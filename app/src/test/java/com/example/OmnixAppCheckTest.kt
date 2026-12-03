package com.example

import com.example.core.AppCheckContract
import com.example.core.AppCheckProviderKind
import com.example.core.AppCheckVariantConfigurator
import com.example.core.AppLanguage
import com.example.data.repository.ChatRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnixAppCheckTest {

    @Test
    fun debugBuild_selectsDebugProviderAndIsolatesPlayIntegrityDependency() {
        assertTrue(BuildConfig.DEBUG)
        assertEquals(AppCheckProviderKind.DEBUG_PROVIDER, AppCheckVariantConfigurator.providerKind)

        // Debug dependency must be present on debug classpath
        val debugFactoryClass = Class.forName(
            "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
        )
        assertTrue(debugFactoryClass.name.endsWith("DebugAppCheckProviderFactory"))

        // Release-only Play Integrity provider must NOT be packaged in debug classpath
        val playIntegrityPresentInDebug = try {
            Class.forName("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory")
            true
        } catch (_: ClassNotFoundException) {
            false
        }
        assertFalse(playIntegrityPresentInDebug)
    }

    @Test
    fun appCheckContract_neverSubstitutesHardcodedDebugToken() {
        assertNull(AppCheckContract.extractDebugToken(null))
        assertNull(AppCheckContract.extractDebugToken(""))
        assertNull(AppCheckContract.extractDebugToken("   \n\t "))

        val sampleRuntimeExtra = "12345678-1234-4123-8123-1234567890AB"
        assertEquals(sampleRuntimeExtra, AppCheckContract.extractDebugToken("  $sampleRuntimeExtra  "))
        assertEquals(
            "12345678-1234-4123-8123-1234567890ab",
            AppCheckContract.normalizeUuidToken("  $sampleRuntimeExtra  ")
        )
        assertNull(AppCheckContract.normalizeUuidToken("not-a-uuid"))
        assertNull(AppCheckContract.normalizeUuidToken("1234-5678"))
        assertEquals(
            "••••••••-••••-••••-••••-••••••••90ab",
            AppCheckContract.maskDebugToken("12345678-1234-4123-8123-1234567890ab")
        )

        assertEquals("FIREBASE_APPCHECK_DEBUG_TOKEN", AppCheckContract.DEBUG_TOKEN_EXTRA)
        assertEquals("com.google.firebase.appcheck.debug.DEBUG_SECRET", AppCheckContract.DEBUG_SECRET_KEY)
        assertEquals(
            "com.google.firebase.appcheck.debug.store.myPersistKey",
            AppCheckContract.debugStoreName("myPersistKey")
        )
    }

    @Test
    fun chatRepository_neverMasksAppCheckErrorsAndSeparatesDebugVsReleaseGuidance() {
        // App Check / 403 errors must NEVER be treated as transient failover candidates
        assertFalse(
            ChatRepository.classifyTransientFailure(
                isTimeoutOrQuota = false,
                isServerException = true,
                rawMessage = "HTTP 403: Firebase App Check token is invalid."
            )
        )
        assertTrue(
            ChatRepository.classifyTransientFailure(
                isTimeoutOrQuota = false,
                isServerException = true,
                rawMessage = "HTTP 503 Service Unavailable"
            )
        )

        val debugMessageEn = ChatRepository.formatAiErrorMessage(
            rawDetail = "Firebase App Check token is invalid.",
            language = AppLanguage.ENGLISH,
            isDebugBuild = true
        )
        assertTrue(debugMessageEn.contains("Firebase App Check token is invalid."))
        assertTrue(debugMessageEn.contains("Manage debug tokens"))
        assertFalse(debugMessageEn.contains("adb logcat"))

        val debugMessageHi = ChatRepository.formatAiErrorMessage(
            rawDetail = "Firebase App Check token is invalid.",
            language = AppLanguage.HINDI,
            isDebugBuild = true
        )
        assertTrue(debugMessageHi.contains("App Check Debug"))
        assertTrue(debugMessageHi.contains("Manage debug tokens"))
        assertFalse(debugMessageHi.contains("Logcat"))

        val releaseMessage = ChatRepository.formatAiErrorMessage(
            rawDetail = "Firebase App Check token is invalid.",
            language = AppLanguage.ENGLISH,
            isDebugBuild = false
        )
        assertTrue(releaseMessage.contains("Play Integrity"))
        assertFalse(releaseMessage.contains("Manage debug tokens"))
    }
}
