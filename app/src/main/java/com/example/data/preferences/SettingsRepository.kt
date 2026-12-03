package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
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

enum class NetworkPreference(val labelEn: String, val labelHi: String) {
    AUTO("Auto", "ऑटो"),
    FORCE_ONLINE("Online", "ऑनलाइन"),
    FORCE_OFFLINE("Offline", "ऑफ़लाइन");

    companion object {
        fun fromName(name: String?): NetworkPreference =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AccentPalette(val labelEn: String, val labelHi: String, val primaryHex: Long, val secondaryHex: Long) {
    CYAN_BLUE("Cyan Pulse", "सियान ब्लू", 0xFF00E5FF, 0xFF2979FF),
    INDIGO_VIOLET("Royal Indigo", "रॉयल इंडिगो", 0xFF8C9EFF, 0xFF536DFE),
    EMERALD_CYBER("Emerald Neon", "एमराल्ड ग्रीन", 0xFF00E676, 0xFF00BFA5),
    SOLAR_GOLD("Solar Gold", "सोलर गोल्ड", 0xFFFFD166, 0xFFFF9100);

    companion object {
        fun fromName(name: String?): AccentPalette =
            entries.firstOrNull { it.name == name } ?: CYAN_BLUE
    }
}

const val FREE_DAILY_AI_LIMIT = 30
const val PRO_DAILY_AI_LIMIT = 500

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
    val autoAnnounceIncoming: Boolean = false,
    val isDarkTheme: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.CYAN_BLUE,
    val networkPreference: NetworkPreference = NetworkPreference.AUTO,
    val continuousVoiceMode: Boolean = false,
    val selectedTtsVoiceName: String = "",
    val assistantNotificationEnabled: Boolean = false,
    val cloudMemorySyncEnabled: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val dailyAiUsageCount: Int = 0,
    val dailyAiUsageDate: String = "",
    val userPersonaNote: String = ""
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
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val NETWORK_PREF = stringPreferencesKey("network_preference")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_mode")
        val SELECTED_TTS_VOICE = stringPreferencesKey("selected_tts_voice_name")
        val ASSISTANT_NOTIF_ENABLED = booleanPreferencesKey("assistant_notif_enabled")
        val CLOUD_MEMORY_SYNC = booleanPreferencesKey("cloud_memory_sync_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("has_completed_onboarding")
        val DAILY_AI_COUNT = intPreferencesKey("daily_ai_usage_count")
        val DAILY_AI_DATE = stringPreferencesKey("daily_ai_usage_date")
        val USER_PERSONA_NOTE = stringPreferencesKey("user_persona_note")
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
            autoAnnounceIncoming = prefs[Keys.AUTO_ANNOUNCE_INCOMING] ?: false,
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            accentPalette = AccentPalette.fromName(prefs[Keys.ACCENT_PALETTE]),
            networkPreference = NetworkPreference.fromName(prefs[Keys.NETWORK_PREF]),
            continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            selectedTtsVoiceName = prefs[Keys.SELECTED_TTS_VOICE].orEmpty(),
            assistantNotificationEnabled = prefs[Keys.ASSISTANT_NOTIF_ENABLED] ?: false,
            cloudMemorySyncEnabled = prefs[Keys.CLOUD_MEMORY_SYNC] ?: false,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            dailyAiUsageCount = prefs[Keys.DAILY_AI_COUNT] ?: 0,
            dailyAiUsageDate = prefs[Keys.DAILY_AI_DATE].orEmpty(),
            userPersonaNote = prefs[Keys.USER_PERSONA_NOTE].orEmpty()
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

    suspend fun setDarkTheme(isDark: Boolean) {
        context.omnixDataStore.edit { it[Keys.DARK_THEME] = isDark }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.omnixDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setNetworkPreference(preference: NetworkPreference) {
        context.omnixDataStore.edit { it[Keys.NETWORK_PREF] = preference.name }
    }

    suspend fun setContinuousVoiceMode(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun setSelectedTtsVoiceName(voiceName: String) {
        context.omnixDataStore.edit { it[Keys.SELECTED_TTS_VOICE] = voiceName }
    }

    suspend fun setAssistantNotificationEnabled(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.ASSISTANT_NOTIF_ENABLED] = enabled }
    }

    suspend fun setCloudMemorySyncEnabled(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.CLOUD_MEMORY_SYNC] = enabled }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.omnixDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setUserPersonaNote(note: String) {
        context.omnixDataStore.edit { it[Keys.USER_PERSONA_NOTE] = note.trim().take(240) }
    }

    suspend fun recordAiUsage(todayIso: String) {
        context.omnixDataStore.edit { prefs ->
            val currentDate = prefs[Keys.DAILY_AI_DATE].orEmpty()
            val prevCount = if (currentDate == todayIso) (prefs[Keys.DAILY_AI_COUNT] ?: 0) else 0
            prefs[Keys.DAILY_AI_DATE] = todayIso
            prefs[Keys.DAILY_AI_COUNT] = prevCount + 1
        }
    }
}
