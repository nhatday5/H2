package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class PlayAccountProfile(
  val userId: String = "",
  val gamerTag: String = "",
  val email: String = "",
  val autoConnectGames: Boolean = true,
  val syncCloudSaves: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LinkedGameProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val gameName: String = "",
  val packageName: String = "",
  val status: String = STATUS_CONNECTED,
  val autoLinkEnabled: Boolean = true,
  val sessionCount: Int = 0,
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  companion object {
    const val STATUS_CONNECTED = "CONNECTED"
    const val STATUS_PAUSED = "PAUSED"
  }
}

class PlayAccountRepository(context: Context) {
  private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
    context.getString(R.string.firestore_database_id)
  )

  private fun userDoc(uid: String) = db.collection("users").document(uid)
  private fun gameLinksCol(uid: String) = userDoc(uid).collection("gameLinks")

  fun observeProfile(uid: String): Flow<PlayAccountProfile?> =
    userDoc(uid).snapshots().map { snapshot ->
      if (!snapshot.exists()) null
      else snapshot.toObject(
        PlayAccountProfile::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      )
    }

  fun observeLinkedGames(uid: String): Flow<List<LinkedGameProfile>> =
    gameLinksCol(uid)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snapshot ->
        snapshot.documents.mapNotNull { doc ->
          doc.toObject(
            LinkedGameProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
      }

  suspend fun ensureProfile(
    uid: String,
    defaultGamerTag: String,
    email: String
  ): Result<Unit> {
    val path = "users/$uid"
    return try {
      val docRef = userDoc(uid)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val safeTag = sanitizeGamerTag(defaultGamerTag)
        val safeEmail = email.trim().take(120)
        val payload = mapOf(
          "userId" to uid,
          "gamerTag" to safeTag,
          "email" to safeEmail,
          "autoConnectGames" to true,
          "syncCloudSaves" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
    }
  }

  suspend fun updateProfile(
    uid: String,
    gamerTag: String,
    email: String,
    autoConnectGames: Boolean,
    syncCloudSaves: Boolean
  ): Result<Unit> {
    val path = "users/$uid"
    val safeTag = sanitizeGamerTag(gamerTag)
    val safeEmail = email.trim().take(120)
    return try {
      val updates = mapOf(
        "gamerTag" to safeTag,
        "email" to safeEmail,
        "autoConnectGames" to autoConnectGames,
        "syncCloudSaves" to syncCloudSaves,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      userDoc(uid).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
    }
  }

  suspend fun linkGame(
    uid: String,
    gameName: String,
    packageName: String,
    notes: String = "",
    autoLinkEnabled: Boolean = true
  ): Result<String> {
    val cleanPkg = packageName.trim().take(140)
    val cleanName = gameName.trim().ifBlank { cleanPkg.substringAfterLast('.') }.take(80)
    if (cleanPkg.length < 3) {
      return Result.failure(IllegalArgumentException("Tên gói game phải từ 3 ký tự trở lên."))
    }
    val linkId = toSafeLinkId(cleanPkg)
    val path = "users/$uid/gameLinks/$linkId"
    return try {
      val docRef = gameLinksCol(uid).document(linkId)
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(
          mapOf(
            "gameName" to cleanName,
            "status" to LinkedGameProfile.STATUS_CONNECTED,
            "autoLinkEnabled" to autoLinkEnabled,
            "notes" to notes.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        val payload = mapOf(
          "userId" to uid,
          "gameName" to cleanName,
          "packageName" to cleanPkg,
          "status" to LinkedGameProfile.STATUS_CONNECTED,
          "autoLinkEnabled" to autoLinkEnabled,
          "sessionCount" to 0,
          "notes" to notes.trim().take(300),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
      }
      Result.success(linkId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
    }
  }

  suspend fun updateGameLink(
    uid: String,
    linkId: String,
    gameName: String? = null,
    status: String? = null,
    autoLinkEnabled: Boolean? = null,
    notes: String? = null
  ): Result<Unit> {
    val path = "users/$uid/gameLinks/$linkId"
    return try {
      val updates = mutableMapOf<String, Any>(
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (gameName != null) updates["gameName"] = gameName.trim().take(80).ifEmpty { "Game" }
      if (status != null && (status == LinkedGameProfile.STATUS_CONNECTED || status == LinkedGameProfile.STATUS_PAUSED)) {
        updates["status"] = status
      }
      if (autoLinkEnabled != null) updates["autoLinkEnabled"] = autoLinkEnabled
      if (notes != null) updates["notes"] = notes.trim().take(300)

      gameLinksCol(uid).document(linkId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
    }
  }

  suspend fun recordGameSession(uid: String, linkId: String): Result<Unit> {
    val path = "users/$uid/gameLinks/$linkId"
    return try {
      gameLinksCol(uid).document(linkId).update(
        mapOf(
          "sessionCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
    }
  }

  suspend fun unlinkGame(uid: String, linkId: String): Result<Unit> {
    val path = "users/$uid/gameLinks/$linkId"
    return try {
      gameLinksCol(uid).document(linkId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(handleFirestoreError(e, OperationType.DELETE, path))
    }
  }

  companion object {
    fun sanitizeGamerTag(raw: String): String {
      val cleaned = raw.trim().take(32)
      return if (cleaned.length >= 2) cleaned else "GemN Player"
    }

    fun toSafeLinkId(packageName: String): String {
      val replaced = packageName.trim()
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .take(120)
      return replaced.ifBlank { "game_${System.currentTimeMillis()}" }
    }
  }
}
