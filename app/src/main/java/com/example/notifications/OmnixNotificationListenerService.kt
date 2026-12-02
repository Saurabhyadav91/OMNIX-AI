package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class IncomingCommType {
    CALL,
    MESSAGE
}

data class IncomingCommEvent(
    val id: String,
    val type: IncomingCommType,
    val sender: String,
    val body: String,
    val appName: String,
    val packageName: String,
    val timestampMillis: Long,
    val canDirectReply: Boolean,
    val aiSuggestedReply: String? = null,
    val isGeneratingReply: Boolean = false
)

internal data class RemoteInputActionHolder(
    val pendingIntent: PendingIntent,
    val remoteInputs: Array<RemoteInput>
)

object IncomingCommBus {

    private const val MAX_EVENTS = 30

    private val _events = MutableStateFlow<List<IncomingCommEvent>>(emptyList())
    val events: StateFlow<List<IncomingCommEvent>> = _events.asStateFlow()

    private val _newEventStream = MutableSharedFlow<IncomingCommEvent>(extraBufferCapacity = 16)
    val newEventStream: SharedFlow<IncomingCommEvent> = _newEventStream.asSharedFlow()

    private val replyHolders = ConcurrentHashMap<String, RemoteInputActionHolder>()

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        if (enabled.isBlank()) return false
        val component = ComponentName(context, OmnixNotificationListenerService::class.java)
        val fullName = component.flattenToString()
        val shortName = component.flattenToShortString()
        return enabled.split(":").any { entry ->
            entry.equals(fullName, ignoreCase = true) ||
                entry.equals(shortName, ignoreCase = true)
        }
    }

    fun openNotificationListenerSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    internal fun publishEvent(
        event: IncomingCommEvent,
        replyHolder: RemoteInputActionHolder?
    ) {
        if (replyHolder != null) {
            replyHolders[event.id] = replyHolder
        }

        val current = _events.value
        val duplicateRecent = current.firstOrNull { existing ->
            existing.type == event.type &&
                existing.sender == event.sender &&
                existing.body == event.body &&
                (event.timestampMillis - existing.timestampMillis) < 5_000L
        }
        if (duplicateRecent != null) {
            if (replyHolder != null && duplicateRecent.id != event.id) {
                replyHolders[duplicateRecent.id] = replyHolder
            }
            return
        }

        val preservedSuggestion = current.firstOrNull { it.id == event.id }?.aiSuggestedReply
        val mergedEvent = if (preservedSuggestion != null && event.aiSuggestedReply == null) {
            event.copy(aiSuggestedReply = preservedSuggestion)
        } else {
            event
        }

        val updated = (listOf(mergedEvent) + current.filterNot { it.id == event.id }).take(MAX_EVENTS)
        _events.value = updated
        _newEventStream.tryEmit(mergedEvent)
    }

    fun setGeneratingReply(eventId: String, generating: Boolean) {
        _events.value = _events.value.map { item ->
            if (item.id == eventId) item.copy(isGeneratingReply = generating) else item
        }
    }

    fun updateSuggestedReply(eventId: String, reply: String?) {
        _events.value = _events.value.map { item ->
            if (item.id == eventId) {
                item.copy(
                    aiSuggestedReply = reply,
                    isGeneratingReply = false
                )
            } else {
                item
            }
        }
    }

    fun sendDirectReply(context: Context, eventId: String, replyText: String): Boolean {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) return false
        val holder = replyHolders[eventId] ?: return false
        return try {
            val localIntent = Intent()
            val bundle = Bundle()
            for (input in holder.remoteInputs) {
                bundle.putCharSequence(input.resultKey, cleanReply)
            }
            RemoteInput.addResultsToIntent(holder.remoteInputs, localIntent, bundle)
            holder.pendingIntent.send(context, 0, localIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearEvents() {
        replyHolders.clear()
        _events.value = emptyList()
    }
}

class OmnixNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: Bundle.EMPTY
        val rawTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val rawBody = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val sender = rawTitle.trim()
        val body = rawBody.trim()
        if (sender.isBlank() && body.isBlank()) return

        val replyAction = findReplyAction(notification)
        val commType = classifyNotification(pkg, notification, sender, body, replyAction != null)
            ?: return

        val appName = resolveAppName(pkg)
        val eventId = "${pkg}:${sbn.id}:${sender.take(32)}"
        val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        val event = IncomingCommEvent(
            id = eventId,
            type = commType,
            sender = sender.ifBlank { appName },
            body = body,
            appName = appName,
            packageName = pkg,
            timestampMillis = timestamp,
            canDirectReply = replyAction != null
        )
        IncomingCommBus.publishEvent(event, replyAction)
    }

    private fun findReplyAction(notification: Notification): RemoteInputActionHolder? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs
            val intent = action.actionIntent
            if (inputs != null && inputs.isNotEmpty() && intent != null) {
                return RemoteInputActionHolder(
                    pendingIntent = intent,
                    remoteInputs = inputs
                )
            }
        }
        return null
    }

    private fun classifyNotification(
        packageName: String,
        notification: Notification,
        sender: String,
        body: String,
        hasRemoteInput: Boolean
    ): IncomingCommType? {
        val category = notification.category
        val pkgLower = packageName.lowercase()
        val combinedLower = "$sender $body".lowercase()

        if (category == Notification.CATEGORY_CALL ||
            combinedLower.contains("incoming call") ||
            combinedLower.contains("missed call") ||
            combinedLower.contains("voice call") ||
            combinedLower.contains("video call") ||
            (pkgLower.contains("dialer") || pkgLower.contains("incallui") || pkgLower.contains("telecom"))
        ) {
            return IncomingCommType.CALL
        }

        val isMessagingPackage = pkgLower.contains("messaging") ||
            pkgLower.contains("mms") ||
            pkgLower.contains("sms") ||
            pkgLower.contains("whatsapp") ||
            pkgLower.contains("telegram") ||
            pkgLower.contains("signal") ||
            pkgLower.contains("orca") ||
            pkgLower.contains("viber") ||
            pkgLower.contains("instagram")

        if (category == Notification.CATEGORY_MESSAGE || hasRemoteInput || isMessagingPackage) {
            return IncomingCommType.MESSAGE
        }

        return null
    }

    private fun resolveAppName(packageName: String): String {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
