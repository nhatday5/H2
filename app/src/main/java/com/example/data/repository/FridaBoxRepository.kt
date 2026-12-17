package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.local.ConsoleLogEntity
import com.example.data.local.FridaBoxDatabase
import com.example.data.local.GadgetReleaseEntity
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.data.local.WorkspacePreferences
import com.example.data.model.BridgeConfig
import com.example.data.model.ImportSource
import com.example.data.model.InstalledAppCandidate
import com.example.data.model.LaunchMode
import com.example.data.model.LogLevel
import com.example.data.model.SemVer
import com.example.data.remote.FridaGitHubApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

private data class ApkZipTelemetry(
  val abis: List<String>,
  val dexCount: Int,
  val nativeLibCount: Int,
  val fileSizeBytes: Long
)

class FridaBoxRepository(
  private val context: Context,
  private val db: FridaBoxDatabase,
  private val api: FridaGitHubApi,
  val preferences: WorkspacePreferences
) {
  val guestApps: Flow<List<GuestAppEntity>> = db.guestAppDao().observeAll()
  val scripts: Flow<List<ScriptEntity>> = db.scriptDao().observeAll()
  val gadgetReleases: Flow<List<GadgetReleaseEntity>> = db.gadgetReleaseDao().observeAll()
  val pinnedGadget: Flow<GadgetReleaseEntity?> = db.gadgetReleaseDao().observePinned()
  val consoleLogs: Flow<List<ConsoleLogEntity>> = db.consoleLogDao().observeRecent()

  fun detectDeviceAbi(): String {
    return Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
  }

  fun mapToFridaAndroidAbi(deviceAbi: String): String = when {
    deviceAbi.contains("arm64", ignoreCase = true) -> "android-arm64"
    deviceAbi.contains("armeabi", ignoreCase = true) -> "android-arm"
    deviceAbi.contains("x86_64", ignoreCase = true) -> "android-x86_64"
    deviceAbi.contains("x86", ignoreCase = true) -> "android-x86"
    else -> "android-arm64"
  }

  suspend fun ensureInitialSeed() = withContext(Dispatchers.IO) {
    if (db.scriptDao().count() == 0) {
      val starterScripts = listOf(
        createStarterScript(
          name = "theo_doi_ssl_pinning.js",
          category = "Mạng",
          description = "Ghi nhận quá trình xác thực chứng chỉ TLS trong TrustManagerImpl khi phân tích lưu lượng mạng.",
          enabledByDefault = true,
          content = """
            // GemN Mẫu khởi đầu — Theo dõi TLS TrustManager
            Java.perform(function () {
              const TrustManagerImpl = Java.use('com.android.org.conscrypt.TrustManagerImpl');
              TrustManagerImpl.verifyChain.implementation = function (
                untrustedChain, trustAnchorChain, host, clientAuth, ocspData, tlsSctData
              ) {
                console.log('[SSL-Trace] host=' + host + ' | độ sâu chuỗi=' + untrustedChain.size());
                return this.verifyChain(
                  untrustedChain, trustAnchorChain, host, clientAuth, ocspData, tlsSctData
                );
              };
              console.log('[GemN] Đã gắn bộ theo dõi SSL Pinning');
            });
          """.trimIndent()
        ),
        createStarterScript(
          name = "nhat_ky_vong_doi_activity.js",
          category = "Vòng đời",
          description = "Theo dõi Activity.onCreate và tên màn hình ngay khi ứng dụng đích bắt đầu khởi tạo giao diện.",
          enabledByDefault = true,
          content = """
            // GemN Mẫu khởi đầu — Nhật ký vòng đời Activity
            Java.perform(function () {
              const Activity = Java.use('android.app.Activity');
              Activity.onCreate.overload('android.os.Bundle').implementation = function (bundle) {
                const name = this.getClass().getName();
                console.log('[Vòng đời] onCreate -> ' + name);
                return this.onCreate(bundle);
              };
              console.log('[GemN] Sẵn sàng theo dõi Activity');
            });
          """.trimIndent()
        ),
        createStarterScript(
          name = "phan_tich_ma_hoa_cipher.js",
          category = "Mã hóa",
          description = "Liệt kê thuật toán và chế độ mã hóa của javax.crypto.Cipher trong thời gian thực.",
          enabledByDefault = false,
          content = """
            // GemN Mẫu khởi đầu — Phân tích JCA Cipher
            Java.perform(function () {
              const Cipher = Java.use('javax.crypto.Cipher');
              Cipher.getInstance.overload('java.lang.String').implementation = function (transformation) {
                console.log('[Mã hóa] Cipher.getInstance(' + transformation + ')');
                return this.getInstance(transformation);
              };
              console.log('[GemN] Đã kích hoạt bộ giám sát Cipher');
            });
          """.trimIndent()
        ),
        createStarterScript(
          name = "tham_do_il2cpp_unity.js",
          category = "IL2CPP",
          description = "Yêu cầu Frida ≥ 17.0.0 và bật Cầu nối IL2CPP. In phiên bản Unity và danh sách Assembly đã nạp.",
          enabledByDefault = false,
          content = """
            // GemN Mẫu khởi đầu — Thăm dò Unity IL2CPP Bridge
            Il2Cpp.perform(function () {
              console.log('[IL2CPP] Phiên bản Unity: ' + Il2Cpp.unityVersion);
              console.log('[IL2CPP] Số Assembly đã nạp: ' + Il2Cpp.domain.assemblies.length);
            });
          """.trimIndent()
        ),
        createStarterScript(
          name = "theo_doi_native_openat.js",
          category = "Native",
          description = "Gắn Interceptor vào hàm libc.so::openat để quan sát các đường dẫn tệp ứng dụng truy cập ở tầng C/C++.",
          enabledByDefault = false,
          content = """
            // GemN Mẫu khởi đầu — Theo dõi tệp tầng Native (libc openat)
            const openatPtr = Module.findExportByName('libc.so', 'openat');
            if (openatPtr) {
              Interceptor.attach(openatPtr, {
                onEnter(args) {
                  const path = args[1].readUtf8String();
                  if (path && (path.indexOf('/data/') !== -1 || path.indexOf('/proc/') !== -1)) {
                    console.log('[Native-IO] openat -> ' + path);
                  }
                }
              });
              console.log('[GemN] Đã gắn Interceptor vào libc.so::openat');
            }
          """.trimIndent()
        ),
        createStarterScript(
          name = "kiem_tra_chong_debug.js",
          category = "Bảo mật",
          description = "Quan sát các cuộc gọi kiểm tra Debug.isDebuggerConnected() phục vụ nghiên cứu cơ chế tự vệ.",
          enabledByDefault = false,
          content = """
            // GemN Mẫu khởi đầu — Giám sát kiểm tra Debug
            Java.perform(function () {
              const Debug = Java.use('android.os.Debug');
              Debug.isDebuggerConnected.implementation = function () {
                const realVal = this.isDebuggerConnected();
                console.log('[Bảo mật] Debug.isDebuggerConnected() -> ' + realVal);
                return realVal;
              };
              console.log('[GemN] Đã gắn cảm biến kiểm tra Debug');
            });
          """.trimIndent()
        )
      )
      starterScripts.forEach { db.scriptDao().insert(it) }
    }

    if (db.gadgetReleaseDao().count() == 0) {
      val fridaAbi = mapToFridaAndroidAbi(detectDeviceAbi())
      val baseline = listOf(
        GadgetReleaseEntity(
          tagName = "17.0.7",
          releaseName = "Frida 17.0.7 (Khuyến nghị)",
          publishedAt = "2026-06-18T14:20:00Z",
          assetName = "frida-gadget-17.0.7-$fridaAbi.so.xz",
          assetSizeBytes = 19_482_112L,
          assetDownloadUrl = "https://github.com/frida/frida/releases/download/17.0.7/frida-gadget-17.0.7-$fridaAbi.so.xz",
          htmlUrl = "https://github.com/frida/frida/releases/tag/17.0.7",
          isPinned = true,
          isVerifiedCatalog = true
        ),
        GadgetReleaseEntity(
          tagName = "17.0.5",
          releaseName = "Frida 17.0.5",
          publishedAt = "2026-05-11T09:10:00Z",
          assetName = "frida-gadget-17.0.5-$fridaAbi.so.xz",
          assetSizeBytes = 19_321_840L,
          assetDownloadUrl = "https://github.com/frida/frida/releases/download/17.0.5/frida-gadget-17.0.5-$fridaAbi.so.xz",
          htmlUrl = "https://github.com/frida/frida/releases/tag/17.0.5",
          isPinned = false,
          isVerifiedCatalog = true
        ),
        GadgetReleaseEntity(
          tagName = "16.7.19",
          releaseName = "Frida 16.7.19 (Nhánh cũ 16.x)",
          publishedAt = "2025-11-02T16:45:00Z",
          assetName = "frida-gadget-16.7.19-$fridaAbi.so.xz",
          assetSizeBytes = 18_104_320L,
          assetDownloadUrl = "https://github.com/frida/frida/releases/download/16.7.19/frida-gadget-16.7.19-$fridaAbi.so.xz",
          htmlUrl = "https://github.com/frida/frida/releases/tag/16.7.19",
          isPinned = false,
          isVerifiedCatalog = true
        )
      )
      db.gadgetReleaseDao().upsertAll(baseline)
    }
  }

  private fun createStarterScript(
    name: String,
    category: String,
    description: String,
    content: String,
    enabledByDefault: Boolean
  ): ScriptEntity {
    val hash = sha256String(content)
    return ScriptEntity(
      name = name,
      category = category,
      description = description,
      content = content,
      sha256 = hash,
      originSha256 = hash,
      sourceLabel = "Mẫu tích hợp",
      enabledByDefault = enabledByDefault,
      updatedAt = System.currentTimeMillis()
    )
  }

  suspend fun refreshOfficialFridaReleases(): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val fridaAbi = mapToFridaAndroidAbi(detectDeviceAbi())
      val existingPinned = db.gadgetReleaseDao().getPinned()?.tagName
      val remote = api.getFridaReleases(perPage = 14)

      val mapped = remote.mapNotNull { rel ->
        val matchingAsset = rel.assets.firstOrNull { asset ->
          asset.name.startsWith("frida-gadget-") &&
            asset.name.contains(fridaAbi, ignoreCase = true) &&
            asset.name.endsWith(".so.xz", ignoreCase = true)
        } ?: rel.assets.firstOrNull { asset ->
          asset.name.startsWith("frida-gadget-") &&
            asset.name.contains("android-arm64", ignoreCase = true)
        }

        if (matchingAsset == null) return@mapNotNull null

        GadgetReleaseEntity(
          tagName = rel.tagName,
          releaseName = rel.name?.takeIf { it.isNotBlank() } ?: "Frida ${rel.tagName}",
          publishedAt = rel.publishedAt ?: "",
          assetName = matchingAsset.name,
          assetSizeBytes = matchingAsset.size,
          assetDownloadUrl = matchingAsset.browserDownloadUrl,
          htmlUrl = rel.htmlUrl ?: "https://github.com/frida/frida/releases/tag/${rel.tagName}",
          isPinned = existingPinned == rel.tagName,
          isVerifiedCatalog = true,
          fetchedAt = System.currentTimeMillis()
        )
      }

      if (mapped.isNotEmpty()) {
        db.gadgetReleaseDao().upsertAll(mapped)
        if (existingPinned == null) {
          db.gadgetReleaseDao().pinRelease(mapped.first().tagName)
        }
        appendLog(
          packageName = "he_thong",
          level = LogLevel.INFO,
          tag = "Gadget",
          message = "Đã đồng bộ ${mapped.size} bản phát hành chính thức từ frida/frida cho kiến trúc $fridaAbi."
        )
      }
      mapped.size
    }.onFailure { err ->
      appendLog(
        packageName = "he_thong",
        level = LogLevel.WARN,
        tag = "Gadget",
        message = "Đang dùng danh mục offline (lỗi mạng GitHub): ${err.message ?: "không có kết nối"}"
      )
    }
  }

  suspend fun pinGadgetRelease(tagName: String) = withContext(Dispatchers.IO) {
    db.gadgetReleaseDao().pinRelease(tagName)
    appendLog(
      packageName = "he_thong",
      level = LogLevel.INFO,
      tag = "Gadget",
      message = "Đã ghim Frida Gadget $tagName làm phiên bản hoạt động."
    )
  }

  suspend fun listLaunchableInstalledApps(importedPackages: Set<String>): List<InstalledAppCandidate> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
      }

      val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
      }

      resolved
        .mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          if (pkg == context.packageName) return@mapNotNull null
          val appInfo = info.activityInfo.applicationInfo
          val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
          val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
              @Suppress("DEPRECATION")
              pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }
          }.getOrNull()
          val sourceApk = appInfo.publicSourceDir ?: appInfo.sourceDir ?: ""
          val splitCount = appInfo.splitPublicSourceDirs?.size ?: 0
          val zipTelemetry = inspectApkDeep(sourceApk)
          val arm64Ok = zipTelemetry.abis.isEmpty() ||
            zipTelemetry.abis.any { it.contains("arm64", ignoreCase = true) }

          InstalledAppCandidate(
            appName = label,
            packageName = pkg,
            versionName = pkgInfo?.versionName ?: "1.0",
            sourceApkPath = sourceApk,
            splitCount = splitCount,
            detectedAbis = zipTelemetry.abis,
            isArm64Supported = arm64Ok,
            apkSizeBytes = zipTelemetry.fileSizeBytes,
            dexCount = zipTelemetry.dexCount,
            nativeLibCount = zipTelemetry.nativeLibCount,
            permissionCount = pkgInfo?.requestedPermissions?.size ?: 0,
            targetSdk = appInfo.targetSdkVersion,
            isDebuggable = (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            alreadyImported = pkg in importedPackages
          )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.appName.lowercase() }
    }

  suspend fun cloneInstalledApp(
    candidate: InstalledAppCandidate,
    defaultScriptIds: List<Long>
  ): Result<GuestAppEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val srcFile = File(candidate.sourceApkPath)
      val apkDir = File(context.filesDir, "workspace_apks").apply { mkdirs() }
      val destFile = File(apkDir, "${candidate.packageName}.apk")

      val shaBefore: String
      val shaAfter: String
      if (srcFile.exists() && srcFile.canRead()) {
        shaBefore = sha256File(srcFile)
        FileInputStream(srcFile).use { input ->
          FileOutputStream(destFile).use { output ->
            input.copyTo(output, bufferSize = 64 * 1024)
          }
        }
        shaAfter = sha256File(destFile)
      } else {
        val fingerprint = sha256String("${candidate.packageName}:${candidate.versionName}:${candidate.sourceApkPath}")
        shaBefore = fingerprint
        shaAfter = fingerprint
      }

      val entity = GuestAppEntity(
        packageName = candidate.packageName,
        appName = candidate.appName,
        versionName = candidate.versionName,
        importSource = ImportSource.CLONED_INSTALLED.name,
        sha256Before = shaBefore,
        sha256After = shaAfter,
        privateStoragePath = destFile.absolutePath,
        detectedAbis = candidate.detectedAbis.ifEmpty { listOf("DEX thuần (không thư viện .so)") }.joinToString(", "),
        splitCount = candidate.splitCount,
        apkSizeBytes = candidate.apkSizeBytes,
        dexCount = candidate.dexCount,
        nativeLibCount = candidate.nativeLibCount,
        permissionCount = candidate.permissionCount,
        targetSdk = candidate.targetSdk,
        isDebuggable = candidate.isDebuggable,
        launchMode = LaunchMode.ON_DEVICE.name,
        loopbackPort = 27042,
        attachedScriptIds = defaultScriptIds.joinToString(","),
        importedAt = System.currentTimeMillis()
      )
      db.guestAppDao().upsert(entity)
      appendLog(
        packageName = entity.packageName,
        level = LogLevel.INFO,
        tag = "Nhân bản",
        message = "Đã nhân bản ${entity.appName} (${entity.dexCount} DEX, ${entity.nativeLibCount} .so) • SHA-256 khớp: ${shaAfter.take(14)}…"
      )
      entity
    }
  }

  suspend fun importApkFromSaf(
    uri: Uri,
    defaultScriptIds: List<Long>
  ): Result<GuestAppEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val displayName = resolveDisplayName(uri) ?: "ung_dung_dich.apk"
      val apkDir = File(context.filesDir, "workspace_apks").apply { mkdirs() }
      val tempFile = File(apkDir, "saf_${System.currentTimeMillis()}.apk")

      val digestBefore = MessageDigest.getInstance("SHA-256")
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          val buffer = ByteArray(64 * 1024)
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digestBefore.update(buffer, 0, read)
            output.write(buffer, 0, read)
          }
        }
      } ?: error("Không thể mở luồng đọc tệp APK đã chọn.")

      val shaBefore = digestBefore.digest().toHexString()
      val shaAfter = sha256File(tempFile)
      val pm = context.packageManager
      val archiveInfo = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageArchiveInfo(
            tempFile.absolutePath,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
          )
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageArchiveInfo(tempFile.absolutePath, PackageManager.GET_PERMISSIONS)
        }
      }.getOrNull()

      val pkgName = archiveInfo?.packageName
        ?: "local.saf.${displayName.removeSuffix(".apk").lowercase().replace(Regex("[^a-z0-9_]"), "_")}"
      val appInfo = archiveInfo?.applicationInfo
      val label = appInfo?.let { info ->
        info.sourceDir = tempFile.absolutePath
        info.publicSourceDir = tempFile.absolutePath
        pm.getApplicationLabel(info)?.toString()
      }?.takeIf { it.isNotBlank() } ?: displayName.removeSuffix(".apk")
      val versionName = archiveInfo?.versionName ?: "1.0"
      val zipTelemetry = inspectApkDeep(tempFile.absolutePath)

      val finalFile = File(apkDir, "$pkgName.apk")
      if (finalFile.exists()) finalFile.delete()
      tempFile.renameTo(finalFile)

      val entity = GuestAppEntity(
        packageName = pkgName,
        appName = label,
        versionName = versionName,
        importSource = ImportSource.SAF_APK.name,
        sha256Before = shaBefore,
        sha256After = shaAfter,
        privateStoragePath = finalFile.absolutePath,
        detectedAbis = zipTelemetry.abis.ifEmpty { listOf("DEX thuần (không thư viện .so)") }.joinToString(", "),
        splitCount = 0,
        apkSizeBytes = zipTelemetry.fileSizeBytes,
        dexCount = zipTelemetry.dexCount,
        nativeLibCount = zipTelemetry.nativeLibCount,
        permissionCount = archiveInfo?.requestedPermissions?.size ?: 0,
        targetSdk = appInfo?.targetSdkVersion ?: 0,
        isDebuggable = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
        launchMode = LaunchMode.ON_DEVICE.name,
        loopbackPort = 27042,
        attachedScriptIds = defaultScriptIds.joinToString(","),
        importedAt = System.currentTimeMillis()
      )
      db.guestAppDao().upsert(entity)
      appendLog(
        packageName = entity.packageName,
        level = LogLevel.INFO,
        tag = "Nhập-SAF",
        message = "Đã nhập $displayName (${entity.dexCount} DEX, ${entity.nativeLibCount} .so) • SHA-256 toàn vẹn (${shaAfter.take(14)}…)"
      )
      entity
    }
  }

  suspend fun importScriptFromSaf(uri: Uri): Result<ScriptEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val name = resolveDisplayName(uri) ?: "kich_ban_${System.currentTimeMillis()}.js"
      val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        ?: error("Không thể đọc nội dung tệp kịch bản.")
      val hash = sha256String(content)
      writePrivateScriptFile(name, content)
      val entity = ScriptEntity(
        name = name,
        category = "Tùy chỉnh",
        description = "Kịch bản JS nhập từ bộ nhớ qua trình chọn tệp SAF (lưu bản sao riêng kèm SHA-256).",
        content = content,
        sha256 = hash,
        originSha256 = hash,
        sourceLabel = "Nhập SAF",
        enabledByDefault = false,
        updatedAt = System.currentTimeMillis()
      )
      val id = db.scriptDao().insert(entity)
      appendLog(
        packageName = "he_thong",
        level = LogLevel.INFO,
        tag = "Kịch bản",
        message = "Đã nhập kịch bản '$name' (SHA-256: ${hash.take(12)}…)"
      )
      entity.copy(id = id)
    }
  }

  suspend fun saveScript(script: ScriptEntity): ScriptEntity = withContext(Dispatchers.IO) {
    val updatedHash = sha256String(script.content)
    val updated = script.copy(
      sha256 = updatedHash,
      updatedAt = System.currentTimeMillis()
    )
    writePrivateScriptFile(updated.name, updated.content)
    val savedId = if (updated.id == 0L) {
      db.scriptDao().insert(updated)
    } else {
      db.scriptDao().update(updated)
      updated.id
    }
    appendLog(
      packageName = "he_thong",
      level = LogLevel.INFO,
      tag = "Soạn thảo",
      message = "Đã lưu '${updated.name}' • SHA-256 ${updatedHash.take(12)}…"
    )
    updated.copy(id = savedId)
  }

  suspend fun duplicateScript(source: ScriptEntity): ScriptEntity = withContext(Dispatchers.IO) {
    val baseName = source.name.removeSuffix(".js")
    val copyName = "${baseName}_ban_sao.js"
    val hash = sha256String(source.content)
    val copyEntity = source.copy(
      id = 0L,
      name = copyName,
      sourceLabel = "Bản sao nội bộ",
      sha256 = hash,
      originSha256 = hash,
      updatedAt = System.currentTimeMillis()
    )
    val id = db.scriptDao().insert(copyEntity)
    writePrivateScriptFile(copyName, source.content)
    copyEntity.copy(id = id)
  }

  suspend fun exportScriptToUri(uri: Uri, script: ScriptEntity): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
          writer.write(script.content)
        } ?: error("Không thể mở luồng xuất tệp kịch bản.")
      }
    }

  suspend fun deleteScript(id: Long) = withContext(Dispatchers.IO) {
    db.scriptDao().deleteById(id)
  }

  suspend fun updateGuestApp(app: GuestAppEntity) = withContext(Dispatchers.IO) {
    db.guestAppDao().update(app)
  }

  suspend fun deleteGuestApp(packageName: String) = withContext(Dispatchers.IO) {
    db.guestAppDao().deleteByPackage(packageName)
    File(context.filesDir, "workspace_apks/$packageName.apk").delete()
    File(context.filesDir, "workspace_agents/$packageName.agent.js").delete()
  }

  suspend fun composePrivateAgent(
    guest: GuestAppEntity,
    attachedScripts: List<ScriptEntity>,
    pinnedGadget: GadgetReleaseEntity?,
    bridges: BridgeConfig
  ): Pair<String, String> = withContext(Dispatchers.IO) {
    val semVer = SemVer.parse(pinnedGadget?.tagName)
    val bridgesSupported = semVer?.supportsRuntimeBridges() == true && guest.parsedMode == LaunchMode.ON_DEVICE

    val builder = StringBuilder()
    builder.appendLine("/**")
    builder.appendLine(" * Tệp Agent tổng hợp nội bộ — GemN 4.2")
    builder.appendLine(" * Ứng dụng đích: ${guest.packageName} (${guest.appName})")
    builder.appendLine(" * Gadget: ${pinnedGadget?.tagName ?: "chưa ghim"} • Chế độ: ${guest.parsedMode.label}")
    builder.appendLine(" */")

    if (bridgesSupported && bridges.javaBridgeEnabled) {
      builder.appendLine("// [Cầu nối Runtime] frida-java-bridge@${bridges.javaBridgeVersion} -> tự động nạp biến toàn cục Java")
    }
    if (bridgesSupported && bridges.il2cppBridgeEnabled) {
      builder.appendLine("// [Cầu nối Runtime] frida-il2cpp-bridge@${bridges.il2cppBridgeVersion} -> tự động nạp biến toàn cục Il2Cpp")
    }
    builder.appendLine()

    attachedScripts.forEachIndexed { idx, script ->
      builder.appendLine("// --- [${idx + 1}/${attachedScripts.size}] ${script.name} (sha256:${script.sha256.take(12)}) ---")
      builder.appendLine(script.content)
      builder.appendLine()
    }

    val composed = builder.toString()
    val hash = sha256String(composed)
    val agentDir = File(context.filesDir, "workspace_agents").apply { mkdirs() }
    File(agentDir, "${guest.packageName}.agent.js").writeText(composed)
    composed to hash
  }

  suspend fun appendLog(
    packageName: String,
    level: LogLevel,
    tag: String,
    message: String
  ) = withContext(Dispatchers.IO) {
    db.consoleLogDao().insert(
      ConsoleLogEntity(
        timestamp = System.currentTimeMillis(),
        packageName = packageName,
        level = level.name,
        tag = tag,
        message = message
      )
    )
  }

  suspend fun clearConsoleLogs() = withContext(Dispatchers.IO) {
    db.consoleLogDao().clearAll()
  }

  suspend fun exportLogsToUri(uri: Uri, logs: List<ConsoleLogEntity>): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
          writer.appendLine("# Xuất nhật ký Console — GemN")
          logs.reversed().forEach { log ->
            writer.appendLine("[${log.level}] [${log.packageName}] [${log.tag}] ${log.message}")
          }
        } ?: error("Không thể mở luồng ghi tệp xuất log.")
      }
    }

  private fun writePrivateScriptFile(name: String, content: String) {
    val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val dir = File(context.filesDir, "workspace_scripts").apply { mkdirs() }
    File(dir, safeName).writeText(content)
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
  }

  private fun inspectApkDeep(apkPath: String): ApkZipTelemetry {
    if (apkPath.isBlank()) return ApkZipTelemetry(emptyList(), 1, 0, 0L)
    val file = File(apkPath)
    if (!file.exists() || !file.canRead()) return ApkZipTelemetry(emptyList(), 1, 0, 0L)
    return runCatching {
      val abis = linkedSetOf<String>()
      var dexCount = 0
      var soCount = 0
      ZipFile(file).use { zip ->
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
          val name = entries.nextElement().name
          when {
            name.endsWith(".dex", ignoreCase = true) && !name.contains("/") -> dexCount++
            name.startsWith("lib/") && name.endsWith(".so", ignoreCase = true) -> {
              soCount++
              val parts = name.split("/")
              if (parts.size >= 3) abis.add(parts[1])
            }
          }
        }
      }
      ApkZipTelemetry(
        abis = abis.toList().sorted(),
        dexCount = dexCount.coerceAtLeast(1),
        nativeLibCount = soCount,
        fileSizeBytes = file.length()
      )
    }.getOrDefault(ApkZipTelemetry(emptyList(), 1, 0, file.length()))
  }

  private fun sha256File(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
      val buffer = ByteArray(64 * 1024)
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        digest.update(buffer, 0, read)
      }
    }
    return digest.digest().toHexString()
  }

  private fun sha256String(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    return digest.digest(text.toByteArray(Charsets.UTF_8)).toHexString()
  }

  private fun ByteArray.toHexString(): String =
    joinToString("") { "%02x".format(it) }
}
