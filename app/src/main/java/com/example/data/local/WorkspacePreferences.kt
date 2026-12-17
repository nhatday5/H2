package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BridgeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workspaceDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "fridabox_preferences"
)

class WorkspacePreferences(private val context: Context) {

  private object Keys {
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    val JAVA_BRIDGE_ENABLED = booleanPreferencesKey("java_bridge_enabled")
    val JAVA_BRIDGE_VERSION = stringPreferencesKey("java_bridge_version")
    val IL2CPP_BRIDGE_ENABLED = booleanPreferencesKey("il2cpp_bridge_enabled")
    val IL2CPP_BRIDGE_VERSION = stringPreferencesKey("il2cpp_bridge_version")
  }

  val darkTheme: Flow<Boolean> = context.workspaceDataStore.data.map { prefs ->
    prefs[Keys.DARK_THEME] ?: true
  }

  val onboardingDone: Flow<Boolean> = context.workspaceDataStore.data.map { prefs ->
    prefs[Keys.ONBOARDING_DONE] ?: false
  }

  val bridgeConfig: Flow<BridgeConfig> = context.workspaceDataStore.data.map { prefs ->
    BridgeConfig(
      javaBridgeEnabled = prefs[Keys.JAVA_BRIDGE_ENABLED] ?: true,
      javaBridgeVersion = prefs[Keys.JAVA_BRIDGE_VERSION] ?: "7.0.5",
      il2cppBridgeEnabled = prefs[Keys.IL2CPP_BRIDGE_ENABLED] ?: false,
      il2cppBridgeVersion = prefs[Keys.IL2CPP_BRIDGE_VERSION] ?: "0.12.2"
    )
  }

  suspend fun setDarkTheme(enabled: Boolean) {
    context.workspaceDataStore.edit { it[Keys.DARK_THEME] = enabled }
  }

  suspend fun setOnboardingDone(done: Boolean) {
    context.workspaceDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
  }

  suspend fun setJavaBridgeEnabled(enabled: Boolean) {
    context.workspaceDataStore.edit { it[Keys.JAVA_BRIDGE_ENABLED] = enabled }
  }

  suspend fun setJavaBridgeVersion(version: String) {
    context.workspaceDataStore.edit { it[Keys.JAVA_BRIDGE_VERSION] = version }
  }

  suspend fun setIl2cppBridgeEnabled(enabled: Boolean) {
    context.workspaceDataStore.edit { it[Keys.IL2CPP_BRIDGE_ENABLED] = enabled }
  }

  suspend fun setIl2cppBridgeVersion(version: String) {
    context.workspaceDataStore.edit { it[Keys.IL2CPP_BRIDGE_VERSION] = version }
  }
}
