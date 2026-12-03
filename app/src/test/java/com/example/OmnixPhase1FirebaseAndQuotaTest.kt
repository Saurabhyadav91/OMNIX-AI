package com.example

import com.example.auth.GoogleAuthHelper
import com.example.core.AppCheckProviderKind
import com.example.core.AppLanguage
import com.example.data.preferences.FREE_DAILY_AI_LIMIT
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.PRO_DAILY_AI_LIMIT
import com.example.data.preferences.QuotaPolicy
import com.example.data.preferences.SubscriptionTier
import com.example.data.repository.ChatRepository
import com.example.data.repository.FirebaseConfigDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnixPhase1FirebaseAndQuotaTest {

    @Test
    fun quotaPolicy_enforcesFreeLimitAndResetsOnNewDate() {
        val today = "2026-12-03"
        val underLimit = OmnixSettings(
            dailyAiUsageDate = today,
            dailyAiUsageCount = FREE_DAILY_AI_LIMIT - 1,
            verifiedTier = SubscriptionTier.FREE
        )
        assertTrue(QuotaPolicy.canConsumeDirectAi(underLimit, today))
        assertEquals(1, QuotaPolicy.resolveEffectiveQuota(underLimit, today).remaining)

        val atLimit = underLimit.copy(dailyAiUsageCount = FREE_DAILY_AI_LIMIT)
        assertFalse(QuotaPolicy.canConsumeDirectAi(atLimit, today))
        assertTrue(QuotaPolicy.resolveEffectiveQuota(atLimit, today).isLimitReached)

        // Next day resets usage automatically
        val tomorrow = "2026-12-04"
        assertTrue(QuotaPolicy.canConsumeDirectAi(atLimit, tomorrow))
        assertEquals(0, QuotaPolicy.resolveEffectiveQuota(atLimit, tomorrow).usedToday)
    }

    @Test
    fun quotaPolicy_respectsVerifiedProLimitAndBackendSnapshot() {
        val today = "2026-12-03"
        val proSettings = OmnixSettings(
            dailyAiUsageDate = today,
            dailyAiUsageCount = FREE_DAILY_AI_LIMIT + 5,
            verifiedTier = SubscriptionTier.PRO
        )
        assertTrue(QuotaPolicy.canConsumeDirectAi(proSettings, today))
        assertEquals(PRO_DAILY_AI_LIMIT, QuotaPolicy.resolveDirectAiCap(proSettings))

        val backendSettings = OmnixSettings(
            useBackendGateway = true,
            verifiedTier = SubscriptionTier.PRO,
            backendDailyLimit = 500,
            backendUsedToday = 42,
            dailyAiUsageDate = today,
            dailyAiUsageCount = 3
        )
        val snap = QuotaPolicy.resolveEffectiveQuota(backendSettings, today)
        assertEquals(42, snap.usedToday)
        assertEquals(500, snap.dailyLimit)
        assertFalse(snap.isLimitReached)

        val msgEn = QuotaPolicy.quotaExceededMessage(AppLanguage.ENGLISH, FREE_DAILY_AI_LIMIT)
        val msgHi = QuotaPolicy.quotaExceededMessage(AppLanguage.HINDI, FREE_DAILY_AI_LIMIT)
        assertTrue(msgEn.contains("30/30"))
        assertTrue(msgHi.contains("30/30"))
    }

    @Test
    fun googleAuthHelper_rejectsPlaceholderClientIdsAndExplainsShaMismatch() {
        assertFalse(GoogleAuthHelper.isValidWebClientId(null))
        assertFalse(GoogleAuthHelper.isValidWebClientId("   "))
        assertFalse(GoogleAuthHelper.isValidWebClientId("YOUR_WEB_OAUTH_CLIENT_ID.apps.googleusercontent.com"))
        assertFalse(GoogleAuthHelper.isValidWebClientId("placeholder-client-id"))
        assertTrue(GoogleAuthHelper.isValidWebClientId("1234567890-abcdef.apps.googleusercontent.com"))

        val devErr = GoogleAuthHelper.formatSignInException("10: DEVELOPER_ERROR")
        assertTrue(devErr.contains("SHA-1"))
        assertTrue(devErr.contains("google-services.json"))
    }

    @Test
    fun firebaseConfigDiagnostics_preservesCustomDatabaseIdAndRejectsDefault() {
        val customDbId = "ai-studio-android-omnix-eb6680cb-c8c8-4f10-953e-6dde16e410da"

        val healthy = FirebaseConfigDiagnostics.inspectValues(
            firebaseAppInitialized = true,
            webClientIdRaw = "12345-abc.apps.googleusercontent.com",
            firestoreDatabaseIdRaw = customDbId,
            appCheckProviderKind = AppCheckProviderKind.DEBUG_PROVIDER,
            appCheckInitialized = true,
            appCheckVerified = true
        )
        assertTrue(healthy.missingItems.isEmpty())
        assertEquals(customDbId, healthy.firestoreDatabaseId)
        assertTrue(healthy.firestoreDatabaseConfigured)
        assertEquals(true, healthy.appCheckVerified)

        val defaultRejected = FirebaseConfigDiagnostics.inspectValues(
            firebaseAppInitialized = true,
            webClientIdRaw = "12345-abc.apps.googleusercontent.com",
            firestoreDatabaseIdRaw = "(default)",
            appCheckProviderKind = AppCheckProviderKind.DEBUG_PROVIDER,
            appCheckInitialized = true
        )
        assertFalse(defaultRejected.firestoreDatabaseConfigured)
        assertTrue(defaultRejected.missingItems.any { it.contains("firestore_database_id") })

        val missingConfig = FirebaseConfigDiagnostics.inspectValues(
            firebaseAppInitialized = false,
            webClientIdRaw = "YOUR_WEB_OAUTH_CLIENT_ID",
            firestoreDatabaseIdRaw = customDbId,
            appCheckProviderKind = AppCheckProviderKind.DEBUG_PROVIDER,
            appCheckInitialized = false
        )
        assertFalse(missingConfig.googleWebClientConfigured)
        assertTrue(missingConfig.missingItems.any { it.contains("google-services.json") })
        assertTrue(missingConfig.missingItems.any { it.contains("default_web_client_id") })
    }

    @Test
    fun chatRepository_formatsMissingFirebaseAndPermissionDeniedMessagesClearly() {
        val missingEn = ChatRepository.formatAiErrorMessage(
            rawDetail = "Default FirebaseApp is not initialized in this process",
            language = AppLanguage.ENGLISH,
            isDebugBuild = true
        )
        assertTrue(missingEn.contains("GOOGLE_SERVICES_JSON"))

        val permHi = ChatRepository.formatAiErrorMessage(
            rawDetail = "PERMISSION_DENIED: Firebase AI Logic API disabled",
            language = AppLanguage.HINDI,
            isDebugBuild = true
        )
        assertTrue(permHi.contains("Firebase AI Logic"))
    }
}
