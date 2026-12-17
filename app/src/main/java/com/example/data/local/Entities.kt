package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ImportSource
import com.example.data.model.LaunchMode

@Entity(tableName = "guest_apps")
data class GuestAppEntity(
  @PrimaryKey val packageName: String,
  val appName: String,
  val versionName: String,
  val importSource: String = ImportSource.SAF_APK.name,
  val sha256Before: String,
  val sha256After: String,
  val privateStoragePath: String,
  val detectedAbis: String,
  val splitCount: Int = 0,
  val apkSizeBytes: Long = 0L,
  val dexCount: Int = 1,
  val nativeLibCount: Int = 0,
  val permissionCount: Int = 0,
  val targetSdk: Int = 0,
  val isDebuggable: Boolean = false,
  val launchMode: String = LaunchMode.ON_DEVICE.name,
  val loopbackPort: Int = 27042,
  val attachedScriptIds: String = "",
  val importedAt: Long = System.currentTimeMillis(),
  val lastLaunchedAt: Long? = null
) {
  val parsedMode: LaunchMode
    get() = LaunchMode.fromString(launchMode)

  val parsedSource: ImportSource
    get() = ImportSource.fromString(importSource)

  val abiList: List<String>
    get() = detectedAbis.split(",").map { it.trim() }.filter { it.isNotEmpty() }

  val isArm64Ready: Boolean
    get() = abiList.isEmpty() ||
      abiList.any { it.contains("arm64", ignoreCase = true) || it.contains("DEX", ignoreCase = true) }

  val scriptIdSet: Set<Long>
    get() = attachedScriptIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()

  val sha256Verified: Boolean
    get() = sha256Before.isNotEmpty() && sha256Before == sha256After

  val formattedSizeMb: String
    get() = if (apkSizeBytes <= 0L) "—" else "%.1f MB".format(apkSizeBytes / (1024.0 * 1024.0))
}

@Entity(tableName = "scripts")
data class ScriptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val category: String,
  val description: String,
  val content: String,
  val sha256: String,
  val originSha256: String,
  val sourceLabel: String,
  val enabledByDefault: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis()
) {
  val isModifiedLocally: Boolean
    get() = originSha256.isNotEmpty() && sha256 != originSha256
}

@Entity(tableName = "gadget_releases")
data class GadgetReleaseEntity(
  @PrimaryKey val tagName: String,
  val releaseName: String,
  val publishedAt: String,
  val assetName: String,
  val assetSizeBytes: Long,
  val assetDownloadUrl: String,
  val htmlUrl: String,
  val isPinned: Boolean = false,
  val isVerifiedCatalog: Boolean = true,
  val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "console_logs")
data class ConsoleLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val timestamp: Long = System.currentTimeMillis(),
  val packageName: String,
  val level: String,
  val tag: String,
  val message: String
)
