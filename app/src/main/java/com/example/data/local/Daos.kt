package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GuestAppDao {
  @Query("SELECT * FROM guest_apps ORDER BY COALESCE(lastLaunchedAt, importedAt) DESC")
  fun observeAll(): Flow<List<GuestAppEntity>>

  @Query("SELECT * FROM guest_apps WHERE packageName = :packageName LIMIT 1")
  suspend fun getByPackage(packageName: String): GuestAppEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(app: GuestAppEntity)

  @Update
  suspend fun update(app: GuestAppEntity)

  @Query("DELETE FROM guest_apps WHERE packageName = :packageName")
  suspend fun deleteByPackage(packageName: String)
}

@Dao
interface ScriptDao {
  @Query("SELECT * FROM scripts ORDER BY updatedAt DESC")
  fun observeAll(): Flow<List<ScriptEntity>>

  @Query("SELECT * FROM scripts WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): ScriptEntity?

  @Query("SELECT COUNT(*) FROM scripts")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(script: ScriptEntity): Long

  @Update
  suspend fun update(script: ScriptEntity)

  @Query("DELETE FROM scripts WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface GadgetReleaseDao {
  @Query("SELECT * FROM gadget_releases ORDER BY isPinned DESC, publishedAt DESC")
  fun observeAll(): Flow<List<GadgetReleaseEntity>>

  @Query("SELECT * FROM gadget_releases WHERE isPinned = 1 LIMIT 1")
  fun observePinned(): Flow<GadgetReleaseEntity?>

  @Query("SELECT * FROM gadget_releases WHERE isPinned = 1 LIMIT 1")
  suspend fun getPinned(): GadgetReleaseEntity?

  @Query("SELECT COUNT(*) FROM gadget_releases")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(releases: List<GadgetReleaseEntity>)

  @Query("UPDATE gadget_releases SET isPinned = CASE WHEN tagName = :tagName THEN 1 ELSE 0 END")
  suspend fun pinRelease(tagName: String)
}

@Dao
interface ConsoleLogDao {
  @Query("SELECT * FROM console_logs ORDER BY timestamp DESC, id DESC LIMIT 400")
  fun observeRecent(): Flow<List<ConsoleLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(log: ConsoleLogEntity)

  @Query("DELETE FROM console_logs")
  suspend fun clearAll()
}
