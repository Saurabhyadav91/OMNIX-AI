package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.local.NoteReminderEntity
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.GlowCard
import com.example.ui.components.NeuralPulseOrb
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalOmnixPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QuickActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    isOnline: Boolean,
    memoriesCount: Int,
    activeReminders: List<NoteReminderEntity>,
    recentNotes: List<NoteReminderEntity>,
    onOpenChat: () -> Unit,
    onQuickAskSubmit: (String) -> Unit,
    onOpenVoiceAssistant: () -> Unit,
    onOpenSmartBrief: () -> Unit,
    onOpenCreateNote: () -> Unit,
    onOpenCreateReminder: () -> Unit,
    onRequestCall: () -> Unit,
    onRequestMessage: () -> Unit,
    onOpenHubTab: () -> Unit,
    onOpenMemoryScreen: () -> Unit,
    onOpenNotesTab: () -> Unit,
    onToggleReminderComplete: (NoteReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmnixPalette.current
    var visible by remember { mutableStateOf(false) }
    var quickInput by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { visible = true }

    val quickActions = remember(strings, palette, memoriesCount) {
        listOf(
            QuickActionItem("voice_ask", strings.actionVoiceAsk, Icons.Filled.Mic, palette.primaryAccent, "qa_voice_ask", onOpenVoiceAssistant),
            QuickActionItem("smart_brief", strings.actionQuickDraft, Icons.Filled.AutoAwesome, palette.secondaryAccent, "qa_smart_brief", onOpenSmartBrief),
            QuickActionItem("life_hub", strings.actionLifeTools, Icons.Filled.Explore, palette.primaryAccent, "qa_life_hub", onOpenHubTab),
            QuickActionItem("memory_vault", "${strings.actionMemoryVault} ($memoriesCount)", Icons.Filled.Psychology, palette.secondaryAccent, "qa_memory_vault", onOpenMemoryScreen),
            QuickActionItem("new_note", strings.actionNewNote, Icons.AutoMirrored.Filled.NoteAdd, palette.primaryAccent, "qa_new_note", onOpenCreateNote),
            QuickActionItem("new_reminder", strings.actionNewReminder, Icons.Filled.AddAlert, palette.secondaryAccent, "qa_new_reminder", onOpenCreateReminder),
            QuickActionItem("call", strings.actionCallContact, Icons.Filled.Call, EmeraldOnline, "qa_call", onRequestCall),
            QuickActionItem("message", strings.actionSendMessage, Icons.AutoMirrored.Filled.Message, palette.primaryAccent, "qa_message", onRequestMessage)
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + slideInVertically { -24 }
                ) {
                    HeroCommandCard(
                        strings = strings,
                        isOnline = isOnline,
                        memoriesCount = memoriesCount,
                        onOpenChat = onOpenChat,
                        onOpenVoiceChat = onOpenVoiceAssistant,
                        onOpenMemory = onOpenMemoryScreen
                    )
                }
            }

            // Inline Quick Ask Input Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        placeholder = { Text(strings.chatInputPlaceholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (quickInput.isNotBlank()) {
                                    onQuickAskSubmit(quickInput)
                                    quickInput = ""
                                }
                            }
                        ),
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
                            .testTag("dashboard_quick_input")
                    )
                    Surface(
                        onClick = {
                            if (quickInput.isNotBlank()) {
                                onQuickAskSubmit(quickInput)
                                quickInput = ""
                            } else {
                                onOpenChat()
                            }
                        },
                        shape = CircleShape,
                        color = palette.secondaryAccent,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("dashboard_quick_send")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.askOmnixCta,
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.quickActionsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth > 540.dp) 3 else 2
                        val rows = quickActions.chunked(columns)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { action ->
                                        QuickActionTile(
                                            item = action,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionPreviewHeader(
                    title = strings.upcomingRemindersTitle,
                    actionText = strings.viewAll,
                    onAction = onOpenNotesTab
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (activeReminders.isEmpty()) {
                    GlowCard(onClick = onOpenCreateReminder) {
                        Text(
                            text = strings.noRemindersYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeReminders.take(3).forEach { reminder ->
                            DashboardReminderRow(
                                item = reminder,
                                language = language,
                                onToggle = { onToggleReminderComplete(reminder) },
                                onOpen = onOpenNotesTab
                            )
                        }
                    }
                }
            }

            item {
                SectionPreviewHeader(
                    title = strings.recentNotesTitle,
                    actionText = strings.viewAll,
                    onAction = onOpenNotesTab
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (recentNotes.isEmpty()) {
                    GlowCard(onClick = onOpenCreateNote) {
                        Text(
                            text = strings.noNotesYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentNotes.take(3).forEach { note ->
                            GlowCard(onClick = onOpenNotesTab) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = palette.primaryAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (note.content.isNotBlank()) {
                                            Text(
                                                text = note.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HeroCommandCard(
    strings: OmnixStrings,
    isOnline: Boolean,
    memoriesCount: Int,
    onOpenChat: () -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenMemory: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(palette.primaryAccent.copy(alpha = 0.8f), palette.secondaryAccent, MaterialTheme.colorScheme.outline)
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .background(palette.surfaceCard)
    ) {
        Image(
            painter = painterResource(id = R.drawable.omnix_hero_core_1796148968323),
            contentDescription = stringResource(id = R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(if (palette.isDark) 0.35f else 0.14f)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.surfaceCard.copy(alpha = 0.6f),
                            palette.backgroundTop.copy(alpha = 0.88f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectivityStatusPill(isOnline = isOnline, strings = strings)
                Surface(
                    onClick = onOpenMemory,
                    shape = RoundedCornerShape(50),
                    color = palette.primaryAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${strings.actionMemoryVault}: $memoriesCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NeuralPulseOrb(
                    isActive = isOnline,
                    size = 76.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.heroTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.heroSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenChat,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.secondaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_ask_omnix_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.askOmnixCta, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onOpenVoiceChat,
                    border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_voice_ask_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.voiceCommandCta, color = palette.primaryAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    item: QuickActionItem,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmnixPalette.current
    Surface(
        onClick = item.onClick,
        shape = RoundedCornerShape(18.dp),
        color = palette.elevatedCard.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(72.dp)
            .testTag(item.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(item.accent.copy(alpha = 0.16f))
                    .border(1.dp, item.accent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = item.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionPreviewHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )
        TextButton(onClick = onAction) {
            Text(text = actionText, color = palette.primaryAccent)
        }
    }
}

@Composable
private fun DashboardReminderRow(
    item: NoteReminderEntity,
    language: AppLanguage,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    val timeFormatted = remember(item.reminderAtMillis, language) {
        item.reminderAtMillis?.let { millis ->
            val locale = if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
            SimpleDateFormat("dd MMM • hh:mm a", locale).format(Date(millis))
        }
    }

    GlowCard(onClick = onOpen) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (item.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = stringResource(id = R.string.cd_toggle_complete),
                    tint = if (item.isCompleted) EmeraldOnline else palette.primaryAccent
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (timeFormatted != null) {
                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryAccent
                    )
                }
            }
        }
    }
}
