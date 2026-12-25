package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "campus_circle_prefs")

object ThemePreferences {
    private val THEME_KEY = stringPreferencesKey("selected_theme")

    fun observeTheme(context: Context): Flow<AppThemeOption> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            AppThemeOption.fromKey(prefs[THEME_KEY])
        }

    suspend fun saveTheme(context: Context, option: AppThemeOption) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[THEME_KEY] = option.name
        }
    }
}
