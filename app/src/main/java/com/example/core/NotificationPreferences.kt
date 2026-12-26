package com.example.core

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.notificationDataStore by preferencesDataStore(name = "loopin_notification_prefs")

const val SOUND_URI_SILENT = "__SILENT__"

data class NotificationSettings(
    val snapsEnabled: Boolean = true,
    val reelsEnabled: Boolean = true,
    /** null = system default notification sound, SOUND_URI_SILENT = silent, otherwise content:// URI string */
    val soundUri: String? = null,
    val soundLabel: String = "Default",
    /** Bumped each time the user changes sound so Android 8+ creates a fresh channel with the new tone. */
    val soundVersion: Int = 1,
) {
    val isSilent: Boolean get() = soundUri == SOUND_URI_SILENT

    fun resolveSoundUri(): Uri? = when (soundUri) {
        null -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        SOUND_URI_SILENT -> null
        else -> runCatching { Uri.parse(soundUri) }.getOrNull()
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }
}

object NotificationPreferences {
    private val SNAPS_ENABLED_KEY = booleanPreferencesKey("notif_snaps_enabled")
    private val REELS_ENABLED_KEY = booleanPreferencesKey("notif_reels_enabled")
    private val SOUND_URI_KEY = stringPreferencesKey("notif_sound_uri")
    private val SOUND_LABEL_KEY = stringPreferencesKey("notif_sound_label")
    private val SOUND_VERSION_KEY = intPreferencesKey("notif_sound_version")
    private val SOUND_DEFAULT_FLAG = "__DEFAULT__"

    fun observeSettings(context: Context): Flow<NotificationSettings> =
        context.applicationContext.notificationDataStore.data.map { prefs ->
            val rawUri = prefs[SOUND_URI_KEY]
            val resolvedUri = when (rawUri) {
                null, SOUND_DEFAULT_FLAG -> null
                else -> rawUri
            }
            NotificationSettings(
                snapsEnabled = prefs[SNAPS_ENABLED_KEY] ?: true,
                reelsEnabled = prefs[REELS_ENABLED_KEY] ?: true,
                soundUri = resolvedUri,
                soundLabel = prefs[SOUND_LABEL_KEY] ?: "Default",
                soundVersion = (prefs[SOUND_VERSION_KEY] ?: 1).coerceAtLeast(1),
            )
        }

    suspend fun setSnapsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.notificationDataStore.edit { prefs ->
            prefs[SNAPS_ENABLED_KEY] = enabled
        }
    }

    suspend fun setReelsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.notificationDataStore.edit { prefs ->
            prefs[REELS_ENABLED_KEY] = enabled
        }
    }

    suspend fun setSound(context: Context, uriString: String?, label: String) {
        context.applicationContext.notificationDataStore.edit { prefs ->
            val nextVersion = ((prefs[SOUND_VERSION_KEY] ?: 1) + 1).coerceAtLeast(2)
            prefs[SOUND_URI_KEY] = uriString ?: SOUND_DEFAULT_FLAG
            prefs[SOUND_LABEL_KEY] = label.ifBlank { "Default" }.take(60)
            prefs[SOUND_VERSION_KEY] = nextVersion
        }
    }
}
