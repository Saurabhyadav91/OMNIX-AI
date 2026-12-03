package com.example.core

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.notifications.IncomingCommBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PhoneControlState(
    val flashlightOn: Boolean = false,
    val flashlightAvailable: Boolean = false,
    val mediaVolume: Int = 0,
    val mediaMaxVolume: Int = 15,
    val ringVolume: Int = 0,
    val ringMaxVolume: Int = 7,
    val isRingMuted: Boolean = false
)

sealed interface PhoneAiCommand {
    data class SetFlashlight(val enabled: Boolean) : PhoneAiCommand
    data object ToggleFlashlight : PhoneAiCommand
    data class AdjustMediaVolume(val raise: Boolean) : PhoneAiCommand
    data class SetRingMute(val muted: Boolean) : PhoneAiCommand
    data object OpenWifi : PhoneAiCommand
    data object OpenInternet : PhoneAiCommand
    data object OpenBluetooth : PhoneAiCommand
    data object OpenCamera : PhoneAiCommand
    data object OpenAlarm : PhoneAiCommand
    data object OpenDisplay : PhoneAiCommand
    data object OpenBattery : PhoneAiCommand
    data object OpenNotificationAccess : PhoneAiCommand
}

class PhoneControlHelper(context: Context) {

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val torchCameraId: String? = findTorchCameraId()

    private val _state = MutableStateFlow(readCurrentState(flashlightOn = false))
    val state: StateFlow<PhoneControlState> = _state.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _state.value = readCurrentState(flashlightOn = enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                _state.value = readCurrentState(flashlightOn = false)
            }
        }
    }

    init {
        try {
            if (torchCameraId != null) {
                cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            }
        } catch (_: Exception) {
        }
    }

    private fun findTorchCameraId(): String? {
        val cm = cameraManager ?: return null
        return try {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    fun refreshState() {
        _state.value = readCurrentState(flashlightOn = _state.value.flashlightOn)
    }

    private fun readCurrentState(flashlightOn: Boolean): PhoneControlState {
        val mediaVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val mediaMax = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
        val ringVol = audioManager?.getStreamVolume(AudioManager.STREAM_RING) ?: 0
        val ringMax = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: 7).coerceAtLeast(1)
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val muted = ringerMode != AudioManager.RINGER_MODE_NORMAL || ringVol == 0
        return PhoneControlState(
            flashlightOn = flashlightOn,
            flashlightAvailable = torchCameraId != null,
            mediaVolume = mediaVol,
            mediaMaxVolume = mediaMax,
            ringVolume = ringVol,
            ringMaxVolume = ringMax,
            isRingMuted = muted
        )
    }

    fun setFlashlight(enabled: Boolean): Boolean {
        val cm = cameraManager ?: return false
        val id = torchCameraId ?: return false
        return try {
            cm.setTorchMode(id, enabled)
            _state.value = readCurrentState(flashlightOn = enabled)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun toggleFlashlight(): Boolean {
        return setFlashlight(!_state.value.flashlightOn)
    }

    fun setMediaVolume(level: Int) {
        val am = audioManager ?: return
        val clamped = level.coerceIn(0, _state.value.mediaMaxVolume)
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
            refreshState()
        } catch (_: Exception) {
        }
    }

    fun adjustMediaVolume(raise: Boolean): Boolean {
        val am = audioManager ?: return false
        return try {
            val direction = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            refreshState()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setRingVolume(level: Int) {
        val am = audioManager ?: return
        val clamped = level.coerceIn(0, _state.value.ringMaxVolume)
        try {
            am.setStreamVolume(AudioManager.STREAM_RING, clamped, 0)
            refreshState()
        } catch (_: SecurityException) {
            openSoundSettings(appContext)
        } catch (_: Exception) {
        }
    }

    fun setRingMute(muted: Boolean): Boolean {
        val am = audioManager ?: return false
        return try {
            am.ringerMode = if (muted) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
            refreshState()
            true
        } catch (_: SecurityException) {
            openSoundSettings(appContext)
            false
        } catch (_: Exception) {
            false
        }
    }

    fun toggleRingMute(): Boolean {
        return setRingMute(!_state.value.isRingMuted)
    }

    fun executeCommand(command: PhoneAiCommand): Boolean {
        return when (command) {
            is PhoneAiCommand.SetFlashlight -> setFlashlight(command.enabled)
            PhoneAiCommand.ToggleFlashlight -> toggleFlashlight()
            is PhoneAiCommand.AdjustMediaVolume -> adjustMediaVolume(command.raise)
            is PhoneAiCommand.SetRingMute -> setRingMute(command.muted)
            PhoneAiCommand.OpenWifi -> openWifiPanel(appContext)
            PhoneAiCommand.OpenInternet -> openInternetPanel(appContext)
            PhoneAiCommand.OpenBluetooth -> openBluetoothSettings(appContext)
            PhoneAiCommand.OpenCamera -> openCamera(appContext)
            PhoneAiCommand.OpenAlarm -> openSetAlarm(appContext)
            PhoneAiCommand.OpenDisplay -> openDisplaySettings(appContext)
            PhoneAiCommand.OpenBattery -> openBatterySettings(appContext)
            PhoneAiCommand.OpenNotificationAccess -> IncomingCommBus.openNotificationListenerSettings(appContext)
        }
    }

    fun release() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    companion object {
        fun openWifiPanel(context: Context): Boolean {
            val intents = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Intent(Settings.Panel.ACTION_WIFI))
                }
                add(Intent(Settings.ACTION_WIFI_SETTINGS))
            }
            return launchFirstValid(context, intents)
        }

        fun openInternetPanel(context: Context): Boolean {
            val intents = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                }
                add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            }
            return launchFirstValid(context, intents)
        }

        fun openBluetoothSettings(context: Context): Boolean {
            return launchFirstValid(context, listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
        }

        fun openSoundSettings(context: Context): Boolean {
            val intents = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Intent(Settings.Panel.ACTION_VOLUME))
                }
                add(Intent(Settings.ACTION_SOUND_SETTINGS))
            }
            return launchFirstValid(context, intents)
        }

        fun openDisplaySettings(context: Context): Boolean {
            return launchFirstValid(context, listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS)))
        }

        fun openBatterySettings(context: Context): Boolean {
            return launchFirstValid(
                context,
                listOf(
                    Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                    Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                )
            )
        }

        fun openCamera(context: Context): Boolean {
            return launchFirstValid(
                context,
                listOf(
                    Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                    Intent("android.media.action.IMAGE_CAPTURE")
                )
            )
        }

        fun openSetAlarm(context: Context): Boolean {
            return launchFirstValid(
                context,
                listOf(
                    Intent(AlarmClock.ACTION_SHOW_ALARMS),
                    Intent(AlarmClock.ACTION_SET_ALARM)
                )
            )
        }

        private fun launchFirstValid(context: Context, intents: List<Intent>): Boolean {
            for (intent in intents) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return true
                } catch (_: Exception) {
                }
            }
            return false
        }

        fun detectCommand(prompt: String): PhoneAiCommand? {
            val lower = OfflineLocalEngine.stripWakePrefix(prompt).lowercase()
            if (lower.isBlank()) return null

            val isTurnOff = lower.contains("off") || lower.contains("band") || lower.contains("बंद") || lower.contains("disable")
            val isTurnOn = lower.contains("on") || lower.contains("chalu") || lower.contains("चालू") || lower.contains("enable") || lower.contains("start")

            return when {
                lower.contains("flashlight") || lower.contains("torch") || lower.contains("टॉर्च") || lower.contains("फ़्लैशलाइट") || lower.contains("फ्लैशलाइट") -> {
                    when {
                        isTurnOff -> PhoneAiCommand.SetFlashlight(false)
                        isTurnOn -> PhoneAiCommand.SetFlashlight(true)
                        else -> PhoneAiCommand.ToggleFlashlight
                    }
                }
                (lower.contains("volume") || lower.contains("awaz") || lower.contains("आवाज़") || lower.contains("sound")) &&
                    (lower.contains("up") || lower.contains("increase") || lower.contains("badha") || lower.contains("बढ़ा") || lower.contains("तेज़") || lower.contains("high")) ->
                    PhoneAiCommand.AdjustMediaVolume(raise = true)
                (lower.contains("volume") || lower.contains("awaz") || lower.contains("आवाज़") || lower.contains("sound")) &&
                    (lower.contains("down") || lower.contains("decrease") || lower.contains("kam") || lower.contains("कम") || lower.contains("low")) ->
                    PhoneAiCommand.AdjustMediaVolume(raise = false)
                lower.contains("unmute") || lower.contains("ring on") || lower.contains("अनम्यूट") ->
                    PhoneAiCommand.SetRingMute(false)
                lower.contains("mute") || lower.contains("silent") || lower.contains("म्यूट") || lower.contains("साइलेंट") ->
                    PhoneAiCommand.SetRingMute(true)
                lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाई-फ़ाई") || lower.contains("वाईफाई") ->
                    PhoneAiCommand.OpenWifi
                lower.contains("mobile data") || lower.contains("internet panel") || lower.contains("मोबाइल डेटा") ->
                    PhoneAiCommand.OpenInternet
                lower.contains("bluetooth") || lower.contains("ब्लूटूथ") ->
                    PhoneAiCommand.OpenBluetooth
                lower.contains("open camera") || lower.contains("launch camera") || lower.contains("कैमरा खोल") ->
                    PhoneAiCommand.OpenCamera
                lower.contains("alarm") || lower.contains("अलार्म") ->
                    PhoneAiCommand.OpenAlarm
                lower.contains("brightness") || lower.contains("display setting") || lower.contains("डिस्प्ले") ->
                    PhoneAiCommand.OpenDisplay
                lower.contains("battery") || lower.contains("बैटरी") ->
                    PhoneAiCommand.OpenBattery
                lower.contains("notification access") || lower.contains("incoming call setting") ->
                    PhoneAiCommand.OpenNotificationAccess
                else -> null
            }
        }

        fun describeCommandResult(
            command: PhoneAiCommand,
            succeeded: Boolean,
            language: AppLanguage
        ): String {
            val hi = language == AppLanguage.HINDI
            if (!succeeded) {
                return if (hi) {
                    "माफ़ करें, इस डिवाइस पर यह फ़ोन कंट्रोल क्रिया अभी उपलब्ध नहीं हो सकी।"
                } else {
                    "Sorry, that phone control action could not be completed on this device."
                }
            }
            return when (command) {
                is PhoneAiCommand.SetFlashlight -> if (hi) {
                    if (command.enabled) "फ़्लैशलाइट चालू कर दी गई है।" else "फ़्लैशलाइट बंद कर दी गई है।"
                } else {
                    if (command.enabled) "Flashlight turned ON." else "Flashlight turned OFF."
                }
                PhoneAiCommand.ToggleFlashlight ->
                    if (hi) "फ़्लैशलाइट टॉगल कर दी गई है।" else "Toggled flashlight."
                is PhoneAiCommand.AdjustMediaVolume -> if (hi) {
                    if (command.raise) "मीडिया वॉल्यूम बढ़ा दिया गया है।" else "मीडिया वॉल्यूम कम कर दिया गया है।"
                } else {
                    if (command.raise) "Media volume increased." else "Media volume decreased."
                }
                is PhoneAiCommand.SetRingMute -> if (hi) {
                    if (command.muted) "फ़ोन को वाइब्रेट/म्यूट मोड पर सेट कर दिया गया है।" else "रिंगर वॉल्यूम सामान्य कर दिया गया है।"
                } else {
                    if (command.muted) "Phone ringer set to vibrate/mute." else "Phone ringer unmuted to normal mode."
                }
                PhoneAiCommand.OpenWifi ->
                    if (hi) "वाई-फ़ाई कंट्रोल पैनल खोल दिया गया है।" else "Opened Wi-Fi control panel."
                PhoneAiCommand.OpenInternet ->
                    if (hi) "इंटरनेट / मोबाइल डेटा पैनल खोल दिया गया है।" else "Opened Internet & Mobile Data panel."
                PhoneAiCommand.OpenBluetooth ->
                    if (hi) "ब्लूटूथ सेटिंग्स खोल दी गई हैं।" else "Opened Bluetooth settings."
                PhoneAiCommand.OpenCamera ->
                    if (hi) "कैमरा ऐप खोल दिया गया है।" else "Opened Camera app."
                PhoneAiCommand.OpenAlarm ->
                    if (hi) "अलार्म ऐप खोल दिया गया है।" else "Opened Alarm & Clock."
                PhoneAiCommand.OpenDisplay ->
                    if (hi) "डिस्प्ले सेटिंग्स खोल दी गई हैं।" else "Opened Display settings."
                PhoneAiCommand.OpenBattery ->
                    if (hi) "बैटरी विवरण खोल दिया गया है।" else "Opened Battery settings."
                PhoneAiCommand.OpenNotificationAccess ->
                    if (hi) "इनकमिंग कॉल व मैसेज के लिए Notification Access सेटिंग्स खोल दी गई हैं।" else "Opened Notification Access settings for incoming calls & messages."
            }
        }
    }
}
