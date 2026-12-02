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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.local.NoteReminderEntity
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.GlowCard
import com.example.ui.components.NeuralPulseOrb
import com.example.ui.theme.CyberNavySurface
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassBorderBlue
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.MutedSlateBlue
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
    activeReminders: List<NoteReminderEntity>,
    recentNotes: List<NoteReminderEntity>,
    onOpenChat: () -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenSmartBrief: () -> Unit,
    onOpenCreateNote: () -> Unit,
    onOpenCreateReminder: () -> Unit,
    onRequestCall: () -> Unit,
    onRequestMessage: () -> Unit,
    onOpenNotesTab: () -> Unit,
    onToggleReminderComplete: (NoteReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val quickActions = remember(strings) {
        listOf(
            QuickActionItem(
                id = "voice_ask",
                label = strings.actionVoiceAsk,
                icon = Icons.Filled.Mic,
                accent = ElectricCyan,
                testTag = "qa_voice_ask",
                onClick = onOpenVoiceChat
            ),
            QuickActionItem(
                id = "smart_brief",
                label = strings.actionQuickDraft,
                icon = Icons.Filled.AutoAwesome,
                accent = ElectricBlue,
                testTag = "qa_smart_brief",
                onClick = onOpenSmartBrief
            ),
            QuickActionItem(
                id = "new_note",
                label = strings.actionNewNote,
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                accent = ElectricCyan,
                testTag = "qa_new_note",
                onClick = onOpenCreateNote
            ),
            QuickActionItem(
                id = "new_reminder",
                label = strings.actionNewReminder,
                icon = Icons.Filled.AddAlert,
                accent = ElectricBlue,
                testTag = "qa_new_reminder",
                onClick = onOpenCreateReminder
            ),
            QuickActionItem(
                id = "call",
                label = strings.actionCallContact,
                icon = Icons.Filled.Call,
                accent = EmeraldOnline,
                testTag = "qa_call",
                onClick = onRequestCall
            ),
            QuickActionItem(
                id = "message",
                label = strings.actionSendMessage,
                icon = Icons.AutoMirrored.Filled.Message,
                accent = ElectricCyan,
                testTag = "qa_message",
                onClick = onRequestMessage
            )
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
                        onOpenChat = onOpenChat,
                        onOpenVoiceChat = onOpenVoiceChat
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.quickActionsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = IceWhite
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
                            color = MutedSlateBlue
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
                            color = MutedSlateBlue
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
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IceWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (note.content.isNotBlank()) {
                                            Text(
                                                text = note.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MistBlue,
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
    onOpenChat: () -> Unit,
    onOpenVoiceChat: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(ElectricCyan.copy(alpha = 0.8f), ElectricBlue, GlassBorderBlue)
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .background(CyberNavySurface)
    ) {
        Image(
            painter = painterResource(id = R.drawable.omnix_hero_core_1796148968323),
            contentDescription = stringResource(id = R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(0.38f)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            DeepSpaceNavy.copy(alpha = 0.55f),
                            DeepSpaceNavy.copy(alpha = 0.88f)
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
                Text(
                    text = strings.statusReady,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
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
                        color = IceWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.heroSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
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
                        containerColor = ElectricBlue,
                        contentColor = IceWhite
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
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_voice_ask_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.voiceCommandCta, color = ElectricCyan, fontWeight = FontWeight.SemiBold)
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
    Surface(
        onClick = item.onClick,
        shape = RoundedCornerShape(18.dp),
        color = ElevatedNavyCard.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, GlassBorderBlue),
        modifier = modifier
            .height(74.dp)
            .testTag(item.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(item.accent.copy(alpha = 0.16f))
                    .border(1.dp, item.accent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = item.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = IceWhite
        )
        TextButton(onClick = onAction) {
            Text(text = actionText, color = ElectricCyan)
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
                    tint = if (item.isCompleted) EmeraldOnline else ElectricCyan
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (timeFormatted != null) {
                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }
        }
    }
}
