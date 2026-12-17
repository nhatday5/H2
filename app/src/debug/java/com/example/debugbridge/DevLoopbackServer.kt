package com.example.debugbridge

import android.app.Application
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.data.antigem.McpTrafficEntry
import com.example.data.local.ConsoleLogEntity
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.ui.FridaBoxUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets

private const val TAG = "DevLoopbackServer"

/**
 * Debug-only on-board loopback HTTP + Streamable HTTP / JSON-RPC 2.0 MCP Server.
 * - Binds strictly to 127.0.0.1:<port> (never 0.0.0.0).
 * - Requires X-Dev-Token (or Authorization: Bearer) on EVERY request when enabled.
 * - Exposes 14 deep MCP tools + direct REST endpoints for AntiGem (curl / python3 / node / mcp_config.json).
 */
class DevLoopbackServer(
  private val app: Application,
  private val delegate: DevBridgeActionDelegate
) {
  private val storage = DevStorageInspector(app)

  @Volatile
  private var serverSocket: ServerSocket? = null

  @Volatile
  private var acceptJob: Job? = null

  @Volatile
  var isRunning: Boolean = false
    private set

  @Volatile
  var activePort: Int = DEFAULT_PORT
    private set

  @Volatile
  var devToken: String = ""
    private set

  @Volatile
  var requireToken: Boolean = true

  @Volatile
  var allowSqliteWrites: Boolean = false

  @Volatile
  private var trafficSink: (McpTrafficEntry) -> Unit = {}

  fun start(
    scope: CoroutineScope,
    port: Int,
    token: String,
    requireAuthToken: Boolean,
    allowWrites: Boolean,
    onTrafficEvent: (McpTrafficEntry) -> Unit
  ): Result<Int> {
    if (!BuildConfig.DEBUG) {
      return Result.failure(IllegalStateException("On-board debug bridge is disabled outside DEBUG builds."))
    }
    stop()
    val safePort = port.coerceIn(1024, 65535)
    return try {
      val socket = ServerSocket(safePort, 24, InetAddress.getByName("127.0.0.1"))
      serverSocket = socket
      activePort = safePort
      devToken = token
      requireToken = requireAuthToken
      allowSqliteWrites = allowWrites
      trafficSink = onTrafficEvent
      isRunning = true

      acceptJob = scope.launch(Dispatchers.IO) {
        trafficSink(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "SERVER",
            method = "START",
            summary = "GemN Debug Bridge (14 tools + REST) lắng nghe tại 127.0.0.1:$safePort • X-Dev-Token",
            success = true
          )
        )
        while (isActive && !socket.isClosed) {
          val client = try {
            socket.accept()
          } catch (_: SocketException) {
            break
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            Log.w(TAG, "Accept error", e)
            continue
          }
          launch(Dispatchers.IO) {
            handleClient(client)
          }
        }
      }
      Result.success(safePort)
    } catch (e: Exception) {
      isRunning = false
      Log.e(TAG, "Failed to bind 127.0.0.1:$safePort", e)
      Result.failure(e)
    }
  }

  fun stop() {
    isRunning = false
    runCatching { serverSocket?.close() }
    serverSocket = null
    acceptJob?.cancel()
    acceptJob = null
  }

  private suspend fun handleClient(client: Socket) {
    client.soTimeout = 12_000
    client.use { sock ->
      val input = BufferedInputStream(sock.getInputStream())
      val output = sock.getOutputStream()

      val rawHeaderBytes = readUntilHeaderEnd(input) ?: return
      val headerText = rawHeaderBytes.toString(StandardCharsets.UTF_8)
      val lines = headerText.split("\r\n")
      if (lines.isEmpty()) return

      val requestParts = lines.first().split(" ")
      if (requestParts.size < 2) return
      val method = requestParts[0].uppercase()
      val fullTarget = requestParts[1]
      val parsedUri = Uri.parse("http://127.0.0.1$fullTarget")
      val path = parsedUri.path.orEmpty().ifEmpty { "/" }

      val headers = mutableMapOf<String, String>()
      for (i in 1 until lines.size) {
        val idx = lines[i].indexOf(':')
        if (idx > 0) {
          headers[lines[i].substring(0, idx).trim().lowercase()] = lines[i].substring(idx + 1).trim()
        }
      }

      val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 1_000_000) ?: 0
      val body = if (contentLength > 0) {
        readExactBytes(input, contentLength).toString(StandardCharsets.UTF_8)
      } else {
        ""
      }

      if (method == "OPTIONS") {
        writeHttpResponse(output, 204, "No Content", "")
        return
      }

      // Mandatory X-Dev-Token (or Bearer) check on EVERY request so other apps on device cannot probe
      if (requireToken && devToken.isNotBlank()) {
        val xDevToken = headers["x-dev-token"].orEmpty().trim()
        val authHeader = headers["authorization"].orEmpty().trim()
        val bearer = if (authHeader.startsWith("Bearer ", ignoreCase = true)) {
          authHeader.removePrefix("Bearer ").trim()
        } else {
          ""
        }
        if (xDevToken != devToken && bearer != devToken) {
          trafficSink(
            McpTrafficEntry(
              timestampMs = System.currentTimeMillis(),
              direction = "AUTH",
              method = "$method $path",
              summary = "Chặn truy cập 401: thiếu hoặc sai header X-Dev-Token",
              success = false
            )
          )
          writeHttpResponse(
            output,
            401,
            "Unauthorized",
            JSONObject()
              .put("error", "Unauthorized: valid X-Dev-Token header is required on all requests.")
              .toString()
          )
          return
        }
      }

      when {
        method == "GET" && path == "/health" -> {
          val ws = delegate.currentWorkspaceSnapshot()
          val resp = JSONObject().apply {
            put("status", "ok")
            put("service", "GemN-OnBoard-DebugBridge")
            put("buildDebug", BuildConfig.DEBUG)
            put("bind", "127.0.0.1:$activePort")
            put("authHeader", "X-Dev-Token")
            put("mcpToolsCount", 14)
            put("appsCount", ws.guestApps.size)
            put("scriptsCount", ws.scripts.size)
            put("networkCapturesCount", DevNetworkRingBuffer.captures.value.size)
          }
          writeHttpResponse(output, 200, "OK", resp.toString())
        }

        method == "GET" && path == "/api/workspace" -> {
          emitRestTraffic("GET /api/workspace", "AntiGem đọc snapshot toàn bộ không gian GemN")
          writeHttpResponse(output, 200, "OK", buildWorkspaceJson(delegate.currentWorkspaceSnapshot()).toString())
        }

        method == "GET" && path == "/api/views" -> {
          val maxDepth = parsedUri.getQueryParameter("depth")?.toIntOrNull() ?: 14
          emitRestTraffic("GET /api/views", "Dump live View/Compose tree (không cần Accessibility)")
          writeHttpResponse(output, 200, "OK", DevActivityRegistry.dumpLiveViewTree(maxDepth).toString())
        }

        method == "GET" && path == "/api/sqlite/tables" -> {
          emitRestTraffic("GET /api/sqlite/tables", "Liệt kê bảng & schema Room SupportSQLiteDatabase")
          writeHttpResponse(output, 200, "OK", storage.listSqliteTables().toString())
        }

        method == "POST" && path == "/api/sqlite/query" -> {
          val req = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
          val sql = req.optString("sql", "")
          emitRestTraffic("POST /api/sqlite/query", "Truy vấn SQLite: ${sql.take(64)}")
          writeHttpResponse(output, 200, "OK", storage.querySqlite(sql, allowSqliteWrites).toString())
        }

        method == "GET" && path == "/api/prefs" -> {
          val name = parsedUri.getQueryParameter("name").orEmpty()
          val resp = if (name.isBlank()) storage.listSharedPrefsFiles() else storage.readSharedPrefs(name)
          emitRestTraffic("GET /api/prefs", if (name.isBlank()) "Liệt kê SharedPreferences" else "Đọc SharedPreferences '$name'")
          writeHttpResponse(output, 200, "OK", resp.toString())
        }

        method == "POST" && path == "/api/prefs" -> {
          val req = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
          val resp = storage.writeSharedPref(
            name = req.optString("name", ""),
            key = req.optString("key", ""),
            value = req.optString("value", ""),
            type = req.optString("type", "string")
          )
          emitRestTraffic("POST /api/prefs", "Ghi SharedPreferences ${req.optString("name")}/${req.optString("key")}")
          writeHttpResponse(output, 200, "OK", resp.toString())
        }

        method == "GET" && path == "/api/fs" -> {
          val root = parsedUri.getQueryParameter("root") ?: "files"
          val rel = parsedUri.getQueryParameter("path").orEmpty()
          emitRestTraffic("GET /api/fs", "Duyệt tệp $root/$rel")
          writeHttpResponse(output, 200, "OK", storage.listInternalFiles(root, rel).toString())
        }

        method == "GET" && path == "/api/network" -> {
          val limit = parsedUri.getQueryParameter("limit")?.toIntOrNull() ?: 30
          emitRestTraffic("GET /api/network", "Đọc ring-buffer HTTPS đã giải mã")
          writeHttpResponse(output, 200, "OK", DevNetworkRingBuffer.capturesToJson(limit).toString())
        }

        method == "GET" && path == "/api/runtime" -> {
          val stacks = parsedUri.getQueryParameter("stacks") != "false"
          emitRestTraffic("GET /api/runtime", "Đọc Memory Stats + Thread.getAllStackTraces()")
          writeHttpResponse(output, 200, "OK", DevNetworkRingBuffer.runtimeStatsToJson(stacks).toString())
        }

        method == "POST" && path == "/api/reflect" -> {
          val req = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
          val op = req.optString("op", "inspect").lowercase()
          val target = req.optString("target", "activity")
          val resp = when (op) {
            "set" -> DevActivityRegistry.reflectSetField(
              targetName = target,
              fieldName = req.optString("field", ""),
              rawValue = req.optString("value", "")
            )
            "invoke" -> {
              val argsArr = req.optJSONArray("args")
              val argsList = mutableListOf<String>()
              if (argsArr != null) {
                for (i in 0 until argsArr.length()) argsList.add(argsArr.optString(i))
              }
              DevActivityRegistry.reflectInvoke(
                targetName = target,
                methodName = req.optString("method", ""),
                argsList = argsList,
                onMainThread = req.optBoolean("mainThread", false)
              )
            }
            else -> DevActivityRegistry.reflectInspect(
              targetName = target,
              includeMethods = req.optBoolean("includeMethods", true)
            )
          }
          emitRestTraffic("POST /api/reflect", "Java Reflection ($op) trên '$target'")
          writeHttpResponse(output, 200, "OK", resp.toString())
        }

        method == "POST" && path == "/api/action" -> {
          val req = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
          val action = req.optString("action", "")
          val arg = req.optString("argument", "").ifBlank { null }
          val (ok, msg) = delegate.triggerInternalAction(action, arg)
          emitRestTraffic("POST /api/action", "Kích hoạt hành động nội bộ '$action' -> $ok")
          writeHttpResponse(
            output,
            if (ok) 200 else 400,
            if (ok) "OK" else "Bad Request",
            JSONObject().put("ok", ok).put("message", msg).toString()
          )
        }

        method == "POST" && (path == "/mcp" || path == "/") -> {
          val rpcResponse = handleJsonRpcMcp(body)
          writeHttpResponse(output, 200, "OK", rpcResponse.toString())
        }

        else -> {
          writeHttpResponse(
            output,
            404,
            "Not Found",
            JSONObject()
              .put("error", "Unknown endpoint '$path'. Try /health, /mcp, /api/workspace, /api/views, /api/sqlite/tables, /api/sqlite/query, /api/prefs, /api/fs, /api/network, /api/runtime, /api/reflect, /api/action")
              .toString()
          )
        }
      }
    }
  }

  private suspend fun handleJsonRpcMcp(rawBody: String): JSONObject {
    val req = try {
      JSONObject(rawBody)
    } catch (_: Exception) {
      return jsonRpcError(JSONObject.NULL, -32700, "Invalid JSON payload")
    }

    val id: Any = if (req.has("id")) req.get("id") else JSONObject.NULL
    val rpcMethod = req.optString("method", "")
    val params = req.optJSONObject("params") ?: JSONObject()

    return when (rpcMethod) {
      "initialize" -> {
        trafficSink(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "MCP",
            method = "initialize",
            summary = "AntiGem kết nối Streamable HTTP MCP (14 công cụ sâu)",
            success = true
          )
        )
        jsonRpcResult(
          id,
          JSONObject().apply {
            put("protocolVersion", "2024-11-05")
            put(
              "serverInfo",
              JSONObject()
                .put("name", "gemn-onboard-debug-mcp")
                .put("version", "4.3.0-debug")
            )
            put("capabilities", JSONObject().put("tools", JSONObject()))
          }
        )
      }

      "notifications/initialized", "ping" -> jsonRpcResult(id, JSONObject().put("ok", true))

      "tools/list" -> {
        trafficSink(
          McpTrafficEntry(
            timestampMs = System.currentTimeMillis(),
            direction = "MCP",
            method = "tools/list",
            summary = "Trả danh sách 14 MCP tools (Workspace, Reflection, SQLite, Prefs, FS, HTTPS, Threads)",
            success = true
          )
        )
        jsonRpcResult(id, JSONObject().put("tools", buildToolManifest()))
      }

      "tools/call" -> {
        val toolName = params.optString("name", "")
        val args = params.optJSONObject("arguments") ?: JSONObject()
        executeMcpTool(id, toolName, args)
      }

      else -> jsonRpcError(id, -32601, "Method not found: $rpcMethod")
    }
  }

  private suspend fun executeMcpTool(id: Any, toolName: String, args: JSONObject): JSONObject {
    val state = delegate.currentWorkspaceSnapshot()
    return try {
      val textPayload = when (toolName) {
        "gemn_get_workspace" -> buildWorkspaceJson(state).toString(2)

        "gemn_list_scripts" -> {
          val arr = JSONArray()
          val includeCode = args.optBoolean("includeCode", false)
          state.scripts.forEach { arr.put(scriptToJson(it, includeCode)) }
          JSONObject().put("count", state.scripts.size).put("scripts", arr).toString(2)
        }

        "gemn_create_script" -> {
          val name = args.optString("name", "").trim()
          val content = args.optString("content", "").trim()
          if (name.isBlank() || content.isBlank()) {
            return jsonRpcError(id, -32602, "Both 'name' and 'content' are required.")
          }
          val newId = delegate.createScriptFromAgent(
            name = name,
            category = args.optString("category", "AI Agent").ifBlank { "AI Agent" },
            description = args.optString("description", "Tạo bởi AntiGem MCP"),
            content = content
          )
          delegate.logAgentEvent("AntiGem-MCP", "Tạo kịch bản '$name' (id=$newId)")
          JSONObject().put("created", true).put("scriptId", newId).put("name", name).toString(2)
        }

        "gemn_attach_script" -> {
          val pkg = args.optString("packageName", "").trim()
          val scriptId = args.optLong("scriptId", -1L)
          val ok = delegate.attachScriptFromAgent(pkg, scriptId)
          delegate.logAgentEvent("AntiGem-MCP", "Gán script #$scriptId -> $pkg ($ok)")
          JSONObject().put("attached", ok).put("packageName", pkg).put("scriptId", scriptId).toString(2)
        }

        "gemn_configure_bridges" -> {
          val javaOpt = if (args.has("javaBridgeEnabled")) args.optBoolean("javaBridgeEnabled") else null
          val il2cppOpt = if (args.has("il2cppBridgeEnabled")) args.optBoolean("il2cppBridgeEnabled") else null
          delegate.configureBridgesFromAgent(javaOpt, il2cppOpt)
          JSONObject().put("updated", true).toString(2)
        }

        "gemn_get_console_logs" -> {
          val limit = args.optInt("limit", 25).coerceIn(1, 100)
          val arr = JSONArray()
          state.consoleLogs.take(limit).forEach { arr.put(logToJson(it)) }
          JSONObject().put("count", arr.length()).put("logs", arr).toString(2)
        }

        "dev_dump_view_tree" -> {
          val depth = args.optInt("maxDepth", 14)
          DevActivityRegistry.dumpLiveViewTree(depth).toString(2)
        }

        "dev_reflect_inspect" -> {
          val target = args.optString("target", "activity")
          val includeMethods = args.optBoolean("includeMethods", true)
          DevActivityRegistry.reflectInspect(target, includeMethods).toString(2)
        }

        "dev_reflect_set_field" -> {
          DevActivityRegistry.reflectSetField(
            targetName = args.optString("target", "activity"),
            fieldName = args.optString("field", ""),
            rawValue = args.optString("value", "")
          ).toString(2)
        }

        "dev_reflect_invoke" -> {
          val actionName = args.optString("internalAction", "").trim()
          if (actionName.isNotEmpty()) {
            val (ok, msg) = delegate.triggerInternalAction(actionName, args.optString("argument", "").ifBlank { null })
            JSONObject().put("ok", ok).put("message", msg).toString(2)
          } else {
            val argsArr = args.optJSONArray("args")
            val argsList = mutableListOf<String>()
            if (argsArr != null) {
              for (i in 0 until argsArr.length()) argsList.add(argsArr.optString(i))
            }
            DevActivityRegistry.reflectInvoke(
              targetName = args.optString("target", "activity"),
              methodName = args.optString("method", ""),
              argsList = argsList,
              onMainThread = args.optBoolean("mainThread", false)
            ).toString(2)
          }
        }

        "dev_sqlite_query" -> {
          val sql = args.optString("sql", "").trim()
          if (sql.isEmpty()) storage.listSqliteTables().toString(2)
          else storage.querySqlite(sql, allowSqliteWrites).toString(2)
        }

        "dev_shared_prefs" -> {
          val op = args.optString("op", "read").lowercase()
          val name = args.optString("name", "")
          when (op) {
            "write" -> storage.writeSharedPref(
              name = name,
              key = args.optString("key", ""),
              value = args.optString("value", ""),
              type = args.optString("type", "string")
            ).toString(2)
            "list" -> storage.listSharedPrefsFiles().toString(2)
            else -> storage.readSharedPrefs(name).toString(2)
          }
        }

        "dev_fs_inspect" -> {
          val root = args.optString("root", "files")
          val path = args.optString("path", "")
          storage.listInternalFiles(root, path).toString(2)
        }

        "dev_network_and_runtime" -> {
          val limit = args.optInt("networkLimit", 20)
          val includeStacks = args.optBoolean("includeStackTraces", true)
          JSONObject()
            .put("network", DevNetworkRingBuffer.capturesToJson(limit))
            .put("runtime", DevNetworkRingBuffer.runtimeStatsToJson(includeStacks))
            .toString(2)
        }

        else -> return jsonRpcError(id, -32602, "Unknown MCP tool: $toolName")
      }

      trafficSink(
        McpTrafficEntry(
          timestampMs = System.currentTimeMillis(),
          direction = "TOOL",
          method = toolName,
          summary = "Thực thi MCP tool '$toolName' thành công",
          success = true
        )
      )

      jsonRpcResult(
        id,
        JSONObject().put(
          "content",
          JSONArray().put(
            JSONObject()
              .put("type", "text")
              .put("text", textPayload)
          )
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      trafficSink(
        McpTrafficEntry(
          timestampMs = System.currentTimeMillis(),
          direction = "TOOL",
          method = toolName,
          summary = "Lỗi '$toolName': ${e.message}",
          success = false
        )
      )
      jsonRpcError(id, -32000, e.message ?: "Tool execution failed")
    }
  }

  private fun buildToolManifest(): JSONArray {
    fun tool(name: String, desc: String, props: JSONObject, required: List<String> = emptyList()): JSONObject {
      val schema = JSONObject().put("type", "object").put("properties", props)
      if (required.isNotEmpty()) schema.put("required", JSONArray(required))
      return JSONObject().put("name", name).put("description", desc).put("inputSchema", schema)
    }

    return JSONArray().apply {
      put(tool("gemn_get_workspace", "Read all apps, APK stats, Gadget, Bridges, and running sessions in GemN.", JSONObject()))
      put(tool("gemn_list_scripts", "List JS scripts in GemN.", JSONObject().put("includeCode", JSONObject().put("type", "boolean"))))
      put(
        tool(
          "gemn_create_script",
          "Create and save a Frida JS script directly into GemN.",
          JSONObject()
            .put("name", JSONObject().put("type", "string"))
            .put("category", JSONObject().put("type", "string"))
            .put("description", JSONObject().put("type", "string"))
            .put("content", JSONObject().put("type", "string")),
          required = listOf("name", "content")
        )
      )
      put(
        tool(
          "gemn_attach_script",
          "Attach a scriptId to a target guest app packageName.",
          JSONObject()
            .put("packageName", JSONObject().put("type", "string"))
            .put("scriptId", JSONObject().put("type", "integer")),
          required = listOf("packageName", "scriptId")
        )
      )
      put(
        tool(
          "gemn_configure_bridges",
          "Toggle Java or IL2CPP Runtime Bridges for Frida 17.x.",
          JSONObject()
            .put("javaBridgeEnabled", JSONObject().put("type", "boolean"))
            .put("il2cppBridgeEnabled", JSONObject().put("type", "boolean"))
        )
      )
      put(tool("gemn_get_console_logs", "Fetch live Console logs.", JSONObject().put("limit", JSONObject().put("type", "integer"))))
      put(tool("dev_dump_view_tree", "Dump live Android DecorView / Compose host hierarchy without Accessibility.", JSONObject().put("maxDepth", JSONObject().put("type", "integer"))))
      put(
        tool(
          "dev_reflect_inspect",
          "Inspect live fields & methods via Java Reflection on 'application', 'activity', 'viewmodel', or any class FQN.",
          JSONObject()
            .put("target", JSONObject().put("type", "string"))
            .put("includeMethods", JSONObject().put("type", "boolean"))
        )
      )
      put(
        tool(
          "dev_reflect_set_field",
          "Mutate an in-memory field via Java Reflection.",
          JSONObject()
            .put("target", JSONObject().put("type", "string"))
            .put("field", JSONObject().put("type", "string"))
            .put("value", JSONObject().put("type", "string")),
          required = listOf("target", "field", "value")
        )
      )
      put(
        tool(
          "dev_reflect_invoke",
          "Invoke a method via Java Reflection or trigger internalAction (open_console, diagnostic_ping, toggle_theme, stop_all_sessions).",
          JSONObject()
            .put("target", JSONObject().put("type", "string"))
            .put("method", JSONObject().put("type", "string"))
            .put("args", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")))
            .put("mainThread", JSONObject().put("type", "boolean"))
            .put("internalAction", JSONObject().put("type", "string"))
            .put("argument", JSONObject().put("type", "string"))
        )
      )
      put(
        tool(
          "dev_sqlite_query",
          "List Room SupportSQLiteDatabase tables (when sql omitted) or run SQL SELECT/PRAGMA queries.",
          JSONObject().put("sql", JSONObject().put("type", "string"))
        )
      )
      put(
        tool(
          "dev_shared_prefs",
          "List, read, or write Android SharedPreferences.",
          JSONObject()
            .put("op", JSONObject().put("type", "string").put("description", "list | read | write"))
            .put("name", JSONObject().put("type", "string"))
            .put("key", JSONObject().put("type", "string"))
            .put("value", JSONObject().put("type", "string"))
            .put("type", JSONObject().put("type", "string"))
        )
      )
      put(
        tool(
          "dev_fs_inspect",
          "List directories or read UTF-8 files inside filesDir ('files') or cacheDir ('cache').",
          JSONObject()
            .put("root", JSONObject().put("type", "string").put("description", "files | cache"))
            .put("path", JSONObject().put("type", "string"))
        )
      )
      put(
        tool(
          "dev_network_and_runtime",
          "Read decrypted OkHttp HTTPS ring buffer, Thread.getAllStackTraces(), and JVM/Native memory stats.",
          JSONObject()
            .put("networkLimit", JSONObject().put("type", "integer"))
            .put("includeStackTraces", JSONObject().put("type", "boolean"))
        )
      )
    }
  }

  private fun emitRestTraffic(methodPath: String, summary: String) {
    trafficSink(
      McpTrafficEntry(
        timestampMs = System.currentTimeMillis(),
        direction = "REST",
        method = methodPath,
        summary = summary,
        success = true
      )
    )
  }

  private fun buildWorkspaceJson(state: FridaBoxUiState): JSONObject = JSONObject().apply {
    put("app", "GemN")
    put("deviceAbi", state.deviceAbi)
    put("pinnedGadget", state.pinnedGadget?.tagName ?: "none")
    put("bridgesSupported", state.bridgesSupportedByGadget)
    put("javaBridgeEnabled", state.bridgeConfig.javaBridgeEnabled)
    put("il2cppBridgeEnabled", state.bridgeConfig.il2cppBridgeEnabled)
    put("runningSessionCount", state.runningSessionCount)
    put("guestApps", JSONArray().apply { state.guestApps.forEach { put(guestToJson(it)) } })
    put("scriptsCount", state.scripts.size)
  }

  private fun guestToJson(app: GuestAppEntity): JSONObject = JSONObject().apply {
    put("packageName", app.packageName)
    put("appName", app.appName)
    put("versionName", app.versionName)
    put("launchMode", app.launchMode)
    put("abi", app.detectedAbis)
    put("dexCount", app.dexCount)
    put("nativeLibCount", app.nativeLibCount)
    put("permissionCount", app.permissionCount)
    put("targetSdk", app.targetSdk)
    put("debuggable", app.isDebuggable)
    put("attachedScriptIds", JSONArray(app.scriptIdSet.toList()))
  }

  private fun scriptToJson(script: ScriptEntity, includeCode: Boolean): JSONObject = JSONObject().apply {
    put("id", script.id)
    put("name", script.name)
    put("category", script.category)
    put("description", script.description)
    if (includeCode) put("content", script.content)
  }

  private fun logToJson(log: ConsoleLogEntity): JSONObject = JSONObject().apply {
    put("timestamp", log.timestamp)
    put("packageName", log.packageName)
    put("level", log.level)
    put("tag", log.tag)
    put("message", log.message)
  }

  private fun jsonRpcResult(id: Any, result: JSONObject): JSONObject =
    JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", result)

  private fun jsonRpcError(id: Any, code: Int, message: String): JSONObject =
    JSONObject().put("jsonrpc", "2.0").put("id", id).put("error", JSONObject().put("code", code).put("message", message))

  private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
    val buffer = ByteArrayOutputStream()
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    while (buffer.size() < 24_576) {
      val b = input.read()
      if (b == -1) return if (buffer.size() > 0) buffer.toByteArray() else null
      buffer.write(b)
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
        return buffer.toByteArray()
      }
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }
    return buffer.toByteArray()
  }

  private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
    val data = ByteArray(length)
    var offset = 0
    while (offset < length) {
      val read = input.read(data, offset, length - offset)
      if (read == -1) break
      offset += read
    }
    return if (offset == length) data else data.copyOf(offset)
  }

  private fun writeHttpResponse(output: OutputStream, statusCode: Int, statusText: String, jsonBody: String) {
    val bodyBytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
    val header = buildString {
      append("HTTP/1.1 $statusCode $statusText\r\n")
      append("Content-Type: application/json; charset=utf-8\r\n")
      append("Content-Length: ${bodyBytes.size}\r\n")
      append("Access-Control-Allow-Origin: http://127.0.0.1\r\n")
      append("Access-Control-Allow-Headers: Content-Type, X-Dev-Token, Authorization\r\n")
      append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
      append("Connection: close\r\n\r\n")
    }
    output.write(header.toByteArray(StandardCharsets.UTF_8))
    if (bodyBytes.isNotEmpty()) output.write(bodyBytes)
    output.flush()
  }

  companion object {
    const val DEFAULT_PORT = 1248
  }
}
