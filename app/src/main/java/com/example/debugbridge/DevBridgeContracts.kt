package com.example.debugbridge

import com.example.data.antigem.GemNMcpToolDelegate
import com.example.data.antigem.McpTrafficEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Interceptor

data class DevNetworkCaptureEntry(
  val id: Long,
  val timestampMs: Long,
  val method: String,
  val url: String,
  val statusCode: Int,
  val latencyMs: Long,
  val requestHeaders: Map<String, String>,
  val responseHeaders: Map<String, String>,
  val requestBodyPreview: String,
  val responseBodyPreview: String,
  val error: String? = null
)

interface DevBridgeActionDelegate : GemNMcpToolDelegate {
  fun triggerInternalAction(action: String, argument: String?): Pair<Boolean, String>
}

interface DevBridgeServerHandle {
  val isSupportedInThisBuild: Boolean
  val isRunning: Boolean
  val activePort: Int
  val networkCaptures: StateFlow<List<DevNetworkCaptureEntry>>

  fun start(
    scope: CoroutineScope,
    port: Int,
    devToken: String,
    requireAuthToken: Boolean,
    allowSqliteWrites: Boolean,
    onTrafficEvent: (McpTrafficEntry) -> Unit
  ): Result<Int>

  fun updateConfig(requireAuthToken: Boolean, allowSqliteWrites: Boolean)
  fun clearNetworkCaptures()
  fun stop()
}

interface DevBridgePlatformApi {
  val isDebugBuildEnabled: Boolean
  fun installAppHooks(application: android.app.Application)
  fun registerNamedTarget(name: String, instance: Any)
  fun networkInterceptor(): Interceptor?
  fun createServerHandle(
    application: android.app.Application,
    delegate: DevBridgeActionDelegate
  ): DevBridgeServerHandle
}
