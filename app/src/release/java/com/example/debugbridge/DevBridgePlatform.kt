package com.example.debugbridge

import android.app.Application
import com.example.data.antigem.McpTrafficEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor

/**
 * Release build no-op implementation.
 * Ensures zero debug server, reflection, SQLite query, or network inspection code is packaged in release APKs.
 */
object DevBridgePlatform : DevBridgePlatformApi {
  override val isDebugBuildEnabled: Boolean = false

  override fun installAppHooks(application: Application) = Unit

  override fun registerNamedTarget(name: String, instance: Any) = Unit

  override fun networkInterceptor(): Interceptor? = null

  override fun createServerHandle(
    application: Application,
    delegate: DevBridgeActionDelegate
  ): DevBridgeServerHandle = NoOpDevBridgeHandle
}

private object NoOpDevBridgeHandle : DevBridgeServerHandle {
  private val emptyCaptures = MutableStateFlow<List<DevNetworkCaptureEntry>>(emptyList())
  override val isSupportedInThisBuild: Boolean = false
  override val isRunning: Boolean = false
  override val activePort: Int = 0
  override val networkCaptures: StateFlow<List<DevNetworkCaptureEntry>> = emptyCaptures.asStateFlow()

  override fun start(
    scope: CoroutineScope,
    port: Int,
    devToken: String,
    requireAuthToken: Boolean,
    allowSqliteWrites: Boolean,
    onTrafficEvent: (McpTrafficEntry) -> Unit
  ): Result<Int> = Result.failure(IllegalStateException("Debug bridge is stripped in release builds."))

  override fun updateConfig(requireAuthToken: Boolean, allowSqliteWrites: Boolean) = Unit
  override fun clearNetworkCaptures() = Unit
  override fun stop() = Unit
}
