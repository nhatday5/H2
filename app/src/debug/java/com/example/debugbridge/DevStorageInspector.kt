package com.example.debugbridge

import android.app.Application
import android.content.Context
import android.database.Cursor
import com.example.data.local.FridaBoxDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val MAX_FILE_READ_BYTES = 128 * 1024

/**
 * Debug-only direct storage inspector exposing:
 * 1. Direct Room / SupportSQLiteDatabase inspection & SQL queries
 * 2. SharedPreferences listing, reading, and editing
 * 3. filesDir & cacheDir directory listing and safe text file reading
 */
class DevStorageInspector(private val app: Application) {

  fun listSqliteTables(): JSONObject {
    return try {
      val db = FridaBoxDatabase.getInstance(app).openHelper.readableDatabase
      val tablesArr = JSONArray()
      db.query(
        "SELECT name, sql FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name"
      ).use { cursor ->
        while (cursor.moveToNext()) {
          val name = cursor.getString(0)
          val schemaSql = cursor.getString(1).orEmpty()
          val rowCount = runCatching {
            db.query("SELECT COUNT(*) FROM \"$name\"").use { c ->
              if (c.moveToFirst()) c.getLong(0) else 0L
            }
          }.getOrDefault(-1L)
          tablesArr.put(
            JSONObject()
              .put("table", name)
              .put("rowCount", rowCount)
              .put("schema", schemaSql)
          )
        }
      }
      JSONObject()
        .put("database", FridaBoxDatabase.getInstance(app).openHelper.databaseName)
        .put("tables", tablesArr)
    } catch (e: Exception) {
      JSONObject().put("error", e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  fun querySqlite(sql: String, allowWrite: Boolean): JSONObject {
    val trimmed = sql.trim()
    if (trimmed.isEmpty()) return JSONObject().put("error", "SQL query is empty.")
    val upper = trimmed.uppercase()
    val isReadOnly = upper.startsWith("SELECT") || upper.startsWith("PRAGMA") || upper.startsWith("EXPLAIN")
    if (!isReadOnly && !allowWrite) {
      return JSONObject().put(
        "error",
        "Write SQL blocked. Enable 'Cho phép ghi SQLite' in GemN Debug Bridge to execute non-SELECT statements."
      )
    }

    return try {
      val helper = FridaBoxDatabase.getInstance(app).openHelper
      if (isReadOnly) {
        val db = helper.readableDatabase
        db.query(trimmed).use { cursor ->
          cursorToJson(cursor, trimmed)
        }
      } else {
        val db = helper.writableDatabase
        db.execSQL(trimmed)
        JSONObject()
          .put("executed", true)
          .put("sql", trimmed)
      }
    } catch (e: Exception) {
      JSONObject().put("error", e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  private fun cursorToJson(cursor: Cursor, sql: String): JSONObject {
    val cols = cursor.columnNames
    val rowsArr = JSONArray()
    var count = 0
    while (cursor.moveToNext() && count < 200) {
      val rowObj = JSONObject()
      for (i in cols.indices) {
        val value: Any = when (cursor.getType(i)) {
          Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
          Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
          Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
          Cursor.FIELD_TYPE_STRING -> cursor.getString(i)
          Cursor.FIELD_TYPE_BLOB -> "<blob:${cursor.getBlob(i).size}B>"
          else -> cursor.getString(i) ?: JSONObject.NULL
        }
        rowObj.put(cols[i], value)
      }
      rowsArr.put(rowObj)
      count++
    }
    return JSONObject()
      .put("sql", sql)
      .put("columns", JSONArray(cols.toList()))
      .put("rowCount", count)
      .put("rows", rowsArr)
  }

  fun listSharedPrefsFiles(): JSONObject {
    val prefsDir = File(app.applicationInfo.dataDir, "shared_prefs")
    val files = prefsDir.listFiles()
      ?.filter { it.isFile && it.name.endsWith(".xml") }
      ?.map { it.name.removeSuffix(".xml") }
      ?.sorted()
      ?: emptyList()
    return JSONObject()
      .put("prefsDir", prefsDir.absolutePath)
      .put("names", JSONArray(files))
  }

  fun readSharedPrefs(name: String): JSONObject {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return listSharedPrefsFiles()
    val prefs = app.getSharedPreferences(cleanName, Context.MODE_PRIVATE)
    val entriesObj = JSONObject()
    prefs.all.forEach { (k, v) ->
      entriesObj.put(k, v ?: JSONObject.NULL)
    }
    return JSONObject()
      .put("name", cleanName)
      .put("count", prefs.all.size)
      .put("entries", entriesObj)
  }

  fun writeSharedPref(name: String, key: String, value: String, type: String = "string"): JSONObject {
    val cleanName = name.trim()
    val cleanKey = key.trim()
    if (cleanName.isEmpty() || cleanKey.isEmpty()) {
      return JSONObject().put("error", "Both 'name' and 'key' are required.")
    }
    val prefs = app.getSharedPreferences(cleanName, Context.MODE_PRIVATE)
    val editor = prefs.edit()
    return try {
      when (type.lowercase()) {
        "int", "integer" -> editor.putInt(cleanKey, value.toInt())
        "long" -> editor.putLong(cleanKey, value.toLong())
        "bool", "boolean" -> editor.putBoolean(cleanKey, value.toBooleanStrict())
        "float" -> editor.putFloat(cleanKey, value.toFloat())
        "remove", "delete" -> editor.remove(cleanKey)
        else -> editor.putString(cleanKey, value)
      }
      editor.commit()
      JSONObject()
        .put("written", true)
        .put("name", cleanName)
        .put("key", cleanKey)
        .put("type", type)
    } catch (e: Exception) {
      JSONObject().put("error", e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  fun listInternalFiles(rootKind: String = "files", relativePath: String = ""): JSONObject {
    val baseDir = resolveBaseDir(rootKind)
    val target = resolveConfinedFile(baseDir, relativePath)
      ?: return JSONObject().put("error", "Path escapes $rootKind sandbox.")
    if (!target.exists()) {
      return JSONObject().put("error", "Path does not exist: ${target.name}")
    }
    if (target.isFile) {
      return readInternalFile(rootKind, relativePath)
    }
    val arr = JSONArray()
    target.listFiles()?.sortedBy { it.name }?.take(150)?.forEach { f ->
      arr.put(
        JSONObject()
          .put("name", f.name)
          .put("isDir", f.isDirectory)
          .put("sizeBytes", if (f.isFile) f.length() else 0L)
          .put("lastModified", f.lastModified())
      )
    }
    return JSONObject()
      .put("root", rootKind)
      .put("path", relativePath)
      .put("absolutePath", target.absolutePath)
      .put("entries", arr)
  }

  fun readInternalFile(rootKind: String = "files", relativePath: String): JSONObject {
    val baseDir = resolveBaseDir(rootKind)
    val target = resolveConfinedFile(baseDir, relativePath)
      ?: return JSONObject().put("error", "Path escapes $rootKind sandbox.")
    if (!target.exists() || !target.isFile) {
      return JSONObject().put("error", "File not found: $relativePath")
    }
    val size = target.length()
    val bytes = target.inputStream().use { input ->
      val toRead = minOf(size, MAX_FILE_READ_BYTES.toLong()).toInt()
      val buf = ByteArray(toRead)
      var offset = 0
      while (offset < toRead) {
        val read = input.read(buf, offset, toRead - offset)
        if (read == -1) break
        offset += read
      }
      if (offset == toRead) buf else buf.copyOf(offset)
    }
    return JSONObject()
      .put("root", rootKind)
      .put("path", relativePath)
      .put("sizeBytes", size)
      .put("truncated", size > MAX_FILE_READ_BYTES)
      .put("content", String(bytes, Charsets.UTF_8))
  }

  private fun resolveBaseDir(rootKind: String): File =
    if (rootKind.equals("cache", ignoreCase = true)) app.cacheDir else app.filesDir

  private fun resolveConfinedFile(baseDir: File, relativePath: String): File? {
    val cleanRel = relativePath.trim().trimStart('/')
    val candidate = if (cleanRel.isEmpty()) baseDir else File(baseDir, cleanRel)
    val baseCanon = baseDir.canonicalPath
    val targetCanon = candidate.canonicalPath
    return if (targetCanon == baseCanon || targetCanon.startsWith("$baseCanon${File.separator}")) {
      candidate
    } else {
      null
    }
  }
}
