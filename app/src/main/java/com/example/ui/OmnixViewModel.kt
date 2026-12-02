package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.NetworkMonitor
import com.example.core.PendingSensitiveAction
import com.example.core.SensitiveActionHelper
import com.example.core.SensitiveActionType
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ItemPriority
import com.example.data.local.NoteReminderEntity
import com.example.data.local.OmnixDatabase
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.ResponseStyle
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.AppReleaseInfo
import com.example.data.repository.AppUpdateCheckResult
import com.example.data.repository.AppUpdateRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.StreamChunkResult
import com.example.notifications.ReminderScheduler
import com.example.voice.VoiceController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

class OmnixViewModel(application: Application) : AndroidViewModel(application) {

    private val db = OmnixDatabase.getInstance(application)
    private val dao = db.omnixDao()
    private val settingsRepository = SettingsRepository(application)
    private val notesRepository = NotesRepository(dao)
    private val chatRepository = ChatRepository(dao)
    private val appUpdateRepository = AppUpdateRepository(application)
    private val networkMonitor = NetworkMonitor(application)
    private val voiceController = VoiceController(application)

    val settings: StateFlow<OmnixSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OmnixSettings()
        )

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val messages: StateFlow<List<ChatMessageEntity>> = chatRepository.messagesFlow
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

    private val _pendingSensitiveAction = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingSensitiveAction: StateFlow<PendingSensitiveAction?> = _pendingSensitiveAction.asStateFlow()

    private val _updateUiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState.asStateFlow()

    private val _pendingUpdateDialog = MutableStateFlow<AppReleaseInfo?>(null)
    val pendingUpdateDialog: StateFlow<AppReleaseInfo?> = _pendingUpdateDialog.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private var activeGenerationJob: Job? = null

    init {
        settings
            .onEach { current ->
                voiceController.updateSettings(current.language, current.ttsSpeechRate)
            }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            if (initialSettings.autoCheckUpdates && networkMonitor.refresh()) {
                checkForUpdatesInternal(
                    isManual = false,
                    skippedTag = initialSettings.skippedUpdateTag
                )
            }
        }
    }

    fun refreshConnectivity(): Boolean {
        return networkMonitor.refresh()
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
        }
    }

    fun toggleLanguage() {
        val next = if (settings.value.language == AppLanguage.ENGLISH) {
            AppLanguage.HINDI
        } else {
            AppLanguage.ENGLISH
        }
        setLanguage(next)
    }

    fun setAppShareUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.setAppShareUrl(url)
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoCheckUpdates(enabled)
        }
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

    private suspend fun checkForUpdatesInternal(
        isManual: Boolean,
        skippedTag: String
    ) {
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
        viewModelScope.launch {
            settingsRepository.setSkippedUpdateTag(tagName)
        }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoSpeakReplies(enabled)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch {
            settingsRepository.setTtsSpeechRate(rate)
        }
    }

    fun setConfirmSensitiveActions(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setConfirmSensitiveActions(enabled)
        }
    }

    fun setProPreviewEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setProPreviewEnabled(enabled)
        }
    }

    fun setResponseStyle(style: ResponseStyle) {
        viewModelScope.launch {
            settingsRepository.setResponseStyle(style)
        }
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        val currentSettings = settings.value
        val detectedAction = SensitiveActionHelper.detectActionFromPrompt(prompt)
        if (detectedAction != null) {
            if (currentSettings.confirmSensitiveActions || detectedAction.phoneNumber.isBlank()) {
                _pendingSensitiveAction.value = detectedAction
            } else {
                when (detectedAction.type) {
                    SensitiveActionType.CALL ->
                        SensitiveActionHelper.launchDialer(getApplication(), detectedAction.phoneNumber)
                    SensitiveActionType.MESSAGE ->
                        SensitiveActionHelper.launchMessaging(
                            getApplication(),
                            detectedAction.phoneNumber,
                            detectedAction.messageBody
                        )
                }
            }
        }
        val online = networkMonitor.refresh()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            chatRepository.saveMessage("user", prompt, currentSettings.language)

            if (!online) {
                val offlineMsg = if (currentSettings.language == AppLanguage.HINDI) {
                    "डिवाइस ऑफ़लाइन है। क्लाउड AI के लिए इंटरनेट कनेक्शन की आवश्यकता है।"
                } else {
                    "Device is offline. An active internet connection is required for OMNIX cloud AI."
                }
                _chatStreamState.value = ChatStreamState.Error(offlineMsg, prompt)
                return@launch
            }

            _chatStreamState.value = ChatStreamState.Loading

            chatRepository.streamAssistantReply(
                userPrompt = prompt,
                language = currentSettings.language,
                responseStyle = currentSettings.responseStyle,
                proPreviewEnabled = currentSettings.isProPreviewEnabled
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
                        if (settings.value.autoSpeakReplies) {
                            voiceController.speak(result.finalText, savedId)
                        }
                    }
                    is StreamChunkResult.Error -> {
                        _chatStreamState.value = ChatStreamState.Error(result.message, prompt)
                    }
                }
            }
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
        }
    }

    fun startVoiceInput(onRecognized: (String) -> Unit) {
        val currentLang = settings.value.language
        voiceController.startListening(
            language = currentLang,
            onResult = { recognized ->
                onRecognized(recognized)
            },
            onError = { errorMsg ->
                viewModelScope.launch {
                    _toastEvent.emit(errorMsg)
                }
            }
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

    fun createNoteOrReminder(
        title: String,
        content: String,
        isReminder: Boolean,
        reminderAtMillis: Long?,
        priority: ItemPriority
    ) {
        if (title.isBlank() && content.isBlank()) return
        val resolvedTitle = title.ifBlank {
            content.trim().take(40)
        }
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
        val resolvedTitle = title.ifBlank {
            content.trim().take(40)
        }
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
        }
        if (!launched) {
            viewModelScope.launch {
                val msg = if (settings.value.language == AppLanguage.HINDI) {
                    "इस डिवाइस पर संबंधित सिस्टम ऐप उपलब्ध नहीं है।"
                } else {
                    "No compatible system app found for this action."
                }
                _toastEvent.emit(msg)
            }
        }
    }

    fun emitToast(message: String) {
        viewModelScope.launch {
            _toastEvent.emit(message)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
        networkMonitor.unregister()
    }
}
