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

enum class SubscriptionTier(val code: String) {
    FREE("free"),
    PRO("pro");

    companion object {
        fun fromCode(raw: String?): SubscriptionTier =
            if (raw.equals("pro", ignoreCase = true)) PRO else FREE
    }
}

enum class VoiceStylePreset(
    val labelEn: String,
    val labelHi: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float,
    val preferFemaleHint: Boolean?
) {
    NATURAL("Natural", "नेचुरल", 1.0f, 1.0f, null),
    FRIENDLY("Friendly", "मित्रवत", 1.08f, 1.04f, true),
    PROFESSIONAL("Professional", "प्रोफेशनल", 0.96f, 0.98f, false),
    DEEP("Deep", "गंभीर (डीप)", 0.82f, 0.93f, false),
    SOFT("Soft", "सॉफ्ट", 1.05f, 0.90f, true),
    ENERGETIC("Energetic", "ऊर्जावान", 1.12f, 1.12f, true);

    companion object {
        fun fromName(name: String?): VoiceStylePreset =
            entries.firstOrNull { it.name == name } ?: NATURAL
    }
}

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
const val DEFAULT_WAKE_PHRASE = "Hey OMNIX"

val SUPPORTED_WAKE_PHRASES = listOf(
    "Hey OMNIX",
    "OMNIX",
    "Namaste OMNIX",
    "नमस्ते OMNIX"
)

const val DEFAULT_OMNIX_APP_URL =
    "https://ais-pre-3kuyasgu7hemwraqh6ufg5-523627085615.asia-southeast1.run.app"

const val DEFAULT_OMNIX_RELEASES_URL =
    "https://github.com/Saurabhyadav91/OMNIX-AI/releases/latest"

data class OmnixSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val autoSpeakReplies: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val voiceStylePreset: VoiceStylePreset = VoiceStylePreset.NATURAL,
    val confirmSensitiveActions: Boolean = true,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val appShareUrl: String = DEFAULT_OMNIX_APP_URL,
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateTag: String = "",
    val autoAnnounceIncoming: Boolean = false,
    val isDarkTheme: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.CYAN_BLUE,
    val networkPreference: NetworkPreference = NetworkPreference.AUTO,
    val continuousVoiceMode: Boolean = false,
    val handsFreeWakeWordEnabled: Boolean = false,
    val wakePhrase: String = DEFAULT_WAKE_PHRASE,
    val selectedTtsVoiceName: String = "",
    val assistantNotificationEnabled: Boolean = false,
    val cloudMemorySyncEnabled: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val dailyAiUsageCount: Int = 0,
    val dailyAiUsageDate: String = "",
    val userPersonaNote: String = "",
    val backendBaseUrl: String = "",
    val useBackendGateway: Boolean = false,
    val verifiedTier: SubscriptionTier = SubscriptionTier.FREE,
    val backendDailyLimit: Int = FREE_DAILY_AI_LIMIT,
    val backendUsedToday: Int = 0
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val TTS_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val VOICE_STYLE = stringPreferencesKey("voice_style_preset")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val RESPONSE_STYLE = stringPreferencesKey("response_style")
        val APP_SHARE_URL = stringPreferencesKey("app_share_url")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SKIPPED_UPDATE_TAG = stringPreferencesKey("skipped_update_tag")
        val AUTO_ANNOUNCE_INCOMING = booleanPreferencesKey("auto_announce_incoming")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val NETWORK_PREF = stringPreferencesKey("network_preference")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("hands_free_wake_word_enabled")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val SELECTED_TTS_VOICE = stringPreferencesKey("selected_tts_voice_name")
        val ASSISTANT_NOTIF_ENABLED = booleanPreferencesKey("assistant_notif_enabled")
        val CLOUD_MEMORY_SYNC = booleanPreferencesKey("cloud_memory_sync_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("has_completed_onboarding")
        val DAILY_AI_COUNT = intPreferencesKey("daily_ai_usage_count")
        val DAILY_AI_DATE = stringPreferencesKey("daily_ai_usage_date")
        val USER_PERSONA_NOTE = stringPreferencesKey("user_persona_note")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
        val USE_BACKEND_GATEWAY = booleanPreferencesKey("use_backend_gateway")
        val VERIFIED_TIER = stringPreferencesKey("verified_subscription_tier")
        val BACKEND_DAILY_LIMIT = intPreferencesKey("backend_daily_limit")
        val BACKEND_USED_TODAY = intPreferencesKey("backend_used_today")
    }

    val settingsFlow: Flow<OmnixSettings> = context.omnixDataStore.data.map { prefs ->
        val tier = SubscriptionTier.fromCode(prefs[Keys.VERIFIED_TIER])
        val defaultLimit = if (tier == SubscriptionTier.PRO) PRO_DAILY_AI_LIMIT else FREE_DAILY_AI_LIMIT
        OmnixSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            voiceStylePreset = VoiceStylePreset.fromName(prefs[Keys.VOICE_STYLE]),
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            responseStyle = ResponseStyle.fromName(prefs[Keys.RESPONSE_STYLE]),
            appShareUrl = prefs[Keys.APP_SHARE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_OMNIX_APP_URL,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG].orEmpty(),
            autoAnnounceIncoming = prefs[Keys.AUTO_ANNOUNCE_INCOMING] ?: false,
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            accentPalette = AccentPalette.fromName(prefs[Keys.ACCENT_PALETTE]),
            networkPreference = NetworkPreference.fromName(prefs[Keys.NETWORK_PREF]),
            continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            handsFreeWakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakePhrase = prefs[Keys.WAKE_PHRASE]?.takeIf { it.isNotBlank() } ?: DEFAULT_WAKE_PHRASE,
            selectedTtsVoiceName = prefs[Keys.SELECTED_TTS_VOICE].orEmpty(),
            assistantNotificationEnabled = prefs[Keys.ASSISTANT_NOTIF_ENABLED] ?: false,
            cloudMemorySyncEnabled = prefs[Keys.CLOUD_MEMORY_SYNC] ?: false,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            dailyAiUsageCount = prefs[Keys.DAILY_AI_COUNT] ?: 0,
            dailyAiUsageDate = prefs[Keys.DAILY_AI_DATE].orEmpty(),
            userPersonaNote = prefs[Keys.USER_PERSONA_NOTE].orEmpty(),
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL].orEmpty(),
            useBackendGateway = prefs[Keys.USE_BACKEND_GATEWAY] ?: false,
            verifiedTier = tier,
            backendDailyLimit = prefs[Keys.BACKEND_DAILY_LIMIT] ?: defaultLimit,
            backendUsedToday = prefs[Keys.BACKEND_USED_TODAY] ?: 0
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

    suspend fun setTtsPitch(pitch: Float) {
        context.omnixDataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }

    suspend fun setVoiceStylePreset(style: VoiceStylePreset) {
        context.omnixDataStore.edit { it[Keys.VOICE_STYLE] = style.name }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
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

    suspend fun setHandsFreeWakeWordEnabled(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakePhrase(phrase: String) {
        val clean = phrase.trim().ifBlank { DEFAULT_WAKE_PHRASE }.take(40)
        context.omnixDataStore.edit { it[Keys.WAKE_PHRASE] = clean }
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

    suspend fun setBackendBaseUrl(url: String) {
        context.omnixDataStore.edit { it[Keys.BACKEND_BASE_URL] = url.trim().removeSuffix("/") }
    }

    suspend fun setUseBackendGateway(enabled: Boolean) {
        context.omnixDataStore.edit { it[Keys.USE_BACKEND_GATEWAY] = enabled }
    }

    suspend fun updateVerifiedEntitlement(tier: SubscriptionTier, dailyLimit: Int, usedToday: Int) {
        context.omnixDataStore.edit {
            it[Keys.VERIFIED_TIER] = tier.code
            it[Keys.BACKEND_DAILY_LIMIT] = dailyLimit.coerceAtLeast(1)
            it[Keys.BACKEND_USED_TODAY] = usedToday.coerceAtLeast(0)
        }
    }

    suspend fun resetEntitlementToFree() {
        context.omnixDataStore.edit {
            it[Keys.VERIFIED_TIER] = SubscriptionTier.FREE.code
            it[Keys.BACKEND_DAILY_LIMIT] = FREE_DAILY_AI_LIMIT
            it[Keys.BACKEND_USED_TODAY] = 0
        }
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
