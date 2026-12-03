package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.OmnixStrings
import com.example.data.local.ChatMessageEntity
import com.example.ui.ChatStreamState
import com.example.ui.components.GlowCard
import com.example.ui.components.NeuralPulseOrb
import com.example.ui.components.TypingIndicatorDots
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LocalOmnixPalette

@Composable
fun ChatScreen(
    strings: OmnixStrings,
    messages: List<ChatMessageEntity>,
    searchResults: List<ChatMessageEntity>,
    streamState: ChatStreamState,
    isOnline: Boolean,
    isListening: Boolean,
    partialTranscript: String,
    voiceRms: Float,
    isSpeaking: Boolean,
    speakingMessageId: Long?,
    autoSpeakReplies: Boolean,
    triggerVoiceOnLaunch: Boolean,
    onConsumedVoiceLaunch: () -> Unit,
    onSendMessage: (
        prompt: String,
        attachedBitmap: Bitmap?,
        attachedBytes: ByteArray?,
        attachedMime: String?,
        attachmentLabel: String
    ) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRetryFailed: (String) -> Unit,
    onDismissError: () -> Unit,
    onRefreshConnectivity: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleSpeakMessage: (ChatMessageEntity) -> Unit,
    onSaveAsNote: (String) -> Unit,
    onRememberText: (String) -> Unit,
    onClearHistory: () -> Unit,
    onStartVoiceInput: (onRecognized: (String) -> Unit) -> Unit,
    onStopVoiceInput: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachedMime by remember { mutableStateOf<String?>(null) }
    var attachmentLabel by remember { mutableStateOf("") }

    val listState = rememberLazyListState()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    attachedBitmap = BitmapFactory.decodeStream(stream)
                    attachedBytes = null
                    attachedMime = null
                    attachmentLabel = "Photo"
                }
            } catch (_: Exception) {
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            attachedBitmap = bmp
            attachedBytes = null
            attachedMime = null
            attachmentLabel = "Camera"
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.size <= 4 * 1024 * 1024) {
                    attachedBytes = bytes
                    attachedMime = mime
                    attachedBitmap = null
                    attachmentLabel = uri.lastPathSegment ?: "Document"
                } else {
                    onShowToast("Document must be under 4 MB.")
                }
            } catch (_: Exception) {
            }
        }
    }

    val voiceActivityFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                onSendMessage(recognized, null, null, null, "")
                inputText = ""
            }
        }
    }

    val startVoiceCapture = remember(onStartVoiceInput, context, strings.speechNotSupported) {
        {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                onStartVoiceInput { recognized ->
                    onSendMessage(recognized, null, null, null, "")
                    inputText = ""
                }
            } else {
                try {
                    val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, strings.statusListening)
                    }
                    voiceActivityFallbackLauncher.launch(speechIntent)
                } catch (_: Exception) {
                    onShowToast(strings.speechNotSupported)
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceCapture() else onShowToast(strings.micPermissionDenied)
    }

    val launchVoiceWithPermissionCheck: () -> Unit = {
        if (isListening) {
            onStopVoiceInput()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) startVoiceCapture() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(triggerVoiceOnLaunch) {
        if (triggerVoiceOnLaunch) {
            onConsumedVoiceLaunch()
            launchVoiceWithPermissionCheck()
        }
    }

    val displayedMessages = remember(messages, searchResults, showSearchBar, searchQuery) {
        if (showSearchBar && searchQuery.isNotBlank()) searchResults else messages
    }

    LaunchedEffect(displayedMessages.size, streamState) {
        val extraItem = if (streamState !is ChatStreamState.Idle) 1 else 0
        val total = displayedMessages.size + extraItem
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val submitCurrentMessage = {
        if (inputText.isNotBlank() || attachedBitmap != null || attachedBytes != null) {
            onSendMessage(inputText, attachedBitmap, attachedBytes, attachedMime, attachmentLabel)
            inputText = ""
            attachedBitmap = null
            attachedBytes = null
            attachedMime = null
            attachmentLabel = ""
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            // Sub-header controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isListening -> strings.statusListening
                        streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming -> strings.statusThinking
                        isSpeaking -> strings.statusSpeaking
                        !isOnline -> strings.statusOffline
                        else -> strings.chatHeaderSubtitle
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isListening || isSpeaking -> palette.primaryAccent
                        !isOnline -> AmberWarning
                        else -> palette.textSecondary
                    }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = strings.searchChatPlaceholder,
                            tint = if (showSearchBar) palette.primaryAccent else palette.textSecondary
                        )
                    }
                    FilterChip(
                        selected = autoSpeakReplies,
                        onClick = { onToggleAutoSpeak(!autoSpeakReplies) },
                        label = { Text(strings.autoSpeakLabel, style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = palette.primaryAccent,
                            selectedLeadingIconColor = palette.primaryAccent
                        ),
                        modifier = Modifier.testTag("chat_autospeak_chip")
                    )
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("chat_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = strings.clearHistory,
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchQueryChange(it)
                    },
                    placeholder = { Text(strings.searchChatPlaceholder) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            searchQuery = ""
                            showSearchBar = false
                            onSearchQueryChange("")
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Offline Banner
            AnimatedVisibility(visible = !isOnline) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("chat_offline_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = AmberWarning)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.chatOfflineTitle, style = MaterialTheme.typography.labelLarge, color = AmberWarning)
                            Text(strings.chatOfflineBody, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        }
                        TextButton(onClick = onRefreshConnectivity) {
                            Text(strings.retryConnection, color = palette.primaryAccent)
                        }
                    }
                }
            }

            // Messages List or Empty State
            Box(modifier = Modifier.weight(1f)) {
                if (displayedMessages.isEmpty() && streamState is ChatStreamState.Idle) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NeuralPulseOrb(isActive = isOnline, size = 88.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(strings.chatEmptyTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(strings.chatEmptySubtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        Spacer(modifier = Modifier.height(20.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            strings.suggestionPrompts.forEachIndexed { idx, prompt ->
                                GlowCard(
                                    onClick = { onSendMessage(prompt, null, null, null, "") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_suggestion_$idx")
                                ) {
                                    Text(prompt, style = MaterialTheme.typography.bodyMedium, color = palette.primaryAccent)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(displayedMessages, key = { it.id }) { msg ->
                            ChatBubble(
                                message = msg,
                                isSpeakingThis = isSpeaking && speakingMessageId == msg.id,
                                strings = strings,
                                onToggleSpeak = { onToggleSpeakMessage(msg) },
                                onSaveAsNote = { onSaveAsNote(msg.text) },
                                onRememberText = { onRememberText(msg.text) }
                            )
                        }

                        when (streamState) {
                            is ChatStreamState.Loading -> {
                                item(key = "typing_indicator") {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(palette.elevatedCard)
                                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag("chat_typing_indicator"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TypingIndicatorDots()
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(strings.statusThinking, style = MaterialTheme.typography.labelMedium, color = palette.primaryAccent)
                                    }
                                }
                            }
                            is ChatStreamState.Streaming -> {
                                item(key = "streaming_reply") {
                                    StreamingAssistantBubble(text = streamState.partialText)
                                }
                            }
                            is ChatStreamState.Error -> {
                                item(key = "error_card") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = CrimsonErrorContainer,
                                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_error_card")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CrimsonError)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(streamState.message, style = MaterialTheme.typography.bodyMedium, color = IceWhite, modifier = Modifier.weight(1f))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { onRetryFailed(streamState.failedPrompt) },
                                                border = BorderStroke(1.dp, palette.primaryAccent)
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.retryPrompt, color = palette.primaryAccent)
                                            }
                                            IconButton(onClick = onDismissError) {
                                                Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = IceWhite, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            is ChatStreamState.Idle -> Unit
                        }
                    }
                }
            }

            // Live Voice Listening Banner
            AnimatedVisibility(visible = isListening) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.secondaryAccent.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, palette.primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeuralPulseOrb(isActive = true, rmsLevel = voiceRms, size = 34.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = partialTranscript.ifBlank { strings.statusListening },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onStopVoiceInput) {
                            Icon(Icons.Filled.Stop, contentDescription = strings.cancel, tint = CrimsonError)
                        }
                    }
                }
            }

            // Attachment preview chip + quick multimodal pickers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = attachedBitmap != null && attachmentLabel == "Photo",
                    onClick = {
                        imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(strings.attachImageLabel, style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = attachedBitmap != null && attachmentLabel == "Camera",
                    onClick = { cameraPreviewLauncher.launch(null) },
                    leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(strings.cameraCaptureLabel, style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = attachedBytes != null,
                    onClick = { docPickerLauncher.launch(arrayOf("application/pdf", "text/*")) },
                    leadingIcon = { Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(strings.attachDocumentLabel, style = MaterialTheme.typography.labelSmall) }
                )
                if (attachmentLabel.isNotBlank()) {
                    TextButton(onClick = {
                        attachedBitmap = null
                        attachedBytes = null
                        attachedMime = null
                        attachmentLabel = ""
                    }) {
                        Text("× $attachmentLabel", style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                    }
                }
            }

            // Bottom Input Composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = launchVoiceWithPermissionCheck,
                    shape = CircleShape,
                    color = if (isListening) CrimsonError else palette.elevatedCard,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) CrimsonError else palette.primaryAccent.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("chat_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = stringResource(id = R.string.cd_voice_input),
                            tint = if (isListening) Color.White else palette.primaryAccent
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(strings.chatInputPlaceholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCurrentMessage() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = palette.surfaceCard,
                        unfocusedContainerColor = palette.surfaceCard,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                val canSend = inputText.isNotBlank() || attachedBitmap != null || attachedBytes != null
                Surface(
                    onClick = submitCurrentMessage,
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) palette.secondaryAccent else palette.elevatedCard,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(id = R.string.cd_send_message),
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = palette.surfaceCard,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.clearHistoryConfirmTitle) },
            text = { Text(strings.clearHistoryConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) {
                    Text(strings.delete, color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    isSpeakingThis: Boolean,
    strings: OmnixStrings,
    onToggleSpeak: () -> Unit,
    onSaveAsNote: () -> Unit,
    onRememberText: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                    .background(Brush.linearGradient(listOf(palette.secondaryAccent, DeepCobalt)))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(message.text, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                    .background(palette.elevatedCard)
                    .border(
                        1.dp,
                        if (isSpeakingThis) palette.primaryAccent else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text("OMNIX", style = MaterialTheme.typography.labelSmall, color = palette.primaryAccent)
                Spacer(modifier = Modifier.height(4.dp))
                Text(message.text, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleSpeak, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isSpeakingThis) {
                                stringResource(id = R.string.cd_stop_speaking)
                            } else {
                                stringResource(id = R.string.cd_speak_message)
                            },
                            tint = if (isSpeakingThis) palette.primaryAccent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(
                        onClick = onSaveAsNote,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(strings.saveAsNote, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    TextButton(
                        onClick = onRememberText,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(strings.rememberThisLabel, style = MaterialTheme.typography.labelSmall, color = palette.primaryAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(text: String) {
    val palette = LocalOmnixPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                .background(palette.elevatedCard)
                .border(1.dp, palette.primaryAccent.copy(alpha = 0.7f), RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("OMNIX", style = MaterialTheme.typography.labelSmall, color = palette.primaryAccent)
                Spacer(modifier = Modifier.width(8.dp))
                TypingIndicatorDots()
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        }
    }
}
