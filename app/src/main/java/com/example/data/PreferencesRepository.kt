package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "whatsapp_indian_prefs"
)

data class LocalAppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationToneEnabled: Boolean = true,
    val compactBubbles: Boolean = false,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATION_TONE = booleanPreferencesKey("notification_tone")
        val COMPACT_BUBBLES = booleanPreferencesKey("compact_bubbles")
    }

    val preferences: Flow<LocalAppPreferences> = context.appSettingsDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        LocalAppPreferences(
            themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM,
            notificationToneEnabled = prefs[Keys.NOTIFICATION_TONE] ?: true,
            compactBubbles = prefs[Keys.COMPACT_BUBBLES] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setNotificationToneEnabled(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.NOTIFICATION_TONE] = enabled }
    }

    suspend fun setCompactBubbles(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.COMPACT_BUBBLES] = enabled }
    }
}
