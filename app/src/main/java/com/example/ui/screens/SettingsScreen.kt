package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.core.PhoneDiagnosticsAndApps
import com.example.data.preferences.AccentPalette
import com.example.data.preferences.DEFAULT_OMNIX_APP_URL
import com.example.data.preferences.DEFAULT_OMNIX_RELEASES_URL
import com.example.data.preferences.FREE_DAILY_AI_LIMIT
import com.example.data.preferences.NetworkPreference
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.PRO_DAILY_AI_LIMIT
import com.example.data.preferences.ResponseStyle
import com.example.ui.AppUpdateUiState
import com.example.ui.components.GlowCard
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.LocalOmnixPalette
import com.google.firebase.auth.FirebaseUser
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    strings: OmnixStrings,
    settings: OmnixSettings,
    currentUser: FirebaseUser?,
    isAuthBusy: Boolean,
    memoriesCount: Int,
    notesCount: Int,
    chatCount: Int,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onSelectNetworkPreference: (NetworkPreference) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onToggleAssistantNotification: (Boolean) -> Unit,
    onToggleConfirmSensitive: (Boolean) -> Unit,
    onToggleCloudMemorySync: (Boolean) -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onOpenMemoryVault: () -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onSelectResponseStyle: (ResponseStyle) -> Unit,
    onUpdateAppShareUrl: (String) -> Unit,
    onShareAppUrl: (String) -> Unit,
    updateUiState: AppUpdateUiState,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onExportDataJson: suspend () -> String,
    onDeleteAllData: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    val scope = rememberCoroutineScope()
    val isHindi = settings.language == AppLanguage.HINDI

    var isExportingApk by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var editableAppUrl by remember(settings.appShareUrl) { mutableStateOf(settings.appShareUrl) }

    val apkFile = remember(context) {
        val path = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
        path?.let { File(it) }
    }
    val apkSizeMb = remember(apkFile) {
        val bytes = apkFile?.takeIf { it.exists() }?.length() ?: 0L
        if (bytes > 0L) String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0)) else null
    }

    val createApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { destinationUri: Uri? ->
        if (destinationUri == null) return@rememberLauncherForActivityResult
        val source = apkFile
        if (source == null || !source.exists()) {
            onShowToast(strings.apkSaveFailed)
            return@rememberLauncherForActivityResult
        }
        isExportingApk = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        FileInputStream(source).use { input -> input.copyTo(out) }
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            isExportingApk = false
            onShowToast(if (saved) strings.apkSavedSuccess else strings.apkSaveFailed)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destinationUri: Uri? ->
        if (destinationUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jsonPayload = onExportDataJson()
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        out.write(jsonPayload.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            onShowToast(
                if (saved) {
                    if (isHindi) "डेटा JSON के रूप में सेव हो गया।" else "User data exported to JSON."
                } else {
                    if (isHindi) "JSON एक्सपोर्ट विफल रहा।" else "Failed to export data."
                }
            )
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleAssistantNotification(true)
        } else {
            onToggleAssistantNotification(false)
            onShowToast(strings.notifPermissionNeededToast)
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
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
            }

            // 1. Google Account & Cloud Sync
            item {
                GlowCard(
                    highlightGlow = currentUser != null,
                    modifier = Modifier.testTag("settings_account_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = if (currentUser != null) EmeraldOnline else palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.accountSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (currentUser != null) {
                        Text(
                            text = currentUser.displayName ?: "OMNIX User",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        if (!currentUser.email.isNullOrBlank()) {
                            Text(
                                text = currentUser.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudSync,
                                        contentDescription = null,
                                        tint = palette.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.cloudSyncToggleLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                }
                                Text(
                                    text = strings.cloudSyncDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.cloudMemorySyncEnabled,
                                onCheckedChange = onToggleCloudMemorySync,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = EmeraldOnline
                                ),
                                modifier = Modifier.testTag("settings_cloud_sync_switch")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            enabled = !isAuthBusy,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_signout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = palette.textSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.signOutButton, color = palette.textSecondary)
                        }
                    } else {
                        Text(
                            text = strings.signedOutDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onSignInGoogle,
                            enabled = !isAuthBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.secondaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_google_signin_button")
                        ) {
                            if (isAuthBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(strings.signInGoogleButton)
                        }
                    }
                }
            }

            // 2. Appearance (Light / Dark + Accent Palettes)
            item {
                GlowCard(modifier = Modifier.testTag("settings_theme_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.themeSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = settings.isDarkTheme,
                            onClick = { onToggleDarkTheme(true) },
                            leadingIcon = { Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text(strings.darkThemeLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                selectedLabelColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_dark_theme_chip")
                        )
                        FilterChip(
                            selected = !settings.isDarkTheme,
                            onClick = { onToggleDarkTheme(false) },
                            leadingIcon = { Icon(Icons.Filled.LightMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text(strings.lightThemeLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                selectedLabelColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_light_theme_chip")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.accentColorLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentPalette.entries.forEach { accent ->
                            val selected = settings.accentPalette == accent
                            val dotColor = Color(accent.primaryHex)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectAccentPalette(accent) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                },
                                label = { Text(if (isHindi) accent.labelHi else accent.labelEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = dotColor.copy(alpha = 0.2f),
                                    selectedLabelColor = if (palette.isDark) dotColor else palette.textPrimary
                                )
                            )
                        }
                    }
                }
            }

            // 3. Language & Network Mode
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.languageSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) palette.secondaryAccent.copy(alpha = 0.24f) else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryAccent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_lang_${lang.code}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) palette.primaryAccent else palette.textPrimary
                                    )
                                    Text(
                                        text = lang.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.networkModeSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NetworkPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = settings.networkPreference == pref,
                                onClick = { onSelectNetworkPreference(pref) },
                                label = { Text(if (isHindi) pref.labelHi else pref.labelEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = palette.primaryAccent
                                )
                            )
                        }
                    }
                }
            }

            // 4. Voice, TTS & Quick-Launch Notification
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.voiceAudioSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.autoSpeakLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Switch(
                            checked = settings.autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.secondaryAccent
                            ),
                            modifier = Modifier.testTag("settings_autospeak_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.speechRateLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${((settings.ttsSpeechRate * 100).roundToInt() / 100.0)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryAccent
                        )
                    }
                    Slider(
                        value = settings.ttsSpeechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primaryAccent,
                            activeTrackColor = palette.secondaryAccent
                        )
                    )
                    OutlinedButton(
                        onClick = onTestVoice,
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.testVoiceLabel, color = palette.primaryAccent)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.assistantNotifLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = strings.assistantNotifDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.assistantNotificationEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                onToggleAssistantNotification(enable)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.secondaryAccent
                            ),
                            modifier = Modifier.testTag("settings_quick_notif_switch")
                        )
                    }
                }
            }

            // 5. Privacy, Consent, Quota, Memory & Data Ownership
            item {
                val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
                val usedToday = if (settings.dailyAiUsageDate == todayIso) settings.dailyAiUsageCount else 0
                val dailyCap = if (settings.isProPreviewEnabled) PRO_DAILY_AI_LIMIT else FREE_DAILY_AI_LIMIT
                val quotaFraction = (usedToday.toFloat() / dailyCap.toFloat()).coerceIn(0f, 1f)

                GlowCard(modifier = Modifier.testTag("settings_privacy_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldOnline)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.safetySectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.confirmSensitiveLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.confirmSensitiveDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = onToggleConfirmSensitive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EmeraldOnline
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.dailyUsageLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "$usedToday / $dailyCap",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { quotaFraction },
                        color = palette.primaryAccent,
                        trackColor = palette.elevatedCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isHindi) {
                            "लोकल वॉल्ट: $memoriesCount मेमोरी • $notesCount नोट्स • $chatCount संदेश"
                        } else {
                            "Local Vault: $memoriesCount memories • $notesCount notes & reminders • $chatCount messages"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryAccent
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenMemoryVault,
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_open_memory_button")
                        ) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.actionMemoryVault, color = palette.primaryAccent, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { PhoneDiagnosticsAndApps.openAppPermissionsSettings(context) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_permissions_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.permissionsManagerButton, color = palette.textSecondary, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportJsonLauncher.launch("omnix-backup-$todayIso.json")
                            },
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_export_json_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportDataButton, color = palette.primaryAccent, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { confirmDeleteAll = true },
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_delete_all_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.deleteAllDataButton, color = CrimsonError, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = strings.privacyPolicyTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldOnline
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.privacyPolicySummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 6. Free Plan Card
            item {
                GlowCard(highlightGlow = !settings.isProPreviewEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.freePlanTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        PlanBadge(text = strings.freePlanBadge, color = EmeraldOnline)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val freeFeatures = if (isHindi) {
                        listOf(
                            "Gemini 4 Hydrogen लाइव AI चैट, इमेज व PDF विश्लेषण",
                            "अंग्रेज़ी और हिंदी वॉइस इनपुट, वॉइस चयन व TTS",
                            "ऑफ़लाइन कैलकुलेटर, यूनिट कन्वर्टर, नोट्स व ऐप लॉन्चर",
                            "कॉल, SMS और WhatsApp से पहले स्पष्ट सुरक्षा पुष्टि"
                        )
                    } else {
                        listOf(
                            "Live Gemini 4 Hydrogen streaming chat, image & PDF analysis",
                            "English & Hindi voice input, voice selection & TTS",
                            "Offline calculator, unit converter, notes & app launcher",
                            "Explicit confirmation gate before calls, SMS, or WhatsApp"
                        )
                    }
                    freeFeatures.forEach { feature ->
                        PlanFeatureRow(text = feature, tint = palette.primaryAccent)
                    }
                }
            }

            // 7. Pro Plan Preview Card
            item {
                GlowCard(
                    highlightGlow = settings.isProPreviewEnabled,
                    modifier = Modifier.testTag("settings_premium_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = GoldPremium)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.premiumPlanTitle, style = MaterialTheme.typography.titleLarge, color = GoldPremium)
                        }
                        PlanBadge(text = strings.premiumPlanBadge, color = GoldPremium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val proFeatures = if (isHindi) {
                        listOf(
                            "कस्टम AI उत्तर शैली (संक्षिप्त, संतुलित, विस्तृत)",
                            "500/दिन विस्तारित क्लाउड AI कोटा प्रीव्यू",
                            "पर्सनल मेमोरी और लगातार वॉइस संवाद मोड"
                        )
                    } else {
                        listOf(
                            "Custom AI response style (Concise, Balanced, Detailed)",
                            "500/day expanded Cloud AI quota preview",
                            "Deep personal memory context & continuous voice mode"
                        )
                    }
                    proFeatures.forEach { feature ->
                        PlanFeatureRow(text = feature, tint = GoldPremium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.proPreviewToggleLabel, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(strings.proPreviewDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.isProPreviewEnabled,
                            onCheckedChange = onToggleProPreview,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GoldPremium),
                            modifier = Modifier.testTag("settings_pro_preview_switch")
                        )
                    }

                    if (settings.isProPreviewEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(strings.responseStyleLabel, style = MaterialTheme.typography.labelLarge, color = GoldPremium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ResponseStyle.entries.forEach { style ->
                                val label = if (isHindi) style.labelHi else style.labelEn
                                FilterChip(
                                    selected = settings.responseStyle == style,
                                    onClick = { onSelectResponseStyle(style) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldPremium.copy(alpha = 0.22f),
                                        selectedLabelColor = GoldPremium
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 8. Share App (URL)
            item {
                GlowCard(
                    highlightGlow = true,
                    modifier = Modifier.testTag("settings_share_app_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.shareAppSectionTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        if (editableAppUrl.trim() != DEFAULT_OMNIX_APP_URL) {
                            TextButton(
                                onClick = {
                                    editableAppUrl = DEFAULT_OMNIX_APP_URL
                                    onUpdateAppShareUrl(DEFAULT_OMNIX_APP_URL)
                                }
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.resetDefaultUrlButton, color = palette.primaryAccent)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.shareAppSectionDesc, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editableAppUrl,
                        onValueChange = { next ->
                            editableAppUrl = next
                            val trimmed = next.trim()
                            if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
                                onUpdateAppShareUrl(trimmed)
                            }
                        },
                        label = { Text(strings.shareAppUrlLabel) },
                        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = palette.primaryAccent) },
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
                            .testTag("settings_share_url_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editableAppUrl.trim() == DEFAULT_OMNIX_APP_URL,
                            onClick = {
                                editableAppUrl = DEFAULT_OMNIX_APP_URL
                                onUpdateAppShareUrl(DEFAULT_OMNIX_APP_URL)
                            },
                            label = { Text(strings.sharePresetWebLink) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                selectedLabelColor = palette.primaryAccent
                            )
                        )
                        FilterChip(
                            selected = editableAppUrl.trim() == DEFAULT_OMNIX_RELEASES_URL,
                            onClick = {
                                editableAppUrl = DEFAULT_OMNIX_RELEASES_URL
                                onUpdateAppShareUrl(DEFAULT_OMNIX_RELEASES_URL)
                            },
                            label = { Text(strings.sharePresetApkLink) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                selectedLabelColor = palette.primaryAccent
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val target = editableAppUrl.trim()
                                if (target.startsWith("https://") || target.startsWith("http://")) {
                                    onUpdateAppShareUrl(target)
                                    onShareAppUrl(target)
                                } else {
                                    onShowToast(strings.shareAppInvalidUrlError)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_share_app_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.shareAppButton)
                        }

                        OutlinedButton(
                            onClick = {
                                val target = editableAppUrl.trim()
                                if (target.startsWith("https://") || target.startsWith("http://")) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("OMNIX App URL", target))
                                    onUpdateAppShareUrl(target)
                                    onShowToast(strings.appUrlCopiedSuccess)
                                } else {
                                    onShowToast(strings.shareAppInvalidUrlError)
                                }
                            },
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_copy_app_url_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.copyLinkButton, color = palette.primaryAccent)
                        }
                    }
                }
            }

            // 9. App Updates (GitHub Releases)
            item {
                val currentVersionBadge = if (BuildConfig.CI_BUILD_NUMBER > 0) {
                    "v${BuildConfig.VERSION_NAME}-b${BuildConfig.CI_BUILD_NUMBER}"
                } else {
                    "v${BuildConfig.VERSION_NAME}"
                }
                GlowCard(
                    highlightGlow = updateUiState is AppUpdateUiState.Available,
                    modifier = Modifier.testTag("settings_updates_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.updatesSectionTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        PlanBadge(text = currentVersionBadge, color = palette.primaryAccent)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.updatesSectionDesc, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.autoCheckUpdatesLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.secondaryAccent),
                            modifier = Modifier.testTag("settings_autoupdate_switch")
                        )
                    }

                    when (updateUiState) {
                        is AppUpdateUiState.Available -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("${strings.updateAvailableBanner} ${updateUiState.release.tagName}", style = MaterialTheme.typography.labelLarge, color = EmeraldOnline)
                        }
                        is AppUpdateUiState.UpToDate -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            val suffix = updateUiState.latestRelease?.tagName?.let { " ($it)" }.orEmpty()
                            Text("${strings.updateUpToDateLabel}$suffix", style = MaterialTheme.typography.labelMedium, color = EmeraldOnline)
                        }
                        is AppUpdateUiState.NoReleasesYet -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(strings.updateNoReleasesLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        }
                        is AppUpdateUiState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("${strings.updateCheckFailedLabel} (${updateUiState.message})", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        }
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (updateUiState is AppUpdateUiState.Available) {
                        Button(
                            onClick = { onDownloadUpdate(updateUiState.release.downloadUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline, contentColor = Color(0xFF031525)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_download_update_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.updateDownloadButton)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = updateUiState !is AppUpdateUiState.Checking,
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_update_button")
                    ) {
                        if (updateUiState is AppUpdateUiState.Checking) {
                            CircularProgressIndicator(color = palette.primaryAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkingUpdatesLabel, color = palette.primaryAccent)
                        } else {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkForUpdatesButton, color = palette.primaryAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onDownloadUpdate(DEFAULT_OMNIX_RELEASES_URL) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_releases_button")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.openReleasesPageButton, color = palette.textSecondary)
                    }
                }
            }

            // 10. App Package (APK) Export
            item {
                GlowCard(modifier = Modifier.testTag("settings_apk_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.apkSectionTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        if (apkSizeMb != null) {
                            PlanBadge(text = "v${BuildConfig.VERSION_NAME} • $apkSizeMb", color = palette.primaryAccent)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.apkSectionDesc, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { createApkLauncher.launch("OMNIX-v${BuildConfig.VERSION_NAME}.apk") },
                        enabled = !isExportingApk && apkFile?.exists() == true,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_download_apk_button")
                    ) {
                        if (isExportingApk) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.apkExportingLabel)
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.apkDownloadButton)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = palette.surfaceCard,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteAllDataButton) },
            text = {
                Text(
                    if (isHindi) {
                        "यह डिवाइस से सभी चैट, मेमोरी, नोट्स, रिमाइंडर और सिंक किए गए क्लाउड मेमोरी आइटम स्थायी रूप से हटा देगा।"
                    } else {
                        "This permanently deletes all local chats, personal memories, notes, reminders, and synced cloud memories."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAll = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError, contentColor = Color.White)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { confirmDeleteAll = false },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlanBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PlanFeatureRow(text: String, tint: Color) {
    val palette = LocalOmnixPalette.current
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}
