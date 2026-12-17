package com.example.data.antigem

import com.example.ui.FridaBoxUiState

/**
 * Shared lightweight data models for GemN's on-board MCP bridge.
 *
 * The actual loopback TCP ServerSocket, Java Reflection registry, View tree dumper,
 * Room SupportSQLiteDatabase inspector, and OkHttp HTTPS ring buffer live strictly inside
 * `app/src/debug/java/com/example/debugbridge/` so release builds contain ZERO debug server bytes.
 */
const val DEFAULT_LOCAL_MCP_PORT = 1248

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
