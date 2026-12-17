package com.example.debugbridge

import android.app.Application
import com.example.BuildConfig
import com.example.data.antigem.McpTrafficEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Interceptor

/**
 * Debug-variant DevBridgePlatform implementation.
 * Completely excluded from release APKs via Android's debug/ vs release/ source sets and BuildConfig.DEBUG guard.
 */
object DevBridgePlatform : DevBridgePlatformApi {
  override val isDebugBuildEnabled: Boolean = BuildConfig.DEBUG

  override fun installAppHooks(application: Application) {
    if (!BuildConfig.DEBUG) return
    DevActivityRegistry.install(application)
  }

  override fun registerNamedTarget(name: String, instance: Any) {
    if (!BuildConfig.DEBUG) return
    DevActivityRegistry.registerTarget(name, instance)
  }

  override fun networkInterceptor(): Interceptor? =
    if (BuildConfig.DEBUG) DevNetworkRingBuffer.interceptor else null

  override fun createServerHandle(
    application: Application,
    delegate: DevBridgeActionDelegate
  ): DevBridgeServerHandle {
    val server = DevLoopbackServer(application, delegate)
    return object : DevBridgeServerHandle {
      override val isSupportedInThisBuild: Boolean = BuildConfig.DEBUG
      override val isRunning: Boolean get() = server.isRunning
      override val activePort: Int get() = server.activePort
      override val networkCaptures: StateFlow<List<DevNetworkCaptureEntry>> = DevNetworkRingBuffer.captures

      override fun start(
        scope: CoroutineScope,
        port: Int,
        devToken: String,
        requireAuthToken: Boolean,
        allowSqliteWrites: Boolean,
        onTrafficEvent: (McpTrafficEntry) -> Unit
      ): Result<Int> = server.start(
        scope = scope,
        port = port,
        token = devToken,
        requireAuthToken = requireAuthToken,
        allowWrites = allowSqliteWrites,
        onTrafficEvent = onTrafficEvent
      )

      override fun updateConfig(requireAuthToken: Boolean, allowSqliteWrites: Boolean) {
        server.requireToken = requireAuthToken
        server.allowSqliteWrites = allowSqliteWrites
      }

      override fun clearNetworkCaptures() {
        DevNetworkRingBuffer.clear()
      }

      override fun stop() {
        server.stop()
      }
    }
  }
}
