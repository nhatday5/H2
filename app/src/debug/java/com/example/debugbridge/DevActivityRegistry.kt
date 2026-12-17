package com.example.debugbridge

import android.app.Activity
import android.app.Application
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Debug-only in-process registry holding live references to Application, current Activity,
 * and registered ViewModels/repositories for zero-Accessibility View Tree dumping and
 * Java Reflection inspection/mutation/method invocation.
 */
object DevActivityRegistry {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val namedTargets = ConcurrentHashMap<String, WeakReference<Any>>()

  @Volatile
  private var applicationRef: WeakReference<Application>? = null

  @Volatile
  private var currentActivityRef: WeakReference<Activity>? = null

  @Volatile
  private var installed: Boolean = false

  fun install(application: Application) {
    applicationRef = WeakReference(application)
    namedTargets["application"] = WeakReference(application)
    if (installed) return
    installed = true

    application.registerActivityLifecycleCallbacks(
      object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
          currentActivityRef = WeakReference(activity)
          namedTargets["activity"] = WeakReference(activity)
        }

        override fun onActivityStarted(activity: Activity) {
          currentActivityRef = WeakReference(activity)
          namedTargets["activity"] = WeakReference(activity)
        }

        override fun onActivityResumed(activity: Activity) {
          currentActivityRef = WeakReference(activity)
          namedTargets["activity"] = WeakReference(activity)
        }

        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) {
          if (currentActivityRef?.get() === activity) {
            currentActivityRef = null
          }
        }
      }
    )
  }

  fun registerTarget(name: String, instance: Any) {
    namedTargets[name.trim().lowercase()] = WeakReference(instance)
  }

  fun listRegisteredTargets(): JSONArray {
    val arr = JSONArray()
    namedTargets.forEach { (key, ref) ->
      val obj = ref.get()
      if (obj != null) {
        arr.put(
          JSONObject()
            .put("alias", key)
            .put("className", obj.javaClass.name)
        )
      }
    }
    return arr
  }

  fun dumpLiveViewTree(maxDepth: Int = 14): JSONObject {
    val activity = currentActivityRef?.get()
      ?: return JSONObject().put("error", "No active resumed Activity registered yet.")

    var resultJson = JSONObject()
    runOnMainSync(timeoutMs = 3_000L) {
      val decorView = activity.window?.decorView
      resultJson = if (decorView == null) {
        JSONObject().put("error", "Activity window decorView is null.")
      } else {
        JSONObject().apply {
          put("activity", activity.javaClass.name)
          put("windowTitle", activity.title?.toString().orEmpty())
          put("tree", serializeView(decorView, 0, maxDepth.coerceIn(1, 24)))
        }
      }
    }
    return resultJson
  }

  private fun serializeView(view: View, depth: Int, maxDepth: Int): JSONObject {
    val rect = Rect()
    view.getGlobalVisibleRect(rect)
    val idName = if (view.id != View.NO_ID) {
      runCatching { view.resources.getResourceEntryName(view.id) }.getOrDefault(view.id.toString())
    } else {
      ""
    }
    val obj = JSONObject().apply {
      put("class", view.javaClass.simpleName)
      put("fqn", view.javaClass.name)
      if (idName.isNotEmpty()) put("id", idName)
      put("bounds", "${rect.left},${rect.top},${rect.right},${rect.bottom}")
      put(
        "visibility",
        when (view.visibility) {
          View.VISIBLE -> "VISIBLE"
          View.INVISIBLE -> "INVISIBLE"
          else -> "GONE"
        }
      )
      put("clickable", view.isClickable)
      if (!view.contentDescription.isNullOrEmpty()) {
        put("contentDescription", view.contentDescription.toString())
      }
      if (view is TextView && !view.text.isNullOrEmpty()) {
        put("text", view.text.toString().take(160))
      }
    }

    if (view is ViewGroup && depth < maxDepth) {
      val children = JSONArray()
      for (i in 0 until view.childCount) {
        children.put(serializeView(view.getChildAt(i), depth + 1, maxDepth))
      }
      obj.put("childCount", view.childCount)
      obj.put("children", children)
    }
    return obj
  }

  private fun resolveTarget(targetName: String): Pair<Class<*>, Any?> {
    val key = targetName.trim().lowercase()
    val registered = namedTargets[key]?.get()
    if (registered != null) {
      return registered.javaClass to registered
    }
    val clazz = Class.forName(targetName.trim())
    return clazz to null
  }

  fun reflectInspect(targetName: String, includeMethods: Boolean = true): JSONObject {
    return try {
      val (clazz, instance) = resolveTarget(targetName)
      val fieldsArr = JSONArray()
      collectFields(clazz).take(80).forEach { field ->
        val isStatic = Modifier.isStatic(field.modifiers)
        val preview = if (instance != null || isStatic) {
          runCatching {
            field.isAccessible = true
            field.get(if (isStatic) null else instance)?.toString()?.take(180) ?: "null"
          }.getOrElse { "<err: ${it.javaClass.simpleName}>" }
        } else {
          "<static-only class reference>"
        }
        fieldsArr.put(
          JSONObject()
            .put("name", field.name)
            .put("type", field.type.simpleName)
            .put("static", isStatic)
            .put("value", preview)
        )
      }

      val methodsArr = JSONArray()
      if (includeMethods) {
        clazz.declaredMethods
          .sortedBy { it.name }
          .take(60)
          .forEach { m ->
            methodsArr.put(
              JSONObject()
                .put("name", m.name)
                .put("params", JSONArray(m.parameterTypes.map { it.simpleName }))
                .put("returnType", m.returnType.simpleName)
                .put("static", Modifier.isStatic(m.modifiers))
            )
          }
      }

      JSONObject().apply {
        put("target", targetName)
        put("className", clazz.name)
        put("hasLiveInstance", instance != null)
        put("registeredTargets", listRegisteredTargets())
        put("fields", fieldsArr)
        if (includeMethods) put("methods", methodsArr)
      }
    } catch (e: Exception) {
      JSONObject()
        .put("error", e.localizedMessage ?: e.javaClass.simpleName)
        .put("registeredTargets", listRegisteredTargets())
    }
  }

  fun reflectSetField(targetName: String, fieldName: String, rawValue: String): JSONObject {
    return try {
      val (clazz, instance) = resolveTarget(targetName)
      val field = collectFields(clazz).firstOrNull { it.name == fieldName }
        ?: return JSONObject().put("error", "Field '$fieldName' not found on ${clazz.name}")
      val isStatic = Modifier.isStatic(field.modifiers)
      if (!isStatic && instance == null) {
        return JSONObject().put("error", "Cannot write instance field without live object instance.")
      }
      field.isAccessible = true
      val coerced = coerceValue(rawValue, field.type)
      field.set(if (isStatic) null else instance, coerced)
      JSONObject()
        .put("updated", true)
        .put("className", clazz.name)
        .put("field", fieldName)
        .put("newValue", field.get(if (isStatic) null else instance)?.toString() ?: "null")
    } catch (e: Exception) {
      JSONObject().put("error", e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  fun reflectInvoke(
    targetName: String,
    methodName: String,
    argsList: List<String> = emptyList(),
    onMainThread: Boolean = false
  ): JSONObject {
    return try {
      val (clazz, instance) = resolveTarget(targetName)
      val candidate: Method = (clazz.declaredMethods.toList() + clazz.methods.toList())
        .firstOrNull { it.name == methodName && it.parameterTypes.size == argsList.size }
        ?: return JSONObject().put("error", "Method '$methodName' with ${argsList.size} arg(s) not found on ${clazz.name}")

      val isStatic = Modifier.isStatic(candidate.modifiers)
      if (!isStatic && instance == null) {
        return JSONObject().put("error", "Cannot invoke instance method without live object instance.")
      }
      candidate.isAccessible = true
      val typedArgs = candidate.parameterTypes.mapIndexed { idx, type -> coerceValue(argsList[idx], type) }.toTypedArray()

      var invocationResult: Any? = null
      var invocationError: Throwable? = null
      val exec = {
        try {
          invocationResult = candidate.invoke(if (isStatic) null else instance, *typedArgs)
        } catch (t: Throwable) {
          invocationError = t.cause ?: t
        }
      }

      if (onMainThread) runOnMainSync(3_000L, exec) else exec()

      if (invocationError != null) {
        JSONObject().put("error", invocationError?.localizedMessage ?: invocationError?.javaClass?.simpleName)
      } else {
        JSONObject()
          .put("invoked", true)
          .put("className", clazz.name)
          .put("method", methodName)
          .put("result", invocationResult?.toString()?.take(400) ?: "Unit/null")
      }
    } catch (e: Exception) {
      JSONObject().put("error", e.localizedMessage ?: e.javaClass.simpleName)
    }
  }

  private fun collectFields(clazz: Class<*>): List<Field> {
    val result = mutableListOf<Field>()
    var curr: Class<*>? = clazz
    var depth = 0
    while (curr != null && curr != Any::class.java && depth < 4) {
      result.addAll(curr.declaredFields)
      curr = curr.superclass
      depth++
    }
    return result
  }

  private fun coerceValue(raw: String, targetType: Class<*>): Any? = when (targetType) {
    String::class.java -> raw
    Int::class.java, Integer::class.java -> raw.toInt()
    Long::class.java, java.lang.Long::class.java -> raw.toLong()
    Boolean::class.java, java.lang.Boolean::class.java -> raw.toBooleanStrict()
    Float::class.java, java.lang.Float::class.java -> raw.toFloat()
    Double::class.java, java.lang.Double::class.java -> raw.toDouble()
    else -> if (raw == "null") null else raw
  }

  private fun runOnMainSync(timeoutMs: Long, block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
      return
    }
    val latch = CountDownLatch(1)
    mainHandler.post {
      try {
        block()
      } finally {
        latch.countDown()
      }
    }
    latch.await(timeoutMs, TimeUnit.MILLISECONDS)
  }
}
