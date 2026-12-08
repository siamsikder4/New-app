package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "siamchat_prefs")

enum class MessageFontScale(val label: String, val multiplier: Float) {
    SMALL("Small", 0.88f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.18f);

    companion object {
        fun fromRaw(raw: String?): MessageFontScale =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val messageFontScale: MessageFontScale = MessageFontScale.NORMAL,
    val enterToSend: Boolean = false,
    val highQualityMedia: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val backgroundAlertsEnabled: Boolean = true,
    val showNotificationPreview: Boolean = true,
    val notificationSoundEnabled: Boolean = true,
    val notificationVibrateEnabled: Boolean = true,
    val hasPromptedNotificationPermission: Boolean = false,
)

class ThemePreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val fontScaleKey = stringPreferencesKey("message_font_scale")
    private val enterToSendKey = booleanPreferencesKey("enter_to_send")
    private val highQualityMediaKey = booleanPreferencesKey("high_quality_media")
    private val showOnlineStatusKey = booleanPreferencesKey("show_online_status")
    private val readReceiptsKey = booleanPreferencesKey("read_receipts_enabled")
    private val backgroundAlertsKey = booleanPreferencesKey("background_alerts_enabled")
    private val showNotifPreviewKey = booleanPreferencesKey("show_notification_preview")
    private val notifSoundKey = booleanPreferencesKey("notification_sound_enabled")
    private val notifVibrateKey = booleanPreferencesKey("notification_vibrate_enabled")
    private val promptedNotifPermKey = booleanPreferencesKey("prompted_notif_permission")

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[themeModeKey] } ?: ThemeMode.SYSTEM,
            messageFontScale = MessageFontScale.fromRaw(prefs[fontScaleKey]),
            enterToSend = prefs[enterToSendKey] ?: false,
            highQualityMedia = prefs[highQualityMediaKey] ?: false,
            showOnlineStatus = prefs[showOnlineStatusKey] ?: true,
            readReceiptsEnabled = prefs[readReceiptsKey] ?: true,
            backgroundAlertsEnabled = prefs[backgroundAlertsKey] ?: true,
            showNotificationPreview = prefs[showNotifPreviewKey] ?: true,
            notificationSoundEnabled = prefs[notifSoundKey] ?: true,
            notificationVibrateEnabled = prefs[notifVibrateKey] ?: true,
            hasPromptedNotificationPermission = prefs[promptedNotifPermKey] ?: false,
        )
    }

    val themeMode: Flow<ThemeMode> = preferences.map { it.themeMode }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setMessageFontScale(scale: MessageFontScale) {
        context.dataStore.edit { it[fontScaleKey] = scale.name }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        context.dataStore.edit { it[enterToSendKey] = enabled }
    }

    suspend fun setHighQualityMedia(enabled: Boolean) {
        context.dataStore.edit { it[highQualityMediaKey] = enabled }
    }

    suspend fun setShowOnlineStatus(enabled: Boolean) {
        context.dataStore.edit { it[showOnlineStatusKey] = enabled }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[readReceiptsKey] = enabled }
    }

    suspend fun setBackgroundAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[backgroundAlertsKey] = enabled }
    }

    suspend fun setShowNotificationPreview(enabled: Boolean) {
        context.dataStore.edit { it[showNotifPreviewKey] = enabled }
    }

    suspend fun setNotificationSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[notifSoundKey] = enabled }
    }

    suspend fun setNotificationVibrateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[notifVibrateKey] = enabled }
    }

    suspend fun markNotificationPermissionPrompted() {
        context.dataStore.edit { it[promptedNotifPermKey] = true }
    }
}
