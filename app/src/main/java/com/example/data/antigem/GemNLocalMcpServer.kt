package com.example.data.antigem

import android.util.Log
import com.example.data.local.ConsoleLogEntity
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.ui.FridaBoxUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets

private const val TAG = "GemNLocalMcpServer"

data class McpTrafficEntry(
  val timestampMs: Long,
  val direction: String,
  val method: String,
  val summary: String,
  val success: Boolean
)

interface GemNMcpToolDelegate {
  fun currentWorkspaceSnapshot(): FridaBoxUiState
  suspend fun createScriptFromAgent(name: String, category: String, description: String, content: String): Long
  suspend fun attachScriptFromAgent(packageName: String, scriptId: Long): Boolean
  suspend fun configureBridgesFromAgent(javaEnabled: Boolean?, il2cppEnabled: Boolean?)
  suspend fun logAgentEvent(tag: String, message: String)
}

/**
 * Pure userland loopback (127.0.0.1) HTTP + JSON-RPC 2.0 MCP Server embedded inside GemN.
 * Requires ZERO root permissions so AntiGem (antigem/antigem), Antigravity, Claude Code,
 * OpenCode, or Codex on the same device (or PC via `adb forward`) can plug directly into GemN.
 */
class GemNLocalMcpServer(
  private val delegate: GemNMcpToolDelegate,
  private val onTrafficEvent: (McpTrafficEntry) -> Unit
) {
  @Volatile
  private var serverSocket: ServerSocket? = null

  @Volatile
  private var acceptJob: Job? = null

  @Volatile
  var isRunning: Boolean = false
    private set

  @Volatile
  var activePort: Int = DEFAULT_PORT
    private set

  @Volatile
  var authToken: String = ""
    private set

  @Volatile
  var requireToken: Boolean = true

  fun start(
    scope: CoroutineScope,
    port: Int = DEFAULT_PORT,
    token: String,
    requireAuthToken: Boolean
  ): Result<Int> {
    stop()
    val safePort = port.coerceIn(1024, 65535)
    return try {
      val socket = ServerSocket(safePort, 16, InetAddress.getByName("127.0.0.1"))
      serverSocket = socket
      activePort = safePort
      authToken = token
      requireToken = requireAuthToken
      isRunning = true

      acceptJob = scope.launch(Dispatchers.IO) {
        onTrafficEvent(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "SERVER",
            method = "START",
            summary = "GemN MCP Server lắng nghe tại http://127.0.0.1:$safePort/mcp (No-Root)",
            success = true
          )
        )
        while (isActive && !socket.isClosed) {
          val client = try {
            socket.accept()
          } catch (_: SocketException) {
            break
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            Log.w(TAG, "Accept error", e)
            continue
          }
          launch(Dispatchers.IO) {
            handleClient(client)
          }
        }
      }
      Result.success(safePort)
    } catch (e: Exception) {
      isRunning = false
      Log.e(TAG, "Failed to bind 127.0.0.1:$safePort", e)
      Result.failure(e)
    }
  }

  fun stop() {
    isRunning = false
    runCatching { serverSocket?.close() }
    serverSocket = null
    acceptJob?.cancel()
    acceptJob = null
  }

  private suspend fun handleClient(client: Socket) {
    client.soTimeout = 10_000
    client.use { sock ->
      val input = BufferedInputStream(sock.getInputStream())
      val output = sock.getOutputStream()

      val rawHeaderBytes = readUntilHeaderEnd(input) ?: return
      val headerText = rawHeaderBytes.toString(StandardCharsets.UTF_8)
      val lines = headerText.split("\r\n")
      if (lines.isEmpty()) return

      val requestParts = lines.first().split(" ")
      if (requestParts.size < 2) return
      val method = requestParts[0].uppercase()
      val path = requestParts[1].substringBefore("?")

      val headers = mutableMapOf<String, String>()
      for (i in 1 until lines.size) {
        val idx = lines[i].indexOf(':')
        if (idx > 0) {
          val key = lines[i].substring(0, idx).trim().lowercase()
          val value = lines[i].substring(idx + 1).trim()
          headers[key] = value
        }
      }

      val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 512_000) ?: 0
      val bodyBytes = if (contentLength > 0) readExactBytes(input, contentLength) else ByteArray(0)
      val body = bodyBytes.toString(StandardCharsets.UTF_8)

      if (method == "OPTIONS") {
        writeHttpResponse(output, 204, "No Content", "")
        return
      }

      // Health endpoint stays open for local AntiGem port discovery
      if (method == "GET" && path == "/health") {
        val state = delegate.currentWorkspaceSnapshot()
        val payload = JSONObject().apply {
          put("status", "ok")
          put("service", "GemN-MCP-Server")
          put("version", "4.2.0")
          put("noRoot", true)
          put("bind", "127.0.0.1:$activePort")
          put("appsCount", state.guestApps.size)
          put("scriptsCount", state.scripts.size)
          put("runningSessions", state.runningSessionCount)
          put("toolsCount", 6)
        }
        writeHttpResponse(output, 200, "OK", payload.toString())
        return
      }

      // Check local auth token on workspace & MCP RPC endpoints
      if (requireToken && authToken.isNotBlank()) {
        val authHeader = headers["authorization"].orEmpty()
        val customHeader = headers["x-gemn-token"].orEmpty()
        val supplied = when {
          authHeader.startsWith("Bearer ", ignoreCase = true) -> authHeader.removePrefix("Bearer ").trim()
          customHeader.isNotBlank() -> customHeader.trim()
          else -> ""
        }
        if (supplied != authToken) {
          val err = JSONObject().apply {
            put("error", "Unauthorized: missing or invalid local GemN Bearer token")
          }
          onTrafficEvent(
            McpTrafficEntry(
              timestampMs = System.currentTimeMillis(),
              direction = "IN",
              method = "$method $path",
              summary = "Từ chối kết nối: sai mã token bảo mật cục bộ",
              success = false
            )
          )
          writeHttpResponse(output, 401, "Unauthorized", err.toString())
          return
        }
      }

      when {
        method == "GET" && path == "/api/workspace" -> {
          val snap = buildWorkspaceJson(delegate.currentWorkspaceSnapshot())
          onTrafficEvent(
            McpTrafficEntry(
              timestampMs = System.currentTimeMillis(),
              direction = "IN",
              method = "GET /api/workspace",
              summary = "Trả về trạng thái toàn bộ không gian GemN cho agent",
              success = true
            )
          )
          writeHttpResponse(output, 200, "OK", snap.toString())
        }

        method == "POST" && (path == "/mcp" || path == "/") -> {
          val rpcResponse = handleJsonRpcMcp(body)
          writeHttpResponse(output, 200, "OK", rpcResponse.toString())
        }

        else -> {
          val notFound = JSONObject().apply {
            put("error", "Not found. Use GET /health, GET /api/workspace, or POST /mcp")
          }
          writeHttpResponse(output, 404, "Not Found", notFound.toString())
        }
      }
    }
  }

  private suspend fun handleJsonRpcMcp(rawBody: String): JSONObject {
    val req = try {
      JSONObject(rawBody)
    } catch (_: Exception) {
      return jsonRpcError(JSONObject.NULL, -32700, "Invalid JSON payload")
    }

    val id: Any = if (req.has("id")) req.get("id") else JSONObject.NULL
    val rpcMethod = req.optString("method", "")
    val params = req.optJSONObject("params") ?: JSONObject()

    return when (rpcMethod) {
      "initialize" -> {
        onTrafficEvent(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "IN",
            method = "MCP initialize",
            summary = "AntiGem / Agent bắt tay MCP JSON-RPC 2.0 thành công",
            success = true
          )
        )
        jsonRpcResult(
          id,
          JSONObject().apply {
            put("protocolVersion", "2024-11-05")
            put(
              "serverInfo",
              JSONObject().apply {
                put("name", "gemn-android-mcp")
                put("version", "4.2.0")
              }
            )
            put(
              "capabilities",
              JSONObject().apply {
                put("tools", JSONObject())
              }
            )
          }
        )
      }

      "notifications/initialized", "ping" -> {
        jsonRpcResult(id, JSONObject().put("ok", true))
      }

      "tools/list" -> {
        onTrafficEvent(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "IN",
            method = "MCP tools/list",
            summary = "Cung cấp 6 công cụ điều khiển sâu GemN cho AI Agent",
            success = true
          )
        )
        jsonRpcResult(id, JSONObject().put("tools", buildToolManifest()))
      }

      "tools/call" -> {
        val toolName = params.optString("name", "")
        val args = params.optJSONObject("arguments") ?: JSONObject()
        executeTool(id, toolName, args)
      }

      else -> jsonRpcError(id, -32601, "Method not found: $rpcMethod")
    }
  }

  private suspend fun executeTool(id: Any, toolName: String, args: JSONObject): JSONObject {
    val state = delegate.currentWorkspaceSnapshot()
    return try {
      val resultText = when (toolName) {
        "gemn_get_workspace" -> buildWorkspaceJson(state).toString(2)

        "gemn_list_scripts" -> {
          val arr = JSONArray()
          state.scripts.forEach { s -> arr.put(scriptToJson(s, includeCode = args.optBoolean("includeCode", false))) }
          JSONObject().put("count", state.scripts.size).put("scripts", arr).toString(2)
        }

        "gemn_create_script" -> {
          val name = args.optString("name", "").trim()
          val content = args.optString("content", "").trim()
          if (name.isBlank() || content.isBlank()) {
            return jsonRpcError(id, -32602, "Both 'name' and 'content' are required.")
          }
          val category = args.optString("category", "AI Agent").ifBlank { "AI Agent" }
          val desc = args.optString("description", "Tạo bởi AntiGem / AI MCP Agent")
          val newId = delegate.createScriptFromAgent(name, category, desc, content)
          delegate.logAgentEvent("AntiGem-MCP", "Đã nhận kịch bản mới '$name' (id=$newId) qua MCP No-Root")
          JSONObject()
            .put("created", true)
            .put("scriptId", newId)
            .put("name", name)
            .toString(2)
        }

        "gemn_attach_script" -> {
          val pkg = args.optString("packageName", "").trim()
          val scriptId = args.optLong("scriptId", -1L)
          if (pkg.isBlank() || scriptId <= 0L) {
            return jsonRpcError(id, -32602, "Valid 'packageName' and 'scriptId' are required.")
          }
          val ok = delegate.attachScriptFromAgent(pkg, scriptId)
          delegate.logAgentEvent("AntiGem-MCP", "Gán kịch bản #$scriptId vào $pkg -> $ok")
          JSONObject().put("attached", ok).put("packageName", pkg).put("scriptId", scriptId).toString(2)
        }

        "gemn_get_console_logs" -> {
          val limit = args.optInt("limit", 25).coerceIn(1, 100)
          val arr = JSONArray()
          state.consoleLogs.take(limit).forEach { log -> arr.put(logToJson(log)) }
          JSONObject().put("count", arr.length()).put("logs", arr).toString(2)
        }

        "gemn_configure_bridges" -> {
          val javaOpt = if (args.has("javaBridgeEnabled")) args.optBoolean("javaBridgeEnabled") else null
          val il2cppOpt = if (args.has("il2cppBridgeEnabled")) args.optBoolean("il2cppBridgeEnabled") else null
          delegate.configureBridgesFromAgent(javaOpt, il2cppOpt)
          delegate.logAgentEvent("AntiGem-MCP", "Cập nhật Runtime Bridges: java=$javaOpt, il2cpp=$il2cppOpt")
          JSONObject()
            .put("updated", true)
            .put("javaBridgeEnabled", javaOpt ?: state.bridgeConfig.javaBridgeEnabled)
            .put("il2cppBridgeEnabled", il2cppOpt ?: state.bridgeConfig.il2cppBridgeEnabled)
            .toString(2)
        }

        else -> return jsonRpcError(id, -32602, "Unknown tool: $toolName")
      }

      onTrafficEvent(
        McpTrafficEntry(
          timestampMs = System.currentTimeMillis(),
          direction = "TOOL",
          method = toolName,
          summary = "Thực thi công cụ MCP '$toolName' thành công",
          success = true
        )
      )

      jsonRpcResult(
        id,
        JSONObject().put(
          "content",
          JSONArray().put(
            JSONObject()
              .put("type", "text")
              .put("text", resultText)
          )
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onTrafficEvent(
        McpTrafficEntry(
          timestampMs = System.currentTimeMillis(),
          direction = "TOOL",
          method = toolName,
          summary = "Lỗi thực thi '$toolName': ${e.message}",
          success = false
        )
      )
      jsonRpcError(id, -32000, e.message ?: "Tool execution error")
    }
  }

  private fun buildToolManifest(): JSONArray {
    fun tool(name: String, desc: String, props: JSONObject, required: List<String> = emptyList()): JSONObject {
      val schema = JSONObject()
        .put("type", "object")
        .put("properties", props)
      if (required.isNotEmpty()) {
        schema.put("required", JSONArray(required))
      }
      return JSONObject()
        .put("name", name)
        .put("description", desc)
        .put("inputSchema", schema)
    }

    return JSONArray().apply {
      put(
        tool(
          "gemn_get_workspace",
          "Read all target apps, APK telemetry (DEX, .so, ABI, permissions), pinned Frida Gadget, bridges, and active sessions in GemN.",
          JSONObject()
        )
      )
      put(
        tool(
          "gemn_list_scripts",
          "List JavaScript Frida scripts stored in GemN.",
          JSONObject().put("includeCode", JSONObject().put("type", "boolean").put("description", "Include full JS source code"))
        )
      )
      put(
        tool(
          "gemn_create_script",
          "Create and save a new Frida JavaScript script directly into GemN's script library.",
          JSONObject()
            .put("name", JSONObject().put("type", "string").put("description", "Filename e.g. trace_http.js"))
            .put("category", JSONObject().put("type", "string").put("description", "Category label"))
            .put("description", JSONObject().put("type", "string").put("description", "Short description"))
            .put("content", JSONObject().put("type", "string").put("description", "JavaScript source code")),
          required = listOf("name", "content")
        )
      )
      put(
        tool(
          "gemn_attach_script",
          "Attach an existing scriptId to a target guest app packageName in GemN.",
          JSONObject()
            .put("packageName", JSONObject().put("type", "string"))
            .put("scriptId", JSONObject().put("type", "integer")),
          required = listOf("packageName", "scriptId")
        )
      )
      put(
        tool(
          "gemn_get_console_logs",
          "Fetch recent live Console logs from GemN sessions.",
          JSONObject().put("limit", JSONObject().put("type", "integer").put("description", "Max log entries (1..100)"))
        )
      )
      put(
        tool(
          "gemn_configure_bridges",
          "Enable or disable Frida 17.x Java / IL2CPP Runtime Bridges in GemN.",
          JSONObject()
            .put("javaBridgeEnabled", JSONObject().put("type", "boolean"))
            .put("il2cppBridgeEnabled", JSONObject().put("type", "boolean"))
        )
      )
    }
  }

  private fun buildWorkspaceJson(state: FridaBoxUiState): JSONObject = JSONObject().apply {
    put("app", "GemN")
    put("deviceAbi", state.deviceAbi)
    put("pinnedGadget", state.pinnedGadget?.tagName ?: "none")
    put("bridgesSupported", state.bridgesSupportedByGadget)
    put("javaBridgeEnabled", state.bridgeConfig.javaBridgeEnabled)
    put("il2cppBridgeEnabled", state.bridgeConfig.il2cppBridgeEnabled)
    put("runningSessionCount", state.runningSessionCount)
    put(
      "guestApps",
      JSONArray().apply {
        state.guestApps.forEach { put(guestToJson(it)) }
      }
    )
    put("scriptsCount", state.scripts.size)
  }

  private fun guestToJson(app: GuestAppEntity): JSONObject = JSONObject().apply {
    put("packageName", app.packageName)
    put("appName", app.appName)
    put("versionName", app.versionName)
    put("launchMode", app.launchMode)
    put("abi", app.detectedAbis)
    put("dexCount", app.dexCount)
    put("nativeLibCount", app.nativeLibCount)
    put("permissionCount", app.permissionCount)
    put("targetSdk", app.targetSdk)
    put("debuggable", app.isDebuggable)
    put("attachedScriptIds", JSONArray(app.scriptIdSet.toList()))
  }

  private fun scriptToJson(script: ScriptEntity, includeCode: Boolean): JSONObject = JSONObject().apply {
    put("id", script.id)
    put("name", script.name)
    put("category", script.category)
    put("description", script.description)
    if (includeCode) put("content", script.content)
  }

  private fun logToJson(log: ConsoleLogEntity): JSONObject = JSONObject().apply {
    put("timestamp", log.timestamp)
    put("packageName", log.packageName)
    put("level", log.level)
    put("tag", log.tag)
    put("message", log.message)
  }

  private fun jsonRpcResult(id: Any, result: JSONObject): JSONObject = JSONObject().apply {
    put("jsonrpc", "2.0")
    put("id", id)
    put("result", result)
  }

  private fun jsonRpcError(id: Any, code: Int, message: String): JSONObject = JSONObject().apply {
    put("jsonrpc", "2.0")
    put("id", id)
    put("error", JSONObject().put("code", code).put("message", message))
  }

  private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
    val buffer = ByteArrayOutputStream()
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    while (buffer.size() < 16_384) {
      val b = input.read()
      if (b == -1) return if (buffer.size() > 0) buffer.toByteArray() else null
      buffer.write(b)
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
        return buffer.toByteArray()
      }
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }
    return buffer.toByteArray()
  }

  private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
    val data = ByteArray(length)
    var offset = 0
    while (offset < length) {
      val read = input.read(data, offset, length - offset)
      if (read == -1) break
      offset += read
    }
    return if (offset == length) data else data.copyOf(offset)
  }

  private fun writeHttpResponse(output: OutputStream, statusCode: Int, statusText: String, jsonBody: String) {
    val bodyBytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
    val header = buildString {
      append("HTTP/1.1 $statusCode $statusText\r\n")
      append("Content-Type: application/json; charset=utf-8\r\n")
      append("Content-Length: ${bodyBytes.size}\r\n")
      append("Access-Control-Allow-Origin: http://127.0.0.1\r\n")
      append("Access-Control-Allow-Headers: Content-Type, Authorization, X-GemN-Token\r\n")
      append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
      append("Connection: close\r\n\r\n")
    }
    output.write(header.toByteArray(StandardCharsets.UTF_8))
    if (bodyBytes.isNotEmpty()) {
      output.write(bodyBytes)
    }
    output.flush()
  }

  companion object {
    const val DEFAULT_PORT = 1248
  }
}
