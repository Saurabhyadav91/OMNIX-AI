package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.preferences.DEFAULT_OMNIX_APP_URL
import com.example.data.preferences.DEFAULT_OMNIX_RELEASES_URL
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.ResponseStyle
import com.example.ui.AppUpdateUiState
import com.example.ui.components.GlowCard
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassBorderBlue
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.MutedSlateBlue
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    strings: OmnixStrings,
    settings: OmnixSettings,
    notesCount: Int,
    chatCount: Int,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onToggleConfirmSensitive: (Boolean) -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onSelectResponseStyle: (ResponseStyle) -> Unit,
    onUpdateAppShareUrl: (String) -> Unit,
    onShareAppUrl: (String) -> Unit,
    updateUiState: AppUpdateUiState,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHindi = settings.language == AppLanguage.HINDI
    var isExportingApk by remember { mutableStateOf(false) }
    var editableAppUrl by remember(settings.appShareUrl) { mutableStateOf(settings.appShareUrl) }

    val apkFile = remember(context) {
        val path = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
        path?.let { File(it) }
    }
    val apkSizeMb = remember(apkFile) {
        val bytes = apkFile?.takeIf { it.exists() }?.length() ?: 0L
        if (bytes > 0L) String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0)) else null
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
                        FileInputStream(source).use { input ->
                            input.copyTo(out)
                        }
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            isExportingApk = false
            onShowToast(if (saved) strings.apkSavedSuccess else strings.apkSaveFailed)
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
                    color = IceWhite
                )
            }

            // 1. Language Selection (English & Hindi)
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.languageSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = IceWhite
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
                                color = if (selected) ElectricBlue.copy(alpha = 0.28f) else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ElectricCyan else GlassBorderBlue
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
                                        color = if (selected) ElectricCyan else IceWhite
                                    )
                                    Text(
                                        text = lang.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Voice & TTS
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.voiceAudioSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = IceWhite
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
                            color = IceWhite
                        )
                        Switch(
                            checked = settings.autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IceWhite,
                                checkedTrackColor = ElectricBlue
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
                            color = MistBlue
                        )
                        Text(
                            text = "${((settings.ttsSpeechRate * 100).roundToInt() / 100.0)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Slider(
                        value = settings.ttsSpeechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricBlue
                        )
                    )
                    OutlinedButton(
                        onClick = onTestVoice,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.testVoiceLabel, color = ElectricCyan)
                    }
                }
            }

            // 3. Safety & Local Memory
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = EmeraldOnline
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.safetySectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = IceWhite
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
                                color = IceWhite
                            )
                            Text(
                                text = strings.confirmSensitiveDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistBlue
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = onToggleConfirmSensitive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IceWhite,
                                checkedTrackColor = EmeraldOnline
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isHindi) {
                            "लोकल स्टोरेज: $notesCount नोट्स/रिमाइंडर • $chatCount चैट संदेश"
                        } else {
                            "Local Storage: $notesCount notes & reminders • $chatCount saved chat messages"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }

            // 4. Free Section
            item {
                GlowCard(highlightGlow = !settings.isProPreviewEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.freePlanTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = IceWhite
                            )
                        }
                        PlanBadge(text = strings.freePlanBadge, color = EmeraldOnline)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val freeFeatures = if (isHindi) {
                        listOf(
                            "Gemini 3.8 Flash लाइव AI चैट और स्ट्रीमिंग",
                            "अंग्रेज़ी और हिंदी वॉइस इनपुट व TTS",
                            "डिवाइस पर सुरक्षित लोकल नोट्स और रिमाइंडर",
                            "कॉल और मैसेज से पहले स्पष्ट सुरक्षा पुष्टि"
                        )
                    } else {
                        listOf(
                            "Live Gemini 3.8 Flash streaming chat",
                            "English & Hindi voice input + Text-to-Speech",
                            "Local on-device notes & reminders vault",
                            "Confirmation gate before sensitive calls or messages"
                        )
                    }
                    freeFeatures.forEach { feature ->
                        PlanFeatureRow(text = feature, tint = ElectricCyan)
                    }
                }
            }

            // 5. Premium Section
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
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = GoldPremium
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.premiumPlanTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = GoldPremium
                            )
                        }
                        PlanBadge(text = strings.premiumPlanBadge, color = GoldPremium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val proFeatures = if (isHindi) {
                        listOf(
                            "कस्टम AI उत्तर शैली (संक्षिप्त, संतुलित, विस्तृत)",
                            "प्राथमिकता और गहन संदर्भ संवाद मोड",
                            "विस्तारित पर्सनल असिस्टेंट वर्कफ़्लो नियंत्रण"
                        )
                    } else {
                        listOf(
                            "Custom AI response style (Concise, Balanced, Detailed)",
                            "Extended multi-turn context & deep prompt formatting",
                            "Personal assistant voice & workflow tuning"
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
                            Text(
                                text = strings.proPreviewToggleLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Text(
                                text = strings.proPreviewDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateBlue
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.isProPreviewEnabled,
                            onCheckedChange = onToggleProPreview,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IceWhite,
                                checkedTrackColor = GoldPremium
                            ),
                            modifier = Modifier.testTag("settings_pro_preview_switch")
                        )
                    }

                    if (settings.isProPreviewEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.responseStyleLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldPremium
                        )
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

            // 6. Share App (URL)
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
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.shareAppSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = IceWhite
                            )
                        }
                        if (editableAppUrl.trim() != DEFAULT_OMNIX_APP_URL) {
                            TextButton(
                                onClick = {
                                    editableAppUrl = DEFAULT_OMNIX_APP_URL
                                    onUpdateAppShareUrl(DEFAULT_OMNIX_APP_URL)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.resetDefaultUrlButton, color = ElectricCyan)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.shareAppSectionDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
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
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = GlassBorderBlue,
                            focusedTextColor = IceWhite,
                            unfocusedTextColor = IceWhite,
                            focusedLabelColor = ElectricCyan,
                            unfocusedLabelColor = MutedSlateBlue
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
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan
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
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = IceWhite
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_share_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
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
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_copy_app_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.copyLinkButton, color = ElectricCyan)
                        }
                    }
                }
            }

            // 7. App Updates (GitHub Releases)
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
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.updatesSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = IceWhite
                            )
                        }
                        PlanBadge(text = currentVersionBadge, color = ElectricCyan)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.updatesSectionDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.autoCheckUpdatesLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IceWhite,
                                checkedTrackColor = ElectricBlue
                            ),
                            modifier = Modifier.testTag("settings_autoupdate_switch")
                        )
                    }

                    when (updateUiState) {
                        is AppUpdateUiState.Available -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${strings.updateAvailableBanner} ${updateUiState.release.tagName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldOnline
                            )
                        }
                        is AppUpdateUiState.UpToDate -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            val suffix = updateUiState.latestRelease?.tagName?.let { " ($it)" }.orEmpty()
                            Text(
                                text = "${strings.updateUpToDateLabel}$suffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldOnline
                            )
                        }
                        is AppUpdateUiState.NoReleasesYet -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.updateNoReleasesLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MistBlue
                            )
                        }
                        is AppUpdateUiState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${strings.updateCheckFailedLabel} (${updateUiState.message})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MistBlue
                            )
                        }
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (updateUiState is AppUpdateUiState.Available) {
                        Button(
                            onClick = { onDownloadUpdate(updateUiState.release.downloadUrl) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldOnline,
                                contentColor = Color(0xFF031525)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_download_update_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.updateDownloadButton)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = updateUiState !is AppUpdateUiState.Checking,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_update_button")
                    ) {
                        if (updateUiState is AppUpdateUiState.Checking) {
                            CircularProgressIndicator(
                                color = ElectricCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkingUpdatesLabel, color = ElectricCyan)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkForUpdatesButton, color = ElectricCyan)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onDownloadUpdate(DEFAULT_OMNIX_RELEASES_URL) },
                        border = BorderStroke(1.dp, GlassBorderBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_releases_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = MistBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.openReleasesPageButton, color = MistBlue)
                    }
                }
            }

            // 7. App Package (APK) Download / Export
            item {
                GlowCard(modifier = Modifier.testTag("settings_apk_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.apkSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = IceWhite
                            )
                        }
                        if (apkSizeMb != null) {
                            PlanBadge(text = "v${BuildConfig.VERSION_NAME} • $apkSizeMb", color = ElectricCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.apkSectionDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            createApkLauncher.launch("OMNIX-v${BuildConfig.VERSION_NAME}.apk")
                        },
                        enabled = !isExportingApk && apkFile?.exists() == true,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = IceWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_download_apk_button")
                    ) {
                        if (isExportingApk) {
                            CircularProgressIndicator(
                                color = IceWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.apkExportingLabel)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.apkDownloadButton)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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
            color = MistBlue
        )
    }
}
