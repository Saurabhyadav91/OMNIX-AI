package com.example.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AppLanguage
import com.example.data.preferences.DEFAULT_WAKE_PHRASE
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "OmnixWakeWordService"

enum class WakeWordRuntimeState {
    STOPPED,
    ACTIVE_ON_DEVICE,
    UNAVAILABLE_NO_OFFLINE_ENGINE,
    UNAVAILABLE_NO_MIC_PERMISSION,
    ERROR
}

data class WakeWordCapabilityReport(
    val onDeviceRecognizerSupported: Boolean,
    val hasMicPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val trueDspAlwaysOnAvailable: Boolean = false // Restricted to privileged OEM / system apps
)

data class WakePhraseDetectionEvent(
    val wakePhrase: String,
    val trailingCommand: String
)

object WakePhraseMatcher {

    fun matchAndExtract(transcript: String, configuredPhrase: String): WakePhraseDetectionEvent? {
        val trimmed = transcript.trim()
        if (trimmed.isBlank()) return null

        val candidates = buildList {
            if (configuredPhrase.isNotBlank()) add(configuredPhrase.trim())
            add("Hey OMNIX")
            add("OMNIX")
            add("Namaste OMNIX")
            add("नमस्ते OMNIX")
            add("हे ओमनिक्स")
            add("ओमनिक्स")
        }.distinct()

        val normalizedInput = trimmed.lowercase().replace(Regex("""[,.:;!?]+"""), " ").trim()
        for (phrase in candidates) {
            val normPhrase = phrase.lowercase().replace(Regex("""[,.:;!?]+"""), " ").trim()
            if (normPhrase.isBlank()) continue
            if (normalizedInput == normPhrase) {
                return WakePhraseDetectionEvent(wakePhrase = phrase, trailingCommand = "")
            }
            if (normalizedInput.startsWith("$normPhrase ")) {
                val remainder = normalizedInput.removePrefix(normPhrase).trim()
                return WakePhraseDetectionEvent(wakePhrase = phrase, trailingCommand = remainder)
            }
        }
        return null
    }
}

object OmnixWakeWordBus {
    private val _runtimeState = MutableStateFlow(WakeWordRuntimeState.STOPPED)
    val runtimeState: StateFlow<WakeWordRuntimeState> = _runtimeState.asStateFlow()

    private val _detections = MutableSharedFlow<WakePhraseDetectionEvent>(extraBufferCapacity = 4)
    val detections: SharedFlow<WakePhraseDetectionEvent> = _detections.asSharedFlow()

    fun updateState(state: WakeWordRuntimeState) {
        _runtimeState.value = state
    }

    fun emitDetection(event: WakePhraseDetectionEvent) {
        _detections.tryEmit(event)
    }
}

object OmnixWakeWordCapabilities {
    fun inspect(context: Context): WakeWordCapabilityReport {
        val onDeviceSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && pm != null) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
        return WakeWordCapabilityReport(
            onDeviceRecognizerSupported = onDeviceSupported,
            hasMicPermission = micGranted,
            hasNotificationPermission = notifGranted,
            ignoringBatteryOptimizations = batteryUnrestricted,
            trueDspAlwaysOnAvailable = false
        )
    }

    fun startForegroundWakeService(
        context: Context,
        wakePhrase: String,
        language: AppLanguage
    ): WakeWordRuntimeState {
        val report = inspect(context)
        if (!report.hasMicPermission) {
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.UNAVAILABLE_NO_MIC_PERMISSION)
            return WakeWordRuntimeState.UNAVAILABLE_NO_MIC_PERMISSION
        }
        if (!report.onDeviceRecognizerSupported) {
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.UNAVAILABLE_NO_OFFLINE_ENGINE)
            return WakeWordRuntimeState.UNAVAILABLE_NO_OFFLINE_ENGINE
        }
        val intent = Intent(context, OmnixWakeWordService::class.java).apply {
            action = OmnixWakeWordService.ACTION_START
            putExtra(OmnixWakeWordService.EXTRA_WAKE_PHRASE, wakePhrase)
            putExtra(OmnixWakeWordService.EXTRA_LANGUAGE_CODE, language.speechLocaleTag)
        }
        ContextCompat.startForegroundService(context, intent)
        return WakeWordRuntimeState.ACTIVE_ON_DEVICE
    }

    fun stopForegroundWakeService(context: Context) {
        val intent = Intent(context, OmnixWakeWordService::class.java).apply {
            action = OmnixWakeWordService.ACTION_STOP
        }
        try {
            context.stopService(intent)
        } catch (_: Exception) {
        }
        OmnixWakeWordBus.updateState(WakeWordRuntimeState.STOPPED)
    }
}

/**
 * Genuine, transparent Android 12+ On-Device Foreground Wake-Phrase Listener.
 * - Uses SpeechRecognizer.createOnDeviceSpeechRecognizer strictly offline (zero cloud audio upload).
 * - Displays an explicit persistent Microphone Active notification with a one-tap Stop button.
 * - Fails cleanly to Unavailable on Android < 12 or devices lacking an offline speech model.
 */
class OmnixWakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var configuredPhrase: String = DEFAULT_WAKE_PHRASE
    private var speechLocaleTag: String = "en-US"
    private var isStopped = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAndTeardown()
            return START_NOT_STICKY
        }

        configuredPhrase = intent?.getStringExtra(EXTRA_WAKE_PHRASE)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_WAKE_PHRASE
        speechLocaleTag = intent?.getStringExtra(EXTRA_LANGUAGE_CODE)?.takeIf { it.isNotBlank() }
            ?: "en-US"

        val report = OmnixWakeWordCapabilities.inspect(this)
        if (!report.hasMicPermission) {
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.UNAVAILABLE_NO_MIC_PERMISSION)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!report.onDeviceRecognizerSupported || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.UNAVAILABLE_NO_OFFLINE_ENGINE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildForegroundNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Foreground microphone service start blocked by OS", e)
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.ERROR)
            stopSelf()
            return START_NOT_STICKY
        }

        isStopped = false
        OmnixWakeWordBus.updateState(WakeWordRuntimeState.ACTIVE_ON_DEVICE)
        scheduleNextCycle(delayMs = 150L)
        return START_NOT_STICKY
    }

    private fun scheduleNextCycle(delayMs: Long) {
        if (isStopped) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startOnDeviceCycle() }, delayMs)
    }

    private fun startOnDeviceCycle() {
        if (isStopped || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        destroyRecognizerOnly()
        try {
            val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    if (isStopped) return
                    val backoff = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1600L
                        SpeechRecognizer.ERROR_AUDIO -> 2000L
                        else -> 800L
                    }
                    scheduleNextCycle(backoff)
                }

                override fun onResults(results: Bundle?) {
                    if (isStopped) return
                    val transcripts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val matched = transcripts.firstNotNullOfOrNull { candidate ->
                        WakePhraseMatcher.matchAndExtract(candidate, configuredPhrase)
                    }
                    if (matched != null) {
                        OmnixWakeWordBus.emitDetection(matched)
                        val launchIntent = Intent(this@OmnixWakeWordService, MainActivity::class.java).apply {
                            putExtra(MainActivity.EXTRA_OMNIX_ROUTE, "voice")
                            if (matched.trailingCommand.isNotBlank()) {
                                putExtra(MainActivity.EXTRA_VOICE_PROMPT, matched.trailingCommand)
                            }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        try {
                            startActivity(launchIntent)
                        } catch (e: Exception) {
                            Log.w(TAG, "Unable to bring OMNIX foreground activity from wake event", e)
                        }
                        scheduleNextCycle(2200L)
                    } else {
                        scheduleNextCycle(700L)
                    }
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start on-device wake listener", e)
            OmnixWakeWordBus.updateState(WakeWordRuntimeState.ERROR)
            stopAndTeardown()
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "OMNIX On-Device Wake Mic",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Visible notification while on-device foreground wake phrase mode is active"
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    private fun buildForegroundNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_omnix)
        .setContentTitle("OMNIX Mic Active — On-Device Wake")
        .setContentText("Listening offline for \"$configuredPhrase\". Tap Stop anytime.")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                7001,
                Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OMNIX_ROUTE, "voice")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            R.drawable.ic_stat_omnix,
            "Stop Mic",
            PendingIntent.getService(
                this,
                7002,
                Intent(this, OmnixWakeWordService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun destroyRecognizerOnly() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            recognizer = null
        }
    }

    private fun stopAndTeardown() {
        isStopped = true
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizerOnly()
        OmnixWakeWordBus.updateState(WakeWordRuntimeState.STOPPED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isStopped = true
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizerOnly()
        OmnixWakeWordBus.updateState(WakeWordRuntimeState.STOPPED)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.voice.ACTION_START_WAKE_WORD"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP_WAKE_WORD"
        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
        const val EXTRA_LANGUAGE_CODE = "extra_language_code"
        private const val CHANNEL_ID = "omnix_wake_mic_channel"
        private const val NOTIFICATION_ID = 9904
    }
}
