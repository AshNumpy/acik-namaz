package com.aciknamaz.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aciknamaz.app.domain.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val key = stringPreferencesKey("settings_json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        decode(prefs[key])
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = decode(prefs[key])
            prefs[key] = json.encodeToString(AppSettings.serializer(), transform(current))
        }
    }

    suspend fun replace(newSettings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(AppSettings.serializer(), newSettings)
        }
    }

    private fun decode(raw: String?): AppSettings {
        if (raw == null) return AppSettings()
        return runCatching { json.decodeFromString(AppSettings.serializer(), raw) }.getOrNull() ?: AppSettings()
    }
}
