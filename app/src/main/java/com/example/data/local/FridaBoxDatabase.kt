package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    GuestAppEntity::class,
    ScriptEntity::class,
    GadgetReleaseEntity::class,
    ConsoleLogEntity::class
  ],
  version = 2,
  exportSchema = false
)
abstract class FridaBoxDatabase : RoomDatabase() {
  abstract fun guestAppDao(): GuestAppDao
  abstract fun scriptDao(): ScriptDao
  abstract fun gadgetReleaseDao(): GadgetReleaseDao
  abstract fun consoleLogDao(): ConsoleLogDao

  companion object {
    @Volatile
    private var INSTANCE: FridaBoxDatabase? = null

    fun getInstance(context: Context): FridaBoxDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          FridaBoxDatabase::class.java,
          "fridabox_workspace.db"
        ).fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
