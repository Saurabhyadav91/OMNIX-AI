package com.example.ui

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleSignInResult
import com.example.billing.PlayBillingManager
import com.example.billing.PlayBillingUiState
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
import com.example.data.preferences.QuotaPolicy
import com.example.data.preferences.ResponseStyle
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.SubscriptionTier
import com.example.data.preferences.VoiceStylePreset
import com.example.data.repository.AiStudioTool
import com.example.data.repository.AppReleaseInfo
import com.example.data.repository.AppUpdateCheckResult
import com.example.data.repository.AppUpdateRepository
import com.example.data.repository.BackendHealthInfo
import com.example.data.repository.BackendUrlValidator
import com.example.data.repository.ChatRepository
import com.example.data.repository.CloudMemoryItem
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.FirebaseConfigDiagnostics
import com.example.data.repository.FirebaseConfigStatus
import com.example.data.repository.MemoryConflictResolver
import com.example.data.repository.MemoryRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.OmnixBackendClient
import com.example.data.repository.RemoteMemorySnapshot
import com.example.data.repository.StreamChunkResult
import com.example.data.repository.WeatherRepository
import com.example.data.repository.WeatherSnapshot
import com.example.notifications.AssistantQuickNotification
import com.example.notifications.IncomingCommBus
import com.example.notifications.IncomingCommEvent
import com.example.notifications.IncomingCommType
import com.example.notifications.ReminderScheduler
import com.example.voice.OmnixWakeWordBus
import com.example.voice.OmnixWakeWordCapabilities
import com.example.voice.VoiceController
import com.example.voice.VoiceOption
import com.example.voice.WakeWordCapabilityReport
import com.example.voice.WakeWordRuntimeState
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

sealed interface BackendHealthUiState {
    data object Idle : BackendHealthUiState
    data object Checking : BackendHealthUiState
    data class Healthy(val info: BackendHealthInfo) : BackendHealthUiState
    data class Error(val message: String) : BackendHealthUiState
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
    private val backendClient = OmnixBackendClient()
    private val appUpdateRepository = AppUpdateRepository(application)
    private val weatherRepository = WeatherRepository()
    private val networkMonitor = NetworkMonitor(application)
    private val voiceController = VoiceController(application)
    private val phoneControlHelper = PhoneControlHelper(application)

    private val playBillingManager = PlayBillingManager(
        context = application,
        onPurchaseTokenReady = { productId, purchaseToken, onVerifiedAck ->
            verifyPurchaseWithBackend(productId, purchaseToken, onVerifiedAck)
        },
        onBillingStatusMessage = { msg -> emitToast(msg) }
    )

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
    val billingUiState: StateFlow<PlayBillingUiState> = playBillingManager.uiState
    val wakeRuntimeState: StateFlow<WakeWordRuntimeState> = OmnixWakeWordBus.runtimeState

    private val _wakeCapabilityReport = MutableStateFlow(OmnixWakeWordCapabilities.inspect(application))
    val wakeCapabilityReport: StateFlow<WakeWordCapabilityReport> = _wakeCapabilityReport.asStateFlow()

    private val _isBluetoothMicConnected = MutableStateFlow(voiceController.isBluetoothMicConnected())
    val isBluetoothMicConnected: StateFlow<Boolean> = _isBluetoothMicConnected.asStateFlow()

    private var lastAppCheckVerified: Boolean? = null

    private val _firebaseConfigStatus = MutableStateFlow(FirebaseConfigDiagnostics.inspect(application))
    val firebaseConfigStatus: StateFlow<FirebaseConfigStatus> = _firebaseConfigStatus.asStateFlow()

    private val _backendHealthState = MutableStateFlow<BackendHealthUiState>(BackendHealthUiState.Idle)
    val backendHealthState: StateFlow<BackendHealthUiState> = _backendHealthState.asStateFlow()

    private val _isSyncingMemories = MutableStateFlow(false)
    val isSyncingMemories: StateFlow<Boolean> = _isSyncingMemories.asStateFlow()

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
    private var cloudMemoryObserverJob: Job? = null

    init {
        combine(settings, _ttsVolume) { current, vol ->
            voiceController.updateSettings(
                language = current.language,
                speechRate = current.ttsSpeechRate,
                pitch = current.ttsPitch,
                stylePreset = current.voiceStylePreset,
                selectedVoiceName = current.selectedTtsVoiceName,
                volume = vol
            )
            AssistantQuickNotification.sync(
                context = getApplication(),
                enabled = current.assistantNotificationEnabled,
                isHindi = current.language == AppLanguage.HINDI
            )
        }.launchIn(viewModelScope)

        playBillingManager.startConnection()

        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            if (initialSettings.autoCheckUpdates && networkMonitor.refresh()) {
                checkForUpdatesInternal(
                    isManual = false,
                    skippedTag = initialSettings.skippedUpdateTag
                )
            }
            _installedApps.value = PhoneDiagnosticsAndApps.loadLaunchableApps(getApplication())

            val signedUser = _currentUser.value
            if (signedUser != null) {
                if (initialSettings.cloudMemorySyncEnabled) {
                    startCloudMemoryObserver(signedUser.uid)
                }
                if (initialSettings.useBackendGateway && BackendUrlValidator.normalizeAndValidate(initialSettings.backendBaseUrl).isSuccess) {
                    syncProfileAndEntitlements(quiet = true)
                }
            }
        }

        OmnixWakeWordBus.detections
            .onEach { detection ->
                if (detection.trailingCommand.isNotBlank()) {
                    sendChatMessage(
                        rawPrompt = detection.trailingCommand,
                        fromVoiceSession = true
                    )
                } else {
                    _navigationEvent.emit(OmnixRoutes.VOICE)
                    _continuousListenTrigger.emit(Unit)
                }
            }
            .launchIn(viewModelScope)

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

    fun setTtsPitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.setTtsPitch(pitch) }
    }

    fun setVoiceStylePreset(style: VoiceStylePreset) {
        viewModelScope.launch { settingsRepository.setVoiceStylePreset(style) }
    }

    fun previewVoice(voiceName: String = settings.value.selectedTtsVoiceName) {
        voiceController.previewVoiceOption(
            voiceName = voiceName,
            language = settings.value.language
        ) { unavailableMsg -> emitToast(unavailableMsg) }
    }

    fun setWakePhrase(phrase: String) {
        viewModelScope.launch {
            settingsRepository.setWakePhrase(phrase)
            if (settings.value.handsFreeWakeWordEnabled &&
                wakeRuntimeState.value == WakeWordRuntimeState.ACTIVE_ON_DEVICE
            ) {
                OmnixWakeWordCapabilities.startForegroundWakeService(
                    getApplication(),
                    phrase,
                    settings.value.language
                )
            }
        }
    }

    fun setHandsFreeWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            _wakeCapabilityReport.value = OmnixWakeWordCapabilities.inspect(getApplication())
            if (enabled) {
                val result = OmnixWakeWordCapabilities.startForegroundWakeService(
                    context = getApplication(),
                    wakePhrase = settings.value.wakePhrase,
                    language = settings.value.language
                )
                if (result == WakeWordRuntimeState.ACTIVE_ON_DEVICE) {
                    settingsRepository.setHandsFreeWakeWordEnabled(true)
                    emitToast(
                        if (settings.value.language == AppLanguage.HINDI) {
                            "ऑन-डिवाइस वेक वर्ड (${settings.value.wakePhrase}) सक्रिय हो गया।"
                        } else {
                            "On-device wake listener (${settings.value.wakePhrase}) started."
                        }
                    )
                } else {
                    settingsRepository.setHandsFreeWakeWordEnabled(false)
                    val errMsg = when (result) {
                        WakeWordRuntimeState.UNAVAILABLE_NO_MIC_PERMISSION ->
                            stringsFor(settings.value.language).micPermissionDenied
                        WakeWordRuntimeState.UNAVAILABLE_NO_OFFLINE_ENGINE ->
                            if (settings.value.language == AppLanguage.HINDI) {
                                "इस डिवाइस पर Android 12+ ऑफ़लाइन स्पीच पैक उपलब्ध नहीं है।"
                            } else {
                                "On-device offline speech engine is unavailable on this device (requires Android 12+ offline speech pack)."
                            }
                        else ->
                            if (settings.value.language == AppLanguage.HINDI) {
                                "वेक-वर्ड सेवा शुरू नहीं हो सकी।"
                            } else {
                                "Unable to start foreground wake-word listener."
                            }
                    }
                    emitToast(errMsg)
                }
            } else {
                OmnixWakeWordCapabilities.stopForegroundWakeService(getApplication())
                settingsRepository.setHandsFreeWakeWordEnabled(false)
            }
        }
    }

    fun openBatteryOptimizationSettings() {
        val ctx = getApplication<Application>()
        val candidates = listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        )
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        PhoneDiagnosticsAndApps.openAppPermissionsSettings(ctx)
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
            val uid = _currentUser.value?.uid
            if (enabled && uid != null) {
                startCloudMemoryObserver(uid)
                syncAllMemoriesNow()
            } else if (!enabled) {
                cloudMemoryObserverJob?.cancel()
                cloudMemoryObserverJob = null
            }
        }
    }

    fun setHasCompletedOnboarding(completed: Boolean) {
        viewModelScope.launch { settingsRepository.setHasCompletedOnboarding(completed) }
    }

    fun setUserPersonaNote(note: String) {
        viewModelScope.launch {
            settingsRepository.setUserPersonaNote(note)
            if (settings.value.useBackendGateway && _currentUser.value != null) {
                syncProfileAndEntitlements(quiet = true)
            }
        }
    }

    fun setBackendBaseUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.setBackendBaseUrl(url)
            _backendHealthState.value = BackendHealthUiState.Idle
        }
    }

    fun setUseBackendGateway(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val validated = BackendUrlValidator.normalizeAndValidate(settings.value.backendBaseUrl)
                if (validated.isFailure) {
                    emitToast(validated.exceptionOrNull()?.message ?: "Enter a valid HTTPS backend URL first.")
                    settingsRepository.setUseBackendGateway(false)
                    return@launch
                }
            }
            settingsRepository.setUseBackendGateway(enabled)
        }
    }

    fun testBackendConnection() {
        val rawUrl = settings.value.backendBaseUrl
        viewModelScope.launch {
            _backendHealthState.value = BackendHealthUiState.Checking
            backendClient.checkHealth(rawUrl)
                .onSuccess { info ->
                    _backendHealthState.value = BackendHealthUiState.Healthy(info)
                    emitToast("Backend connected (${info.aiModel}).")
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to connect to backend."
                    _backendHealthState.value = BackendHealthUiState.Error(msg)
                    emitToast(msg)
                }
        }
    }

    fun syncProfileAndEntitlements(quiet: Boolean = false) {
        viewModelScope.launch {
            val current = settings.value
            val urlCheck = BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl)
            if (urlCheck.isFailure) {
                if (!quiet) emitToast(urlCheck.exceptionOrNull()?.message ?: "Backend URL required.")
                return@launch
            }
            val token = backendClient.getFirebaseIdToken()
            if (token.isNullOrBlank()) {
                if (!quiet) {
                    emitToast(
                        if (current.language == AppLanguage.HINDI) {
                            "बैकएंड सिंक करने के लिए पहले Google से साइन इन करें।"
                        } else {
                            "Sign in with Google to authenticate with your FastAPI backend."
                        }
                    )
                }
                return@launch
            }
            val userName = _currentUser.value?.displayName ?: "OMNIX User"
            backendClient.syncProfile(
                rawBaseUrl = current.backendBaseUrl,
                idToken = token,
                displayName = userName,
                language = current.language,
                personaNote = current.userPersonaNote
            )
            backendClient.fetchEntitlements(current.backendBaseUrl, token)
                .onSuccess { ent ->
                    settingsRepository.updateVerifiedEntitlement(
                        tier = SubscriptionTier.fromCode(ent.tier),
                        dailyLimit = ent.dailyLimit,
                        usedToday = ent.usedToday
                    )
                    if (!quiet) {
                        emitToast("Synced profile & quota (${ent.tier.uppercase()}: ${ent.usedToday}/${ent.dailyLimit}).")
                    }
                }
                .onFailure { err ->
                    if (!quiet) emitToast(err.localizedMessage ?: "Backend sync failed.")
                }
            syncAllMemoriesNow()
        }
    }

    fun launchProSubscription(activity: Activity) {
        val urlCheck = BackendUrlValidator.normalizeAndValidate(settings.value.backendBaseUrl)
        if (urlCheck.isFailure || _currentUser.value == null) {
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) {
                    "Pro खरीद सत्यापन के लिए Google साइन-इन और HTTPS FastAPI बैकएंड आवश्यक है।"
                } else {
                    "Connect your HTTPS FastAPI backend and sign in with Google before purchasing Pro so receipts can be verified securely."
                }
            )
            return
        }
        playBillingManager.launchSubscriptionPurchase(activity)
    }

    fun restorePlayPurchases() {
        playBillingManager.restorePurchases()
    }

    private fun verifyPurchaseWithBackend(
        productId: String,
        purchaseToken: String,
        onVerifiedAck: () -> Unit
    ) {
        viewModelScope.launch {
            val current = settings.value
            val token = backendClient.getFirebaseIdToken()
            if (token.isNullOrBlank() || BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl).isFailure) {
                val msg = "Backend URL or Google sign-in missing — cannot verify Play purchase."
                playBillingManager.markVerificationFinished(false, msg)
                settingsRepository.resetEntitlementToFree()
                emitToast(msg)
                return@launch
            }
            backendClient.verifyPlayPurchase(
                rawBaseUrl = current.backendBaseUrl,
                idToken = token,
                productId = productId,
                purchaseToken = purchaseToken
            ).onSuccess { res ->
                if (res.verified) {
                    onVerifiedAck()
                    settingsRepository.updateVerifiedEntitlement(
                        tier = SubscriptionTier.fromCode(res.entitlements.tier),
                        dailyLimit = res.entitlements.dailyLimit,
                        usedToday = res.entitlements.usedToday
                    )
                    playBillingManager.markVerificationFinished(true)
                    emitToast("OMNIX Pro verified & unlocked!")
                } else {
                    settingsRepository.resetEntitlementToFree()
                    playBillingManager.markVerificationFinished(false, "Subscription state: ${res.purchaseState}")
                }
            }.onFailure { err ->
                settingsRepository.resetEntitlementToFree()
                val msg = err.localizedMessage ?: "Purchase verification failed."
                playBillingManager.markVerificationFinished(false, msg)
                emitToast(msg)
            }
        }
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
        _firebaseConfigStatus.value = FirebaseConfigDiagnostics.inspect(
            context = getApplication(),
            appCheckVerified = lastAppCheckVerified
        )
        val profileSyncRes = cloudSyncRepository.syncUserProfile(
            uid = user.uid,
            displayName = user.displayName ?: "OMNIX User",
            email = user.email,
            photoUrl = user.photoUrl?.toString(),
            language = settings.value.language
        )
        profileSyncRes.onFailure { err ->
            val detail = err.localizedMessage.orEmpty()
            val msg = if (settings.value.language == AppLanguage.HINDI) {
                "Google साइन-इन हो गया, लेकिन Firestore प्रोफ़ाइल सिंक विफल रहा: ${detail.ifBlank { "App Check/Rules जांचें" }}"
            } else {
                "Signed in with Google, but Firestore profile sync failed: ${detail.ifBlank { "check App Check and Firestore rules" }}"
            }
            _toastEvent.emit(msg)
        }
        if (settings.value.cloudMemorySyncEnabled) {
            startCloudMemoryObserver(user.uid)
            syncAllMemoriesNow()
        }
        if (settings.value.useBackendGateway && BackendUrlValidator.normalizeAndValidate(settings.value.backendBaseUrl).isSuccess) {
            syncProfileAndEntitlements(quiet = true)
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            cloudMemoryObserverJob?.cancel()
            cloudMemoryObserverJob = null
            GoogleAuthHelper.signOut(context)
            _currentUser.value = null
            settingsRepository.setCloudMemorySyncEnabled(false)
            settingsRepository.resetEntitlementToFree()
            _isAuthBusy.value = false
            _toastEvent.emit(
                if (settings.value.language == AppLanguage.HINDI) "साइन आउट हो गया।" else "Signed out."
            )
        }
    }

    private fun startCloudMemoryObserver(uid: String) {
        cloudMemoryObserverJob?.cancel()
        cloudMemoryObserverJob = viewModelScope.launch {
            cloudSyncRepository.observeCloudMemories(uid).collect { remoteItems ->
                if (!settings.value.cloudMemorySyncEnabled) return@collect
                reconcileRemoteFirestoreMemories(uid, remoteItems)
            }
        }
    }

    private suspend fun reconcileRemoteFirestoreMemories(uid: String, remoteItems: List<CloudMemoryItem>) {
        val localList = memoryRepository.getMemoriesSnapshot()
        val remoteSnapshots = remoteItems.map { item ->
            RemoteMemorySnapshot(
                remoteId = item.docId,
                category = item.category,
                title = item.title,
                content = item.content,
                isPinned = item.pinned,
                isSensitive = item.sensitive,
                createdAtMillis = item.createdAt?.toDate()?.time ?: 0L,
                updatedAtMillis = item.updatedAt?.toDate()?.time ?: 0L
            )
        }
        val plan = MemoryConflictResolver.reconcile(localList, remoteSnapshots)
        plan.toInsertLocally.forEach { memoryRepository.insertFromSync(it) }
        plan.toUpdateLocally.forEach { memoryRepository.updateFromSyncPreservingTimestamp(it) }
        plan.toPushToRemote.forEach { mem ->
            if (!mem.isSensitive) {
                cloudSyncRepository.upsertCloudMemory(uid, mem).onSuccess { docId ->
                    if (!mem.syncToCloud || mem.cloudDocId != docId) {
                        memoryRepository.updateFromSyncPreservingTimestamp(
                            mem.copy(syncToCloud = true, cloudDocId = docId)
                        )
                    }
                }
            }
        }
    }

    fun syncAllMemoriesNow() {
        val uid = _currentUser.value?.uid
        val current = settings.value
        viewModelScope.launch {
            if (_isSyncingMemories.value) return@launch
            _isSyncingMemories.value = true
            try {
                // 1. Push/Reconcile with Firestore when Cloud Sync enabled
                if (uid != null && current.cloudMemorySyncEnabled) {
                    val localList = memoryRepository.getMemoriesSnapshot()
                    for (mem in localList) {
                        if (!mem.isSensitive) {
                            cloudSyncRepository.upsertCloudMemory(uid, mem).onSuccess { docId ->
                                if (!mem.syncToCloud || mem.cloudDocId != docId) {
                                    memoryRepository.updateFromSyncPreservingTimestamp(
                                        mem.copy(syncToCloud = true, cloudDocId = docId)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Reconcile with FastAPI Backend when Gateway enabled
                val validBackend = current.useBackendGateway &&
                    BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl).isSuccess
                if (uid != null && validBackend) {
                    val token = backendClient.getFirebaseIdToken()
                    if (!token.isNullOrBlank()) {
                        val remoteBackend = backendClient.listMemories(current.backendBaseUrl, token)
                            .getOrNull().orEmpty()
                        val snapshots = remoteBackend.map { dto ->
                            RemoteMemorySnapshot(
                                remoteId = dto.id,
                                category = dto.category,
                                title = dto.title,
                                content = dto.content,
                                isPinned = dto.pinned,
                                isSensitive = dto.sensitive,
                                createdAtMillis = dto.createdAtMs,
                                updatedAtMillis = dto.updatedAtMs
                            )
                        }
                        val localList = memoryRepository.getMemoriesSnapshot()
                        val plan = MemoryConflictResolver.reconcile(localList, snapshots)
                        plan.toInsertLocally.forEach { memoryRepository.insertFromSync(it) }
                        plan.toUpdateLocally.forEach { memoryRepository.updateFromSyncPreservingTimestamp(it) }
                        plan.toPushToRemote.forEach { mem ->
                            if (!mem.isSensitive) {
                                val backendId = mem.cloudDocId.ifBlank { "mem_${mem.id}" }
                                backendClient.upsertMemory(current.backendBaseUrl, token, mem, backendId)
                                    .onSuccess { dto ->
                                        memoryRepository.updateFromSyncPreservingTimestamp(
                                            mem.copy(syncToCloud = true, cloudDocId = dto.id)
                                        )
                                    }
                            }
                        }
                    }
                }
            } finally {
                _isSyncingMemories.value = false
            }
        }
    }

    private fun isDeviceKeyguardLocked(): Boolean {
        val km = getApplication<Application>().getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked == true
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

            // 2. Offline Local Engine (Language switch, Voice UI, Navigation, Weather, Math, Time, Diagnostics, Notes/Reminders, App Launcher)
            val currentDiag = PhoneDiagnosticsAndApps.readDiagnostics(getApplication())
            _diagnostics.value = currentDiag
            when (val localIntent = OfflineLocalEngine.matchLocalIntent(prompt, currentSettings.language, currentDiag)) {
                is OfflineActionIntent.SwitchLanguage -> {
                    setLanguage(localIntent.language)
                    saveLocalPairAndOptionallySpeak(displayUserText, localIntent.replyText, fromVoiceSession)
                    return
                }
                OfflineActionIntent.OpenVoiceSettings -> {
                    val msg = if (currentSettings.language == AppLanguage.HINDI) {
                        "वॉइस सेटिंग्स खोली गई हैं — यहाँ से आप आवाज़, स्टाइल और पिच बदल सकते हैं।"
                    } else {
                        "Opened Voice Controls so you can switch voice style, pitch, or wake phrase."
                    }
                    saveLocalPairAndOptionallySpeak(displayUserText, msg, fromVoiceSession)
                    viewModelScope.launch { _navigationEvent.emit(OmnixRoutes.VOICE) }
                    return
                }
                OfflineActionIntent.PauseVoiceSession -> {
                    voiceController.stopListening()
                    voiceController.stopSpeaking()
                    if (currentSettings.handsFreeWakeWordEnabled) {
                        setHandsFreeWakeWordEnabled(false)
                    }
                    val msg = if (currentSettings.language == AppLanguage.HINDI) {
                        "वॉइस सुनना रोक दिया गया है।"
                    } else {
                        "Voice listening paused."
                    }
                    saveLocalPairAndOptionallySpeak(displayUserText, msg, fromVoiceSession = false)
                    return
                }
                is OfflineActionIntent.FetchWeather -> {
                    val msg = if (currentSettings.language == AppLanguage.HINDI) {
                        "${localIntent.cityQuery} का मौसम लाइफ हब में देखा जा रहा है।"
                    } else {
                        "Checking weather for ${localIntent.cityQuery} in Life Hub."
                    }
                    saveLocalPairAndOptionallySpeak(displayUserText, msg, fromVoiceSession)
                    viewModelScope.launch { _navigationEvent.emit(OmnixRoutes.HUB) }
                    fetchWeather(localIntent.cityQuery)
                    return
                }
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

            // 3. Call / Message confirmation gate + lock-screen safety guard
            val detectedAction = SensitiveActionHelper.detectActionFromPrompt(prompt)
            if (detectedAction != null) {
                val locked = isDeviceKeyguardLocked()
                val reply = if (locked || currentSettings.confirmSensitiveActions || detectedAction.phoneNumber.isBlank()) {
                    _pendingSensitiveAction.value = detectedAction
                    if (locked) {
                        emitToast(
                            if (currentSettings.language == AppLanguage.HINDI) {
                                "कॉल या मैसेज की पुष्टि के लिए फ़ोन अनलॉक करें।"
                            } else {
                                "Device is locked. Unlock phone and explicitly confirm to place calls or messages."
                            }
                        )
                    }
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

            val todayIso = QuotaPolicy.currentIsoDate()
            val hasAttachment = attachedBitmap != null || attachedBytes != null
            val shouldUseBackend = !hasAttachment &&
                currentSettings.useBackendGateway &&
                BackendUrlValidator.normalizeAndValidate(currentSettings.backendBaseUrl).isSuccess

            if (!shouldUseBackend && !QuotaPolicy.canConsumeDirectAi(currentSettings, todayIso)) {
                val cap = QuotaPolicy.resolveDirectAiCap(currentSettings)
                _chatStreamState.value = ChatStreamState.Error(
                    QuotaPolicy.quotaExceededMessage(currentSettings.language, cap),
                    prompt
                )
                return@launch
            }

            _chatStreamState.value = ChatStreamState.Loading
            if (!shouldUseBackend) {
                settingsRepository.recordAiUsage(todayIso)
            }
            val savedMemories = memoryRepository.getMemoriesSnapshot()

            if (hasAttachment) {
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

            // Route text chat through authenticated FastAPI Backend if explicitly enabled
            if (shouldUseBackend) {
                val idToken = backendClient.getFirebaseIdToken()
                if (idToken.isNullOrBlank()) {
                    val authErr = if (currentSettings.language == AppLanguage.HINDI) {
                        "FastAPI बैकएंड प्रमाणीकरण के लिए कृपया Google से साइन इन करें।"
                    } else {
                        "Sign in with Google to use your authenticated FastAPI backend gateway."
                    }
                    _chatStreamState.value = ChatStreamState.Error(authErr, prompt)
                    return@launch
                }
                val backendRes = backendClient.sendChat(
                    rawBaseUrl = currentSettings.backendBaseUrl,
                    idToken = idToken,
                    prompt = prompt,
                    language = currentSettings.language,
                    includeMemories = true
                )
                backendRes.onSuccess { chatResp ->
                    settingsRepository.updateVerifiedEntitlement(
                        tier = SubscriptionTier.fromCode(chatResp.entitlements.tier),
                        dailyLimit = chatResp.entitlements.dailyLimit,
                        usedToday = chatResp.entitlements.usedToday
                    )
                    val savedId = chatRepository.saveMessage("model", chatResp.reply, currentSettings.language)
                    _chatStreamState.value = ChatStreamState.Idle
                    speakReplyIfNeeded(chatResp.reply, savedId, fromVoiceSession)
                }.onFailure { err ->
                    _chatStreamState.value = ChatStreamState.Error(
                        err.localizedMessage ?: "FastAPI backend request failed.",
                        prompt
                    )
                }
                return@launch
            }

            // Direct Firebase AI Logic streaming path
            chatRepository.streamAssistantReply(
                userPrompt = prompt,
                language = currentSettings.language,
                responseStyle = currentSettings.responseStyle,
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
            val created = memoryRepository.getMemoriesSnapshot().firstOrNull { it.id == id }
            if (created != null && !isSensitive) {
                pushMemoryToConfiguredRemotes(created)
            }
            emitToast(
                if (settings.value.language == AppLanguage.HINDI) "मेमोरी सेव हो गई।" else "Memory saved."
            )
        }
    }

    fun updateMemoryItem(memory: UserMemoryEntity) {
        viewModelScope.launch {
            val updated = memory.copy(updatedAtMillis = System.currentTimeMillis())
            memoryRepository.updateFromSyncPreservingTimestamp(updated)
            if (!updated.isSensitive) {
                pushMemoryToConfiguredRemotes(updated)
            }
        }
    }

    private suspend fun pushMemoryToConfiguredRemotes(memory: UserMemoryEntity) {
        val current = settings.value
        val uid = _currentUser.value?.uid ?: return
        if (current.cloudMemorySyncEnabled) {
            cloudSyncRepository.upsertCloudMemory(uid, memory).onSuccess { docId ->
                if (!memory.syncToCloud || memory.cloudDocId != docId) {
                    memoryRepository.updateFromSyncPreservingTimestamp(
                        memory.copy(syncToCloud = true, cloudDocId = docId)
                    )
                }
            }
        }
        if (current.useBackendGateway && BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl).isSuccess) {
            val token = backendClient.getFirebaseIdToken()
            if (!token.isNullOrBlank()) {
                val backendId = memory.cloudDocId.ifBlank { "mem_${memory.id}" }
                backendClient.upsertMemory(current.backendBaseUrl, token, memory, backendId)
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
            val current = settings.value
            if (uid != null && memory.cloudDocId.isNotBlank()) {
                cloudSyncRepository.deleteCloudMemory(uid, memory.cloudDocId)
                if (current.useBackendGateway && BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl).isSuccess) {
                    val token = backendClient.getFirebaseIdToken()
                    if (!token.isNullOrBlank()) {
                        backendClient.deleteMemory(current.backendBaseUrl, token, memory.cloudDocId)
                    }
                }
            }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            val existing = memoryRepository.getMemoriesSnapshot()
            memoryRepository.clearAllMemories()
            val uid = _currentUser.value?.uid
            val current = settings.value
            val token = if (uid != null && current.useBackendGateway &&
                BackendUrlValidator.normalizeAndValidate(current.backendBaseUrl).isSuccess
            ) {
                backendClient.getFirebaseIdToken()
            } else null

            if (uid != null) {
                existing.filter { it.cloudDocId.isNotBlank() }.forEach { mem ->
                    cloudSyncRepository.deleteCloudMemory(uid, mem.cloudDocId)
                    if (!token.isNullOrBlank()) {
                        backendClient.deleteMemory(current.backendBaseUrl, token, mem.cloudDocId)
                    }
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
        _wakeCapabilityReport.value = OmnixWakeWordCapabilities.inspect(getApplication())
        _isBluetoothMicConnected.value = voiceController.isBluetoothMicConnected()
        _firebaseConfigStatus.value = FirebaseConfigDiagnostics.inspect(
            context = getApplication(),
            appCheckVerified = lastAppCheckVerified
        )
    }

    fun refreshFirebaseDiagnostics(appCheckVerified: Boolean? = lastAppCheckVerified) {
        lastAppCheckVerified = appCheckVerified
        _firebaseConfigStatus.value = FirebaseConfigDiagnostics.inspect(
            context = getApplication(),
            appCheckVerified = appCheckVerified
        )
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
        val currentSettings = settings.value
        val todayIso = QuotaPolicy.currentIsoDate()
        if (!QuotaPolicy.canConsumeDirectAi(currentSettings, todayIso)) {
            val cap = QuotaPolicy.resolveDirectAiCap(currentSettings)
            emitToast(QuotaPolicy.quotaExceededMessage(currentLang, cap))
            return
        }
        IncomingCommBus.setGeneratingReply(eventId, true)
        viewModelScope.launch {
            settingsRepository.recordAiUsage(todayIso)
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
        val currentSettings = settings.value
        val currentLang = currentSettings.language
        if (!refreshConnectivity()) {
            emitToast(
                if (currentLang == AppLanguage.HINDI) "AI ड्राफ्ट के लिए इंटरनेट कनेक्शन आवश्यक है।"
                else "Internet connection is required for AI drafting."
            )
            onDraftReady("")
            return
        }
        val todayIso = QuotaPolicy.currentIsoDate()
        if (!QuotaPolicy.canConsumeDirectAi(currentSettings, todayIso)) {
            val cap = QuotaPolicy.resolveDirectAiCap(currentSettings)
            emitToast(QuotaPolicy.quotaExceededMessage(currentLang, cap))
            onDraftReady("")
            return
        }
        viewModelScope.launch {
            settingsRepository.recordAiUsage(todayIso)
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
        if (isDeviceKeyguardLocked() || settings.value.confirmSensitiveActions || clean.isEmpty()) {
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
        if (isDeviceKeyguardLocked() || settings.value.confirmSensitiveActions || cleanPhone.isEmpty()) {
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
        val currentSettings = settings.value
        val todayIso = QuotaPolicy.currentIsoDate()
        if (!QuotaPolicy.canConsumeDirectAi(currentSettings, todayIso)) {
            val cap = QuotaPolicy.resolveDirectAiCap(currentSettings)
            _aiStudioState.value = AiStudioUiState.Error(
                QuotaPolicy.quotaExceededMessage(currentSettings.language, cap)
            )
            return
        }
        viewModelScope.launch {
            _aiStudioState.value = AiStudioUiState.Running
            settingsRepository.recordAiUsage(todayIso)
            val result = chatRepository.runAiStudioTool(
                tool = tool,
                inputText = inputText,
                targetLanguageLabel = targetLanguageLabel,
                bitmap = bitmap,
                attachmentBytes = attachmentBytes,
                attachmentMimeType = attachmentMimeType,
                language = currentSettings.language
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
        cloudMemoryObserverJob?.cancel()
        playBillingManager.release()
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
