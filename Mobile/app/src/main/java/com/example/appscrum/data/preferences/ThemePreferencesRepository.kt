package com.example.appscrum.data.preferences

import java.io.IOException
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.appscrum.core.designsystem.theme.AccentColor
import com.example.appscrum.core.designsystem.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.RED
)

class ThemePreferencesRepository(private val preferencesDataStore: UserPreferencesDataStore) {

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
    }

    val preferences: Flow<ThemePreferences> =
        preferencesDataStore.dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->

                val mode = preferences[THEME_MODE]
                val accent = preferences[ACCENT_COLOR]

                ThemePreferences(
                    themeMode = runCatching { ThemeMode.valueOf(mode ?: "") }.getOrDefault(ThemeMode.SYSTEM),
                    accentColor = runCatching { AccentColor.valueOf(accent ?: "") }.getOrDefault(AccentColor.RED)
                )
            }

    suspend fun updateThemeMode(mode: ThemeMode) {
        preferencesDataStore.dataStore.edit { preferences -> preferences[THEME_MODE] = mode.name }
    }

    suspend fun updateAccentColor(color: AccentColor) {
        preferencesDataStore.dataStore.edit { preferences -> preferences[ACCENT_COLOR] = color.name }
    }
}