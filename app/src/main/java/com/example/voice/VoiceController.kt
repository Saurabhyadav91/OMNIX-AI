package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.core.AppLanguage
import com.example.data.preferences.VoiceStylePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

private const val TAG = "VoiceController"

data class VoiceOption(
    val name: String,
    val localeTag: String,
    val languageCode: String,
    val genderHint: String,
    val isCloudVoice: Boolean,
    val label: String
)

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isTtsFailed = false
    private var pendingUtterance: Triple<String, Long?, (() -> Unit)?>? = null
    private var activeUtteranceDoneCallback: Pair<String, (() -> Unit)>? = null

    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH
    private var currentSpeechRate: Float = 1.0f
    private var currentPitch: Float = 1.0f
    private var currentStylePreset: VoiceStylePreset = VoiceStylePreset.NATURAL
    private var currentSelectedVoiceName: String = ""
    private var currentVolume: Float = 1.0f

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceRms = MutableStateFlow(0f)
    val voiceRms: StateFlow<Float> = _voiceRms.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    isTtsFailed = false
                    refreshAvailableVoices()
                    applyTtsConfig()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            val callbackPair = activeUtteranceDoneCallback
                            if (callbackPair != null && callbackPair.first == utteranceId) {
                                activeUtteranceDoneCallback = null
                                mainHandler.post { callbackPair.second.invoke() }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            activeUtteranceDoneCallback = null
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            activeUtteranceDoneCallback = null
                        }
                    })
                    pendingUtterance?.let { (text, msgId, onDone) ->
                        pendingUtterance = null
                        speak(text, msgId, onDone = onDone)
                    }
                } else {
                    isTtsFailed = true
                    Log.w(TAG, "TextToSpeech initialization failed with status: $status")
                }
            }
        } catch (e: Exception) {
            isTtsFailed = true
            Log.e(TAG, "Failed to create TextToSpeech", e)
        }
    }

    private fun inferGenderHint(voice: Voice): String {
        val raw = (voice.name + " " + voice.features.orEmpty().joinToString(" ")).lowercase()
        return when {
            raw.contains("female") || raw.contains("-sfg") || raw.contains("-tpf") ||
                raw.contains("-inf-") || raw.contains("-eng-f") || raw.contains("wavenet-c") ||
                raw.contains("wavenet-e") || raw.contains("-iob") -> "Female"
            raw.contains("male") || raw.contains("-iom") || raw.contains("-tpm") ||
                raw.contains("-inm-") || raw.contains("-eng-m") || raw.contains("wavenet-b") ||
                raw.contains("wavenet-d") -> "Male"
            else -> "Neutral"
        }
    }

    private fun refreshAvailableVoices() {
        val engine = tts ?: return
        try {
            val allVoices = engine.voices.orEmpty()
                .sortedWith(
                    compareBy<Voice>(
                        {
                            when (it.locale?.language?.lowercase()) {
                                "hi" -> 0
                                "en" -> 1
                                else -> 2
                            }
                        },
                        { it.locale?.toLanguageTag().orEmpty() },
                        { it.name }
                    )
                )
                .take(28)
                .mapIndexed { idx, v ->
                    val tag = v.locale?.toLanguageTag().orEmpty()
                    val langCode = v.locale?.language.orEmpty().lowercase()
                    val langLabel = when (langCode) {
                        "hi" -> "हिन्दी"
                        "en" -> "EN"
                        else -> v.locale?.displayLanguage?.ifBlank { langCode.uppercase() } ?: "SYS"
                    }
                    val gender = inferGenderHint(v)
                    val quality = if (v.isNetworkConnectionRequired) "Cloud" else "Local"
                    VoiceOption(
                        name = v.name,
                        localeTag = tag,
                        languageCode = langCode,
                        genderHint = gender,
                        isCloudVoice = v.isNetworkConnectionRequired,
                        label = "$langLabel ($tag) • $gender #${idx + 1} • $quality"
                    )
                }
            _availableVoices.value = allVoices
        } catch (_: Exception) {
        }
    }

    fun updateSettings(
        language: AppLanguage,
        speechRate: Float,
        pitch: Float = currentPitch,
        stylePreset: VoiceStylePreset = currentStylePreset,
        selectedVoiceName: String = currentSelectedVoiceName,
        volume: Float = currentVolume
    ) {
        currentLanguage = language
        currentSpeechRate = speechRate.coerceIn(0.6f, 1.6f)
        currentPitch = pitch.coerceIn(0.7f, 1.4f)
        currentStylePreset = stylePreset
        currentSelectedVoiceName = selectedVoiceName
        currentVolume = volume.coerceIn(0f, 1f)
        applyTtsConfig()
    }

    private fun applyTtsConfig() {
        val engine = tts ?: return
        if (!isTtsReady) return
        try {
            val customVoice = if (currentSelectedVoiceName.isNotBlank()) {
                engine.voices?.firstOrNull { it.name == currentSelectedVoiceName }
            } else {
                val hint = currentStylePreset.preferFemaleHint
                if (hint != null) {
                    val targetLang = currentLanguage.code
                    engine.voices?.firstOrNull { v ->
                        v.locale?.language.equals(targetLang, ignoreCase = true) &&
                            !v.isNetworkConnectionRequired &&
                            inferGenderHint(v) == (if (hint) "Female" else "Male")
                    }
                } else null
            }

            if (customVoice != null) {
                engine.voice = customVoice
            } else {
                val result = engine.setLanguage(currentLanguage.ttsLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(AppLanguage.ENGLISH.ttsLocale)
                }
            }
            val effectiveRate = (currentSpeechRate * currentStylePreset.rateMultiplier).coerceIn(0.6f, 1.8f)
            val effectivePitch = (currentPitch * currentStylePreset.pitchMultiplier).coerceIn(0.65f, 1.55f)
            engine.setSpeechRate(effectiveRate)
            engine.setPitch(effectivePitch)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply TTS config", e)
        }
    }

    fun previewVoiceOption(
        voiceName: String,
        language: AppLanguage,
        onUnavailable: ((String) -> Unit)? = null
    ) {
        currentSelectedVoiceName = voiceName
        applyTtsConfig()
        val sample = if (language == AppLanguage.HINDI) {
            "नमस्ते, मैं OMNIX हूँ। आपकी चुनी हुई आवाज़ सक्रिय है।"
        } else {
            "Hello, I am OMNIX. This voice style is ready for hands-free assistance."
        }
        speak(sample, messageId = -2L, onUnavailable = onUnavailable)
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(appContext)
    }

    fun isBluetoothMicConnected(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        return try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            am.getDevices(AudioManager.GET_DEVICES_INPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun startListening(
        language: AppLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isSpeechRecognitionAvailable()) {
            val msg = if (language == AppLanguage.HINDI) {
                "इस डिवाइस पर स्पीच रिकग्निशन सेवा उपलब्ध नहीं है।"
            } else {
                "Speech recognition service is not available on this device."
            }
            onError(msg)
            return
        }

        // Barge-in interruption: stop active TTS before capturing mic
        stopSpeaking()
        stopListening()

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialTranscript.value = ""
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    _voiceRms.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _voiceRms.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceRms.value = 0f
                    _partialTranscript.value = ""
                    onError(mapSpeechError(error, language))
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _voiceRms.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _partialTranscript.value = ""
                    if (best.isNotEmpty()) {
                        onResult(best)
                    } else {
                        onError(
                            if (language == AppLanguage.HINDI) "कोई आवाज़ सुनाई नहीं दी।"
                            else "No speech detected. Please try again."
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _isListening.value = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _isListening.value = false
            onError(e.localizedMessage ?: "Failed to start voice input.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            _isListening.value = false
            _voiceRms.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun speak(
        text: String,
        messageId: Long? = null,
        onDone: (() -> Unit)? = null,
        onUnavailable: ((String) -> Unit)? = null
    ) {
        if (text.isBlank()) return
        if (isTtsFailed) {
            onUnavailable?.invoke(
                if (currentLanguage == AppLanguage.HINDI) {
                    "इस डिवाइस पर टेक्स्ट-टू-स्पीच इंजन उपलब्ध नहीं है।"
                } else {
                    "Text-to-Speech engine is unavailable on this device."
                }
            )
            return
        }
        val engine = tts
        if (engine == null || !isTtsReady) {
            pendingUtterance = Triple(text, messageId, onDone)
            return
        }
        applyTtsConfig()
        val cleanText = text
            .replace("**", "")
            .replace("##", "")
            .replace("`", "")
            .trim()
        val utteranceId = UUID.randomUUID().toString()
        activeUtteranceDoneCallback = if (onDone != null) (utteranceId to onDone) else null
        _speakingMessageId.value = messageId
        _isSpeaking.value = true
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
        }
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stopSpeaking() {
        pendingUtterance = null
        activeUtteranceDoneCallback = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _speakingMessageId.value = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private fun mapSpeechError(code: Int, language: AppLanguage): String {
        val isHi = language == AppLanguage.HINDI
        return when (code) {
            SpeechRecognizer.ERROR_AUDIO ->
                if (isHi) "ऑडियो रिकॉर्डिंग त्रुटि।" else "Audio recording error."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                if (isHi) "माइक्रोफ़ोन अनुमति आवश्यक है।" else "Microphone permission required."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                if (isHi) "स्पीच सेवा के लिए नेटवर्क त्रुटि।" else "Network error during speech recognition."
            SpeechRecognizer.ERROR_NO_MATCH ->
                if (isHi) "आवाज़ समझ नहीं आई, कृपया फिर बोलें।" else "Didn't catch that. Please try speaking again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                if (isHi) "कोई आवाज़ सुनाई नहीं दी।" else "No speech input detected."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                if (isHi) "वॉइस इंजन व्यस्त है, कृपया प्रतीक्षा करें।" else "Voice engine busy. Please try again."
            else ->
                if (isHi) "वॉइस इनपुट त्रुटि (कोड $code)।" else "Voice input error (code $code)."
        }
    }
}
