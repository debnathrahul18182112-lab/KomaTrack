package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DEFAULT_TAB_ID
import com.example.model.GistSyncConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.komaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "komatrack_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val GIST_TOKEN = stringPreferencesKey("gist_token")
        val GIST_ID = stringPreferencesKey("gist_id")
        val GIST_AUTO_SYNC = booleanPreferencesKey("gist_auto_sync")
        val GIST_LAST_SYNCED_AT = longPreferencesKey("gist_last_synced_at")
        val ACTIVE_TAB_ID = stringPreferencesKey("active_tab_id")
    }

    val gistConfigFlow: Flow<GistSyncConfig> = context.komaPrefsDataStore.data.map { prefs ->
        GistSyncConfig(
            token = prefs[Keys.GIST_TOKEN] ?: "",
            gistId = prefs[Keys.GIST_ID] ?: "",
            autoSync = prefs[Keys.GIST_AUTO_SYNC] ?: true,
            lastSyncedAt = prefs[Keys.GIST_LAST_SYNCED_AT]
        )
    }

    val activeTabIdFlow: Flow<String> = context.komaPrefsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_TAB_ID]?.takeIf { it.isNotBlank() } ?: DEFAULT_TAB_ID
    }

    suspend fun getGistConfigOnce(): GistSyncConfig = gistConfigFlow.first()

    suspend fun getActiveTabIdOnce(): String = activeTabIdFlow.first()

    suspend fun setActiveTabId(tabId: String) {
        context.komaPrefsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_TAB_ID] = tabId.ifBlank { DEFAULT_TAB_ID }
        }
    }

    suspend fun saveGistConfig(config: GistSyncConfig) {
        context.komaPrefsDataStore.edit { prefs ->
            prefs[Keys.GIST_TOKEN] = config.token.trim()
            prefs[Keys.GIST_ID] = config.gistId.trim()
            prefs[Keys.GIST_AUTO_SYNC] = config.autoSync
            if (config.lastSyncedAt != null) {
                prefs[Keys.GIST_LAST_SYNCED_AT] = config.lastSyncedAt
            } else {
                prefs.remove(Keys.GIST_LAST_SYNCED_AT)
            }
        }
    }
}
