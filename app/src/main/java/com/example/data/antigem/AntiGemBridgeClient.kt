package com.example.data.antigem

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

data class AntiGemPortProbeResult(
  val serviceName: String,
  val port: Int,
  val reachable: Boolean,
  val httpStatus: Int?,
  val latencyMs: Long,
  val detail: String
)

data class AntiGemHandshakeResult(
  val connected: Boolean,
  val serverName: String,
  val protocolVersion: String,
  val discoveredTools: List<String>,
  val rawDetail: String
)

class AntiGemBridgeClient {
  private val client = OkHttpClient.Builder()
    .connectTimeout(3, TimeUnit.SECONDS)
    .readTimeout(6, TimeUnit.SECONDS)
    .writeTimeout(6, TimeUnit.SECONDS)
    .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun probeAntiGemPorts(
    host: String,
    bridgePort: Int = 1244,
    hubPort: Int = 1245,
    mcpPort: Int = 1246,
    bearerToken: String = ""
  ): List<AntiGemPortProbeResult> = withContext(Dispatchers.IO) {
    val cleanHost = host.trim().ifBlank { "127.0.0.1" }
    val targets = listOf(
      Triple("AntiGem Go Bridge", bridgePort, "/health"),
      Triple("Antigravity Agent Hub", hubPort, "/health"),
      Triple("AntiGem MCP Endpoint", mcpPort, "/mcp")
    )
    targets.map { (name, port, path) ->
      probeSinglePort(cleanHost, name, port, path, bearerToken)
    }
  }

  private fun probeSinglePort(
    host: String,
    serviceName: String,
    port: Int,
    path: String,
    bearerToken: String
  ): AntiGemPortProbeResult {
    val start = System.currentTimeMillis()
    // Step 1: fast TCP socket check (works even if server rejects GET)
    val tcpOk = try {
      Socket().use { sock ->
        sock.connect(InetSocketAddress(host, port), 1_500)
      }
      true
    } catch (_: Exception) {
      false
    }

    if (!tcpOk) {
      return AntiGemPortProbeResult(
        serviceName = serviceName,
        port = port,
        reachable = false,
        httpStatus = null,
        latencyMs = System.currentTimeMillis() - start,
        detail = "Cổng $port chưa mở trên $host (hãy bật AntiGem No-Root trước)"
      )
    }

    // Step 2: HTTP status probe
    return try {
      val reqBuilder = Request.Builder()
        .url("http://$host:$port$path")
        .get()
      if (bearerToken.isNotBlank()) {
        reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
      }
      client.newCall(reqBuilder.build()).execute().use { resp ->
        AntiGemPortProbeResult(
          serviceName = serviceName,
          port = port,
          reachable = true,
          httpStatus = resp.code,
          latencyMs = System.currentTimeMillis() - start,
          detail = "Đã phát hiện phản hồi HTTP ${resp.code}"
        )
      }
    } catch (e: Exception) {
      AntiGemPortProbeResult(
        serviceName = serviceName,
        port = port,
        reachable = true,
        httpStatus = null,
        latencyMs = System.currentTimeMillis() - start,
        detail = "Cổng TCP mở (${e.localizedMessage ?: "chờ giao thức JSON-RPC"})"
      )
    }
  }

  suspend fun performMcpHandshake(
    endpointUrl: String,
    bearerToken: String = ""
  ): AntiGemHandshakeResult = withContext(Dispatchers.IO) {
    try {
      val initBody = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", 1)
        .put("method", "initialize")
        .put(
          "params",
          JSONObject()
            .put("protocolVersion", "2024-11-05")
            .put("capabilities", JSONObject())
            .put(
              "clientInfo",
              JSONObject()
                .put("name", "GemN-Android")
                .put("version", "4.2.0")
            )
        )
        .toString()

      val initResp = postJsonRpc(endpointUrl, initBody, bearerToken)
      val initJson = JSONObject(initResp)
      val resultObj = initJson.optJSONObject("result")
      if (resultObj == null) {
        val errMsg = initJson.optJSONObject("error")?.optString("message") ?: initResp.take(180)
        return@withContext AntiGemHandshakeResult(
          connected = false,
          serverName = "Unknown",
          protocolVersion = "-",
          discoveredTools = emptyList(),
          rawDetail = "Phản hồi MCP không hợp lệ: $errMsg"
        )
      }

      val serverInfo = resultObj.optJSONObject("serverInfo")
      val serverName = serverInfo?.optString("name", "MCP Server") ?: "MCP Server"
      val proto = resultObj.optString("protocolVersion", "2024-11-05")

      // Fetch tools/list
      val listBody = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", 2)
        .put("method", "tools/list")
        .put("params", JSONObject())
        .toString()

      val tools = mutableListOf<String>()
      runCatching {
        val listResp = postJsonRpc(endpointUrl, listBody, bearerToken)
        val arr = JSONObject(listResp).optJSONObject("result")?.optJSONArray("tools")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val name = arr.optJSONObject(i)?.optString("name").orEmpty()
            if (name.isNotBlank()) tools.add(name)
          }
        }
      }

      AntiGemHandshakeResult(
        connected = true,
        serverName = serverName,
        protocolVersion = proto,
        discoveredTools = tools,
        rawDetail = "Kết nối MCP thành công tới $serverName ($proto) • ${tools.size} công cụ khả dụng"
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      AntiGemHandshakeResult(
        connected = false,
        serverName = "Offline",
        protocolVersion = "-",
        discoveredTools = emptyList(),
        rawDetail = "Không kết nối được $endpointUrl: ${e.localizedMessage ?: e.javaClass.simpleName}"
      )
    }
  }

  private fun postJsonRpc(url: String, jsonBody: String, bearerToken: String): String {
    val reqBuilder = Request.Builder()
      .url(url)
      .post(jsonBody.toRequestBody(jsonMediaType))
      .header("Content-Type", "application/json")
    if (bearerToken.isNotBlank()) {
      reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
    }
    client.newCall(reqBuilder.build()).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        error("HTTP ${resp.code}: ${bodyStr.take(160)}")
      }
      return bodyStr
    }
  }

  companion object {
    fun buildAntiGemMcpConfigJson(port: Int, token: String): String {
      return """
        {
          "mcpServers": {
            "gemn-android": {
              "transport": "http",
              "url": "http://127.0.0.1:$port/mcp",
              "headers": {
                "Authorization": "Bearer $token"
              }
            }
          }
        }
      """.trimIndent()
    }

    fun buildAntiGemSkillMarkdown(port: Int, token: String): String {
      return """
        ---
        name: gemn-no-root-bridge
        description: Connect AntiGem AI Agents (Antigravity, Claude Code, OpenCode, Codex) directly into GemN on Android without Root via localhost MCP.
        ---

        # GemN No-Root MCP Bridge

        GemN exposes a local loopback JSON-RPC 2.0 MCP server on `http://127.0.0.1:$port/mcp` (Zero Root).

        ## Authentication Header
        `Authorization: Bearer $token`

        ## Available Tools
        1. `gemn_get_workspace` — Inspect imported apps, APK DEX/so telemetry, pinned Frida Gadget & Runtime Bridges.
        2. `gemn_list_scripts` — List all JavaScript hooks stored in GemN (`{"includeCode": true}`).
        3. `gemn_create_script` — Create & save a Frida JS script straight into GemN (`name`, `category`, `description`, `content`).
        4. `gemn_attach_script` — Attach a script ID to a target `packageName`.
        5. `gemn_get_console_logs` — Read live session logs (`{"limit": 30}`).
        6. `gemn_configure_bridges` — Toggle Frida 17.x `javaBridgeEnabled` / `il2cppBridgeEnabled`.

        ## Quick Curl Verification (Termux / AntiGem Terminal — No Root)
        ```bash
        curl -s http://127.0.0.1:$port/health
        curl -s -X POST http://127.0.0.1:$port/mcp \
          -H "Content-Type: application/json" \
          -H "Authorization: Bearer $token" \
          -d '{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}'
        ```

        ## Optional PC AntiGem Tunnel over USB (No Root)
        ```bash
        adb forward tcp:$port tcp:$port
        ```
      """.trimIndent()
    }
  }
}
