package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.EditNote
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.data.local.NoteReminderEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.core.PendingSensitiveAction
import com.example.core.SensitiveActionType
import com.example.data.local.ItemPriority
import com.example.data.repository.AppReleaseInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberNavySurface
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassBorderBlue
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.MutedSlateBlue

@Composable
fun OmnixBrandHeader(
    language: AppLanguage,
    isOnline: Boolean,
    strings: OmnixStrings,
    onToggleLanguage: () -> Unit,
    onShareApp: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(palette.primaryAccent, palette.secondaryAccent)),
                        shape = CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.omnix_launcher_icon_1796148967737),
                    contentDescription = stringResource(id = R.string.cd_omnix_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            letterSpacing = 3.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ConnectivityStatusDot(isOnline = isOnline)
                }
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryAccent.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = onShareApp,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(palette.elevatedCard)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .testTag("header_share_app_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(id = R.string.cd_share_app),
                tint = palette.primaryAccent,
                modifier = Modifier.size(18.dp)
            )
        }

        if (onOpenSettings != null) {
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.elevatedCard)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .testTag("header_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = strings.navSettings,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            onClick = onToggleLanguage,
            shape = RoundedCornerShape(50),
            color = palette.elevatedCard,
            border = BorderStroke(1.dp, palette.secondaryAccent.copy(alpha = 0.6f)),
            modifier = Modifier.testTag("language_toggle_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EN",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (language == AppLanguage.ENGLISH) palette.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "हिन्दी",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (language == AppLanguage.HINDI) palette.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ConnectivityStatusDot(isOnline: Boolean) {
    val dotColor by animateColorAsState(
        targetValue = if (isOnline) EmeraldOnline else AmberWarning,
        label = "connectivity_dot"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(dotColor)
    )
}

@Composable
fun ConnectivityStatusPill(
    isOnline: Boolean,
    strings: OmnixStrings,
    modifier: Modifier = Modifier
) {
    val color = if (isOnline) EmeraldOnline else AmberWarning
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isOnline) strings.statusOnline else strings.statusOffline,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    highlightGlow: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    val borderBrush = if (highlightGlow) {
        Brush.linearGradient(
            listOf(palette.primaryAccent, palette.secondaryAccent, palette.primaryAccent.copy(alpha = 0.5f))
        )
    } else {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.outline, palette.secondaryAccent.copy(alpha = 0.4f))
        )
    }

    val baseModifier = modifier
        .clip(RoundedCornerShape(20.dp))
        .background(
            Brush.verticalGradient(
                listOf(
                    palette.elevatedCard.copy(alpha = 0.94f),
                    palette.surfaceCard.copy(alpha = 0.96f)
                )
            )
        )
        .border(1.dp, borderBrush, RoundedCornerShape(20.dp))
        .let { mod ->
            if (onClick != null) mod.clickable(onClick = onClick) else mod
        }

    Column(
        modifier = baseModifier.padding(16.dp),
        content = content
    )
}

@Composable
fun NeuralPulseOrb(
    isActive: Boolean,
    rmsLevel: Float = 0f,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "neural_orb")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 850 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 2800 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = this.size.minDimension / 2f
                val activeBoost = if (isActive) 0.14f * rmsLevel else 0f
                val outerRadius = baseRadius * (pulse + activeBoost).coerceAtMost(1.22f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.primaryAccent.copy(alpha = if (isActive) 0.45f else 0.25f),
                            palette.secondaryAccent.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(palette.primaryAccent, palette.secondaryAccent, Color.Transparent, palette.primaryAccent)
                    ),
                    startAngle = rotation,
                    sweepAngle = 220f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                drawArc(
                    color = palette.secondaryAccent.copy(alpha = 0.45f),
                    startAngle = -rotation * 0.7f,
                    sweepAngle = 140f,
                    useCenter = false,
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.primaryAccent, palette.secondaryAccent, DeepCobalt)
                )
            )
        }
    }
}

@Composable
fun TypingIndicatorDots(modifier: Modifier = Modifier) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 0), RepeatMode.Reverse),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 160), RepeatMode.Reverse),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 320), RepeatMode.Reverse),
        label = "dot3"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(dot1, dot2, dot3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size((7 + alpha * 2).dp)
                    .clip(CircleShape)
                    .background(palette.primaryAccent.copy(alpha = alpha))
            )
        }
    }
}

@Composable
fun SensitiveActionConfirmDialog(
    action: PendingSensitiveAction,
    strings: OmnixStrings,
    onDismiss: () -> Unit,
    onConfirm: (phoneNumber: String, messageBody: String) -> Unit
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    var phone by remember(action) { mutableStateOf(action.phoneNumber) }
    var body by remember(action) { mutableStateOf(action.messageBody) }
    val isCall = action.type == SensitiveActionType.CALL
    val isWhatsApp = action.type == SensitiveActionType.WHATSAPP

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryAccent.copy(alpha = 0.2f))
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCall) Icons.Filled.Call else Icons.Filled.Shield,
                    contentDescription = null,
                    tint = palette.primaryAccent
                )
            }
        },
        title = {
            Text(
                text = if (isCall) strings.confirmCallTitle else strings.confirmMessageTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.sensitiveActionWarning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phoneNumberLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedLabelColor = palette.primaryAccent,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sensitive_action_phone_input")
                )
                if (!isCall) {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(strings.messageBodyLabel) },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.primaryAccent,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sensitive_action_message_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(phone, body) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isWhatsApp) EmeraldOnline else palette.secondaryAccent,
                    contentColor = if (isWhatsApp) DeepSpaceNavy else Color.White
                ),
                modifier = Modifier.testTag("sensitive_action_confirm_button")
            ) {
                Icon(
                    imageVector = if (isCall) Icons.Filled.Call else Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    when {
                        isCall -> strings.openDialer
                        isWhatsApp -> strings.openWhatsAppLabel
                        else -> strings.openMessaging
                    }
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("sensitive_action_cancel_button")
            ) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateNoteReminderDialog(
    initialIsReminder: Boolean,
    editingItem: NoteReminderEntity? = null,
    language: AppLanguage,
    strings: OmnixStrings,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit = {},
    onSave: (title: String, content: String, isReminder: Boolean, reminderAtMillis: Long?, priority: ItemPriority) -> Unit
) {
    val context = LocalContext.current
    val initialPriority = remember(editingItem) {
        ItemPriority.entries.firstOrNull { it.name == editingItem?.priority } ?: ItemPriority.NORMAL
    }
    var isReminder by remember(editingItem, initialIsReminder) {
        mutableStateOf(editingItem?.isReminder ?: initialIsReminder)
    }
    var title by remember(editingItem) { mutableStateOf(editingItem?.title.orEmpty()) }
    var content by remember(editingItem) { mutableStateOf(editingItem?.content.orEmpty()) }
    var priority by remember(editingItem) { mutableStateOf(initialPriority) }
    var selectedPresetMinutes by remember(editingItem, initialIsReminder) {
        mutableStateOf(if (editingItem?.reminderAtMillis != null) -1 else 60)
    }
    var customReminderMillis by remember(editingItem) {
        mutableStateOf(
            editingItem?.reminderAtMillis ?: (System.currentTimeMillis() + 60 * 60_000L)
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            onShowToast(strings.notifPermissionNeededToast)
        }
        val reminderTime = if (isReminder) customReminderMillis else null
        onSave(title, content, isReminder, reminderTime, priority)
    }

    val scheduleOptions = remember(language) {
        if (language == AppLanguage.HINDI) {
            listOf(1 to "1 मिनट", 30 to "30 मिनट", 60 to "1 घंटा", 180 to "3 घंटे", 1440 to "कल")
        } else {
            listOf(1 to "1 min", 30 to "30 min", 60 to "1 hour", 180 to "3 hours", 1440 to "Tomorrow")
        }
    }

    val formattedTime = remember(customReminderMillis, language) {
        val locale = if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
        SimpleDateFormat("dd MMM • hh:mm a", locale).format(Date(customReminderMillis))
    }

    val dialogTitle = when {
        editingItem != null && isReminder -> strings.editReminderTitle
        editingItem != null && !isReminder -> strings.editNoteTitle
        isReminder -> strings.createReminderTitle
        else -> strings.createNoteTitle
    }

    val palette = com.example.ui.theme.LocalOmnixPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isReminder) Icons.Filled.NotificationsActive else Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = palette.primaryAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dialogTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = palette.textSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isReminder,
                        onClick = { isReminder = false },
                        label = { Text(strings.filterNotes) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = palette.primaryAccent
                        )
                    )
                    FilterChip(
                        selected = isReminder,
                        onClick = {
                            isReminder = true
                            if (selectedPresetMinutes == 60 && customReminderMillis < System.currentTimeMillis()) {
                                customReminderMillis = System.currentTimeMillis() + 60 * 60_000L
                            }
                        },
                        label = { Text(strings.filterReminders) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = palette.primaryAccent
                        )
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.titleLabel) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedLabelColor = palette.primaryAccent,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(strings.contentLabel) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedLabelColor = palette.primaryAccent,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input")
                )

                Text(
                    text = strings.priorityLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ItemPriority.entries.forEach { itemPriority ->
                        val label = if (language == AppLanguage.HINDI) itemPriority.labelHi else itemPriority.labelEn
                        FilterChip(
                            selected = priority == itemPriority,
                            onClick = { priority = itemPriority },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.28f),
                                selectedLabelColor = palette.primaryAccent
                            )
                        )
                    }
                }

                if (isReminder) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.reminderTimeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryAccent
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        scheduleOptions.forEach { (minutes, label) ->
                            FilterChip(
                                selected = selectedPresetMinutes == minutes,
                                onClick = {
                                    selectedPresetMinutes = minutes
                                    customReminderMillis = System.currentTimeMillis() + minutes * 60_000L
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = palette.primaryAccent
                                )
                            )
                        }
                        FilterChip(
                            selected = selectedPresetMinutes == -1,
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = customReminderMillis
                                }
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        val picked = Calendar.getInstance().apply {
                                            set(Calendar.HOUR_OF_DAY, hourOfDay)
                                            set(Calendar.MINUTE, minute)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                            if (timeInMillis <= System.currentTimeMillis()) {
                                                add(Calendar.DAY_OF_YEAR, 1)
                                            }
                                        }
                                        selectedPresetMinutes = -1
                                        customReminderMillis = picked.timeInMillis
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(strings.customTimeLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primaryAccent.copy(alpha = 0.2f),
                                selectedLabelColor = palette.primaryAccent
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isReminder && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPerm) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            return@Button
                        }
                    }
                    val reminderTime = if (isReminder) customReminderMillis else null
                    onSave(title, content, isReminder, reminderTime, priority)
                },
                enabled = title.isNotBlank() || content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.secondaryAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    strings: OmnixStrings,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit,
    onDownloadUpdate: () -> Unit
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    val currentLabel = if (BuildConfig.CI_BUILD_NUMBER > 0) {
        "v${BuildConfig.VERSION_NAME}-b${BuildConfig.CI_BUILD_NUMBER}"
    } else {
        "v${BuildConfig.VERSION_NAME}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("update_available_dialog"),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryAccent.copy(alpha = 0.22f))
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = palette.primaryAccent
                )
            }
        },
        title = {
            Text(
                text = strings.updateDialogTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.updateDialogSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevatedCard,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.updateCurrentVersionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = currentLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.updateLatestVersionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryAccent
                            )
                            Text(
                                text = release.tagName.ifBlank { release.title },
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldOnline
                            )
                        }
                    }
                }
                if (release.notes.isNotBlank()) {
                    Text(
                        text = release.notes.take(240),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                androidx.compose.material3.TextButton(
                    onClick = onSkipVersion,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(strings.updateSkipButton, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadUpdate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.secondaryAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("update_download_confirm_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.updateDownloadButton)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(strings.updateLaterButton, color = palette.textSecondary)
            }
        }
    )
}
