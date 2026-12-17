package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConsoleLogEntity
import com.example.data.local.FridaBoxDatabase
import com.example.data.local.GadgetReleaseEntity
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.data.local.WorkspacePreferences
import com.example.data.model.ActiveSessionInfo
import com.example.data.model.BridgeConfig
import com.example.data.model.InstalledAppCandidate
import com.example.data.model.LaunchMode
import com.example.data.model.LogLevel
import com.example.data.model.PreFlightFixType
import com.example.data.model.PreFlightIssue
import com.example.data.model.ScriptLintResult
import com.example.data.model.SemVer
import com.example.data.model.SessionState
import com.example.data.remote.FridaGitHubApi
import com.example.data.repository.FridaBoxRepository
import com.example.debugbridge.DevBridgeActionDelegate
import com.example.debugbridge.DevBridgePlatform
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WorkspaceFilter(val label: String) {
  ALL("Tất cả"),
  RUNNING("Đang chạy"),
  ON_DEVICE("Tại máy"),
  COMPUTER("Máy tính"),
  CLEAN("Sạch")
}

data class FridaBoxUiState(
  val guestApps: List<GuestAppEntity> = emptyList(),
  val scripts: List<ScriptEntity> = emptyList(),
  val gadgetReleases: List<GadgetReleaseEntity> = emptyList(),
  val pinnedGadget: GadgetReleaseEntity? = null,
  val consoleLogs: List<ConsoleLogEntity> = emptyList(),
  val activeSessions: Map<String, ActiveSessionInfo> = emptyMap(),
  val bridgeConfig: BridgeConfig = BridgeConfig(),
  val darkTheme: Boolean = true,
  val onboardingDone: Boolean = true,
  val deviceAbi: String = "arm64-v8a",
  val searchQuery: String = "",
  val activeFilter: WorkspaceFilter = WorkspaceFilter.ALL,
  val isSyncingGadgets: Boolean = false,
  val isLoadingInstalledApps: Boolean = false,
  val installedAppCandidates: List<InstalledAppCandidate> = emptyList(),
  val unreadLogCount: Int = 0,
  val isConsoleOpen: Boolean = false,
  val computerAttachSheetPackage: String? = null,
  val composedAgentPreview: Pair<String, String>? = null
) {
  val filteredGuests: List<GuestAppEntity>
    get() = guestApps.filter { app ->
      val matchesQuery = searchQuery.isBlank() ||
        app.appName.contains(searchQuery, ignoreCase = true) ||
        app.packageName.contains(searchQuery, ignoreCase = true)
      val session = activeSessions[app.packageName]
      val matchesFilter = when (activeFilter) {
        WorkspaceFilter.ALL -> true
        WorkspaceFilter.RUNNING -> session != null && session.state != SessionState.STOPPED
        WorkspaceFilter.ON_DEVICE -> app.parsedMode == LaunchMode.ON_DEVICE
        WorkspaceFilter.COMPUTER -> app.parsedMode == LaunchMode.COMPUTER
        WorkspaceFilter.CLEAN -> app.parsedMode == LaunchMode.CLEAN
      }
      matchesQuery && matchesFilter
    }

  val pinnedSemVer: SemVer?
    get() = SemVer.parse(pinnedGadget?.tagName)

  val bridgesSupportedByGadget: Boolean
    get() = pinnedSemVer?.supportsRuntimeBridges() == true

  val runningSessionCount: Int
    get() = activeSessions.values.count { it.state != SessionState.STOPPED }

  val primaryActiveSession: ActiveSessionInfo?
    get() = activeSessions.values.firstOrNull { it.state != SessionState.STOPPED }
}

private data class LocalTransientState(
  val activeSessions: Map<String, ActiveSessionInfo> = emptyMap(),
  val searchQuery: String = "",
  val activeFilter: WorkspaceFilter = WorkspaceFilter.ALL,
  val isSyncingGadgets: Boolean = false,
  val isLoadingInstalledApps: Boolean = false,
  val installedAppCandidates: List<InstalledAppCandidate> = emptyList(),
  val unreadLogCount: Int = 0,
  val isConsoleOpen: Boolean = false,
  val computerAttachSheetPackage: String? = null,
  val composedAgentPreview: Pair<String, String>? = null
)

class FridaBoxViewModel(application: Application) : AndroidViewModel(application), DevBridgeActionDelegate {

  private val repository = FridaBoxRepository(
    context = application.applicationContext,
    db = FridaBoxDatabase.getInstance(application.applicationContext),
    api = FridaGitHubApi.create(),
    preferences = WorkspacePreferences(application.applicationContext)
  )

  private val localState = MutableStateFlow(LocalTransientState())
  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarEvents = _snackbarEvents.asSharedFlow()

  private val _launchNativePackageEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val launchNativePackageEvent = _launchNativePackageEvent.asSharedFlow()

  val uiState: StateFlow<FridaBoxUiState> = combine(
    repository.guestApps,
    repository.scripts,
    repository.gadgetReleases,
    repository.pinnedGadget,
    repository.consoleLogs,
    repository.preferences.bridgeConfig,
    repository.preferences.darkTheme,
    repository.preferences.onboardingDone,
    localState
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val guests = values[0] as List<GuestAppEntity>
    @Suppress("UNCHECKED_CAST")
    val scripts = values[1] as List<ScriptEntity>
    @Suppress("UNCHECKED_CAST")
    val releases = values[2] as List<GadgetReleaseEntity>
    val pinned = values[3] as GadgetReleaseEntity?
    @Suppress("UNCHECKED_CAST")
    val logs = values[4] as List<ConsoleLogEntity>
    val bridges = values[5] as BridgeConfig
    val dark = values[6] as Boolean
    val onboardingDone = values[7] as Boolean
    val local = values[8] as LocalTransientState

    FridaBoxUiState(
      guestApps = guests,
      scripts = scripts,
      gadgetReleases = releases,
      pinnedGadget = pinned,
      consoleLogs = logs,
      activeSessions = local.activeSessions,
      bridgeConfig = bridges,
      darkTheme = dark,
      onboardingDone = onboardingDone,
      deviceAbi = repository.detectDeviceAbi(),
      searchQuery = local.searchQuery,
      activeFilter = local.activeFilter,
      isSyncingGadgets = local.isSyncingGadgets,
      isLoadingInstalledApps = local.isLoadingInstalledApps,
      installedAppCandidates = local.installedAppCandidates,
      unreadLogCount = local.unreadLogCount,
      isConsoleOpen = local.isConsoleOpen,
      computerAttachSheetPackage = local.computerAttachSheetPackage,
      composedAgentPreview = local.composedAgentPreview
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = FridaBoxUiState(deviceAbi = repository.detectDeviceAbi())
  )

  init {
    DevBridgePlatform.registerNamedTarget("viewmodel", this)
    DevBridgePlatform.registerNamedTarget("repository", repository)
    viewModelScope.launch {
      repository.ensureInitialSeed()
    }
  }

  fun validateScriptSyntax(code: String): ScriptLintResult {
    val state = uiState.value
    val stack = ArrayDeque<Char>()
    var inSingle = false
    var inDouble = false
    var inBacktick = false
    var inLineComment = false
    var i = 0
    while (i < code.length) {
      val c = code[i]
      val next = code.getOrNull(i + 1)
      if (inLineComment) {
        if (c == '\n') inLineComment = false
        i++
        continue
      }
      if (!inSingle && !inDouble && !inBacktick && c == '/' && next == '/') {
        inLineComment = true
        i += 2
        continue
      }
      if (c == '\\' && (inSingle || inDouble || inBacktick)) {
        i += 2
        continue
      }
      when {
        c == '\'' && !inDouble && !inBacktick -> inSingle = !inSingle
        c == '"' && !inSingle && !inBacktick -> inDouble = !inDouble
        c == '`' && !inSingle && !inDouble -> inBacktick = !inBacktick
        !inSingle && !inDouble && !inBacktick -> {
          when (c) {
            '{', '(', '[' -> stack.addLast(c)
            '}' -> if (stack.removeLastOrNull() != '{') {
              return ScriptLintResult(false, "Lỗi cú pháp: thừa hoặc lệch dấu '}'")
            }
            ')' -> if (stack.removeLastOrNull() != '(') {
              return ScriptLintResult(false, "Lỗi cú pháp: thừa hoặc lệch dấu ')'")
            }
            ']' -> if (stack.removeLastOrNull() != '[') {
              return ScriptLintResult(false, "Lỗi cú pháp: thừa hoặc lệch dấu ']'")
            }
          }
        }
      }
      i++
    }

    if (inSingle || inDouble || inBacktick) {
      return ScriptLintResult(false, "Lỗi cú pháp: chuỗi ký tự chưa được đóng ngoặc")
    }
    if (stack.isNotEmpty()) {
      return ScriptLintResult(false, "Lỗi cú pháp: thiếu dấu đóng cho '${stack.last()}'")
    }

    val warnings = mutableListOf<String>()
    if (code.contains("Il2Cpp.") && (!state.bridgesSupportedByGadget || !state.bridgeConfig.il2cppBridgeEnabled)) {
      warnings += "Kịch bản dùng Il2Cpp nhưng Cầu nối IL2CPP đang tắt hoặc Gadget < 17.0.0"
    }
    if (code.contains("Java.perform") && state.bridgesSupportedByGadget && !state.bridgeConfig.javaBridgeEnabled) {
      warnings += "Kịch bản dùng Java.perform nhưng Cầu nối Java (Frida 17+) đang tắt"
    }

    return ScriptLintResult(
      isValid = true,
      summary = if (warnings.isEmpty()) "Cú pháp hợp lệ" else "Hợp lệ (${warnings.size} lưu ý cầu nối)",
      warnings = warnings
    )
  }

  fun evaluatePreFlight(app: GuestAppEntity): List<PreFlightIssue> {
    val state = uiState.value
    val issues = mutableListOf<PreFlightIssue>()
    val mode = app.parsedMode

    if (mode != LaunchMode.CLEAN && state.pinnedGadget == null) {
      issues += PreFlightIssue(
        title = "Chưa ghim Frida Gadget",
        detail = "Hãy ghim một bản Frida Gadget khớp kiến trúc ${state.deviceAbi} trước khi chạy.",
        fixLabel = "Mở Gadget",
        fixType = PreFlightFixType.OPEN_GADGETS,
        isBlocking = true
      )
    }

    if (mode == LaunchMode.ON_DEVICE) {
      val attached = state.scripts.filter { it.id in app.scriptIdSet }
      if (attached.isEmpty()) {
        issues += PreFlightIssue(
          title = "Chưa gán kịch bản JS",
          detail = "Chế độ Tại máy cần ít nhất 1 kịch bản để tổng hợp tệp Agent chạy nội bộ.",
          fixLabel = "Gán kịch bản",
          fixType = PreFlightFixType.OPEN_SCRIPTS,
          isBlocking = true
        )
      }
      val wantsBridge = state.bridgeConfig.javaBridgeEnabled || state.bridgeConfig.il2cppBridgeEnabled
      if (wantsBridge && state.pinnedGadget != null && !state.bridgesSupportedByGadget) {
        issues += PreFlightIssue(
          title = "Cầu nối Runtime cần Frida ≥ 17.0.0",
          detail = "Gadget ${state.pinnedGadget.tagName} đang ghim chưa hỗ trợ tự động ghép cầu nối Java/IL2CPP.",
          fixLabel = "Đổi sang 17.x",
          fixType = PreFlightFixType.UPGRADE_GADGET_17,
          isBlocking = false
        )
      }
    }

    if (!app.isArm64Ready) {
      issues += PreFlightIssue(
        title = "Không thấy thư viện ARM64",
        detail = "Kiến trúc phát hiện: ${app.detectedAbis}. Ứng dụng đích có thể cần bản ARM64.",
        fixLabel = "Xem chi tiết",
        fixType = PreFlightFixType.OPEN_GADGETS,
        isBlocking = false
      )
    }

    return issues
  }

  fun setSearchQuery(query: String) {
    localState.update { it.copy(searchQuery = query) }
  }

  fun setFilter(filter: WorkspaceFilter) {
    localState.update { it.copy(activeFilter = filter) }
  }

  fun toggleDarkTheme() {
    viewModelScope.launch {
      repository.preferences.setDarkTheme(!uiState.value.darkTheme)
    }
  }

  fun completeOnboarding() {
    viewModelScope.launch {
      repository.preferences.setOnboardingDone(true)
    }
  }

  fun reopenOnboarding() {
    viewModelScope.launch {
      repository.preferences.setOnboardingDone(false)
    }
  }

  fun loadInstalledAppsForClone() {
    viewModelScope.launch {
      localState.update { it.copy(isLoadingInstalledApps = true) }
      val imported = uiState.value.guestApps.map { it.packageName }.toSet()
      val list = repository.listLaunchableInstalledApps(imported)
      localState.update {
        it.copy(
          isLoadingInstalledApps = false,
          installedAppCandidates = list
        )
      }
    }
  }

  fun cloneInstalledApp(candidate: InstalledAppCandidate) {
    viewModelScope.launch {
      val defaultIds = uiState.value.scripts.filter { it.enabledByDefault }.map { it.id }
      repository.cloneInstalledApp(candidate, defaultIds)
        .onSuccess { entity ->
          incrementUnreadLogs()
          _snackbarEvents.tryEmit("Đã nhân bản ${entity.appName} (xác thực SHA-256)")
          loadInstalledAppsForClone()
        }
        .onFailure { err ->
          _snackbarEvents.tryEmit("Nhân bản thất bại: ${err.message ?: "lỗi không xác định"}")
        }
    }
  }

  fun importApkFromSaf(uri: Uri) {
    viewModelScope.launch {
      val defaultIds = uiState.value.scripts.filter { it.enabledByDefault }.map { it.id }
      repository.importApkFromSaf(uri, defaultIds)
        .onSuccess { entity ->
          incrementUnreadLogs()
          _snackbarEvents.tryEmit("Đã nhập ${entity.appName} • SHA-256 toàn vẹn")
        }
        .onFailure { err ->
          _snackbarEvents.tryEmit("Nhập APK thất bại: ${err.message ?: "tệp không hợp lệ"}")
        }
    }
  }

  fun importScriptFromSaf(uri: Uri) {
    viewModelScope.launch {
      repository.importScriptFromSaf(uri)
        .onSuccess { script ->
          incrementUnreadLogs()
          _snackbarEvents.tryEmit("Đã nhập '${script.name}' vào kho nội bộ")
        }
        .onFailure { err ->
          _snackbarEvents.tryEmit("Nhập kịch bản thất bại: ${err.message ?: "không đọc được tệp"}")
        }
    }
  }

  fun setGuestLaunchMode(app: GuestAppEntity, mode: LaunchMode) {
    if (app.parsedMode == mode) return
    viewModelScope.launch {
      repository.updateGuestApp(app.copy(launchMode = mode.name))
      markSessionDirtyIfRunning(app.packageName)
      repository.appendLog(
        packageName = app.packageName,
        level = LogLevel.INFO,
        tag = "Cấu hình",
        message = "Đã chuyển chế độ chạy của ${app.appName} sang '${mode.label}'."
      )
      incrementUnreadLogs()
    }
  }

  fun updateGuestPort(app: GuestAppEntity, port: Int) {
    val validPort = port.coerceIn(1024, 65535)
    viewModelScope.launch {
      repository.updateGuestApp(app.copy(loopbackPort = validPort))
      markSessionDirtyIfRunning(app.packageName)
    }
  }

  fun toggleScriptForGuest(app: GuestAppEntity, scriptId: Long) {
    viewModelScope.launch {
      val set = app.scriptIdSet.toMutableSet()
      if (!set.add(scriptId)) set.remove(scriptId)
      repository.updateGuestApp(app.copy(attachedScriptIds = set.sorted().joinToString(",")))
      markSessionDirtyIfRunning(app.packageName)
    }
  }

  fun removeGuestApp(packageName: String) {
    viewModelScope.launch {
      stopGuestSession(packageName, silent = true)
      repository.deleteGuestApp(packageName)
      _snackbarEvents.tryEmit("Đã gỡ $packageName khỏi không gian làm việc")
    }
  }

  fun launchGuest(app: GuestAppEntity) {
    viewModelScope.launch {
      val state = uiState.value
      val mode = app.parsedMode
      val blocking = evaluatePreFlight(app).firstOrNull { it.isBlocking }
      if (blocking != null) {
        _snackbarEvents.tryEmit("${blocking.title} — ${blocking.fixLabel}")
        return@launch
      }

      repository.updateGuestApp(app.copy(lastLaunchedAt = System.currentTimeMillis()))

      when (mode) {
        LaunchMode.ON_DEVICE -> {
          val attached = state.scripts.filter { it.id in app.scriptIdSet }
          val (_, composedSha) = repository.composePrivateAgent(
            guest = app,
            attachedScripts = attached,
            pinnedGadget = state.pinnedGadget,
            bridges = state.bridgeConfig
          )
          val session = ActiveSessionInfo(
            packageName = app.packageName,
            appName = app.appName,
            mode = mode,
            state = SessionState.RUNNING,
            startedAtMillis = System.currentTimeMillis(),
            loopbackPort = app.loopbackPort,
            activeGadgetTag = state.pinnedGadget?.tagName,
            composedAgentSha256 = composedSha,
            configDirtySinceLaunch = false
          )
          localState.update { it.copy(activeSessions = it.activeSessions + (app.packageName to session)) }

          val bridgesSummary = buildList {
            if (state.bridgesSupportedByGadget && state.bridgeConfig.javaBridgeEnabled) {
              add("Java@${state.bridgeConfig.javaBridgeVersion}")
            }
            if (state.bridgesSupportedByGadget && state.bridgeConfig.il2cppBridgeEnabled) {
              add("IL2CPP@${state.bridgeConfig.il2cppBridgeVersion}")
            }
          }.ifEmpty { listOf("Không dùng") }.joinToString(", ")

          repository.appendLog(
            packageName = app.packageName,
            level = LogLevel.INFO,
            tag = "Gadget",
            message = "Chuẩn bị Frida Gadget ${state.pinnedGadget?.tagName} (${state.deviceAbi}) trước Application.onCreate()."
          )
          repository.appendLog(
            packageName = app.packageName,
            level = LogLevel.HOOK,
            tag = "Agent",
            message = "Đã tổng hợp ${attached.size} kịch bản [Cầu nối: $bridgesSummary] • SHA-256: ${composedSha.take(14)}…"
          )
          incrementUnreadLogs(2)
          _snackbarEvents.tryEmit("Đang mở ${app.appName} ở chế độ Tại máy")
          _launchNativePackageEvent.tryEmit(app.packageName)
        }

        LaunchMode.COMPUTER -> {
          val session = ActiveSessionInfo(
            packageName = app.packageName,
            appName = app.appName,
            mode = mode,
            state = SessionState.PAUSED_WAITING_ATTACH,
            startedAtMillis = System.currentTimeMillis(),
            loopbackPort = app.loopbackPort,
            activeGadgetTag = state.pinnedGadget?.tagName,
            composedAgentSha256 = null,
            configDirtySinceLaunch = false
          )
          localState.update {
            it.copy(
              activeSessions = it.activeSessions + (app.packageName to session),
              computerAttachSheetPackage = app.packageName
            )
          }
          repository.appendLog(
            packageName = app.packageName,
            level = LogLevel.WARN,
            tag = "Chế độ Máy tính",
            message = "Đã tạm dừng trước Application.onCreate() — lắng nghe 127.0.0.1:${app.loopbackPort}. Chạy adb forward & frida attach."
          )
          incrementUnreadLogs()
        }

        LaunchMode.CLEAN -> {
          val session = ActiveSessionInfo(
            packageName = app.packageName,
            appName = app.appName,
            mode = mode,
            state = SessionState.RUNNING,
            startedAtMillis = System.currentTimeMillis(),
            loopbackPort = app.loopbackPort,
            activeGadgetTag = null,
            composedAgentSha256 = null,
            configDirtySinceLaunch = false
          )
          localState.update { it.copy(activeSessions = it.activeSessions + (app.packageName to session)) }
          repository.appendLog(
            packageName = app.packageName,
            level = LogLevel.INFO,
            tag = "Chạy sạch",
            message = "Đã khởi chạy ${app.appName} ở chế độ Sạch (không nạp Frida Gadget)."
          )
          incrementUnreadLogs()
          _launchNativePackageEvent.tryEmit(app.packageName)
        }
      }
    }
  }

  fun markComputerSessionAttached(packageName: String) {
    val existing = localState.value.activeSessions[packageName] ?: return
    localState.update {
      it.copy(
        activeSessions = it.activeSessions + (
          packageName to existing.copy(state = SessionState.RUNNING)
        )
      )
    }
    viewModelScope.launch {
      repository.appendLog(
        packageName = packageName,
        level = LogLevel.HOOK,
        tag = "Chế độ Máy tính",
        message = "Frida trên máy tính đã kết nối cổng 127.0.0.1:${existing.loopbackPort} — tiếp tục Application.onCreate()."
      )
      incrementUnreadLogs()
    }
  }

  fun stopGuestSession(packageName: String, silent: Boolean = false) {
    val existing = localState.value.activeSessions[packageName] ?: return
    localState.update {
      it.copy(
        activeSessions = it.activeSessions - packageName,
        computerAttachSheetPackage = if (it.computerAttachSheetPackage == packageName) null else it.computerAttachSheetPackage
      )
    }
    if (!silent) {
      viewModelScope.launch {
        repository.appendLog(
          packageName = packageName,
          level = LogLevel.INFO,
          tag = "Vòng đời",
          message = "Đã dừng phiên ${existing.appName} và giải phóng tiến trình ảo."
        )
        incrementUnreadLogs()
      }
      _snackbarEvents.tryEmit("Đã dừng ${existing.appName}")
    }
  }

  fun stopAllSessions() {
    val count = uiState.value.runningSessionCount
    if (count == 0) return
    localState.update {
      it.copy(
        activeSessions = emptyMap(),
        computerAttachSheetPackage = null
      )
    }
    viewModelScope.launch {
      repository.appendLog(
        packageName = "he_thong",
        level = LogLevel.INFO,
        tag = "Vòng đời",
        message = "Đã dừng toàn bộ $count phiên đang hoạt động."
      )
      incrementUnreadLogs()
    }
    _snackbarEvents.tryEmit("Đã dừng toàn bộ $count phiên")
  }

  fun restartGuestSession(packageName: String) {
    val app = uiState.value.guestApps.firstOrNull { it.packageName == packageName } ?: return
    stopGuestSession(packageName, silent = true)
    launchGuest(app)
  }

  fun openRunningGuestApp(packageName: String) {
    _launchNativePackageEvent.tryEmit(packageName)
  }

  fun notifyAppLaunchUnavailable(packageName: String) {
    viewModelScope.launch {
      repository.appendLog(
        packageName = packageName,
        level = LogLevel.WARN,
        tag = "Khởi chạy",
        message = "Không tìm thấy gói '$packageName' đã cài trên thiết bị. Chỉ có thể mở trực tiếp ứng dụng đã cài đặt sẵn."
      )
      incrementUnreadLogs()
    }
    _snackbarEvents.tryEmit("Không mở được $packageName: ứng dụng chưa được cài đặt trên máy")
  }

  fun openComputerAttachSheet(packageName: String?) {
    localState.update { it.copy(computerAttachSheetPackage = packageName) }
  }

  fun saveScript(script: ScriptEntity, relaunchActiveGuest: Boolean = false, onSaved: (Long) -> Unit = {}) {
    viewModelScope.launch {
      val saved = repository.saveScript(script)
      incrementUnreadLogs()
      onSaved(saved.id)

      val runningOnDevice = uiState.value.activeSessions.values.filter {
        it.mode == LaunchMode.ON_DEVICE && it.state != SessionState.STOPPED
      }

      if (relaunchActiveGuest && runningOnDevice.isNotEmpty()) {
        runningOnDevice.forEach { restartGuestSession(it.packageName) }
        _snackbarEvents.tryEmit("Đã lưu '${saved.name}' & khởi chạy lại phiên")
      } else {
        runningOnDevice.forEach { markSessionDirtyIfRunning(it.packageName) }
        _snackbarEvents.tryEmit("Đã lưu '${saved.name}'")
      }
    }
  }

  fun duplicateScript(script: ScriptEntity) {
    viewModelScope.launch {
      val copy = repository.duplicateScript(script)
      _snackbarEvents.tryEmit("Đã nhân bản thành '${copy.name}'")
    }
  }

  fun exportScript(uri: Uri, script: ScriptEntity) {
    viewModelScope.launch {
      repository.exportScriptToUri(uri, script)
        .onSuccess { _snackbarEvents.tryEmit("Đã xuất tệp '${script.name}'") }
        .onFailure { _snackbarEvents.tryEmit("Xuất kịch bản thất bại") }
    }
  }

  fun createNewScript(name: String, category: String, templateContent: String, onCreated: (Long) -> Unit) {
    val normalizedName = if (name.endsWith(".js")) name else "$name.js"
    val entity = ScriptEntity(
      name = normalizedName,
      category = category,
      description = "Kịch bản phân tích động tùy chỉnh trong kho GemN.",
      content = templateContent,
      sha256 = "",
      originSha256 = "",
      sourceLabel = "Tạo nội bộ",
      enabledByDefault = false
    )
    saveScript(entity, relaunchActiveGuest = false, onSaved = onCreated)
  }

  fun deleteScript(script: ScriptEntity) {
    viewModelScope.launch {
      repository.deleteScript(script.id)
      _snackbarEvents.tryEmit("Đã xóa '${script.name}'")
    }
  }

  fun syncOfficialGadgetReleases() {
    viewModelScope.launch {
      localState.update { it.copy(isSyncingGadgets = true) }
      repository.refreshOfficialFridaReleases()
        .onSuccess { count ->
          incrementUnreadLogs()
          _snackbarEvents.tryEmit(
            if (count > 0) "Đã đồng bộ $count bản Frida chính thức" else "Danh mục đã là mới nhất"
          )
        }
        .onFailure {
          incrementUnreadLogs()
          _snackbarEvents.tryEmit("Chế độ offline: hiển thị danh mục Frida đã lưu")
        }
      localState.update { it.copy(isSyncingGadgets = false) }
    }
  }

  fun pinGadgetRelease(tagName: String) {
    viewModelScope.launch {
      repository.pinGadgetRelease(tagName)
      uiState.value.activeSessions.keys.forEach { markSessionDirtyIfRunning(it) }
      incrementUnreadLogs()
      _snackbarEvents.tryEmit("Đã ghim Frida Gadget $tagName")
    }
  }

  fun pinLatest17Gadget() {
    val target = uiState.value.gadgetReleases.firstOrNull {
      SemVer.parse(it.tagName)?.supportsRuntimeBridges() == true
    }
    if (target != null) {
      pinGadgetRelease(target.tagName)
    } else {
      syncOfficialGadgetReleases()
    }
  }

  fun setJavaBridgeEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.preferences.setJavaBridgeEnabled(enabled)
      markAllOnDeviceDirty()
    }
  }

  fun setJavaBridgeVersion(version: String) {
    viewModelScope.launch {
      repository.preferences.setJavaBridgeVersion(version)
      markAllOnDeviceDirty()
    }
  }

  fun setIl2cppBridgeEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.preferences.setIl2cppBridgeEnabled(enabled)
      markAllOnDeviceDirty()
    }
  }

  fun setIl2cppBridgeVersion(version: String) {
    viewModelScope.launch {
      repository.preferences.setIl2cppBridgeVersion(version)
      markAllOnDeviceDirty()
    }
  }

  fun inspectComposedAgent(app: GuestAppEntity) {
    viewModelScope.launch {
      val state = uiState.value
      val attached = state.scripts.filter { it.id in app.scriptIdSet }
      val result = repository.composePrivateAgent(
        guest = app,
        attachedScripts = attached,
        pinnedGadget = state.pinnedGadget,
        bridges = state.bridgeConfig
      )
      localState.update { it.copy(composedAgentPreview = result) }
    }
  }

  fun dismissComposedAgentPreview() {
    localState.update { it.copy(composedAgentPreview = null) }
  }

  fun setConsoleOpen(open: Boolean) {
    localState.update {
      it.copy(
        isConsoleOpen = open,
        unreadLogCount = if (open) 0 else it.unreadLogCount
      )
    }
  }

  fun clearConsole() {
    viewModelScope.launch {
      repository.clearConsoleLogs()
      localState.update { it.copy(unreadLogCount = 0) }
    }
  }

  fun emitDiagnosticPing() {
    viewModelScope.launch {
      val state = uiState.value
      val target = state.primaryActiveSession?.packageName ?: "he_thong"
      repository.appendLog(
        packageName = target,
        level = LogLevel.HOOK,
        tag = "Kiểm tra",
        message = "Chẩn đoán kết nối • ABI=${state.deviceAbi} • Gadget=${state.pinnedGadget?.tagName ?: "chưa ghim"} • Phiên chạy=${state.runningSessionCount}"
      )
      incrementUnreadLogs()
    }
  }

  fun exportLogs(uri: Uri) {
    viewModelScope.launch {
      repository.exportLogsToUri(uri, uiState.value.consoleLogs)
        .onSuccess { _snackbarEvents.tryEmit("Đã xuất nhật ký Console thành công") }
        .onFailure { _snackbarEvents.tryEmit("Xuất nhật ký thất bại") }
    }
  }

  fun notifyCopied(label: String) {
    _snackbarEvents.tryEmit("Đã sao chép $label")
  }

  override fun currentWorkspaceSnapshot(): FridaBoxUiState = uiState.value

  override suspend fun createScriptFromAgent(
    name: String,
    category: String,
    description: String,
    content: String
  ): Long {
    val normalizedName = if (name.endsWith(".js")) name else "$name.js"
    val entity = ScriptEntity(
      name = normalizedName,
      category = category,
      description = description,
      content = content,
      sha256 = "",
      originSha256 = "",
      sourceLabel = "AI / AntiGem MCP",
      enabledByDefault = false
    )
    return repository.saveScript(entity).id
  }

  override suspend fun attachScriptFromAgent(packageName: String, scriptId: Long): Boolean {
    val guest = uiState.value.guestApps.firstOrNull {
      it.packageName.equals(packageName, ignoreCase = true)
    } ?: return false
    val current = guest.scriptIdSet.toMutableSet()
    current.add(scriptId)
    val updated = guest.copy(
      attachedScriptIds = current.sorted().joinToString(","),
      launchMode = if (guest.parsedMode == LaunchMode.CLEAN) LaunchMode.ON_DEVICE.name else guest.launchMode
    )
    repository.updateGuestApp(updated)
    markSessionDirtyIfRunning(guest.packageName)
    return true
  }

  override suspend fun configureBridgesFromAgent(javaEnabled: Boolean?, il2cppEnabled: Boolean?) {
    if (javaEnabled != null) repository.preferences.setJavaBridgeEnabled(javaEnabled)
    if (il2cppEnabled != null) repository.preferences.setIl2cppBridgeEnabled(il2cppEnabled)
    markAllOnDeviceDirty()
  }

  override suspend fun logAgentEvent(tag: String, message: String) {
    repository.appendLog(
      packageName = "ai_bridge",
      level = LogLevel.HOOK,
      tag = tag,
      message = message
    )
    incrementUnreadLogs()
  }

  override fun triggerInternalAction(action: String, argument: String?): Pair<Boolean, String> {
    return when (action.trim().lowercase()) {
      "open_console" -> {
        setConsoleOpen(true)
        true to "Đã mở Console nổi nội bộ GemN"
      }
      "close_console" -> {
        setConsoleOpen(false)
        true to "Đã đóng Console nổi nội bộ GemN"
      }
      "diagnostic_ping" -> {
        emitDiagnosticPing()
        true to "Đã gửi gói kiểm tra chẩn đoán vào Console"
      }
      "toggle_theme" -> {
        toggleDarkTheme()
        true to "Đã chuyển đổi giao diện Sáng / Tối"
      }
      "stop_all_sessions" -> {
        stopAllSessions()
        true to "Đã dừng toàn bộ phiên đang chạy"
      }
      "sync_gadgets" -> {
        syncOfficialGadgetReleases()
        true to "Đang đồng bộ danh mục Frida Gadget chính thức (và ghi vào HTTPS Ring Buffer)"
      }
      "clear_console" -> {
        clearConsole()
        true to "Đã xóa nhật ký Console"
      }
      "search" -> {
        setSearchQuery(argument.orEmpty())
        true to "Đã lọc không gian làm việc với từ khóa '${argument.orEmpty()}'"
      }
      else -> false to "Action không hỗ trợ: '$action'. Dùng: open_console, close_console, diagnostic_ping, toggle_theme, stop_all_sessions, sync_gadgets, clear_console, search."
    }
  }

  private fun markSessionDirtyIfRunning(packageName: String) {
    val existing = localState.value.activeSessions[packageName] ?: return
    if (existing.state != SessionState.STOPPED) {
      localState.update {
        it.copy(
          activeSessions = it.activeSessions + (
            packageName to existing.copy(configDirtySinceLaunch = true)
          )
        )
      }
    }
  }

  private fun markAllOnDeviceDirty() {
    localState.value.activeSessions.values
      .filter { it.mode == LaunchMode.ON_DEVICE && it.state != SessionState.STOPPED }
      .forEach { markSessionDirtyIfRunning(it.packageName) }
  }

  private fun incrementUnreadLogs(delta: Int = 1) {
    localState.update {
      if (it.isConsoleOpen) it else it.copy(unreadLogCount = it.unreadLogCount + delta)
    }
  }
}
