package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write")
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?
): Exception {
  val currentUser = Firebase.auth.currentUser
  val providers = JSONArray().apply {
    currentUser?.providerData?.forEach { info ->
      put(
        JSONObject().apply {
          put("providerId", info.providerId)
          put("displayName", info.displayName)
          put("email", info.email)
          put("photoUrl", info.photoUrl?.toString())
        }
      )
    }
  }
  val payload = JSONObject().apply {
    put("error", exception.message ?: exception.toString())
    put("operationType", operationType.value)
    put("path", path ?: JSONObject.NULL)
    put(
      "authInfo",
      JSONObject().apply {
        put("userId", currentUser?.uid ?: JSONObject.NULL)
        put("email", currentUser?.email ?: JSONObject.NULL)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
        put("isAnonymous", currentUser?.isAnonymous ?: false)
        put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
        put("providerInfo", providers)
      }
    )
  }
  val jsonString = payload.toString()
  Log.e("FirestoreError", jsonString, exception)
  return RuntimeException(jsonString, exception)
}
