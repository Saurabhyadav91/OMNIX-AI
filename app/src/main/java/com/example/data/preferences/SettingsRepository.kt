package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.omnixDataStore: DataStore<Preferences> by preferencesDataStore(name = "omnix_settings")

enum class ResponseStyle(val labelEn: String, val labelHi: String) {
    BALANCED("Balanced", "संतुलित"),
    CONCISE("Concise", "संक्षिप्त"),
    DETAILED("Detailed", "विस्तृत");

    companion object {
        fun fromName(name: String?): ResponseStyle =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

const val DEFAULT_OMNIX_APP_URL =
    "https://ais-pre-3kuyasgu7hemwraqh6ufg5-523627085615.asia-southeast1.run.app"

const val DEFAULT_OMNIX_RELEASES_URL =
    "https://github.com/Saurabhyadav91/OMNIX-AI/releases/latest"

data class OmnixSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val autoSpeakReplies: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val confirmSensitiveActions: Boolean = true,
    val isProPreviewEnabled: Boolean = false,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val appShareUrl: String = DEFAULT_OMNIX_APP_URL,
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateTag: String = "",
    val autoAnnounceIncoming: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val TTS_RATE = floatPreferencesKey("tts_speech_rate")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val PRO_PREVIEW = booleanPreferencesKey("pro_preview_enabled")
        val RESPONSE_STYLE = stringPreferencesKey("response_style")
        val APP_SHARE_URL = stringPreferencesKey("app_share_url")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SKIPPED_UPDATE_TAG = stringPreferencesKey("skipped_update_tag")
        val AUTO_ANNOUNCE_INCOMING = booleanPreferencesKey("auto_announce_incoming")
    }

    val settingsFlow: Flow<OmnixSettings> = context.omnixDataStore.data.map { prefs ->
        OmnixSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            isProPreviewEnabled = prefs[Keys.PRO_PREVIEW] ?: false,
            responseStyle = ResponseStyle.fromName(prefs[Keys.RESPONSE_STYLE]),
            appShareUrl = prefs[Keys.APP_SHARE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_OMNIX_APP_URL,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG].orEmpty(),
            autoAnnounceIncoming = prefs[Keys.AUTO_ANNOUNCE_INCOMING] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.omnixDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.omnixDataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
    }

    suspend fun setProPreviewEnabled(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.PRO_PREVIEW] = enabled }
    }

    suspend fun setResponseStyle(style: ResponseStyle) {
        context.omnixDataStore.edit { it[Keys.RESPONSE_STYLE] = style.name }
    }

    suspend fun setAppShareUrl(url: String) {
        val trimmed = url.trim().ifEmpty { DEFAULT_OMNIX_APP_URL }
        context.omnixDataStore.edit { it[Keys.APP_SHARE_URL] = trimmed }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setSkippedUpdateTag(tag: String) {
        context.omnixDataStore.edit { it[Keys.SKIPPED_UPDATE_TAG] = tag.trim() }
    }

    suspend fun setAutoAnnounceIncoming(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.AUTO_ANNOUNCE_INCOMING] = enabled }
    }
}
