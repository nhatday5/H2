package com.example.debugbridge

import android.os.Debug
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicLong

private const val MAX_RING_ENTRIES = 100
private const val MAX_BODY_PREVIEW_BYTES = 4096L

/**
 * Debug-only in-process OkHttp decrypted HTTPS traffic ring buffer + JVM/Native runtime telemetry.
 * Allows inspecting decrypted HTTPS requests/responses without Root or installing a custom CA cert.
 */
object DevNetworkRingBuffer {
  private val nextId = AtomicLong(1L)
  private val _captures = MutableStateFlow<List<DevNetworkCaptureEntry>>(emptyList())
  val captures: StateFlow<List<DevNetworkCaptureEntry>> = _captures.asStateFlow()

  val interceptor: Interceptor = Interceptor { chain ->
    val request = chain.request()
    val startNs = System.nanoTime()
    val reqHeaders = request.headers.toMultimap().mapValues { it.value.joinToString(", ") }
    val reqBodyPreview = runCatching {
      val body = request.body ?: return@runCatching ""
      val buf = Buffer()
      body.writeTo(buf)
      buf.readString(minOf(buf.size, MAX_BODY_PREVIEW_BYTES), StandardCharsets.UTF_8)
    }.getOrDefault("")

    try {
      val response: Response = chain.proceed(request)
      val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
      val respHeaders = response.headers.toMultimap().mapValues { it.value.joinToString(", ") }
      val respBodyPreview = runCatching {
        response.peekBody(MAX_BODY_PREVIEW_BYTES).string()
      }.getOrDefault("")

      push(
        DevNetworkCaptureEntry(
          id = nextId.getAndIncrement(),
          timestampMs = System.currentTimeMillis(),
          method = request.method,
          url = request.url.toString(),
          statusCode = response.code,
          latencyMs = latencyMs,
          requestHeaders = reqHeaders,
          responseHeaders = respHeaders,
          requestBodyPreview = reqBodyPreview,
          responseBodyPreview = respBodyPreview
        )
      )
      response
    } catch (e: Exception) {
      val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
      push(
        DevNetworkCaptureEntry(
          id = nextId.getAndIncrement(),
          timestampMs = System.currentTimeMillis(),
          method = request.method,
          url = request.url.toString(),
          statusCode = -1,
          latencyMs = latencyMs,
          requestHeaders = reqHeaders,
          responseHeaders = emptyMap(),
          requestBodyPreview = reqBodyPreview,
          responseBodyPreview = "",
          error = e.localizedMessage ?: e.javaClass.simpleName
        )
      )
      throw e
    }
  }

  private fun push(entry: DevNetworkCaptureEntry) {
    _captures.update { current ->
      (listOf(entry) + current).take(MAX_RING_ENTRIES)
    }
  }

  fun clear() {
    _captures.value = emptyList()
  }

  fun capturesToJson(limit: Int = 30): JSONObject {
    val safeLimit = limit.coerceIn(1, MAX_RING_ENTRIES)
    val list = _captures.value.take(safeLimit)
    val arr = JSONArray()
    list.forEach { entry ->
      arr.put(
        JSONObject().apply {
          put("id", entry.id)
          put("timestampMs", entry.timestampMs)
          put("method", entry.method)
          put("url", entry.url)
          put("statusCode", entry.statusCode)
          put("latencyMs", entry.latencyMs)
          put("requestHeaders", JSONObject(entry.requestHeaders))
          put("responseHeaders", JSONObject(entry.responseHeaders))
          put("requestBodyPreview", entry.requestBodyPreview)
          put("responseBodyPreview", entry.responseBodyPreview)
          if (entry.error != null) put("error", entry.error)
        }
      )
    }
    return JSONObject()
      .put("totalCaptured", _captures.value.size)
      .put("returned", list.size)
      .put("entries", arr)
  }

  fun runtimeStatsToJson(includeStackTraces: Boolean = true, maxThreads: Int = 25): JSONObject {
    val rt = Runtime.getRuntime()
    val jvmUsedBytes = rt.totalMemory() - rt.freeMemory()
    val memoryJson = JSONObject().apply {
      put("jvmUsedMb", "%.2f".format(jvmUsedBytes / (1024.0 * 1024.0)))
      put("jvmTotalMb", "%.2f".format(rt.totalMemory() / (1024.0 * 1024.0)))
      put("jvmMaxMb", "%.2f".format(rt.maxMemory() / (1024.0 * 1024.0)))
      put("nativeHeapAllocatedMb", "%.2f".format(Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)))
      put("nativeHeapSizeMb", "%.2f".format(Debug.getNativeHeapSize() / (1024.0 * 1024.0)))
      put("availableProcessors", rt.availableProcessors())
    }

    val allStacks = Thread.getAllStackTraces()
    val threadsArr = JSONArray()
    if (includeStackTraces) {
      allStacks.entries
        .sortedBy { it.key.name }
        .take(maxThreads.coerceIn(1, 80))
        .forEach { (thread, frames) ->
          val frameArr = JSONArray()
          frames.take(8).forEach { frameArr.put(it.toString()) }
          threadsArr.put(
            JSONObject().apply {
              put("id", thread.id)
              put("name", thread.name)
              put("state", thread.state.name)
              put("daemon", thread.isDaemon)
              put("priority", thread.priority)
              put("topFrames", frameArr)
            }
          )
        }
    }

    return JSONObject().apply {
      put("memory", memoryJson)
      put("threadCount", allStacks.size)
      put("threads", threadsArr)
    }
  }
}
