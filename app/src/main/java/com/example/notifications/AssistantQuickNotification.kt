package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object AssistantQuickNotification {
    private const val CHANNEL_ID = "omnix_quick_assistant"
    private const val NOTIFICATION_ID = 9901

    fun sync(context: Context, enabled: Boolean, isHindi: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!enabled) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isHindi) "OMNIX त्वरित शॉर्टकट" else "OMNIX Quick Shortcut",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent quick launch shortcut for Voice Ask and Phone Control"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val voiceIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(OmnixQuickTileService.EXTRA_OMNIX_ROUTE, "voice")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val voicePending = PendingIntent.getActivity(
            context,
            101,
            voiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val controlIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(OmnixQuickTileService.EXTRA_OMNIX_ROUTE, "control")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val controlPending = PendingIntent.getActivity(
            context,
            102,
            controlIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_omnix)
            .setContentTitle(if (isHindi) "OMNIX असिस्टेंट तैयार है" else "OMNIX Assistant Ready")
            .setContentText(if (isHindi) "वॉइस असिस्टेंट या फ़ोन कंट्रोल खोलने के लिए टैप करें" else "Tap to launch Voice Assistant or AI Phone Control")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(voicePending)
            .addAction(
                R.drawable.ic_stat_omnix,
                if (isHindi) "वॉइस पूछें" else "Voice Ask",
                voicePending
            )
            .addAction(
                R.drawable.ic_stat_omnix,
                if (isHindi) "कंट्रोल" else "Control",
                controlPending
            )
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }
}
