package com.example.ui.screens

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.PhoneCallback
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.DeviceDiagnostics
import com.example.core.InstalledAppEntry
import com.example.core.OmnixStrings
import com.example.core.PhoneControlHelper
import com.example.core.PhoneControlState
import com.example.core.PhoneDiagnosticsAndApps
import com.example.notifications.IncomingCommEvent
import com.example.notifications.IncomingCommType
import com.example.ui.components.GlowCard
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.LocalOmnixPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControlScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    isOnline: Boolean,
    autoAnnounceIncoming: Boolean,
    isNotificationAccessGranted: Boolean,
    incomingEvents: List<IncomingCommEvent>,
    phoneControlState: PhoneControlState,
    diagnostics: DeviceDiagnostics,
    installedApps: List<InstalledAppEntry>,
    onOpenNotificationAccess: () -> Unit,
    onToggleAutoAnnounce: (Boolean) -> Unit,
    onClearIncoming: () -> Unit,
    onGenerateAiReply: (String) -> Unit,
    onSendDirectReply: (String, String) -> Unit,
    onSpeakIncoming: (IncomingCommEvent) -> Unit,
    onCallNumber: (String) -> Unit,
    onSendMessage: (String, String) -> Unit,
    onSendWhatsApp: (String, String) -> Unit,
    onGenerateMessageDraft: (topic: String, recipientName: String, onDraftReady: (String) -> Unit) -> Unit,
    onToggleFlashlight: () -> Unit,
    onMediaVolumeChange: (Int) -> Unit,
    onRingVolumeChange: (Int) -> Unit,
    onToggleRingMute: () -> Unit,
    onRefreshDiagnosticsAndApps: () -> Unit,
    onLaunchInstalledApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    val isHi = language == AppLanguage.HINDI

    var outgoingPhone by remember { mutableStateOf("") }
    var recipientName by remember { mutableStateOf("") }
    var draftTopic by remember { mutableStateOf("") }
    var messageBody by remember { mutableStateOf("") }
    var isDraftingAiMessage by remember { mutableStateOf(false) }
    var appSearchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, appSearchQuery) {
        val q = appSearchQuery.trim()
        val list = if (q.isEmpty()) installedApps else installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
        list.take(24)
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.query(
                contactUri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val pickedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val pickedNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (pickedName.isNotBlank()) recipientName = pickedName
                    if (pickedNumber.isNotBlank()) outgoingPhone = pickedNumber
                }
            }
        } catch (_: Exception) {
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
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.controlTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.controlSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            // 1. Incoming Calls & Messages Hub
            item {
                GlowCard(
                    highlightGlow = isNotificationAccessGranted,
                    modifier = Modifier.testTag("control_incoming_card")
                ) {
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
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (isNotificationAccessGranted) EmeraldOnline else GoldPremium
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.incomingHubTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = (if (isNotificationAccessGranted) EmeraldOnline else GoldPremium).copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                (if (isNotificationAccessGranted) EmeraldOnline else GoldPremium).copy(alpha = 0.65f)
                            )
                        ) {
                            Text(
                                text = if (isNotificationAccessGranted) strings.notifAccessGranted else strings.notifAccessNeeded,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNotificationAccessGranted) EmeraldOnline else GoldPremium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.notifAccessDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    if (!isNotificationAccessGranted) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onOpenNotificationAccess,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.secondaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("control_enable_listener_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.enableNotifAccessButton)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.autoAnnounceIncomingLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoAnnounceIncoming,
                            onCheckedChange = onToggleAutoAnnounce,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.secondaryAccent
                            ),
                            modifier = Modifier.testTag("control_auto_announce_switch")
                        )
                    }

                    if (incomingEvents.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onClearIncoming,
                                modifier = Modifier.testTag("control_clear_incoming_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.clearIncomingButton, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }

            if (incomingEvents.isEmpty()) {
                item {
                    GlowCard {
                        Text(
                            text = strings.noIncomingEventsYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(incomingEvents, key = { it.id }) { event ->
                    IncomingEventCard(
                        event = event,
                        strings = strings,
                        language = language,
                        isOnline = isOnline,
                        onGenerateAiReply = { onGenerateAiReply(event.id) },
                        onSendReply = { replyText -> onSendDirectReply(event.id, replyText) },
                        onCallBack = {
                            val digitOnly = event.sender.filter { it.isDigit() || it == '+' }
                            onCallNumber(digitOnly)
                        },
                        onSpeak = { onSpeakIncoming(event) }
                    )
                }
            }

            // 2. Outgoing Call, SMS & WhatsApp Composer
            item {
                GlowCard(modifier = Modifier.testTag("control_outgoing_card")) {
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
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                tint = EmeraldOnline
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.outgoingHubTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                val pickIntent = Intent(
                                    Intent.ACTION_PICK,
                                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                                )
                                contactPickerLauncher.launch(pickIntent)
                            },
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("control_pick_contact_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Contacts,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pickContactButton, color = palette.primaryAccent)
                        }
                    }

                    if (recipientName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = recipientName,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = outgoingPhone,
                        onValueChange = { outgoingPhone = it },
                        label = { Text(strings.phoneNumberLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        colors = omnixTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_phone_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftTopic,
                            onValueChange = { draftTopic = it },
                            label = { Text(strings.aiDraftTopicHint) },
                            singleLine = true,
                            colors = omnixTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_ai_topic_input")
                        )
                        Button(
                            onClick = {
                                val topic = draftTopic.ifBlank { messageBody }.ifBlank {
                                    if (isHi) "हालचाल पूछने के लिए विनम्र संदेश" else "Polite quick check-in message"
                                }
                                isDraftingAiMessage = true
                                onGenerateMessageDraft(topic, recipientName) { generated ->
                                    isDraftingAiMessage = false
                                    if (generated.isNotBlank()) {
                                        messageBody = generated
                                    }
                                }
                            },
                            enabled = !isDraftingAiMessage,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.secondaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("control_ai_draft_button")
                        ) {
                            if (isDraftingAiMessage) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.aiDraftMessageButton)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = messageBody,
                        onValueChange = { messageBody = it },
                        label = { Text(strings.messageBodyLabel) },
                        minLines = 2,
                        maxLines = 4,
                        colors = omnixTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_message_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onCallNumber(outgoingPhone) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldOnline,
                                contentColor = Color(0xFF031525)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("control_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.actionCallContact, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }

                        Button(
                            onClick = { onSendMessage(outgoingPhone, messageBody) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.secondaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("control_send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Message,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openMessaging, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }

                        Button(
                            onClick = { onSendWhatsApp(outgoingPhone, messageBody) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF128C7E),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("control_send_whatsapp_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openWhatsAppLabel, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }

            // 3. Phone Hardware & System Controls
            item {
                GlowCard(modifier = Modifier.testTag("control_device_card")) {
                    Text(
                        text = strings.deviceControlTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        onClick = onToggleFlashlight,
                        shape = RoundedCornerShape(16.dp),
                        color = if (phoneControlState.flashlightOn) {
                            palette.primaryAccent.copy(alpha = 0.2f)
                        } else {
                            palette.elevatedCard
                        },
                        border = BorderStroke(
                            1.dp,
                            if (phoneControlState.flashlightOn) palette.primaryAccent else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("control_flashlight_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (phoneControlState.flashlightOn) {
                                        Icons.Filled.FlashlightOn
                                    } else {
                                        Icons.Filled.FlashlightOff
                                    },
                                    contentDescription = strings.flashlightLabel,
                                    tint = if (phoneControlState.flashlightOn) palette.primaryAccent else palette.textSecondary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = strings.flashlightLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = if (phoneControlState.flashlightOn) strings.flashlightOn else strings.flashlightOff,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (phoneControlState.flashlightOn) palette.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.mediaVolumeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${phoneControlState.mediaVolume} / ${phoneControlState.mediaMaxVolume}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryAccent
                        )
                    }
                    Slider(
                        value = phoneControlState.mediaVolume.toFloat(),
                        onValueChange = { onMediaVolumeChange(it.roundToInt()) },
                        valueRange = 0f..phoneControlState.mediaMaxVolume.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primaryAccent,
                            activeTrackColor = palette.secondaryAccent
                        ),
                        modifier = Modifier.testTag("control_media_volume_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.ringVolumeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${phoneControlState.ringVolume} / ${phoneControlState.ringMaxVolume}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldOnline
                        )
                    }
                    Slider(
                        value = phoneControlState.ringVolume.toFloat(),
                        onValueChange = { onRingVolumeChange(it.roundToInt()) },
                        valueRange = 0f..phoneControlState.ringMaxVolume.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = EmeraldOnline,
                            activeTrackColor = EmeraldOnline
                        ),
                        modifier = Modifier.testTag("control_ring_volume_slider")
                    )

                    OutlinedButton(
                        onClick = onToggleRingMute,
                        border = BorderStroke(
                            1.dp,
                            if (phoneControlState.isRingMuted) GoldPremium else MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("control_mute_ring_button")
                    ) {
                        Icon(
                            imageVector = if (phoneControlState.isRingMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.Filled.RingVolume
                            },
                            contentDescription = null,
                            tint = if (phoneControlState.isRingMuted) GoldPremium else palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.muteRingButton,
                            color = if (phoneControlState.isRingMuted) GoldPremium else palette.primaryAccent
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeviceQuickChip(strings.wifiControlLabel, Icons.Filled.Wifi, "control_wifi_chip") {
                            PhoneControlHelper.openWifiPanel(context)
                        }
                        DeviceQuickChip(strings.internetControlLabel, Icons.Filled.Public, "control_internet_chip") {
                            PhoneControlHelper.openInternetPanel(context)
                        }
                        DeviceQuickChip(strings.bluetoothControlLabel, Icons.Filled.Bluetooth, "control_bluetooth_chip") {
                            PhoneControlHelper.openBluetoothSettings(context)
                        }
                        DeviceQuickChip(strings.cameraControlLabel, Icons.Filled.CameraAlt, "control_camera_chip") {
                            PhoneControlHelper.openCamera(context)
                        }
                        DeviceQuickChip(strings.alarmControlLabel, Icons.Filled.Alarm, "control_alarm_chip") {
                            PhoneControlHelper.openSetAlarm(context)
                        }
                        DeviceQuickChip(strings.displayControlLabel, Icons.Filled.Brightness6, "control_display_chip") {
                            PhoneControlHelper.openDisplaySettings(context)
                        }
                        DeviceQuickChip(strings.batteryControlLabel, Icons.Filled.BatteryStd, "control_battery_chip") {
                            PhoneControlHelper.openBatterySettings(context)
                        }
                    }
                }
            }

            // 4. Live Device Diagnostics & App Permissions
            item {
                GlowCard(modifier = Modifier.testTag("control_diagnostics_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Devices, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.deviceDiagnosticsTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }
                        IconButton(onClick = onRefreshDiagnosticsAndApps) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = palette.primaryAccent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val chargingText = if (diagnostics.isCharging) {
                        if (isHi) "चार्ज हो रहा है" else "Charging"
                    } else {
                        if (isHi) "बैटरी पर" else "On Battery"
                    }
                    Text(
                        text = "${diagnostics.deviceModel} • Android ${diagnostics.androidVersion} (SDK ${diagnostics.sdkInt})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagStatPill(
                            label = if (diagnostics.batteryPercent >= 0) "${diagnostics.batteryPercent}% ($chargingText)" else chargingText,
                            accent = EmeraldOnline
                        )
                        DiagStatPill(
                            label = String.format(
                                Locale.US,
                                "Storage: %.1f / %.1f GB free",
                                diagnostics.availableStorageGb,
                                diagnostics.totalStorageGb
                            ),
                            accent = palette.primaryAccent
                        )
                        DiagStatPill(
                            label = "RAM: ${diagnostics.freeRamMb} / ${diagnostics.totalRamMb} MB free",
                            accent = palette.secondaryAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { PhoneDiagnosticsAndApps.openAppPermissionsSettings(context) },
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("control_permissions_button")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.permissionsManagerButton, color = palette.primaryAccent)
                    }
                }
            }

            // 5. Installed App Search & Launcher
            item {
                GlowCard(modifier = Modifier.testTag("control_apps_launcher_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${strings.installedAppsTitle} (${installedApps.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = appSearchQuery,
                        onValueChange = { appSearchQuery = it },
                        label = { Text(strings.searchAppsHint) },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = palette.primaryAccent)
                        },
                        singleLine = true,
                        colors = omnixTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_app_search_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (filteredApps.isEmpty()) {
                        Text(
                            text = if (isHi) "कोई मेल खाने वाला ऐप नहीं मिला।" else "No matching launchable apps found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredApps.forEach { entry ->
                                Surface(
                                    onClick = { onLaunchInstalledApp(entry.packageName) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.elevatedCard,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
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
private fun DiagStatPill(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun IncomingEventCard(
    event: IncomingCommEvent,
    strings: OmnixStrings,
    language: AppLanguage,
    isOnline: Boolean,
    onGenerateAiReply: () -> Unit,
    onSendReply: (String) -> Unit,
    onCallBack: () -> Unit,
    onSpeak: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    var replyDraft by remember(event.id, event.aiSuggestedReply) {
        mutableStateOf(event.aiSuggestedReply.orEmpty())
    }
    val timeText = remember(event.timestampMillis, language) {
        val locale = if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
        SimpleDateFormat("hh:mm a", locale).format(Date(event.timestampMillis))
    }
    val isCall = event.type == IncomingCommType.CALL
    val accent = if (isCall) EmeraldOnline else palette.primaryAccent

    GlowCard(
        highlightGlow = isCall,
        modifier = Modifier.testTag("incoming_event_${event.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = if (isCall) strings.incomingCallBadge else strings.incomingMsgBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${event.appName} • $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = onSpeak,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = strings.testVoiceLabel,
                    tint = palette.primaryAccent
                )
            }
        }

        Text(
            text = event.sender,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (event.body.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = event.body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onGenerateAiReply,
                enabled = !event.isGeneratingReply && isOnline,
                border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                if (event.isGeneratingReply) {
                    CircularProgressIndicator(
                        color = palette.primaryAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.aiReplyButton, color = palette.primaryAccent)
            }

            if (isCall) {
                Button(
                    onClick = onCallBack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldOnline,
                        contentColor = Color(0xFF031525)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PhoneCallback,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.callBackButton)
                }
            }
        }

        if (!isCall || replyDraft.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = replyDraft,
                    onValueChange = { replyDraft = it },
                    label = { Text(strings.replyInputLabel) },
                    singleLine = true,
                    colors = omnixTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSendReply(replyDraft) },
                    enabled = replyDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.secondaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.sendReplyButton,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceQuickChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalOmnixPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.elevatedCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = palette.primaryAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun omnixTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalOmnixPalette.current.primaryAccent,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedTextColor = LocalOmnixPalette.current.textPrimary,
    unfocusedTextColor = LocalOmnixPalette.current.textPrimary,
    focusedLabelColor = LocalOmnixPalette.current.primaryAccent,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
