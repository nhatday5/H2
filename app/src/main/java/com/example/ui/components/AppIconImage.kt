package com.example.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.ui.theme.LocalFridaSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object AppIconMemoryCache {
  private val cache = LruCache<String, ImageBitmap>(120)

  fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

  fun put(key: String, bitmap: ImageBitmap) {
    synchronized(cache) { cache.put(key, bitmap) }
  }
}

private suspend fun loadAppIconBitmap(
  context: Context,
  packageName: String,
  apkPath: String?
): ImageBitmap? {
  val cacheKey = "$packageName|${apkPath.orEmpty()}"
  AppIconMemoryCache.get(cacheKey)?.let { return it }

  return withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val drawable = runCatching {
      pm.getApplicationIcon(packageName)
    }.getOrNull() ?: run {
      if (!apkPath.isNullOrBlank() && File(apkPath).exists()) {
        runCatching {
          val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, 0)
          }
          val appInfo = archiveInfo?.applicationInfo
          if (appInfo != null) {
            appInfo.sourceDir = apkPath
            appInfo.publicSourceDir = apkPath
            pm.getApplicationIcon(appInfo)
          } else {
            null
          }
        }.getOrNull()
      } else {
        null
      }
    }

    val bitmap = drawable?.let {
      runCatching {
        it.toBitmap(width = 128, height = 128).asImageBitmap()
      }.getOrNull()
    }
    if (bitmap != null) {
      AppIconMemoryCache.put(cacheKey, bitmap)
    }
    bitmap
  }
}

/**
 * Displays the authentic Android launcher icon for an installed package or imported APK file,
 * asynchronously loaded and cached in memory, with a clean monogram fallback.
 */
@Composable
fun AppIconAvatar(
  packageName: String,
  appName: String,
  apkPath: String? = null,
  size: Dp = 44.dp,
  cornerRadius: Dp = 12.dp,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val semantic = LocalFridaSemanticColors.current
  val initialCached = AppIconMemoryCache.get("$packageName|${apkPath.orEmpty()}")

  val iconBitmap by produceState<ImageBitmap?>(
    initialValue = initialCached,
    key1 = packageName,
    key2 = apkPath
  ) {
    if (value == null) {
      value = loadAppIconBitmap(context.applicationContext, packageName, apkPath)
    }
  }

  val shape = RoundedCornerShape(cornerRadius)
  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(
        Brush.linearGradient(
          listOf(
            MaterialTheme.colorScheme.primaryContainer,
            semantic.computerContainer
          )
        )
      ),
    contentAlignment = Alignment.Center
  ) {
    val bmp = iconBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = "Biểu tượng $appName",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      Text(
        text = appName.trim().take(2).uppercase().ifBlank { "AP" },
        style = if (size <= 32.dp) {
          MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
        } else {
          MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        },
        color = MaterialTheme.colorScheme.onPrimaryContainer
      )
    }
  }
}
