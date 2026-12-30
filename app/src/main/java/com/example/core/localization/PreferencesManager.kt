package com.example.core.localization

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.super27DataStore by preferencesDataStore(name = "super27_prefs")

class PreferencesManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")

    val languageFlow: Flow<AppLanguage> = context.super27DataStore.data.map { prefs ->
        val code = prefs[keyLanguage] ?: AppLanguage.ENGLISH.code
        AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.ENGLISH
    }

    val darkThemeFlow: Flow<Boolean?> = context.super27DataStore.data.map { prefs ->
        if (prefs.contains(keyDarkTheme)) prefs[keyDarkTheme] else null
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.super27DataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.super27DataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }
}
