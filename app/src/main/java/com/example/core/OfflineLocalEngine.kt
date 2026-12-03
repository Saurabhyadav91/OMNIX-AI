package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface OfflineActionIntent {
    data class OpenScreen(val route: String, val replyText: String) : OfflineActionIntent
    data class LaunchApp(val query: String) : OfflineActionIntent
    data class CreateQuickNote(val title: String, val content: String, val isReminder: Boolean) : OfflineActionIntent
    data class LocalReply(val replyText: String) : OfflineActionIntent
}

object OfflineLocalEngine {

    fun matchLocalIntent(
        prompt: String,
        language: AppLanguage,
        diagnostics: DeviceDiagnostics? = null
    ): OfflineActionIntent? {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        val hi = language == AppLanguage.HINDI

        // 1. Navigation commands
        when {
            lower == "open notes" || lower == "show notes" || lower == "open reminders" || lower.contains("नोट्स खोल") -> {
                val msg = if (hi) "मेमोरी और नोट्स स्क्रीन खोली गई।" else "Opened Notes & Reminders."
                return OfflineActionIntent.OpenScreen("notes", msg)
            }
            lower == "open control" || lower == "phone control" || lower.contains("फ़ोन कंट्रोल") -> {
                val msg = if (hi) "AI फ़ोन कंट्रोल स्क्रीन खोली गई।" else "Opened AI Phone Control."
                return OfflineActionIntent.OpenScreen("control", msg)
            }
            lower == "open settings" || lower.contains("सेटिंग्स खोल") -> {
                val msg = if (hi) "सेटिंग्स खोली गई।" else "Opened Settings."
                return OfflineActionIntent.OpenScreen("settings", msg)
            }
            lower == "open tools" || lower == "open calculator" || lower == "open life tools" -> {
                val msg = if (hi) "लाइफ़ टूल्स और कैलकुलेटर खोला गया।" else "Opened Life Tools & Calculator."
                return OfflineActionIntent.OpenScreen("hub", msg)
            }
            lower == "open memory" || lower == "memory manager" -> {
                val msg = if (hi) "मेमोरी मैनेजर खोला गया।" else "Opened Memory Manager."
                return OfflineActionIntent.OpenScreen("memory", msg)
            }
            lower == "open voice" || lower == "voice assistant" -> {
                val msg = if (hi) "वॉइस असिस्टेंट खोला गया।" else "Opened Voice Assistant."
                return OfflineActionIntent.OpenScreen("voice", msg)
            }
        }

        // 2. Quick Note / Reminder creation
        if (lower.startsWith("remind me to ") || lower.startsWith("reminder: ") || lower.startsWith("रिमाइंडर ")) {
            val detail = trimmed
                .replaceFirst(Regex("""^(remind me to|reminder:|रिमाइंडर)\s*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (detail.isNotBlank()) {
                return OfflineActionIntent.CreateQuickNote(
                    title = detail.take(48),
                    content = detail,
                    isReminder = true
                )
            }
        }
        if (lower.startsWith("note: ") || lower.startsWith("save note ") || lower.startsWith("नोट सेव ")) {
            val detail = trimmed
                .replaceFirst(Regex("""^(note:|save note|नोट सेव)\s*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (detail.isNotBlank()) {
                return OfflineActionIntent.CreateQuickNote(
                    title = detail.take(48),
                    content = detail,
                    isReminder = false
                )
            }
        }

        // 3. Offline Math Calculation
        val mathPair = MathEvaluator.tryEvaluateNaturalPrompt(trimmed)
        if (mathPair != null) {
            val (expr, value) = mathPair
            val formatted = MathEvaluator.formatResult(value)
            val reply = if (hi) {
                "गणना परिणाम: $expr = $formatted"
            } else {
                "Calculation: $expr = $formatted"
            }
            return OfflineActionIntent.LocalReply(reply)
        }

        // 4. Time & Date offline
        if (lower.contains("what time") || lower.contains("current time") || lower.contains("समय क्या")) {
            val now = SimpleDateFormat("hh:mm a, EEE dd MMM yyyy", Locale.getDefault()).format(Date())
            val reply = if (hi) "वर्तमान समय: $now" else "Current local time: $now"
            return OfflineActionIntent.LocalReply(reply)
        }

        // 5. Device, Battery & Storage Diagnostics
        if (diagnostics != null && (
                lower.contains("battery") || lower.contains("storage info") ||
                    lower.contains("device info") || lower.contains("phone status") ||
                    lower.contains("बैटरी") || lower.contains("स्टोरेज")
                )
        ) {
            val chargeLabel = if (diagnostics.isCharging) {
                if (hi) "चार्ज हो रही है" else "Charging"
            } else {
                if (hi) "बैटरी पर" else "On battery"
            }
            val reply = if (hi) {
                "डिवाइस: ${diagnostics.deviceModel} (Android ${diagnostics.androidVersion})\n" +
                    "बैटरी: ${diagnostics.batteryPercent}% ($chargeLabel)\n" +
                    "स्टोरेज खाली: ${String.format(Locale.US, "%.1f", diagnostics.availableStorageGb)} GB / ${String.format(Locale.US, "%.1f", diagnostics.totalStorageGb)} GB\n" +
                    "RAM खाली: ${diagnostics.freeRamMb} MB / ${diagnostics.totalRamMb} MB"
            } else {
                "Device: ${diagnostics.deviceModel} (Android ${diagnostics.androidVersion})\n" +
                    "Battery: ${diagnostics.batteryPercent}% ($chargeLabel)\n" +
                    "Storage Free: ${String.format(Locale.US, "%.1f", diagnostics.availableStorageGb)} GB / ${String.format(Locale.US, "%.1f", diagnostics.totalStorageGb)} GB\n" +
                    "RAM Free: ${diagnostics.freeRamMb} MB / ${diagnostics.totalRamMb} MB"
            }
            return OfflineActionIntent.LocalReply(reply)
        }

        // 6. Launch Installed App ("open <app>", "launch <app>")
        val launchMatch = Regex("""^(?:open|launch|start)\s+(.+)$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (launchMatch != null) {
            val appQuery = launchMatch.groupValues[1].trim()
            if (appQuery.isNotBlank() && !appQuery.contains("camera") && !appQuery.contains("wifi") && !appQuery.contains("bluetooth")) {
                return OfflineActionIntent.LaunchApp(appQuery)
            }
        }

        return null
    }
}
