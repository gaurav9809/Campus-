package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "campus_circle_prefs")

object ThemePreferences {
    private val THEME_KEY = stringPreferencesKey("selected_theme")
    private val THEME_MIGRATED_AURORA_KEY = booleanPreferencesKey("aurora_default_v1")
    private val IG_REELS_ONLY_MODE_KEY = booleanPreferencesKey("ig_reels_only_mode")

    fun observeTheme(context: Context): Flow<AppThemeOption> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            if (prefs[THEME_MIGRATED_AURORA_KEY] != true) {
                AppThemeOption.AURORA
            } else {
                AppThemeOption.fromKey(prefs[THEME_KEY])
            }
        }

    suspend fun saveTheme(context: Context, option: AppThemeOption) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[THEME_KEY] = option.name
            prefs[THEME_MIGRATED_AURORA_KEY] = true
        }
    }

    /**
     * Device-local UI preference: once the user taps "Use this account" after signing into
     * Instagram in-app, Loopin opens directly into the native Reels-only player UI.
     */
    fun observeIgReelsOnlyMode(context: Context): Flow<Boolean> =
        context.applicationContext.themeDataStore.data.map { prefs ->
            prefs[IG_REELS_ONLY_MODE_KEY] ?: false
        }

    suspend fun saveIgReelsOnlyMode(context: Context, enabled: Boolean) {
        context.applicationContext.themeDataStore.edit { prefs ->
            prefs[IG_REELS_ONLY_MODE_KEY] = enabled
        }
    }
}
