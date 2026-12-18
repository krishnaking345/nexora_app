package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_india_prefs")

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val lowEndPerformanceMode: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val dismissedUpdateVersionCode: Int = 0,
    val notificationPromptShown: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LOW_END_MODE = booleanPreferencesKey("low_end_mode")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val DISMISSED_UPDATE_VERSION_CODE = intPreferencesKey("dismissed_update_version_code")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val mode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE])
        val lowEnd = prefs[Keys.LOW_END_MODE] ?: false
        val searchesRaw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        val searches = if (searchesRaw.isBlank()) {
            emptyList()
        } else {
            searchesRaw.split("\n").filter { it.isNotBlank() }.take(8)
        }
        UserPreferences(
            themeMode = mode,
            lowEndPerformanceMode = lowEnd,
            recentSearches = searches,
            dismissedUpdateVersionCode = prefs[Keys.DISMISSED_UPDATE_VERSION_CODE] ?: 0,
            notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLowEndPerformanceMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOW_END_MODE] = enabled
        }
    }

    suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DISMISSED_UPDATE_VERSION_CODE] ?: 0
            if (versionCode > current) {
                prefs[Keys.DISMISSED_UPDATE_VERSION_CODE] = versionCode
            }
        }
    }

    suspend fun setNotificationPromptShown(shown: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PROMPT_SHOWN] = shown
        }
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim().replace("\n", " ")
        if (clean.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }
}
