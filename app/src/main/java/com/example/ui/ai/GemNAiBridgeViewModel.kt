package com.example.ui.ai

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.antigem.AntiGemBridgeClient
import com.example.data.antigem.AntiGemHandshakeResult
import com.example.data.antigem.AntiGemPortProbeResult
import com.example.data.antigem.DEFAULT_LOCAL_MCP_PORT
import com.example.data.antigem.McpTrafficEntry
import com.example.debugbridge.DevBridgeActionDelegate
import com.example.debugbridge.DevBridgePlatform
import com.example.debugbridge.DevNetworkCaptureEntry
import com.example.ui.FridaBoxUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.security.SecureRandom

private const val TAG = "GemNAiBridgeVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded"
)

data class AiGeneratedScriptDraft(
  val name: String,
  val category: String,
  val description: String,
  val content: String,
  val targetPackageSuggestion: String
)

data class AiChatMessage(
  val id: Long,
  val isUser: Boolean,
  val text: String,
  val scriptDraft: AiGeneratedScriptDraft? = null,
  val isSavedToLibrary: Boolean = false
)

sealed interface AiTurnState {
  data object Idle : AiTurnState
  data object Loading : AiTurnState
  data class Streaming(val partialText: String) : AiTurnState
  data class Error(val message: String) : AiTurnState
}

data class AiAndAntiGemUiState(
  // Deep Gemini AI state
  val messages: List<AiChatMessage> = emptyList(),
  val turnState: AiTurnState = AiTurnState.Idle,
  val isGeneratingScript: Boolean = false,
  val lastScriptError: String? = null,
  val includeWorkspaceContext: Boolean = true,

  // Embedded GemN Debug-Only No-Root Deep MCP + REST Bridge (BuildConfig.DEBUG isolated)
  val isDebugBridgeSupported: Boolean = DevBridgePlatform.isDebugBuildEnabled,
  val localMcpRunning: Boolean = false,
  val localMcpPort: Int = DEFAULT_LOCAL_MCP_PORT,
  val localMcpToken: String = "",
  val requireLocalToken: Boolean = true,
  val allowSqliteWrites: Boolean = false,
  val localServerError: String? = null,
  val mcpTrafficLogs: List<McpTrafficEntry> = emptyList(),
  val networkCaptures: List<DevNetworkCaptureEntry> = emptyList(),
  val selfTestResult: AntiGemHandshakeResult? = null,
  val isRunningSelfTest: Boolean = false,
  val quickProbeTitle: String? = null,
  val quickProbeResult: String? = null,
  val isRunningQuickProbe: Boolean = false,

  // Outbound AntiGem No-Root Bridge Client state (connects to 127.0.0.1:1244/1245/1246 or PC LAN)
  val antiGemHost: String = "127.0.0.1",
  val antiGemBridgePort: Int = 1244,
  val antiGemHubPort: Int = 1245,
  val antiGemMcpPort: Int = 1246,
  val antiGemBearerToken: String = "",
  val isProbingAntiGem: Boolean = false,
  val portProbes: List<AntiGemPortProbeResult> = emptyList(),
  val isHandshakingAntiGem: Boolean = false,
  val antiGemHandshake: AntiGemHandshakeResult? = null
)

class GemNAiBridgeViewModel(
  application: Application,
  private val toolDelegate: DevBridgeActionDelegate
) : ViewModel() {

  private val bridgeClient = AntiGemBridgeClient()
  private val serverHandle = DevBridgePlatform.createServerHandle(
    application = application,
    delegate = toolDelegate
  )

  private val chatHistory = mutableListOf<Content>()
  private var nextMessageId = 1L

  private val _uiState = MutableStateFlow(
    AiAndAntiGemUiState(
      isDebugBridgeSupported = serverHandle.isSupportedInThisBuild,
      localMcpToken = generateLocalToken()
    )
  )
  val uiState: StateFlow<AiAndAntiGemUiState> = _uiState.asStateFlow()

  private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

  private val systemPrompt = content {
    text(
      """
      Bạn là trợ lý kỹ thuật AI chuyên sâu được cắm trực tiếp vào ứng dụng GemN trên Android (không cần Root).
      Vai trò của bạn:
      - Phân tích cấu trúc APK hợp pháp (DEX, thư viện .so, ABI, quyền, Target SDK), đọc log Console và hướng dẫn cấu hình Frida Gadget 17.x + Java/IL2CPP Runtime Bridges.
      - Hướng dẫn kết nối sâu không cần Root giữa GemN và AntiGem (github.com/antigem/antigem: Bridge 1244, Hub 1245, MCP 1246 và GemN Embedded MCP Server 1248).
      - Viết kịch bản JavaScript phân tích động/quan sát hành vi (logging, tracing, TLS inspection, Activity lifecycle, Unity IL2CPP diagnostics) phục vụ kiểm thử bảo mật và phát triển ứng dụng hợp pháp.
      - Luôn trả lời bằng tiếng Việt rõ ràng, thực tế, ngắn gọn và đi thẳng vào giải pháp kỹ thuật.
      """.trimIndent()
    )
  }

  private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = systemPrompt,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      }
    )

  private val primaryChatModel by lazy {
    createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackChatModel by lazy {
    createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val scriptSchema = Schema.obj(
    properties = mapOf(
      "name" to Schema.string(description = "Filename ending in .js using snake_case"),
      "category" to Schema.enumeration(
        values = listOf("Mạng", "Vòng đời", "Mã hóa", "IL2CPP", "Native", "Bảo mật", "AI Agent"),
        description = "Category label in Vietnamese"
      ),
      "description" to Schema.string(description = "Short Vietnamese description of what the script observes"),
      "content" to Schema.string(description = "Complete valid Frida JavaScript source code"),
      "targetPackageSuggestion" to Schema.string(description = "Suggested package name from workspace or empty string")
    ),
    optionalProperties = listOf("targetPackageSuggestion")
  )

  private fun createScriptModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = systemPrompt,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scriptSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      }
    )

  private val primaryScriptModel by lazy {
    createScriptModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackScriptModel by lazy {
    createScriptModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  init {
    viewModelScope.launch {
      serverHandle.networkCaptures.collect { captures ->
        _uiState.update { it.copy(networkCaptures = captures) }
      }
    }
    // Auto-start embedded loopback Debug Bridge only on DEBUG builds (zero footprint in release)
    if (serverHandle.isSupportedInThisBuild) {
      startLocalMcpServer()
    }
  }

  override fun onCleared() {
    super.onCleared()
    serverHandle.stop()
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  fun setIncludeWorkspaceContext(enabled: Boolean) {
    _uiState.update { it.copy(includeWorkspaceContext = enabled) }
  }

  fun clearChat() {
    chatHistory.clear()
    _uiState.update { it.copy(messages = emptyList(), turnState = AiTurnState.Idle, lastScriptError = null) }
  }

  fun sendChatPrompt(rawPrompt: String) {
    val userText = rawPrompt.trim()
    if (userText.isEmpty() || _uiState.value.turnState is AiTurnState.Loading || _uiState.value.turnState is AiTurnState.Streaming) {
      return
    }

    val userMsg = AiChatMessage(id = nextMessageId++, isUser = true, text = userText)
    _uiState.update {
      it.copy(
        messages = it.messages + userMsg,
        turnState = AiTurnState.Loading
      )
    }

    val fullPrompt = if (_uiState.value.includeWorkspaceContext) {
      buildWorkspaceContextHeader() + "\n\nYêu cầu của người dùng:\n" + userText
    } else {
      userText
    }

    viewModelScope.launch {
      try {
        val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
          _uiState.update { it.copy(turnState = AiTurnState.Loading) }
          val chat = model.startChat(history = chatHistory.toList())
          val accumulated = StringBuilder()
          chat.sendMessageStream(fullPrompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              accumulated.append(delta)
              _uiState.update { it.copy(turnState = AiTurnState.Streaming(accumulated.toString())) }
            }
          }
          accumulated.toString()
        }

        if (replyText.isNotBlank()) {
          chatHistory.add(content("user") { text(fullPrompt) })
          chatHistory.add(content("model") { text(replyText) })
          // Keep history compact
          if (chatHistory.size > 16) {
            chatHistory.subList(0, chatHistory.size - 16).clear()
          }
          val aiMsg = AiChatMessage(id = nextMessageId++, isUser = false, text = replyText)
          _uiState.update {
            it.copy(
              messages = it.messages + aiMsg,
              turnState = AiTurnState.Idle
            )
          }
          toolDelegate.logAgentEvent("GemN-AI", "Gemini phản hồi thành công (${replyText.length} ký tự)")
        } else {
          _uiState.update {
            it.copy(turnState = AiTurnState.Error("Mô hình Gemini trả về nội dung trống. Vui lòng thử lại."))
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Chat timed out after fallback", e)
        _uiState.update {
          it.copy(turnState = AiTurnState.Error("Quá thời gian phản hồi AI. Kiểm tra mạng và thử lại."))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Chat inference failed", e)
        _uiState.update {
          it.copy(turnState = AiTurnState.Error(e.localizedMessage ?: "Không thể kết nối Firebase AI Logic."))
        }
      }
    }
  }

  /**
   * Uses Gemini structured JSON output (Schema.obj + responseSchema) to generate a complete
   * Frida JavaScript script ready to save directly into GemN and attach to an app!
   */
  fun generateStructuredFridaScript(goal: String) {
    val trimmedGoal = goal.trim()
    if (trimmedGoal.isEmpty() || _uiState.value.isGeneratingScript) return

    val userMsg = AiChatMessage(
      id = nextMessageId++,
      isUser = true,
      text = "[Tạo kịch bản JS tự động] $trimmedGoal"
    )
    _uiState.update {
      it.copy(
        messages = it.messages + userMsg,
        isGeneratingScript = true,
        lastScriptError = null
      )
    }

    val prompt = buildWorkspaceContextHeader() + "\n\n" +
      "Hãy tạo một kịch bản Frida JavaScript hoàn chỉnh, sạch, dễ đọc cho mục tiêu sau: $trimmedGoal"

    viewModelScope.launch {
      try {
        val jsonString = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
          val buffer = StringBuilder()
          model.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString()
        }

        if (jsonString.isBlank()) {
          _uiState.update {
            it.copy(
              isGeneratingScript = false,
              lastScriptError = "AI không trả về dữ liệu kịch bản JSON."
            )
          }
          return@launch
        }

        val json = JSONObject(jsonString)
        val rawName = json.getString("name").trim()
        val finalName = if (rawName.endsWith(".js")) rawName else "$rawName.js"
        val draft = AiGeneratedScriptDraft(
          name = finalName,
          category = json.optString("category", "AI Agent"),
          description = json.optString("description", "Kịch bản do GemN AI sinh tự động."),
          content = json.getString("content"),
          targetPackageSuggestion = json.optString("targetPackageSuggestion", "")
        )

        val aiMsg = AiChatMessage(
          id = nextMessageId++,
          isUser = false,
          text = "Đã tạo kịch bản **${draft.name}** (${draft.category}): ${draft.description}\nNhấn nút bên dưới để lưu trực tiếp vào kho GemN hoặc gán ngay vào ứng dụng đích.",
          scriptDraft = draft
        )
        _uiState.update {
          it.copy(
            messages = it.messages + aiMsg,
            isGeneratingScript = false
          )
        }
        toolDelegate.logAgentEvent("GemN-AI", "Đã sinh kịch bản cấu trúc '${draft.name}'")
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Structured script generation timed out", e)
        _uiState.update {
          it.copy(
            isGeneratingScript = false,
            lastScriptError = "Quá thời gian tạo kịch bản AI. Vui lòng thử lại."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Structured script generation failed", e)
        _uiState.update {
          it.copy(
            isGeneratingScript = false,
            lastScriptError = e.localizedMessage ?: "Lỗi tạo kịch bản JSON từ Gemini."
          )
        }
      }
    }
  }

  fun saveDraftToGemN(messageId: Long, attachToPackage: String? = null) {
    val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
    val draft = msg.scriptDraft ?: return
    viewModelScope.launch {
      val scriptId = toolDelegate.createScriptFromAgent(
        name = draft.name,
        category = draft.category,
        description = draft.description,
        content = draft.content
      )
      var attachedPkg: String? = null
      if (!attachToPackage.isNullOrBlank()) {
        val ok = toolDelegate.attachScriptFromAgent(attachToPackage, scriptId)
        if (ok) attachedPkg = attachToPackage
      }
      _uiState.update { state ->
        state.copy(
          messages = state.messages.map {
            if (it.id == messageId) it.copy(isSavedToLibrary = true) else it
          }
        )
      }
      val notice = if (attachedPkg != null) {
        "Đã lưu '${draft.name}' vào GemN và gán thẳng vào $attachedPkg"
      } else {
        "Đã lưu '${draft.name}' vào Kho Kịch bản GemN"
      }
      _toastEvents.tryEmit(notice)
    }
  }

  // --- Embedded GemN Debug-Only Loopback Bridge Controls ---

  fun setLocalMcpPort(portText: String) {
    val parsed = portText.filter { it.isDigit() }.toIntOrNull() ?: return
    _uiState.update { it.copy(localMcpPort = parsed.coerceIn(1024, 65535)) }
  }

  fun setRequireLocalToken(required: Boolean) {
    _uiState.update { it.copy(requireLocalToken = required) }
    serverHandle.updateConfig(
      requireAuthToken = required,
      allowSqliteWrites = _uiState.value.allowSqliteWrites
    )
  }

  fun setAllowSqliteWrites(allow: Boolean) {
    _uiState.update { it.copy(allowSqliteWrites = allow) }
    serverHandle.updateConfig(
      requireAuthToken = _uiState.value.requireLocalToken,
      allowSqliteWrites = allow
    )
    _toastEvents.tryEmit(
      if (allow) "Đã bật ghi SQLite (Write) qua Debug Bridge"
      else "Đã khóa SQLite về chế độ Chỉ Đọc (Read-Only)"
    )
  }

  fun clearNetworkCaptures() {
    serverHandle.clearNetworkCaptures()
    _toastEvents.tryEmit("Đã xóa bộ đệm vòng HTTPS")
  }

  fun regenerateLocalToken() {
    val newToken = generateLocalToken()
    _uiState.update { it.copy(localMcpToken = newToken) }
    if (serverHandle.isRunning) {
      startLocalMcpServer()
    }
    _toastEvents.tryEmit("Đã tạo X-Dev-Token mới cho AntiGem")
  }

  fun toggleLocalMcpServer(enable: Boolean) {
    if (enable) startLocalMcpServer() else stopLocalMcpServer()
  }

  fun startLocalMcpServer() {
    val state = _uiState.value
    if (!serverHandle.isSupportedInThisBuild) {
      _uiState.update {
        it.copy(
          localMcpRunning = false,
          localServerError = "Cổng Debug nội bộ bị tắt hoàn toàn ở bản Release (cách ly bằng src/debug/ & BuildConfig.DEBUG)."
        )
      }
      return
    }
    val result = serverHandle.start(
      scope = viewModelScope,
      port = state.localMcpPort,
      devToken = state.localMcpToken,
      requireAuthToken = state.requireLocalToken,
      allowSqliteWrites = state.allowSqliteWrites,
      onTrafficEvent = { entry ->
        _uiState.update { current ->
          current.copy(mcpTrafficLogs = (listOf(entry) + current.mcpTrafficLogs).take(50))
        }
      }
    )
    result.onSuccess { boundPort ->
      _uiState.update {
        it.copy(
          localMcpRunning = true,
          localMcpPort = boundPort,
          localServerError = null
        )
      }
    }.onFailure { err ->
      _uiState.update {
        it.copy(
          localMcpRunning = false,
          localServerError = "Không mở được cổng 127.0.0.1:${state.localMcpPort}: ${err.localizedMessage ?: "Cổng đang bận"}"
        )
      }
    }
  }

  fun stopLocalMcpServer() {
    serverHandle.stop()
    _uiState.update { it.copy(localMcpRunning = false) }
  }

  fun runLocalMcpSelfTest() {
    val state = _uiState.value
    if (!state.localMcpRunning) {
      _toastEvents.tryEmit("Hãy bật GemN Debug Bridge trước khi tự kiểm tra.")
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningSelfTest = true) }
      val result = bridgeClient.performMcpHandshake(
        endpointUrl = "http://127.0.0.1:${state.localMcpPort}/mcp",
        devToken = if (state.requireLocalToken) state.localMcpToken else ""
      )
      _uiState.update {
        it.copy(
          isRunningSelfTest = false,
          selfTestResult = result
        )
      }
      _toastEvents.tryEmit(result.rawDetail)
    }
  }

  fun runDeepQuickProbe(path: String, label: String) {
    val state = _uiState.value
    if (!state.localMcpRunning) {
      _toastEvents.tryEmit("Hãy bật GemN Debug Bridge trên 127.0.0.1:${state.localMcpPort} trước.")
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningQuickProbe = true, quickProbeTitle = label) }
      val token = if (state.requireLocalToken) state.localMcpToken else ""
      val res = bridgeClient.fetchLocalDebugEndpoint(
        port = state.localMcpPort,
        path = path,
        devToken = token
      )
      res.onSuccess { rawJson ->
        val pretty = runCatching { JSONObject(rawJson).toString(2) }.getOrDefault(rawJson)
        _uiState.update {
          it.copy(
            isRunningQuickProbe = false,
            quickProbeTitle = "$label • GET $path",
            quickProbeResult = pretty.take(2600)
          )
        }
        _toastEvents.tryEmit("Đã đọc $label trực tiếp qua 127.0.0.1:${state.localMcpPort}")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isRunningQuickProbe = false,
            quickProbeTitle = "$label • Lỗi",
            quickProbeResult = err.localizedMessage ?: err.javaClass.simpleName
          )
        }
        _toastEvents.tryEmit("Lỗi đọc $label: ${err.localizedMessage}")
      }
    }
  }

  // --- Outbound AntiGem No-Root Bridge Controls (1244 / 1245 / 1246) ---

  fun updateAntiGemConfig(
    host: String,
    bridgePort: String,
    hubPort: String,
    mcpPort: String,
    token: String
  ) {
    _uiState.update { current ->
      current.copy(
        antiGemHost = host.trim().ifBlank { "127.0.0.1" },
        antiGemBridgePort = bridgePort.toIntOrNull()?.coerceIn(1, 65535) ?: current.antiGemBridgePort,
        antiGemHubPort = hubPort.toIntOrNull()?.coerceIn(1, 65535) ?: current.antiGemHubPort,
        antiGemMcpPort = mcpPort.toIntOrNull()?.coerceIn(1, 65535) ?: current.antiGemMcpPort,
        antiGemBearerToken = token.trim()
      )
    }
  }

  fun probeAntiGemNoRoot() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isProbingAntiGem = true) }
      val results = bridgeClient.probeAntiGemPorts(
        host = state.antiGemHost,
        bridgePort = state.antiGemBridgePort,
        hubPort = state.antiGemHubPort,
        mcpPort = state.antiGemMcpPort,
        devToken = state.antiGemBearerToken
      )
      val openCount = results.count { it.reachable }
      _uiState.update {
        it.copy(
          isProbingAntiGem = false,
          portProbes = results
        )
      }
      toolDelegate.logAgentEvent(
        "AntiGem-Probe",
        "Quét AntiGem No-Root trên ${state.antiGemHost}: $openCount/3 cổng hoạt động"
      )
      _toastEvents.tryEmit(
        if (openCount > 0) "Phát hiện $openCount/3 dịch vụ AntiGem đang chạy!"
        else "Chưa thấy AntiGem chạy trên ${state.antiGemHost} (1244/1245/1246)"
      )
    }
  }

  fun handshakeAntiGemMcp() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isHandshakingAntiGem = true) }
      val url = "http://${state.antiGemHost}:${state.antiGemMcpPort}/mcp"
      val res = bridgeClient.performMcpHandshake(url, state.antiGemBearerToken)
      _uiState.update {
        it.copy(
          isHandshakingAntiGem = false,
          antiGemHandshake = res
        )
      }
      toolDelegate.logAgentEvent("AntiGem-MCP", res.rawDetail)
      _toastEvents.tryEmit(res.rawDetail)
    }
  }

  private fun buildWorkspaceContextHeader(): String {
    val ws: FridaBoxUiState = toolDelegate.currentWorkspaceSnapshot()
    val bridgeState = _uiState.value
    return buildString {
      appendLine("[NGỮ CẢNH THỜI GIAN THỰC CỦA GEMN]")
      appendLine("- ABI thiết bị: ${ws.deviceAbi}")
      appendLine("- Frida Gadget đang ghim: ${ws.pinnedGadget?.tagName ?: "chưa ghim"} (Hỗ trợ Bridge 17+: ${ws.bridgesSupportedByGadget})")
      appendLine("- Runtime Bridges: Java=${ws.bridgeConfig.javaBridgeEnabled} (v${ws.bridgeConfig.javaBridgeVersion}), IL2CPP=${ws.bridgeConfig.il2cppBridgeEnabled} (v${ws.bridgeConfig.il2cppBridgeVersion})")
      appendLine("- GemN Embedded MCP Server (No-Root): ${if (bridgeState.localMcpRunning) "BẬT tại 127.0.0.1:${bridgeState.localMcpPort}/mcp" else "TẮT"}")
      appendLine("- Ứng dụng đích (${ws.guestApps.size}):")
      ws.guestApps.take(8).forEach { app ->
        appendLine("  * ${app.appName} (${app.packageName}) | mode=${app.launchMode} | ${app.dexCount} DEX, ${app.nativeLibCount} .so, targetSdk=${app.targetSdk}, scripts=${app.scriptIdSet.size}")
      }
      appendLine("- Kho kịch bản JS (${ws.scripts.size}): ${ws.scripts.take(10).joinToString { "${it.name}[${it.category}]" }}")
      if (ws.consoleLogs.isNotEmpty()) {
        appendLine("- Nhật ký Console gần nhất:")
        ws.consoleLogs.take(8).forEach { log ->
          appendLine("  [${log.level}][${log.tag}] ${log.message.take(140)}")
        }
      }
    }
  }

  private fun generateLocalToken(): String {
    val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    val rng = SecureRandom()
    val suffix = (1..24).map { chars[rng.nextInt(chars.length)] }.joinToString("")
    return "gemn_$suffix"
  }
}
