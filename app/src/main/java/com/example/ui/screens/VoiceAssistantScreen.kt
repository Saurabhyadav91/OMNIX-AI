package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.local.ChatMessageEntity
import com.example.ui.ChatStreamState
import com.example.ui.components.GlowCard
import com.example.ui.components.NeuralPulseOrb
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.LocalOmnixPalette
import com.example.voice.VoiceOption
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    isOnline: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    voiceRms: Float,
    streamState: ChatStreamState,
    continuousMode: Boolean,
    speechRate: Float,
    ttsVolume: Float,
    selectedVoiceName: String,
    availableVoices: List<VoiceOption>,
    lastReply: ChatMessageEntity?,
    continuousTrigger: SharedFlow<Unit>,
    onToggleContinuousMode: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectVoice: (String) -> Unit,
    onStartVoiceInput: (onRecognized: (String) -> Unit) -> Unit,
    onStopVoiceInput: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendVoicePrompt: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    var showVoiceMenu by remember { mutableStateOf(false) }

    val fallbackVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val best = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                onSendVoicePrompt(best)
            }
        }
    }

    val beginListening = remember(onStartVoiceInput, onSendVoicePrompt, context) {
        {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                onStartVoiceInput { recognized ->
                    onSendVoicePrompt(recognized)
                }
            } else {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, strings.statusListening)
                    }
                    fallbackVoiceLauncher.launch(intent)
                } catch (_: Exception) {
                    onShowToast(strings.speechNotSupported)
                }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginListening() else onShowToast(strings.micPermissionDenied)
    }

    val handleOrbTap: () -> Unit = {
        when {
            isListening -> onStopVoiceInput()
            isSpeaking -> {
                // Voice barge-in interruption!
                onStopSpeaking()
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) beginListening() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) beginListening() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(continuousTrigger) {
        continuousTrigger.collect {
            if (continuousMode && !isListening) {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) beginListening()
            }
        }
    }

    val voiceQuickCommands = remember(language) {
        if (language == AppLanguage.HINDI) {
            listOf("टॉर्च चालू करें", "बैटरी और स्टोरेज बताओ", "2500 का 18% कितना होगा", "समय क्या हुआ है")
        } else {
            listOf("Turn on flashlight", "Check battery and storage", "What is 18% of 2400", "Remind me to call Raj")
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.voiceScreenTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.voiceScreenSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            // Central Interactive Voice Orb Card
            item {
                GlowCard(
                    highlightGlow = isListening || isSpeaking,
                    modifier = Modifier.testTag("voice_orb_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when {
                                isListening -> strings.statusListening
                                streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming -> strings.statusThinking
                                isSpeaking -> strings.statusSpeaking
                                else -> strings.tapOrbToSpeak
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent
                        )

                        Box(
                            modifier = Modifier
                                .clickable(onClick = handleOrbTap)
                                .testTag("voice_orb_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            NeuralPulseOrb(
                                isActive = isListening || isSpeaking,
                                rmsLevel = if (isListening) voiceRms else if (isSpeaking) 0.6f else 0f,
                                size = 152.dp
                            )
                            Icon(
                                imageVector = when {
                                    isListening -> Icons.Filled.Stop
                                    isSpeaking -> Icons.Filled.GraphicEq
                                    else -> Icons.Filled.Mic
                                },
                                contentDescription = strings.tapOrbToSpeak,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        if (partialTranscript.isNotBlank()) {
                            Text(
                                text = "\"$partialTranscript\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                        } else if (isSpeaking) {
                            Text(
                                text = strings.bargeInHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryAccent
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = handleOrbTap,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isListening) CrimsonError else palette.secondaryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isListening) strings.cancel else strings.voiceCommandCta)
                            }
                            if (isSpeaking) {
                                OutlinedButton(
                                    onClick = onStopSpeaking,
                                    border = BorderStroke(1.dp, CrimsonError),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = null,
                                        tint = CrimsonError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (lastReply != null) {
                item {
                    GlowCard {
                        Text(
                            text = "OMNIX",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = lastReply.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Quick Voice Commands (Work both Offline & Online)
            item {
                GlowCard {
                    Text(
                        text = if (language == AppLanguage.HINDI) "त्वरित वॉइस कमांड (ऑफ़लाइन व ऑनलाइन)" else "Instant Voice Commands (Offline & Online)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        voiceQuickCommands.forEach { cmd ->
                            Surface(
                                onClick = { onSendVoicePrompt(cmd) },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevatedCard,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = cmd,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primaryAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Voice Controls: Continuous Mode, Voice Selection, Speed, Volume
            item {
                GlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.continuousModeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.continuousModeDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = continuousMode,
                            onCheckedChange = onToggleContinuousMode,
                            colors = SwitchDefaults.colors(checkedTrackColor = palette.secondaryAccent),
                            modifier = Modifier.testTag("voice_continuous_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.voiceSelectorLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        val activeLabel = availableVoices.firstOrNull { it.name == selectedVoiceName }?.label
                            ?: strings.defaultVoiceOption
                        OutlinedButton(
                            onClick = { showVoiceMenu = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(activeLabel, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = palette.primaryAccent)
                        }
                        DropdownMenu(
                            expanded = showVoiceMenu,
                            onDismissRequest = { showVoiceMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.defaultVoiceOption) },
                                onClick = {
                                    showVoiceMenu = false
                                    onSelectVoice("")
                                }
                            )
                            availableVoices.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        showVoiceMenu = false
                                        onSelectVoice(option.name)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.speechRateLabel, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        Text("${((speechRate * 100).roundToInt() / 100.0)}x", style = MaterialTheme.typography.labelMedium, color = palette.primaryAccent)
                    }
                    Slider(
                        value = speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = palette.primaryAccent, activeTrackColor = palette.secondaryAccent)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (language == AppLanguage.HINDI) "आवाज़ वॉल्यूम" else "Voice Volume",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text("${(ttsVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.primaryAccent)
                    }
                    Slider(
                        value = ttsVolume,
                        onValueChange = onVolumeChange,
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = palette.primaryAccent, activeTrackColor = palette.secondaryAccent)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
