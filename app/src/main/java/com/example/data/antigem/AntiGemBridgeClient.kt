package com.example.data.antigem

import com.example.debugbridge.DevBridgePlatform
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
  private val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(3, TimeUnit.SECONDS)
    .readTimeout(6, TimeUnit.SECONDS)
    .writeTimeout(6, TimeUnit.SECONDS)
    .apply {
      DevBridgePlatform.networkInterceptor()?.let { addInterceptor(it) }
    }
    .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun probeAntiGemPorts(
    host: String,
    bridgePort: Int = 1244,
    hubPort: Int = 1245,
    mcpPort: Int = 1246,
    devToken: String = ""
  ): List<AntiGemPortProbeResult> = withContext(Dispatchers.IO) {
    val cleanHost = host.trim().ifBlank { "127.0.0.1" }
    val targets = listOf(
      Triple("AntiGem Go Bridge", bridgePort, "/health"),
      Triple("Antigravity Agent Hub", hubPort, "/health"),
      Triple("AntiGem MCP Endpoint", mcpPort, "/mcp")
    )
    targets.map { (name, port, path) ->
      probeSinglePort(cleanHost, name, port, path, devToken)
    }
  }

  private fun probeSinglePort(
    host: String,
    serviceName: String,
    port: Int,
    path: String,
    devToken: String
  ): AntiGemPortProbeResult {
    val start = System.currentTimeMillis()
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
        detail = "Cổng $port chưa mở trên $host (hãy mở AntiGem trước)"
      )
    }

    return try {
      val reqBuilder = Request.Builder()
        .url("http://$host:$port$path")
        .get()
      if (devToken.isNotBlank()) {
        reqBuilder.header("X-Dev-Token", devToken.trim())
        reqBuilder.header("Authorization", "Bearer ${devToken.trim()}")
      }
      client.newCall(reqBuilder.build()).execute().use { resp ->
        AntiGemPortProbeResult(
          serviceName = serviceName,
          port = port,
          reachable = true,
          httpStatus = resp.code,
          latencyMs = System.currentTimeMillis() - start,
          detail = "Phản hồi HTTP ${resp.code}"
        )
      }
    } catch (e: Exception) {
      AntiGemPortProbeResult(
        serviceName = serviceName,
        port = port,
        reachable = true,
        httpStatus = null,
        latencyMs = System.currentTimeMillis() - start,
        detail = "Cổng TCP mở (${e.localizedMessage ?: "chờ JSON-RPC"})"
      )
    }
  }

  suspend fun performMcpHandshake(
    endpointUrl: String,
    devToken: String = ""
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
            .put("clientInfo", JSONObject().put("name", "GemN-Android").put("version", "4.3.0"))
        )
        .toString()

      val initResp = postJsonRpc(endpointUrl, initBody, devToken)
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

      val listBody = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", 2)
        .put("method", "tools/list")
        .put("params", JSONObject())
        .toString()

      val tools = mutableListOf<String>()
      runCatching {
        val listResp = postJsonRpc(endpointUrl, listBody, devToken)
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
        rawDetail = "Kết nối MCP thành công tới $serverName ($proto) • ${tools.size} công cụ sâu"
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

  suspend fun fetchLocalDebugEndpoint(
    port: Int,
    path: String,
    devToken: String
  ): Result<String> = withContext(Dispatchers.IO) {
    try {
      val req = Request.Builder()
        .url("http://127.0.0.1:$port$path")
        .get()
        .apply {
          if (devToken.isNotBlank()) header("X-Dev-Token", devToken)
        }
        .build()
      client.newCall(req).execute().use { resp ->
        val txt = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) error("HTTP ${resp.code}: ${txt.take(160)}")
        Result.success(txt)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun postJsonRpc(url: String, jsonBody: String, devToken: String): String {
    val reqBuilder = Request.Builder()
      .url(url)
      .post(jsonBody.toRequestBody(jsonMediaType))
      .header("Content-Type", "application/json")
    if (devToken.isNotBlank()) {
      reqBuilder.header("X-Dev-Token", devToken.trim())
      reqBuilder.header("Authorization", "Bearer ${devToken.trim()}")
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
    fun buildAntiGemMcpConfigJson(port: Int, token: String): String = """
      {
        "mcpServers": {
          "gemn-debug-bridge": {
            "transport": "streamable-http",
            "url": "http://127.0.0.1:$port/mcp",
            "headers": {
              "X-Dev-Token": "$token"
            }
          }
        }
      }
    """.trimIndent()

    fun buildCurlCheatSheet(port: Int, token: String): String = """
      # 1. Health & 14 MCP Tools (AntiGem Terminal / Termux aarch64 — No Root)
      curl -s -H "X-Dev-Token: $token" http://127.0.0.1:$port/health
      curl -s -X POST http://127.0.0.1:$port/mcp -H "Content-Type: application/json" -H "X-Dev-Token: $token" -d '{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}'

      # 2. Live View/Compose Tree & Java Reflection (không cần Accessibility)
      curl -s -H "X-Dev-Token: $token" "http://127.0.0.1:$port/api/views?depth=12"
      curl -s -X POST http://127.0.0.1:$port/api/reflect -H "Content-Type: application/json" -H "X-Dev-Token: $token" -d '{"op":"inspect","target":"viewmodel"}'

      # 3. Room SQLite, SharedPreferences & filesDir/cacheDir
      curl -s -H "X-Dev-Token: $token" http://127.0.0.1:$port/api/sqlite/tables
      curl -s -X POST http://127.0.0.1:$port/api/sqlite/query -H "Content-Type: application/json" -H "X-Dev-Token: $token" -d '{"sql":"SELECT name, category FROM scripts LIMIT 10"}'
      curl -s -H "X-Dev-Token: $token" http://127.0.0.1:$port/api/prefs
      curl -s -H "X-Dev-Token: $token" "http://127.0.0.1:$port/api/fs?root=files"

      # 4. HTTPS Ring Buffer (đã giải mã) + Threads/Memory
      curl -s -H "X-Dev-Token: $token" "http://127.0.0.1:$port/api/network?limit=20"
      curl -s -H "X-Dev-Token: $token" http://127.0.0.1:$port/api/runtime
    """.trimIndent()

    fun buildPythonAntiGemClient(port: Int, token: String): String = """
      #!/usr/bin/env python3
      # Chạy trực tiếp trong AntiGem (aarch64 python3) — không cần Root!
      import json, urllib.request

      BASE = "http://127.0.0.1:$port"
      HEADERS = {"X-Dev-Token": "$token", "Content-Type": "application/json"}

      def rpc(method, params=None):
          body = json.dumps({"jsonrpc": "2.0", "id": 1, "method": method, "params": params or {}}).encode()
          req = urllib.request.Request(f"{BASE}/mcp", data=body, headers=HEADERS, method="POST")
          with urllib.request.urlopen(req, timeout=8) as r:
              return json.loads(r.read().decode())

      def call_tool(name, arguments=None):
          return rpc("tools/call", {"name": name, "arguments": arguments or {}})

      if __name__ == "__main__":
          print("TOOLS:", [t["name"] for t in rpc("tools/list")["result"]["tools"]])
          print("SQLITE:", call_tool("dev_sqlite_query")["result"]["content"][0]["text"][:500])
          print("RUNTIME:", call_tool("dev_network_and_runtime", {"includeStackTraces": False})["result"]["content"][0]["text"][:500])
    """.trimIndent()

    fun buildAntiGemSkillMarkdown(port: Int, token: String): String = """
      ---
      name: gemn-onboard-debug-bridge
      description: Connect AntiGem (curl / python3 / node / mcp_config.json) deeply into GemN Debug Build via 127.0.0.1:$port with X-Dev-Token (No Root).
      ---

      # GemN On-Board Debug Bridge (BuildConfig.DEBUG only)

      - Endpoint: `http://127.0.0.1:$port/mcp` (Streamable HTTP JSON-RPC 2.0 MCP) & `/api/*` REST
      - Auth Header (required on every request): `X-Dev-Token: $token`
      - Build isolation: Compiled exclusively inside `src/debug/`; release builds ship zero bridge code.

      ## 14 Deep MCP Tools
      1. `gemn_get_workspace` / `gemn_list_scripts` / `gemn_create_script` / `gemn_attach_script` / `gemn_configure_bridges` / `gemn_get_console_logs`
      2. `dev_dump_view_tree` — Live DecorView / Compose hierarchy (no Accessibility needed)
      3. `dev_reflect_inspect` / `dev_reflect_set_field` / `dev_reflect_invoke` — Java Reflection on `application`, `activity`, `viewmodel`, or any class FQN + internal actions
      4. `dev_sqlite_query` — Room `SupportSQLiteDatabase` schema & SQL queries
      5. `dev_shared_prefs` — List / read / write `SharedPreferences`
      6. `dev_fs_inspect` — List / read files inside `filesDir` & `cacheDir`
      7. `dev_network_and_runtime` — Decrypted OkHttp HTTPS ring buffer + `Thread.getAllStackTraces()` + JVM/Native memory
    """.trimIndent()
  }
}
