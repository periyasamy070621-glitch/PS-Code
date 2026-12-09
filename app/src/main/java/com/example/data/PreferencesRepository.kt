package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "codestudio_prefs")

data class LocalIdePreferences(
    val isDarkTheme: Boolean = true,
    val editorFontSizeSp: Int = 14,
    val sandboxEndpointUrl: String = ""
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val FONT_SIZE = intPreferencesKey("editor_font_size")
        val SANDBOX_URL = stringPreferencesKey("sandbox_endpoint_url")
    }

    val preferencesFlow: Flow<LocalIdePreferences> = context.dataStore.data.map { prefs ->
        LocalIdePreferences(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            editorFontSizeSp = (prefs[Keys.FONT_SIZE] ?: 14).coerceIn(10, 28),
            sandboxEndpointUrl = prefs[Keys.SANDBOX_URL] ?: ""
        )
    }

    suspend fun savePreferences(
        isDarkTheme: Boolean,
        editorFontSizeSp: Int,
        sandboxEndpointUrl: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = isDarkTheme
            prefs[Keys.FONT_SIZE] = editorFontSizeSp.coerceIn(10, 28)
            prefs[Keys.SANDBOX_URL] = sandboxEndpointUrl.trim().take(300)
        }
    }
}
