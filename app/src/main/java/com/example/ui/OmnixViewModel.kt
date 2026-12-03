package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleSignInResult
import com.example.core.AppLanguage
import com.example.core.CurrencyRatesSnapshot
import com.example.core.DeviceDiagnostics
import com.example.core.InstalledAppEntry
import com.example.core.NetworkMonitor
import com.example.core.OfflineActionIntent
import com.example.core.OfflineLocalEngine
import com.example.core.PendingSensitiveAction
import com.example.core.PhoneControlHelper
import com.example.core.PhoneControlState
import com.example.core.PhoneDiagnosticsAndApps
import com.example.core.SensitiveActionHelper
import com.example.core.SensitiveActionType
import com.example.core.UnitAndCurrencyConverter
import com.example.core.stringsFor
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ItemPriority
import com.example.data.local.MemoryCategory
import com.example.data.local.NoteReminderEntity
import com.example.data.local.OmnixDatabase
import com.example.data.local.UserMemoryEntity
import com.example.data.preferences.AccentPalette
import com.example.data.preferences.NetworkPreference
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.ResponseStyle
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.AiStudioTool
import com.example.data.repository.AppReleaseInfo
import com.example.data.repository.AppUpdateCheckResult
import com.example.data.repository.AppUpdateRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.MemoryRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.StreamChunkResult
import com.example.data.repository.WeatherRepository
import com.example.data.repository.WeatherSnapshot
import com.example.notifications.AssistantQuickNotification
import com.example.notifications.IncomingCommBus
import com.example.notifications.IncomingCommEvent
import com.example.notifications.IncomingCommType
import com.example.notifications.ReminderScheduler
import com.example.voice.VoiceController
import com.example.voice.VoiceOption
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val partialText: String) : ChatStreamState
    data class Error(val message: String, val failedPrompt: String) : ChatStreamState
}

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class Available(val release: AppReleaseInfo) : AppUpdateUiState
    data class UpToDate(val latestRelease: AppReleaseInfo?) : AppUpdateUiState
    data object NoReleasesYet : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

sealed interface WeatherUiState {
    data object Idle : WeatherUiState
    data object Loading : WeatherUiState
    data class Success(val snapshot: WeatherSnapshot) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface AiStudioUiState {
    data object Idle : AiStudioUiState
    data object Running : AiStudioUiState
    data class ResultReady(val output: String) : AiStudioUiState
    data class Error(val message: String) : AiStudioUiState
}

data class PendingSensitiveMemoryDraft(
    val title: String,
    val content: String,
    val category: MemoryCategory
)

class OmnixViewModel(application: Application) : AndroidViewModel(application) {

    private val db = OmnixDatabase.getInstance(application)
    private val dao = db.omnixDao()
    private val settingsRepository = SettingsRepository(application)
    private val notesRepository = NotesRepository(dao)
    private val memoryRepository = MemoryRepository(dao)
    private val chatRepository = ChatRepository(dao)
    private val cloudSyncRepository = CloudSyncRepository(application)
    private val appUpdateRepository = AppUpdateRepository(application)
    private val weatherRepository = WeatherRepository()
    private val networkMonitor = NetworkMonitor(application)
    private val voiceController = VoiceController(application)
    private val phoneControlHelper = PhoneControlHelper(application)

    val settings: StateFlow<OmnixSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OmnixSettings()
        )

    val systemOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val isOnline: StateFlow<Boolean> = combine(
        networkMonitor.isOnline,
        settings
    ) { netAvailable, currentSettings ->
        when (currentSettings.networkPreference) {
            NetworkPreference.FORCE_OFFLINE -> false
            NetworkPreference.AUTO, NetworkPreference.FORCE_ONLINE -> netAvailable
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = networkMonitor.isOnline.value
    )

    val messages: StateFlow<List<ChatMessageEntity>> = chatRepository.messagesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val memories: StateFlow<List<UserMemoryEntity>> = memoryRepository.allMemories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allNotesAndReminders: StateFlow<List<NoteReminderEntity>> = notesRepository.allItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeReminders: StateFlow<List<NoteReminderEntity>> = notesRepository.activeReminders
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val notesOnly: StateFlow<List<NoteReminderEntity>> = notesRepository.notesOnly
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _chatStreamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val chatStreamState: StateFlow<ChatStreamState> = _chatStreamState.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceController.isListening
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val voiceRms: StateFlow<Float> = voiceController.voiceRms
    val isSpeaking: StateFlow<Boolean> = voiceController.isSpeaking
    val speakingMessageId: StateFlow<Long?> = voiceController.speakingMessageId
    val availableTtsVoices: StateFlow<List<VoiceOption>> = voiceController.availableVoices

    private val _ttsVolume = MutableStateFlow(1.0f)
    val ttsVolume: StateFlow<Float> = _ttsVolume.asStateFlow()

    private val _pendingSensitiveAction = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingSensitiveAction: StateFlow<PendingSensitiveAction?> = _pendingSensitiveAction.asStateFlow()

    private val _pendingSensitiveMemory = MutableStateFlow<PendingSensitiveMemoryDraft?>(null)
    val pendingSensitiveMemory: StateFlow<PendingSensitiveMemoryDraft?> = _pendingSensitiveMemory.asStateFlow()

    private val _updateUiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState.asStateFlow()

    private val _pendingUpdateDialog = MutableStateFlow<AppReleaseInfo?>(null)
    val pendingUpdateDialog: StateFlow<AppReleaseInfo?> = _pendingUpdateDialog.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private val _navigationEvent = MutableSharedFlow<String>()
    val navigationEvent: SharedFlow<String> = _navigationEvent.asSharedFlow()

    private val _continuousListenTrigger = MutableSharedFlow<Unit>()
    val continuousListenTrigger: SharedFlow<Unit> = _continuousListenTrigger.asSharedFlow()

    val phoneControlState: StateFlow<PhoneControlState> = phoneControlHelper.state
    val incomingEvents: StateFlow<List<IncomingCommEvent>> = IncomingCommBus.events

    private val _isNotificationAccessGranted = MutableStateFlow(
        IncomingCommBus.isNotificationListenerEnabled(application)
    )
    val isNotificationAccessGranted: StateFlow<Boolean> = _isNotificationAccessGranted.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(GoogleAuthHelper.currentFirebaseUser(application))
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _diagnostics = MutableStateFlow(PhoneDiagnosticsAndApps.readDiagnostics(application))
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Idle)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _currencyRates = MutableStateFlow(
        CurrencyRatesSnapshot(
            ratesFromUsd = UnitAndCurrencyConverter.fallbackUsdRates,
            isLiveNetwork = false,
            lastUpdatedLabel = "Offline baseline"
        )
    )
    val currencyRates: StateFlow<CurrencyRatesSnapshot> = _currencyRates.asStateFlow()

    private val _aiStudioState = MutableStateFlow<AiStudioUiState>(AiStudioUiState.Idle)
    val aiStudioState: StateFlow<AiStudioUiState> = _aiStudioState.asStateFlow()

    private val _chatSearchResults = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    val chatSearchResults: StateFlow<List<ChatMessageEntity>> = _chatSearchResults.asStateFlow()

    private var activeGenerationJob: Job? = null

    init {
        combine(settings, _ttsVolume) { current, vol ->
            voiceController.updateSettings(
                language = current.language,
                speechRate = current.ttsSpeechRate,
                selectedVoiceName = current.selectedTtsVoiceName,
                volume = vol
            )
            AssistantQuickNotification.sync(
                context = getApplication(),
                enabled = current.assistantNotificationEnabled,
                isHindi = current.language == AppLanguage.HINDI
            )
        }.launchIn(viewModelScope)

        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            if (initialSettings.autoCheckUpdates && networkMonitor.refresh()) {
                checkForUpdatesInternal(
                    isManual = false,
                    skippedTag = initialSettings.skippedUpdateTag
                )
            }
            _installedApps.value = PhoneDiagnosticsAndApps.loadLaunchableApps(getApplication())
        }

        IncomingCommBus.newEventStream
            .onEach { event ->
                val currentSettings = settings.value
                if (currentSettings.autoAnnounceIncoming) {
                    val announcement = if (currentSettings.language == AppLanguage.HINDI) {
                        if (event.type == IncomingCommType.CALL) {
                            "${event.sender} का कॉल आ रहा है।"
                        } else {
                            "${event.sender} का नया संदेश: ${event.body.take(120)}"
                        }
                    } else {
                        if (event.type == IncomingCommType.CALL) {
                            "Incoming call from ${event.sender}."
                        } else {
                            "New message from ${event.sender}: ${event.body.take(120)}"
                        }
                    }
                    voiceController.speak(announcement)
                }
            }
            .launchIn(viewModelScope)
    }

    fun refreshConnectivity(): Boolean {
        val online = networkMonitor.refresh()
        return online && settings.value.networkPreference != NetworkPreference.FORCE_OFFLINE
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun toggleLanguage() {
        val next = if (settings.value.language == AppLanguage.ENGLISH) {
            AppLanguage.HINDI
        } else {
            AppLanguage.ENGLISH
        }
        setLanguage(next)
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkTheme(isDark) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { settingsRepository.setAccentPalette(palette) }
    }

    fun setNetworkPreference(preference: NetworkPreference) {
        viewModelScope.launch { settingsRepository.setNetworkPreference(preference) }
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setContinuousVoiceMode(enabled) }
    }

    fun setSelectedTtsVoiceName(voiceName: String) {
        viewModelScope.launch { settingsRepository.setSelectedTtsVoiceName(voiceName) }
    }

    fun setTtsVolume(volume: Float) {
        _ttsVolume.value = volume.coerceIn(0f, 1f)
    }

    fun setAssistantNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAssistantNotificationEnabled(enabled) }
    }

    fun setCloudMemorySyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCloudMemorySyncEnabled(enabled)
            if (enabled) {
                val uid = _currentUser.value?.uid
                if (uid != null) {
                    syncLocalMemoriesToCloud(uid)
                }
            }
        }
    }

    fun setHasCompletedOnboarding(completed: Boolean) {
        viewModelScope.launch { settingsRepository.setHasCompletedOnboarding(completed) }
    }

    fun setUserPersonaNote(note: String) {
        viewModelScope.launch { settingsRepository.setUserPersonaNote(note) }
    }

    fun setAppShareUrl(url: String) {
        viewModelScope.launch { settingsRepository.setAppShareUrl(url) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoCheckUpdates(enabled) }
    }

    fun checkForUpdates(isManual: Boolean = true) {
        viewModelScope.launch {
            val currentSettings = settingsRepository.settingsFlow.first()
            checkForUpdatesInternal(
                isManual = isManual,
                skippedTag = currentSettings.skippedUpdateTag
            )
        }
    }

    private suspend fun checkForUpdatesInternal(isManual: Boolean, skippedTag: String) {
        if (_updateUiState.value is AppUpdateUiState.Checking) return
        _updateUiState.value = AppUpdateUiState.Checking
        when (val result = appUpdateRepository.checkForUpdates()) {
            is AppUpdateCheckResult.UpdateAvailable -> {
                _updateUiState.value = AppUpdateUiState.Available(result.release)
                if (isManual || result.release.tagName != skippedTag) {
                    _pendingUpdateDialog.value = result.release
                }
            }
            is AppUpdateCheckResult.UpToDate -> {
                _updateUiState.value = AppUpdateUiState.UpToDate(result.latestRelease)
            }
            is AppUpdateCheckResult.NoReleasesYet -> {
                _updateUiState.value = AppUpdateUiState.NoReleasesYet
            }
            is AppUpdateCheckResult.Error -> {
                _updateUiState.value = AppUpdateUiState.Error(result.message)
            }
        }
    }

    fun dismissUpdateDialog() {
        _pendingUpdateDialog.value = null
    }

    fun skipUpdateVersion(tagName: String) {
        _pendingUpdateDialog.value = null
        viewModelScope.launch { settingsRepository.setSkippedUpdateTag(tagName) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSpeakReplies(enabled) }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepository.setTtsSpeechRate(rate) }
    }

    fun setConfirmSensitiveActions(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setConfirmSensitiveActions(enabled) }
    }

    fun setProPreviewEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setProPreviewEnabled(enabled) }
    }

    fun setResponseStyle(style: ResponseStyle) {
        viewModelScope.launch { settingsRepository.setResponseStyle(style) }
    }

    fun attemptAutoSignIn(activityContext: Context) {
        if (_currentUser.value != null || _isAuthBusy.value) return
        viewModelScope.launch {
            val user = GoogleAuthHelper.attemptAutoSignIn(activityContext)
            if (user != null) {
                onUserSignedIn(user)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_isAuthBusy.value) return
        viewModelScope.launch {
            _isAuthBusy.value = true
            when (val res = GoogleAuthHelper.signInWithGoogle(activityContext)) {
                is GoogleSignInResult.Success -> {
                    onUserSignedIn(res.user)
                    val msg = if (settings.value.language == AppLanguage.HINDI) {
                        "Google से सफलतापूर्वक साइन इन हो गया।"
                    } else {
                        "Signed in with Google."
                    }
                    _toastEvent.emit(msg)
                }
                GoogleSignInResult.Cancelled -> Unit
                GoogleSignInResult.NoSavedAccounts -> {
                    _toastEvent.emit(
                        if (settings.value.language == AppLanguage.HINDI) {
                            "इस डिवाइस पर कोई Google खाता उपलब्ध नहीं है।"
                        } else {
                            "No Google accounts available on this device."
                        }
                    )
                }
                is GoogleSignInResult.Error -> {
                    _toastEvent.emit(res.message)
                }
            }
            _isAuthBusy.value = false
        }
    }

    private suspend fun onUserSignedIn(user: FirebaseUser) {
        _currentUser.value = user
        cloudSyncRepository.syncUserProfile(
            uid = user.uid,
            displayName = user.displayName ?: "OMNIX User",
            email = user.email,
            photoUrl = user.photoUrl?.toString(),
            language = settings.value.language
        )
        if (settings.value.cloudMemorySyncEnabled) {
            syncLocalMemoriesToCloud(user.uid)
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            GoogleAuthHelper.signOut(context)
            _currentUser.value = null
            settingsRepository.setCloudMemorySyncEnabled(false)
            _isAuthBusy.value = false
            _toastEvent.emit(
                if (settings.value.language == AppLanguage.HINDI) "साइन आउट हो गया।" else "Signed out."
            )
        }
    }

    private suspend fun syncLocalMemoriesToCloud(uid: String) {
        val list = memoryRepository.getMemoriesSnapshot()
        for (mem in list) {
            if (!mem.isSensitive) {
                val res = cloudSyncRepository.upsertCloudMemory(uid, mem)
                res.onSuccess { docId ->
                    if (!mem.syncToCloud || mem.cloudDocId != docId) {
                        memoryRepository.updateMemory(mem.copy(syncToCloud = true, cloudDocId = docId))
                    }
                }
            }
        }
    }

    fun sendChatMessage(
        rawPrompt: String,
        attachedBitmap: Bitmap? = null,
        attachedBytes: ByteArray? = null,
        attachedMimeType: String? = null,
        attachmentLabel: String = "",
        fromVoiceSession: Boolean = false
    ) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() && attachedBitmap == null && attachedBytes == null) return

        val currentSettings = settings.value
        val displayUserText = if (attachmentLabel.isNotBlank()) {
            val base = prompt.ifBlank { "Analyze attached $attachmentLabel" }
            "[$attachmentLabel]\n$base"
        } else {
            prompt
        }

        // 1. Hardware & System Phone Control (works offline & online)
        if (attachedBitmap == null && attachedBytes == null) {
            val phoneCmd = PhoneControlHelper.detectCommand(prompt)
            if (phoneCmd != null) {
                val ok = phoneControlHelper.executeCommand(phoneCmd)
                val reply = PhoneControlHelper.describeCommandResult(phoneCmd, ok, currentSettings.language)
                saveLocalPairAndOptionallySpeak(displayUserText, reply, fromVoiceSession)
                return
            }

            // 2. Offline Local Engine (Navigation, Math, Time, Diagnostics, Notes/Reminders, App Launcher)
            val currentDiag = PhoneDiagnosticsAndApps.readDiagnostics(getApplication())
            _diagnostics.value = currentDiag
            when (val localIntent = OfflineLocalEngine.matchLocalIntent(prompt, currentSettings.language, currentDiag)) {
                is OfflineActionIntent.OpenScreen -> {
                    saveLocalPairAndOptionallySpeak(displayUserText, localIntent.replyText, fromVoiceSession)
                    viewModelScope.launch { _navigationEvent.emit(localIntent.route) }
                    return
                }
                is OfflineActionIntent.CreateQuickNote -> {
                    createNoteOrReminder(
                        title = localIntent.title,
                        content = localIntent.content,
                        isReminder = localIntent.isReminder,
                        reminderAtMillis = if (localIntent.isReminder) System.currentTimeMillis() + 30 * 60_000L else null,
                        priority = ItemPriority.NORMAL
                    )
                    val ack = if (currentSettings.language == AppLanguage.HINDI) {
                        if (localIntent.isReminder) "रिमाइंडर सेव हो गया: ${localIntent.title}" else "नोट सेव हो गया: ${localIntent.title}"
                    } else {
                        if (localIntent.isReminder) "Saved reminder: ${localIntent.title}" else "Saved note: ${localIntent.title}"
                    }
                    saveLocalPairAndOptionallySpeak(displayUserText, ack, fromVoiceSession)
                    return
                }
                is OfflineActionIntent.LaunchApp -> {
                    val launchedApp = PhoneDiagnosticsAndApps.findAndLaunchAppByName(getApplication(), localIntent.query)
                    if (launchedApp != null) {
                        val ack = if (currentSettings.language == AppLanguage.HINDI) {
                            "${launchedApp.label} खोला जा रहा है।"
                        } else {
                            "Opening ${launchedApp.label}."
                        }
                        saveLocalPairAndOptionallySpeak(displayUserText, ack, fromVoiceSession)
                        return
                    }
                }
                is OfflineActionIntent.LocalReply -> {
                    saveLocalPairAndOptionallySpeak(displayUserText, localIntent.replyText, fromVoiceSession)
                    return
                }
                null -> Unit
            }

            // 3. Call / Message confirmation gate
            val detectedAction = SensitiveActionHelper.detectActionFromPrompt(prompt)
            if (detectedAction != null) {
                val reply = if (currentSettings.confirmSensitiveActions || detectedAction.phoneNumber.isBlank()) {
                    _pendingSensitiveAction.value = detectedAction
                    if (currentSettings.language == AppLanguage.HINDI) {
                        "कृपया आगे बढ़ने से पहले स्क्रीन पर दिखाए गए संवाद में इस कार्रवाई की पुष्टि करें।"
                    } else {
                        "Please confirm the action in the prompt before OMNIX opens your phone or messaging app."
                    }
                } else {
                    confirmSensitiveAction(
                        context = getApplication(),
                        type = detectedAction.type,
                        phoneNumber = detectedAction.phoneNumber,
                        messageBody = detectedAction.messageBody
                    )
                    if (currentSettings.language == AppLanguage.HINDI) {
                        "सिस्टम ऐप खोला जा रहा है।"
                    } else {
                        "Opening your system app."
                    }
                }
                saveLocalPairAndOptionallySpeak(displayUserText, reply, fromVoiceSession)
                return
            }
        }

        val effectiveOnline = refreshConnectivity()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            chatRepository.saveMessage("user", displayUserText, currentSettings.language)

            if (!effectiveOnline) {
                val offlineMsg = if (currentSettings.language == AppLanguage.HINDI) {
                    if (currentSettings.networkPreference == NetworkPreference.FORCE_OFFLINE) {
                        "OMNIX अभी ऑफ़लाइन मोड पर सेट है। क्लाउड AI उत्तर पाने के लिए सेटिंग्स में ऑटो/ऑनलाइन मोड चुनें।"
                    } else {
                        "डिवाइस ऑफ़लाइन है। क्लाउड AI और वेब विश्लेषण के लिए इंटरनेट कनेक्शन की आवश्यकता है।"
                    }
                } else {
                    if (currentSettings.networkPreference == NetworkPreference.FORCE_OFFLINE) {
                        "OMNIX is set to Offline Mode. Switch Network Mode to Auto or Online in Settings to query Gemini Cloud AI."
                    } else {
                        "Device is offline. An active internet connection is required for OMNIX cloud AI."
                    }
                }
                _chatStreamState.value = ChatStreamState.Error(offlineMsg, prompt)
                return@launch
            }

            _chatStreamState.value = ChatStreamState.Loading
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            settingsRepository.recordAiUsage(todayIso)
            val savedMemories = memoryRepository.getMemoriesSnapshot()

            if (attachedBitmap != null || attachedBytes != null) {
                val res = chatRepository.analyzeImageOrDocument(
                    prompt = prompt,
                    bitmap = attachedBitmap,
                    attachmentBytes = attachedBytes,
                    attachmentMimeType = attachedMimeType,
                    memories = savedMemories,
                    language = currentSettings.language
                )
                res.onSuccess { answer ->
                    val savedId = chatRepository.saveMessage("model", answer, currentSettings.language)
                    _chatStreamState.value = ChatStreamState.Idle
                    speakReplyIfNeeded(answer, savedId, fromVoiceSession)
                }.onFailure { err ->
                    _chatStreamState.value = ChatStreamState.Error(
                        err.localizedMessage ?: "Failed to analyze attachment.",
                        prompt
                    )
                }
                return@launch
            }

            chatRepository.streamAssistantReply(
                userPrompt = prompt,
                language = currentSettings.language,
                responseStyle = currentSettings.responseStyle,
                proPreviewEnabled = currentSettings.isProPreviewEnabled,
                memories = savedMemories,
                userPersonaNote = currentSettings.userPersonaNote
            ).collect { result ->
                when (result) {
                    is StreamChunkResult.Partial -> {
                        _chatStreamState.value = ChatStreamState.Streaming(result.accumulatedText)
                    }
                    is StreamChunkResult.Completed -> {
                        val savedId = chatRepository.saveMessage(
                            role = "model",
                            text = result.finalText,
                            language = currentSettings.language
                        )
                        _chatStreamState.value = ChatStreamState.Idle
                        speakReplyIfNeeded(result.finalText, savedId, fromVoiceSession)
                    }
                    is StreamChunkResult.Error -> {
                        _chatStreamState.value = ChatStreamState.Error(result.message, prompt)
                    }
                }
            }
        }
    }

    private fun saveLocalPairAndOptionallySpeak(
        userText: String,
        replyText: String,
        fromVoiceSession: Boolean
    ) {
        val currentLang = settings.value.language
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            chatRepository.saveMessage("user", userText, currentLang)
            val savedId = chatRepository.saveMessage("model", replyText, currentLang)
            _chatStreamState.value = ChatStreamState.Idle
            speakReplyIfNeeded(replyText, savedId, fromVoiceSession)
        }
    }

    private fun speakReplyIfNeeded(replyText: String, messageId: Long, fromVoiceSession: Boolean) {
        val current = settings.value
        val shouldSpeak = current.autoSpeakReplies || fromVoiceSession
        if (!shouldSpeak) return
        val onDone = if (fromVoiceSession && current.continuousVoiceMode) {
            { viewModelScope.launch { _continuousListenTrigger.emit(Unit) }; Unit }
        } else null
        voiceController.speak(
            text = replyText,
            messageId = messageId,
            onDone = onDone
        )
    }

    fun searchChatHistory(query: String) {
        viewModelScope.launch {
            _chatSearchResults.value = chatRepository.searchMessages(query)
        }
    }

    fun retryFailedPrompt(prompt: String) {
        _chatStreamState.value = ChatStreamState.Idle
        sendChatMessage(prompt)
    }

    fun dismissChatError() {
        if (_chatStreamState.value is ChatStreamState.Error) {
            _chatStreamState.value = ChatStreamState.Idle
        }
    }

    fun clearChatHistory() {
        activeGenerationJob?.cancel()
        _chatStreamState.value = ChatStreamState.Idle
        voiceController.stopSpeaking()
        viewModelScope.launch {
            chatRepository.clearHistory()
            _chatSearchResults.value = emptyList()
        }
    }

    fun startVoiceInput(onRecognized: (String) -> Unit) {
        val currentLang = settings.value.language
        voiceController.startListening(
            language = currentLang,
            onResult = { recognized -> onRecognized(recognized) },
            onError = { errorMsg -> viewModelScope.launch { _toastEvent.emit(errorMsg) } }
        )
    }

    fun stopVoiceInput() {
        voiceController.stopListening()
    }

    fun toggleSpeakMessage(message: ChatMessageEntity) {
        if (speakingMessageId.value == message.id && isSpeaking.value) {
            voiceController.stopSpeaking()
        } else {
            voiceController.speak(message.text, message.id) { unavailableMsg ->
                emitToast(unavailableMsg)
            }
        }
    }

    fun speakSampleVoice() {
        val lang = settings.value.language
        val sample = if (lang == AppLanguage.HINDI) {
            "नमस्ते, मैं OMNIX हूँ। एक बुद्धिमत्ता, हर संभावना।"
        } else {
            "Hello, I am OMNIX. One Intelligence, Every Possibility."
        }
        voiceController.speak(sample, messageId = -1L) { unavailableMsg ->
            emitToast(unavailableMsg)
        }
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    fun requestSaveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        isPinned: Boolean = false
    ) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        val cleanTitle = title.trim().ifBlank { cleanContent.take(40) }
        val sensitive = isLikelySensitiveContent("$cleanTitle $cleanContent")
        if (sensitive) {
            _pendingSensitiveMemory.value = PendingSensitiveMemoryDraft(cleanTitle, cleanContent, category)
        } else {
            saveMemoryConfirmed(cleanTitle, cleanContent, category, isPinned = isPinned, isSensitive = false)
        }
    }

    fun dismissSensitiveMemoryPrompt() {
        _pendingSensitiveMemory.value = null
    }

    fun confirmSensitiveMemorySave() {
        val draft = _pendingSensitiveMemory.value ?: return
        _pendingSensitiveMemory.value = null
        saveMemoryConfirmed(
            title = draft.title,
            content = draft.content,
            category = draft.category,
            isPinned = false,
            isSensitive = true
        )
    }

    private fun saveMemoryConfirmed(
        title: String,
        content: String,
        category: MemoryCategory,
        isPinned: Boolean,
        isSensitive: Boolean
    ) {
        viewModelScope.launch {
            val id = memoryRepository.addMemory(
                category = category,
                title = title,
                content = content,
                isPinned = isPinned,
                isSensitive = isSensitive
            )
            val uid = _currentUser.value?.uid
            if (uid != null && settings.value.cloudMemorySyncEnabled && !isSensitive) {
                val created = UserMemoryEntity(
                    id = id,
                    category = category.name,
                    title = title,
                    content = content,
                    isPinned = isPinned,
                    isSensitive = false
                )
                cloudSyncRepository.upsertCloudMemory(uid, created).onSuccess { docId ->
                    memoryRepository.updateMemory(created.copy(syncToCloud = true, cloudDocId = docId))
                }
            }
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "मेमोरी सेव हो गई।" else "Memory saved."
            )
        }
    }

    fun updateMemoryItem(memory: UserMemoryEntity) {
        viewModelScope.launch {
            memoryRepository.updateMemory(memory)
            val uid = _currentUser.value?.uid
            if (uid != null && settings.value.cloudMemorySyncEnabled && !memory.isSensitive) {
                cloudSyncRepository.upsertCloudMemory(uid, memory)
            }
        }
    }

    fun toggleMemoryPinned(memory: UserMemoryEntity) {
        updateMemoryItem(memory.copy(isPinned = !memory.isPinned))
    }

    fun deleteMemoryItem(memory: UserMemoryEntity) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(memory.id)
            val uid = _currentUser.value?.uid
            if (uid != null && memory.cloudDocId.isNotBlank()) {
                cloudSyncRepository.deleteCloudMemory(uid, memory.cloudDocId)
            }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            val existing = memoryRepository.getMemoriesSnapshot()
            memoryRepository.clearAllMemories()
            val uid = _currentUser.value?.uid
            if (uid != null) {
                existing.filter { it.cloudDocId.isNotBlank() }.forEach {
                    cloudSyncRepository.deleteCloudMemory(uid, it.cloudDocId)
                }
            }
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "सभी मेमोरी हटा दी गईं।" else "All memories cleared."
            )
        }
    }

    fun createNoteOrReminder(
        title: String,
        content: String,
        isReminder: Boolean,
        reminderAtMillis: Long?,
        priority: ItemPriority
    ) {
        if (title.isBlank() && content.isBlank()) return
        val resolvedTitle = title.ifBlank { content.trim().take(40) }
        viewModelScope.launch {
            val id = notesRepository.createItem(
                title = resolvedTitle,
                content = content,
                isReminder = isReminder,
                reminderAtMillis = reminderAtMillis,
                priority = priority
            )
            if (isReminder && reminderAtMillis != null) {
                ReminderScheduler.schedule(
                    context = getApplication(),
                    reminderId = id,
                    title = resolvedTitle,
                    content = content,
                    triggerAtMillis = reminderAtMillis
                )
            }
            val msg = if (settings.value.language == AppLanguage.HINDI) {
                if (isReminder) "रिमाइंडर लोकल मेमोरी में सेव किया गया।" else "नोट लोकल मेमोरी में सेव किया गया।"
            } else {
                if (isReminder) "Reminder saved locally." else "Note saved locally."
            }
            _toastEvent.emit(msg)
        }
    }

    fun updateNoteOrReminder(
        existing: NoteReminderEntity,
        title: String,
        content: String,
        isReminder: Boolean,
        reminderAtMillis: Long?,
        priority: ItemPriority
    ) {
        if (title.isBlank() && content.isBlank()) return
        val resolvedTitle = title.ifBlank { content.trim().take(40) }
        val updated = existing.copy(
            title = resolvedTitle,
            content = content.trim(),
            isReminder = isReminder,
            reminderAtMillis = if (isReminder) reminderAtMillis else null,
            priority = priority.name
        )
        viewModelScope.launch {
            notesRepository.updateItem(updated)
            if (updated.isReminder && !updated.isCompleted && updated.reminderAtMillis != null) {
                ReminderScheduler.schedule(
                    context = getApplication(),
                    reminderId = updated.id,
                    title = updated.title,
                    content = updated.content,
                    triggerAtMillis = updated.reminderAtMillis
                )
            } else {
                ReminderScheduler.cancel(getApplication(), updated.id)
            }
            val msg = if (settings.value.language == AppLanguage.HINDI) {
                if (isReminder) "रिमाइंडर अपडेट किया गया।" else "नोट अपडेट किया गया।"
            } else {
                if (isReminder) "Reminder updated." else "Note updated."
            }
            _toastEvent.emit(msg)
        }
    }

    fun saveAiReplyAsNote(text: String) {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(48) ?: "OMNIX Note"
        createNoteOrReminder(
            title = firstLine,
            content = text,
            isReminder = false,
            reminderAtMillis = null,
            priority = ItemPriority.NORMAL
        )
    }

    fun toggleNoteCompleted(item: NoteReminderEntity) {
        viewModelScope.launch {
            notesRepository.toggleCompleted(item)
            val nowCompleted = !item.isCompleted
            if (nowCompleted) {
                ReminderScheduler.cancel(getApplication(), item.id)
            } else if (item.isReminder && item.reminderAtMillis != null && item.reminderAtMillis > System.currentTimeMillis()) {
                ReminderScheduler.schedule(
                    context = getApplication(),
                    reminderId = item.id,
                    title = item.title,
                    content = item.content,
                    triggerAtMillis = item.reminderAtMillis
                )
            }
        }
    }

    fun deleteNoteItem(id: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancel(getApplication(), id)
            notesRepository.deleteItem(id)
        }
    }

    fun requestSensitiveAction(action: PendingSensitiveAction) {
        _pendingSensitiveAction.value = action
    }

    fun dismissSensitiveAction() {
        _pendingSensitiveAction.value = null
    }

    fun confirmSensitiveAction(
        context: Context,
        type: SensitiveActionType,
        phoneNumber: String,
        messageBody: String
    ) {
        _pendingSensitiveAction.value = null
        val launched = when (type) {
            SensitiveActionType.CALL -> SensitiveActionHelper.launchDialer(context, phoneNumber)
            SensitiveActionType.MESSAGE -> SensitiveActionHelper.launchMessaging(context, phoneNumber, messageBody)
            SensitiveActionType.WHATSAPP -> SensitiveActionHelper.launchWhatsAppShare(context, phoneNumber, messageBody)
        }
        if (!launched) {
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) {
                    "इस डिवाइस पर संबंधित सिस्टम ऐप उपलब्ध नहीं है।"
                } else {
                    "No compatible system app found for this action."
                }
            )
        }
    }

    fun setAutoAnnounceIncoming(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoAnnounceIncoming(enabled) }
    }

    fun refreshPhoneControlStatus() {
        _isNotificationAccessGranted.value =
            IncomingCommBus.isNotificationListenerEnabled(getApplication())
        phoneControlHelper.refreshState()
        _diagnostics.value = PhoneDiagnosticsAndApps.readDiagnostics(getApplication())
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = PhoneDiagnosticsAndApps.loadLaunchableApps(getApplication())
        }
    }

    fun launchInstalledApp(packageName: String) {
        if (!PhoneDiagnosticsAndApps.launchAppByPackage(getApplication(), packageName)) {
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "यह ऐप खोला नहीं जा सका।" else "Could not open app."
            )
        }
    }

    fun openNotificationAccessSettings() {
        IncomingCommBus.openNotificationListenerSettings(getApplication())
    }

    fun toggleFlashlight() {
        if (!phoneControlHelper.toggleFlashlight()) {
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) {
                    "इस डिवाइस पर फ़्लैशलाइट उपलब्ध नहीं है।"
                } else {
                    "Flashlight is not available on this device."
                }
            )
        }
    }

    fun setMediaVolume(level: Int) = phoneControlHelper.setMediaVolume(level)
    fun setRingVolume(level: Int) = phoneControlHelper.setRingVolume(level)
    fun toggleRingMute() { phoneControlHelper.toggleRingMute() }
    fun clearIncomingEvents() = IncomingCommBus.clearEvents()

    fun speakIncomingEvent(event: IncomingCommEvent) {
        val text = if (settings.value.language == AppLanguage.HINDI) {
            if (event.type == IncomingCommType.CALL) "${event.sender} का कॉल। ${event.body}"
            else "${event.sender} का संदेश: ${event.body}"
        } else {
            if (event.type == IncomingCommType.CALL) "Call from ${event.sender}. ${event.body}"
            else "Message from ${event.sender}: ${event.body}"
        }
        voiceController.speak(text) { unavailable -> emitToast(unavailable) }
    }

    fun generateAiReplyForEvent(eventId: String) {
        val target = incomingEvents.value.firstOrNull { it.id == eventId } ?: return
        val currentLang = settings.value.language
        if (!refreshConnectivity()) {
            emitToast(
                if (currentLang == AppLanguage.HINDI) "AI उत्तर के लिए इंटरनेट कनेक्शन आवश्यक है।"
                else "Internet connection is required for AI reply."
            )
            return
        }
        IncomingCommBus.setGeneratingReply(eventId, true)
        viewModelScope.launch {
            val prompt = if (target.type == IncomingCommType.CALL) {
                "Draft a short, polite SMS callback reply to an incoming/missed call from '${target.sender}'. Context: ${target.body}"
            } else {
                "Draft a short, natural reply to this incoming message on ${target.appName} from '${target.sender}': \"${target.body}\""
            }
            val result = chatRepository.generateSingleReply(prompt, currentLang)
            result.onSuccess { reply ->
                IncomingCommBus.updateSuggestedReply(eventId, reply)
            }.onFailure { err ->
                IncomingCommBus.setGeneratingReply(eventId, false)
                emitToast(err.localizedMessage ?: "Failed to generate AI reply")
            }
        }
    }

    fun sendIncomingReply(context: Context, eventId: String, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        val strings = stringsFor(settings.value.language)
        if (IncomingCommBus.sendDirectReply(context, eventId, clean)) {
            emitToast(strings.replySentSuccess)
        } else {
            val target = incomingEvents.value.firstOrNull { it.id == eventId }
            val digitOnly = target?.sender?.filter { it.isDigit() || it == '+' }.orEmpty()
            SensitiveActionHelper.launchMessaging(context, digitOnly, clean)
            emitToast(strings.replyFallbackOpened)
        }
    }

    fun generateAiMessageDraft(
        topic: String,
        recipientName: String,
        onDraftReady: (String) -> Unit
    ) {
        val currentLang = settings.value.language
        if (!refreshConnectivity()) {
            emitToast(
                if (currentLang == AppLanguage.HINDI) "AI ड्राफ्ट के लिए इंटरनेट कनेक्शन आवश्यक है।"
                else "Internet connection is required for AI drafting."
            )
            onDraftReady("")
            return
        }
        viewModelScope.launch {
            val prompt = buildString {
                append("Write a concise, polite personal message")
                if (recipientName.isNotBlank()) append(" to $recipientName")
                append(" about: $topic")
            }
            val result = chatRepository.generateSingleReply(prompt, currentLang)
            result.onSuccess { draft -> onDraftReady(draft) }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to draft message")
                    onDraftReady("")
                }
        }
    }

    fun requestCallNumber(phoneNumber: String) {
        val clean = phoneNumber.trim()
        if (settings.value.confirmSensitiveActions || clean.isEmpty()) {
            requestSensitiveAction(PendingSensitiveAction(type = SensitiveActionType.CALL, phoneNumber = clean))
        } else {
            SensitiveActionHelper.launchDialer(getApplication(), clean)
        }
    }

    fun requestSendMessage(
        phoneNumber: String,
        messageBody: String,
        viaWhatsApp: Boolean = false
    ) {
        val cleanPhone = phoneNumber.trim()
        val cleanBody = messageBody.trim()
        val type = if (viaWhatsApp) SensitiveActionType.WHATSAPP else SensitiveActionType.MESSAGE
        if (settings.value.confirmSensitiveActions || cleanPhone.isEmpty()) {
            requestSensitiveAction(
                PendingSensitiveAction(type = type, phoneNumber = cleanPhone, messageBody = cleanBody)
            )
        } else {
            if (viaWhatsApp) {
                SensitiveActionHelper.launchWhatsAppShare(getApplication(), cleanPhone, cleanBody)
            } else {
                SensitiveActionHelper.launchMessaging(getApplication(), cleanPhone, cleanBody)
            }
        }
    }

    fun fetchWeather(cityQuery: String) {
        if (!refreshConnectivity()) {
            _weatherState.value = WeatherUiState.Error(
                if (settings.value.language == AppLanguage.HINDI) "लाइव मौसम के लिए इंटरनेट आवश्यक है।"
                else "Internet connection is required for live weather."
            )
            return
        }
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            weatherRepository.fetchWeatherForCity(cityQuery)
                .onSuccess { _weatherState.value = WeatherUiState.Success(it) }
                .onFailure { err ->
                    _weatherState.value = WeatherUiState.Error(err.localizedMessage ?: "Weather lookup failed.")
                }
        }
    }

    fun refreshCurrencyRates() {
        if (!refreshConnectivity()) {
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "ऑफ़लाइन बेसलाइन दरें उपयोग की जा रही हैं।"
                else "Using offline baseline exchange rates."
            )
            return
        }
        viewModelScope.launch {
            _currencyRates.value = UnitAndCurrencyConverter.fetchLiveUsdRates()
        }
    }

    fun runAiStudioTool(
        tool: AiStudioTool,
        inputText: String,
        targetLanguageLabel: String,
        bitmap: Bitmap? = null,
        attachmentBytes: ByteArray? = null,
        attachmentMimeType: String? = null
    ) {
        if (!refreshConnectivity()) {
            _aiStudioState.value = AiStudioUiState.Error(
                if (settings.value.language == AppLanguage.HINDI) "AI स्टूडियो के लिए इंटरनेट आवश्यक है।"
                else "Internet connection is required for AI Studio tools."
            )
            return
        }
        viewModelScope.launch {
            _aiStudioState.value = AiStudioUiState.Running
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            settingsRepository.recordAiUsage(todayIso)
            val result = chatRepository.runAiStudioTool(
                tool = tool,
                inputText = inputText,
                targetLanguageLabel = targetLanguageLabel,
                bitmap = bitmap,
                attachmentBytes = attachmentBytes,
                attachmentMimeType = attachmentMimeType,
                language = settings.value.language
            )
            result.onSuccess { _aiStudioState.value = AiStudioUiState.ResultReady(it) }
                .onFailure { _aiStudioState.value = AiStudioUiState.Error(it.localizedMessage ?: "AI tool error") }
        }
    }

    suspend fun exportAllUserDataJson(): String {
        val chatList = dao.getAllChatMessagesOnce()
        val notesList = notesRepository.allItems.first()
        val memList = memoryRepository.getMemoriesSnapshot()
        val root = JSONObject().apply {
            put("app", "OMNIX")
            put("exportedAt", System.currentTimeMillis())
            put("language", settings.value.language.code)
            put("memories", JSONArray().apply {
                memList.forEach { m ->
                    put(JSONObject().apply {
                        put("category", m.category)
                        put("title", m.title)
                        put("content", m.content)
                        put("pinned", m.isPinned)
                        put("sensitive", m.isSensitive)
                    })
                }
            })
            put("notesAndReminders", JSONArray().apply {
                notesList.forEach { n ->
                    put(JSONObject().apply {
                        put("title", n.title)
                        put("content", n.content)
                        put("isReminder", n.isReminder)
                        put("isCompleted", n.isCompleted)
                        put("priority", n.priority)
                    })
                }
            })
            put("chatMessages", JSONArray().apply {
                chatList.forEach { c ->
                    put(JSONObject().apply {
                        put("role", c.role)
                        put("text", c.text)
                        put("timestampMillis", c.timestampMillis)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun deleteAllLocalAndCloudData() {
        viewModelScope.launch {
            activeGenerationJob?.cancel()
            voiceController.stopSpeaking()
            chatRepository.clearHistory()
            memoryRepository.clearAllMemories()
            allNotesAndReminders.value.forEach { item ->
                ReminderScheduler.cancel(getApplication(), item.id)
                notesRepository.deleteItem(item.id)
            }
            settingsRepository.setUserPersonaNote("")
            val uid = _currentUser.value?.uid
            if (uid != null) {
                cloudSyncRepository.deleteAllUserCloudData(uid)
            }
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "सभी लोकल और क्लाउड डेटा मिटा दिया गया।"
                else "All local and synced cloud data deleted."
            )
        }
    }

    fun emitToast(message: String) {
        viewModelScope.launch { _toastEvent.emit(message) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
        phoneControlHelper.release()
        networkMonitor.unregister()
    }

    companion object {
        fun isLikelySensitiveContent(text: String): Boolean {
            val lower = text.lowercase()
            val keywords = listOf(
                "password", "pin", "otp", "cvv", "aadhaar", "pan card", "passport",
                "bank account", "credit card", "debit card", "ssn", "secret", "पासवर्ड", "पिन", "बैंक"
            )
            return keywords.any { lower.contains(it) }
        }
    }
}
