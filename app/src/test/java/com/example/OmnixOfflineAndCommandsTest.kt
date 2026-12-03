package com.example

import com.example.core.AppLanguage
import com.example.core.OfflineActionIntent
import com.example.core.OfflineLocalEngine
import com.example.core.PhoneAiCommand
import com.example.core.PhoneControlHelper
import com.example.core.SensitiveActionHelper
import com.example.core.SensitiveActionType
import com.example.core.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnixOfflineAndCommandsTest {

    @Test
    fun offlineLocalEngine_matchesNavigationReminderMathAndTime() {
        val navIntent = OfflineLocalEngine.matchLocalIntent("open notes", AppLanguage.ENGLISH)
        assertTrue(navIntent is OfflineActionIntent.OpenScreen)
        assertEquals("notes", (navIntent as OfflineActionIntent.OpenScreen).route)

        val reminderIntent = OfflineLocalEngine.matchLocalIntent(
            "remind me to buy milk",
            AppLanguage.ENGLISH
        )
        assertTrue(reminderIntent is OfflineActionIntent.CreateQuickNote)
        val created = reminderIntent as OfflineActionIntent.CreateQuickNote
        assertTrue(created.isReminder)
        assertEquals("buy milk", created.content)

        val mathIntent = OfflineLocalEngine.matchLocalIntent("15% of 400", AppLanguage.ENGLISH)
        assertTrue(mathIntent is OfflineActionIntent.LocalReply)
        assertTrue((mathIntent as OfflineActionIntent.LocalReply).replyText.contains("60"))

        val timeIntent = OfflineLocalEngine.matchLocalIntent("what time is it", AppLanguage.ENGLISH)
        assertTrue(timeIntent is OfflineActionIntent.LocalReply)

        val launchIntent = OfflineLocalEngine.matchLocalIntent("open YouTube", AppLanguage.ENGLISH)
        assertTrue(launchIntent is OfflineActionIntent.LaunchApp)
        assertEquals("YouTube", (launchIntent as OfflineActionIntent.LaunchApp).query)
    }

    @Test
    fun phoneControlHelper_detectsBilingualHardwareCommands() {
        assertEquals(
            PhoneAiCommand.SetFlashlight(true),
            PhoneControlHelper.detectCommand("turn on flashlight")
        )
        assertEquals(
            PhoneAiCommand.SetFlashlight(false),
            PhoneControlHelper.detectCommand("टॉर्च बंद करो")
        )
        assertEquals(
            PhoneAiCommand.AdjustMediaVolume(raise = true),
            PhoneControlHelper.detectCommand("volume up please")
        )
        assertEquals(
            PhoneAiCommand.SetRingMute(muted = true),
            PhoneControlHelper.detectCommand("mute phone")
        )
        assertEquals(
            PhoneAiCommand.OpenWifi,
            PhoneControlHelper.detectCommand("open wifi settings")
        )
    }

    @Test
    fun sensitiveActionHelper_detectsCallSmsWhatsappAndIgnoresQuestions() {
        val callAction = SensitiveActionHelper.detectActionFromPrompt("call 9876543210")
        assertNotNull(callAction)
        assertEquals(SensitiveActionType.CALL, callAction!!.type)
        assertEquals("9876543210", callAction.phoneNumber)

        val whatsappAction = SensitiveActionHelper.detectActionFromPrompt("whatsapp +919876543210 hello")
        assertNotNull(whatsappAction)
        assertEquals(SensitiveActionType.WHATSAPP, whatsappAction!!.type)
        assertEquals("+919876543210", whatsappAction.phoneNumber)
        assertEquals("hello", whatsappAction.messageBody)

        val smsAction = SensitiveActionHelper.detectActionFromPrompt("sms 9876543210 running late")
        assertNotNull(smsAction)
        assertEquals(SensitiveActionType.MESSAGE, smsAction!!.type)
        assertEquals("running late", smsAction.messageBody)

        assertNull(SensitiveActionHelper.detectActionFromPrompt("how does whatsapp work?"))
    }

    @Test
    fun appStrings_returnsDistinctBilingualResources() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)
        assertEquals("OMNIX", en.appName)
        assertEquals("OMNIX", hi.appName)
        assertTrue(en.navVoice != hi.navVoice)
        assertTrue(en.suggestionPrompts.isNotEmpty())
        assertTrue(hi.suggestionPrompts.isNotEmpty())
    }
}
