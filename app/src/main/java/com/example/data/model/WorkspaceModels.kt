package com.example.data.model

enum class LaunchMode(val label: String, val shortLabel: String) {
  ON_DEVICE("Tại máy", "Tại máy"),
  COMPUTER("Máy tính", "Máy tính"),
  CLEAN("Sạch", "Sạch");

  companion object {
    fun fromString(value: String): LaunchMode =
      entries.firstOrNull { it.name == value } ?: ON_DEVICE
  }
}

enum class SessionState {
  STOPPED,
  PAUSED_WAITING_ATTACH,
  RUNNING
}

enum class LogLevel(val label: String) {
  INFO("INFO"),
  HOOK("HOOK"),
  WARN("CẢNH BÁO"),
  ERROR("LỖI");

  companion object {
    fun fromString(value: String): LogLevel =
      entries.firstOrNull { it.name == value } ?: INFO
  }
}

enum class ImportSource(val label: String) {
  SAF_APK("Nhập APK (SAF)"),
  CLONED_INSTALLED("Nhân bản trên máy");

  companion object {
    fun fromString(value: String): ImportSource =
      entries.firstOrNull { it.name == value } ?: SAF_APK
  }
}

enum class PreFlightFixType {
  OPEN_GADGETS,
  OPEN_SCRIPTS,
  UPGRADE_GADGET_17
}

data class PreFlightIssue(
  val title: String,
  val detail: String,
  val fixLabel: String,
  val fixType: PreFlightFixType,
  val isBlocking: Boolean
)

data class InstalledAppCandidate(
  val appName: String,
  val packageName: String,
  val versionName: String,
  val sourceApkPath: String,
  val splitCount: Int,
  val detectedAbis: List<String>,
  val isArm64Supported: Boolean,
  val apkSizeBytes: Long = 0L,
  val dexCount: Int = 1,
  val nativeLibCount: Int = 0,
  val permissionCount: Int = 0,
  val targetSdk: Int = 0,
  val isDebuggable: Boolean = false,
  val alreadyImported: Boolean = false
)

data class ScriptLintResult(
  val isValid: Boolean,
  val summary: String,
  val warnings: List<String> = emptyList()
)

data class ActiveSessionInfo(
  val packageName: String,
  val appName: String,
  val mode: LaunchMode,
  val state: SessionState,
  val startedAtMillis: Long,
  val loopbackPort: Int,
  val activeGadgetTag: String?,
  val composedAgentSha256: String?,
  val configDirtySinceLaunch: Boolean = false
)

data class BridgeConfig(
  val javaBridgeEnabled: Boolean = true,
  val javaBridgeVersion: String = "7.0.5",
  val il2cppBridgeEnabled: Boolean = false,
  val il2cppBridgeVersion: String = "0.12.2"
)

data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {
  override fun compareTo(other: SemVer): Int {
    if (major != other.major) return major.compareTo(other.major)
    if (minor != other.minor) return minor.compareTo(other.minor)
    return patch.compareTo(other.patch)
  }

  fun supportsRuntimeBridges(): Boolean = major >= 17

  companion object {
    private val regex = Regex("""(\d+)\.(\d+)\.(\d+)""")

    fun parse(raw: String?): SemVer? {
      if (raw.isNullOrBlank()) return null
      val match = regex.find(raw) ?: return null
      return SemVer(
        major = match.groupValues[1].toIntOrNull() ?: return null,
        minor = match.groupValues[2].toIntOrNull() ?: return null,
        patch = match.groupValues[3].toIntOrNull() ?: return null
      )
    }
  }
}
