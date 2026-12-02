package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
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
import com.example.ui.theme.CyberNavySurface
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.GlassBorderBlue
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.MutedSlateBlue

@Composable
fun ChatScreen(
    strings: OmnixStrings,
    messages: List<ChatMessageEntity>,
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
    onSendMessage: (String) -> Unit,
    onRetryFailed: (String) -> Unit,
    onDismissError: () -> Unit,
    onRefreshConnectivity: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleSpeakMessage: (ChatMessageEntity) -> Unit,
    onSaveAsNote: (String) -> Unit,
    onClearHistory: () -> Unit,
    onStartVoiceInput: (onRecognized: (String) -> Unit) -> Unit,
    onStopVoiceInput: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val voiceActivityFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                onSendMessage(recognized)
                inputText = ""
            }
        }
    }

    val startVoiceCapture = remember(onStartVoiceInput, context, strings.speechNotSupported) {
        {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                onStartVoiceInput { recognized ->
                    inputText = recognized
                    onSendMessage(recognized)
                    inputText = ""
                }
            } else {
                try {
                    val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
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
        if (granted) {
            startVoiceCapture()
        } else {
            onShowToast(strings.micPermissionDenied)
        }
    }

    val launchVoiceWithPermissionCheck: () -> Unit = {
        if (isListening) {
            onStopVoiceInput()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                startVoiceCapture()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(triggerVoiceOnLaunch) {
        if (triggerVoiceOnLaunch) {
            onConsumedVoiceLaunch()
            launchVoiceWithPermissionCheck()
        }
    }

    LaunchedEffect(messages.size, streamState) {
        val extraItem = if (streamState !is ChatStreamState.Idle) 1 else 0
        val total = messages.size + extraItem
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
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
                        isListening || isSpeaking -> ElectricCyan
                        !isOnline -> AmberWarning
                        else -> MistBlue
                    }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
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
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                            selectedLabelColor = ElectricCyan,
                            selectedLeadingIconColor = ElectricCyan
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
                                tint = MutedSlateBlue
                            )
                        }
                    }
                }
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
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = AmberWarning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.chatOfflineTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberWarning
                            )
                            Text(
                                text = strings.chatOfflineBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IceWhite
                            )
                        }
                        TextButton(onClick = onRefreshConnectivity) {
                            Text(strings.retryConnection, color = ElectricCyan)
                        }
                    }
                }
            }

            // Messages List or Empty State
            Box(modifier = Modifier.weight(1f)) {
                if (messages.isEmpty() && streamState is ChatStreamState.Idle) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NeuralPulseOrb(isActive = isOnline, size = 88.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.chatEmptyTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = IceWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.chatEmptySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistBlue
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            strings.suggestionPrompts.forEachIndexed { idx, prompt ->
                                GlowCard(
                                    onClick = { onSendMessage(prompt) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_suggestion_$idx")
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ElectricCyan
                                    )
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
                        items(messages, key = { it.id }) { msg ->
                            ChatBubble(
                                message = msg,
                                isSpeakingThis = isSpeaking && speakingMessageId == msg.id,
                                strings = strings,
                                onToggleSpeak = { onToggleSpeakMessage(msg) },
                                onSaveAsNote = { onSaveAsNote(msg.text) }
                            )
                        }

                        when (streamState) {
                            is ChatStreamState.Loading -> {
                                item(key = "typing_indicator") {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(ElevatedNavyCard)
                                            .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag("chat_typing_indicator"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TypingIndicatorDots()
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = strings.statusThinking,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ElectricCyan
                                        )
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
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = CrimsonError
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = streamState.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = IceWhite,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { onRetryFailed(streamState.failedPrompt) },
                                                border = BorderStroke(1.dp, ElectricCyan)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Refresh,
                                                    contentDescription = null,
                                                    tint = ElectricCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.retryPrompt, color = ElectricCyan)
                                            }
                                            IconButton(onClick = onDismissError) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = strings.cancel,
                                                    tint = MistBlue,
                                                    modifier = Modifier.size(18.dp)
                                                )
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
                    color = ElectricBlue.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, ElectricCyan),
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
                            color = IceWhite,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onStopVoiceInput) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = strings.cancel,
                                tint = CrimsonError
                            )
                        }
                    }
                }
            }

            // Bottom Input Composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = launchVoiceWithPermissionCheck,
                    shape = CircleShape,
                    color = if (isListening) CrimsonError else ElevatedNavyCard,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) CrimsonError else ElectricCyan.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("chat_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = stringResource(id = R.string.cd_voice_input),
                            tint = if (isListening) IceWhite else ElectricCyan
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = strings.chatInputPlaceholder,
                            color = MutedSlateBlue
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSendMessage(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = GlassBorderBlue,
                        focusedContainerColor = CyberNavySurface,
                        unfocusedContainerColor = CyberNavySurface,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Surface(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank(),
                    shape = CircleShape,
                    color = if (inputText.isNotBlank()) ElectricBlue else ElevatedNavyCard,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(id = R.string.cd_send_message),
                            tint = if (inputText.isNotBlank()) IceWhite else MutedSlateBlue
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CyberNavySurface,
            titleContentColor = IceWhite,
            textContentColor = MistBlue,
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
                    Text(strings.delete, color = IceWhite)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    border = BorderStroke(1.dp, GlassBorderBlue)
                ) {
                    Text(strings.cancel, color = MistBlue)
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
    onSaveAsNote: () -> Unit
) {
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
                    .background(Brush.linearGradient(listOf(ElectricBlue, DeepCobalt)))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = IceWhite
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                    .background(ElevatedNavyCard)
                    .border(
                        1.dp,
                        if (isSpeakingThis) ElectricCyan else GlassBorderBlue,
                        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "OMNIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = IceWhite
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isSpeakingThis) {
                                stringResource(id = R.string.cd_stop_speaking)
                            } else {
                                stringResource(id = R.string.cd_speak_message)
                            },
                            tint = if (isSpeakingThis) ElectricCyan else MistBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(
                        onClick = onSaveAsNote,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            tint = MistBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.saveAsNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MistBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                .background(ElevatedNavyCard)
                .border(1.dp, ElectricCyan.copy(alpha = 0.7f), RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "OMNIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                TypingIndicatorDots()
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = IceWhite
            )
        }
    }
}
