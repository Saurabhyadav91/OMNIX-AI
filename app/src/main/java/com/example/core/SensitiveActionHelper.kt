package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri

enum class SensitiveActionType {
    CALL,
    MESSAGE,
    WHATSAPP
}

data class PendingSensitiveAction(
    val type: SensitiveActionType,
    val phoneNumber: String = "",
    val messageBody: String = ""
)

object SensitiveActionHelper {

    fun detectActionFromPrompt(prompt: String): PendingSensitiveAction? {
        val trimmed = OfflineLocalEngine.stripWakePrefix(prompt)
        val lower = trimmed.lowercase()

        if (lower.startsWith("how ") || lower.startsWith("what ") || lower.startsWith("why ") ||
            lower.startsWith("explain ") || lower.contains("kya hai") || lower.contains("kaise ")
        ) {
            return null
        }

        val phoneRegex = Regex("""(\+?\d[\d\s\-]{5,}\d)""")
        val foundPhone = phoneRegex.find(trimmed)?.value?.replace(Regex("""[\s\-]"""), "") ?: ""

        return when {
            lower.startsWith("call ") || lower.startsWith("dial ") ||
                lower.contains("phone call") || lower.contains("call karo") ||
                lower.contains("कॉल करें") || lower.contains("कॉल करो") -> {
                PendingSensitiveAction(
                    type = SensitiveActionType.CALL,
                    phoneNumber = foundPhone
                )
            }
            lower.startsWith("whatsapp ") || lower.contains("send whatsapp") ||
                lower.contains("prepare a whatsapp") || lower.contains("prepare whatsapp") ||
                lower.contains("whatsapp message") || lower.contains("व्हाट्सएप") -> {
                val body = trimmed
                    .replaceFirst(
                        Regex("""^(prepare\s+a?\s*whatsapp(\s+message)?|send\s+whatsapp(\s+message)?|whatsapp\s+message|whatsapp)\s*""", RegexOption.IGNORE_CASE),
                        ""
                    )
                    .replace(foundPhone, "")
                    .trim()
                PendingSensitiveAction(
                    type = SensitiveActionType.WHATSAPP,
                    phoneNumber = foundPhone,
                    messageBody = body
                )
            }
            lower.startsWith("text ") || lower.startsWith("sms ") || lower.startsWith("message ") ||
                lower.contains("send message") || lower.contains("message bhejo") ||
                lower.contains("message karo") || lower.contains("मैसेज भेजें") ||
                lower.contains("मैसेज करो") -> {
                val body = trimmed
                    .replaceFirst(Regex("""^(text|sms|message|send message to)\s+""", RegexOption.IGNORE_CASE), "")
                    .replace(foundPhone, "")
                    .trim()
                PendingSensitiveAction(
                    type = SensitiveActionType.MESSAGE,
                    phoneNumber = foundPhone,
                    messageBody = body
                )
            }
            else -> null
        }
    }

    fun launchDialer(context: Context, phoneNumber: String): Boolean {
        return try {
            val cleanNumber = phoneNumber.trim()
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = if (cleanNumber.isNotEmpty()) Uri.parse("tel:$cleanNumber") else Uri.parse("tel:")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchMessaging(context: Context, phoneNumber: String, body: String): Boolean {
        val cleanNumber = phoneNumber.trim()
        val cleanBody = body.trim()
        val candidates = buildList {
            if (cleanNumber.isNotEmpty()) {
                add(
                    Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("smsto:$cleanNumber")
                        if (cleanBody.isNotBlank()) putExtra("sms_body", cleanBody)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } else {
                add(
                    Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("smsto:")
                        if (cleanBody.isNotBlank()) putExtra("sms_body", cleanBody)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                add(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        if (cleanBody.isNotBlank()) putExtra(Intent.EXTRA_TEXT, cleanBody)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun launchWhatsAppShare(context: Context, phoneNumber: String, body: String): Boolean {
        val cleanDigits = phoneNumber.filter { it.isDigit() }
        val cleanBody = body.trim()
        val intents = buildList {
            if (cleanDigits.length >= 7) {
                val encoded = Uri.encode(cleanBody)
                add(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanDigits?text=$encoded")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            add(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    if (cleanBody.isNotBlank()) putExtra(Intent.EXTRA_TEXT, cleanBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            add(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    if (cleanBody.isNotBlank()) putExtra(Intent.EXTRA_TEXT, cleanBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }
}
