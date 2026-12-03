package com.example.data.preferences

import com.example.core.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DailyQuotaSnapshot(
    val usedToday: Int,
    val dailyLimit: Int,
    val tier: SubscriptionTier
) {
    val remaining: Int
        get() = (dailyLimit - usedToday).coerceAtLeast(0)

    val isLimitReached: Boolean
        get() = usedToday >= dailyLimit
}

object QuotaPolicy {

    fun currentIsoDate(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

    fun resolveLocalUsedToday(settings: OmnixSettings, todayIso: String): Int =
        if (settings.dailyAiUsageDate == todayIso) {
            settings.dailyAiUsageCount.coerceAtLeast(0)
        } else {
            0
        }

    fun resolveDirectAiCap(settings: OmnixSettings): Int =
        if (settings.verifiedTier == SubscriptionTier.PRO) {
            PRO_DAILY_AI_LIMIT
        } else {
            FREE_DAILY_AI_LIMIT
        }

    fun resolveEffectiveQuota(settings: OmnixSettings, todayIso: String): DailyQuotaSnapshot {
        val used = if (settings.useBackendGateway) {
            settings.backendUsedToday.coerceAtLeast(0)
        } else {
            resolveLocalUsedToday(settings, todayIso)
        }
        val cap = if (settings.useBackendGateway) {
            settings.backendDailyLimit.coerceAtLeast(1)
        } else {
            resolveDirectAiCap(settings)
        }
        return DailyQuotaSnapshot(
            usedToday = used,
            dailyLimit = cap,
            tier = settings.verifiedTier
        )
    }

    fun canConsumeDirectAi(settings: OmnixSettings, todayIso: String): Boolean =
        resolveLocalUsedToday(settings, todayIso) < resolveDirectAiCap(settings)

    fun quotaExceededMessage(language: AppLanguage, dailyLimit: Int): String =
        if (language == AppLanguage.HINDI) {
            "आज की मुफ्त क्लाउड AI सीमा ($dailyLimit/$dailyLimit) पूरी हो गई है। ऑफ़लाइन टूल्स, नोट्स, मेमोरी और फ़ोन कंट्रोल बिना सीमा के काम करते रहेंगे।"
        } else {
            "Daily cloud AI limit reached ($dailyLimit/$dailyLimit). Offline tools, notes, local memory, and phone controls remain available without limits."
        }
}
