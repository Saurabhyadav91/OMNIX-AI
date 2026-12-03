package com.example

import com.example.core.AppLanguage
import com.example.core.OfflineActionIntent
import com.example.core.OfflineLocalEngine
import com.example.core.SensitiveActionHelper
import com.example.core.SensitiveActionType
import com.example.data.local.MemoryCategory
import com.example.data.local.UserMemoryEntity
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.SubscriptionTier
import com.example.data.preferences.VoiceStylePreset
import com.example.data.repository.BackendUrlValidator
import com.example.data.repository.MemoryConflictResolver
import com.example.data.repository.RemoteMemorySnapshot
import com.example.voice.WakePhraseMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnixIntegrationAndSecurityTest {

    @Test
    fun backendUrlValidator_enforcesHttpsRemoteAndPermitsLoopbackOnly() {
        val httpsResult = BackendUrlValidator.normalizeAndValidate("https://api.omnix.example.com/")
        assertTrue(httpsResult.isSuccess)
        assertEquals("https://api.omnix.example.com", httpsResult.getOrThrow())

        assertTrue(BackendUrlValidator.normalizeAndValidate("http://10.0.2.2:8000").isSuccess)
        assertTrue(BackendUrlValidator.normalizeAndValidate("http://localhost:8000").isSuccess)
        assertTrue(BackendUrlValidator.normalizeAndValidate("http://127.0.0.1:8000").isSuccess)

        assertTrue(BackendUrlValidator.normalizeAndValidate("http://api.omnix.example.com").isFailure)
        assertTrue(BackendUrlValidator.normalizeAndValidate("https://user:secret@api.omnix.example.com").isFailure)
        assertTrue(BackendUrlValidator.normalizeAndValidate("   ").isFailure)
    }

    @Test
    fun memoryConflictResolver_appliesLwwAndProtectsSensitiveMemories() {
        val local = listOf(
            UserMemoryEntity(
                id = 1L,
                category = MemoryCategory.PREFERENCE.name,
                title = "Favorite City",
                content = "Old Delhi",
                isPinned = false,
                isSensitive = false,
                syncToCloud = true,
                cloudDocId = "doc_city",
                createdAtMillis = 1000L,
                updatedAtMillis = 1000L
            ),
            UserMemoryEntity(
                id = 2L,
                category = MemoryCategory.CONTEXT.name,
                title = "Workout Note",
                content = "Evening 6pm",
                isPinned = true,
                isSensitive = false,
                syncToCloud = true,
                cloudDocId = "doc_workout",
                createdAtMillis = 1000L,
                updatedAtMillis = 5000L
            ),
            UserMemoryEntity(
                id = 3L,
                category = MemoryCategory.PERSONAL.name,
                title = "Bank PIN Reminder",
                content = "secret local note",
                isPinned = false,
                isSensitive = true,
                syncToCloud = false,
                cloudDocId = "",
                createdAtMillis = 1000L,
                updatedAtMillis = 9000L
            )
        )

        val remote = listOf(
            RemoteMemorySnapshot(
                remoteId = "doc_city",
                category = MemoryCategory.PREFERENCE.name,
                title = "Favorite City",
                content = "Bengaluru",
                isPinned = true,
                isSensitive = false,
                createdAtMillis = 1000L,
                updatedAtMillis = 3000L
            ),
            RemoteMemorySnapshot(
                remoteId = "doc_workout",
                category = MemoryCategory.CONTEXT.name,
                title = "Workout Note",
                content = "Older server copy",
                isPinned = false,
                isSensitive = false,
                createdAtMillis = 1000L,
                updatedAtMillis = 2000L
            ),
            RemoteMemorySnapshot(
                remoteId = "doc_new_remote",
                category = MemoryCategory.INSTRUCTION.name,
                title = "Project Deadline",
                content = "Friday 5pm",
                isPinned = false,
                isSensitive = false,
                createdAtMillis = 2500L,
                updatedAtMillis = 2500L
            )
        )

        val plan = MemoryConflictResolver.reconcile(local, remote)

        // Newer remote overwrites stale local
        assertEquals(1, plan.toUpdateLocally.size)
        assertEquals("Bengaluru", plan.toUpdateLocally.first().content)
        assertTrue(plan.toUpdateLocally.first().isPinned)

        // Unmatched remote inserts locally
        assertEquals(1, plan.toInsertLocally.size)
        assertEquals("doc_new_remote", plan.toInsertLocally.first().cloudDocId)

        // Newer non-sensitive local pushes to remote, while sensitive stays strictly local
        assertEquals(1, plan.toPushToRemote.size)
        assertEquals("doc_workout", plan.toPushToRemote.first().cloudDocId)
        assertFalse(plan.toPushToRemote.any { it.isSensitive })
    }

    @Test
    fun memoryConflictResolver_exportsValidJson() {
        val sample = listOf(
            UserMemoryEntity(
                id = 10L,
                category = MemoryCategory.PREFERENCE.name,
                title = "Language",
                content = "Bilingual English + Hindi",
                isPinned = true,
                isSensitive = false,
                syncToCloud = false,
                cloudDocId = "",
                createdAtMillis = 1000L,
                updatedAtMillis = 2000L
            )
        )
        val json = MemoryConflictResolver.exportMemoriesToJson(sample)
        assertTrue(json.contains("\"app\": \"OMNIX\""))
        assertTrue(json.contains("\"type\": \"memories_export\""))
        assertTrue(json.contains("\"count\": 1"))
        assertTrue(json.contains("\"title\": \"Language\""))
        assertTrue(json.contains("\"content\": \"Bilingual English + Hindi\""))
    }

    @Test
    fun wakePhraseMatcher_matchesWakeWordsAndExtractsCommand() {
        val exact = WakePhraseMatcher.matchAndExtract("Hey OMNIX", "Hey OMNIX")
        assertNotNull(exact)
        assertEquals("", exact!!.trailingCommand)

        val withCmd = WakePhraseMatcher.matchAndExtract("Hey OMNIX, open YouTube", "Hey OMNIX")
        assertNotNull(withCmd)
        assertEquals("open youtube", withCmd!!.trailingCommand)

        val hindi = WakePhraseMatcher.matchAndExtract("नमस्ते OMNIX टॉर्च चालू करें", "नमस्ते OMNIX")
        assertNotNull(hindi)
        assertTrue(hindi!!.trailingCommand.contains("टॉर्च"))

        assertNull(WakePhraseMatcher.matchAndExtract("what is the temperature outside", "Hey OMNIX"))
    }

    @Test
    fun advancedVoiceCommands_andDefaultsBehaveCorrectly() {
        val langHi = OfflineLocalEngine.matchLocalIntent("Hey OMNIX, switch to Hindi", AppLanguage.ENGLISH)
        assertTrue(langHi is OfflineActionIntent.SwitchLanguage)
        assertEquals(AppLanguage.HINDI, (langHi as OfflineActionIntent.SwitchLanguage).language)

        val langEn = OfflineLocalEngine.matchLocalIntent("switch to english", AppLanguage.HINDI)
        assertTrue(langEn is OfflineActionIntent.SwitchLanguage)
        assertEquals(AppLanguage.ENGLISH, (langEn as OfflineActionIntent.SwitchLanguage).language)

        assertTrue(OfflineLocalEngine.matchLocalIntent("Hey OMNIX, change your voice", AppLanguage.ENGLISH) is OfflineActionIntent.OpenVoiceSettings)
        assertTrue(OfflineLocalEngine.matchLocalIntent("pause voice", AppLanguage.ENGLISH) is OfflineActionIntent.PauseVoiceSession)

        val weather = OfflineLocalEngine.matchLocalIntent("Hey OMNIX, weather in Mumbai", AppLanguage.ENGLISH)
        assertTrue(weather is OfflineActionIntent.FetchWeather)
        assertEquals("Mumbai", (weather as OfflineActionIntent.FetchWeather).cityQuery)

        val whatsappDraft = SensitiveActionHelper.detectActionFromPrompt("Hey OMNIX, prepare a WhatsApp message")
        assertNotNull(whatsappDraft)
        assertEquals(SensitiveActionType.WHATSAPP, whatsappDraft!!.type)

        // Subscription defaults must remain strictly FREE unless server-verified
        assertEquals(SubscriptionTier.FREE, OmnixSettings().verifiedTier)
        assertEquals(SubscriptionTier.PRO, SubscriptionTier.fromCode("pro"))
        assertEquals(SubscriptionTier.FREE, SubscriptionTier.fromCode("unknown"))

        // 6 distinct voice presets available
        assertEquals(6, VoiceStylePreset.entries.size)
    }
}
