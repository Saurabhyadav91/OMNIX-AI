package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.material.icons.filled.CloudQueue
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
import androidx.compose.material.icons.filled.Sync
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
import com.example.billing.PlayBillingUiState
import com.example.core.AppCheckProviderKind
import com.example.core.AppCheckVariantDiagnosticsCard
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.core.PhoneDiagnosticsAndApps
import com.example.data.preferences.AccentPalette
import com.example.data.preferences.DEFAULT_OMNIX_APP_URL
import com.example.data.preferences.DEFAULT_OMNIX_RELEASES_URL
import com.example.data.preferences.FREE_DAILY_AI_LIMIT
import com.example.data.preferences.NetworkPreference
import com.example.data.preferences.OmnixSettings
import com.example.data.preferences.QuotaPolicy
import com.example.data.preferences.ResponseStyle
import com.example.data.preferences.SubscriptionTier
import com.example.data.repository.BackendUrlValidator
import com.example.data.repository.FirebaseConfigStatus
import com.example.ui.AppUpdateUiState
import com.example.ui.BackendHealthUiState
import com.example.ui.components.GlowCard
import com.example.ui.theme.AmberWarning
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    strings: OmnixStrings,
    settings: OmnixSettings,
    currentUser: FirebaseUser?,
    isAuthBusy: Boolean,
    firebaseConfigStatus: FirebaseConfigStatus,
    backendHealthState: BackendHealthUiState,
    billingUiState: PlayBillingUiState,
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
    onSelectResponseStyle: (ResponseStyle) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onToggleBackendGateway: (Boolean) -> Unit,
    onTestBackendConnection: () -> Unit,
    onSyncBackendNow: () -> Unit,
    onSubscribePro: (Activity) -> Unit,
    onRestorePlayPurchases: () -> Unit,
    onUpdateAppShareUrl: (String) -> Unit,
    onShareAppUrl: (String) -> Unit,
    updateUiState: AppUpdateUiState,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onExportDataJson: suspend () -> String,
    onDeleteAllData: () -> Unit,
    onShowToast: (String) -> Unit,
    onAppCheckVerificationResult: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val palette = LocalOmnixPalette.current
    val scope = rememberCoroutineScope()
    val isHindi = settings.language == AppLanguage.HINDI

    var isExportingApk by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var editableAppUrl by remember(settings.appShareUrl) { mutableStateOf(settings.appShareUrl) }
    var editableBackendUrl by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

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

            // 1. Google Account, Cloud Sync & Firebase Config Diagnostics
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

                    Spacer(modifier = Modifier.height(12.dp))
                    val firebaseHealthy = firebaseConfigStatus.missingItems.isEmpty()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (firebaseHealthy) EmeraldOnline else AmberWarning).copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            (if (firebaseHealthy) EmeraldOnline else AmberWarning).copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = strings.firebaseDiagTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (firebaseHealthy) EmeraldOnline else AmberWarning
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val providerLabel = when (firebaseConfigStatus.appCheckProviderKind) {
                                AppCheckProviderKind.DEBUG_PROVIDER ->
                                    if (isHindi) "Debug Provider (Debug APK)" else "Debug Provider (Debug APK)"
                                AppCheckProviderKind.PLAY_INTEGRITY_PROVIDER ->
                                    if (isHindi) "Play Integrity Provider (Release APK)" else "Play Integrity Provider (Release APK)"
                            }
                            if (firebaseHealthy) {
                                Text(
                                    text = if (isHindi) {
                                        "Firebase, Firestore, Google Auth और App Check ($providerLabel) सक्रिय हैं।"
                                    } else {
                                        "FirebaseApp, Firestore, Google Auth, and App Check ($providerLabel) are active."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                if (firebaseConfigStatus.firestoreDatabaseId.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (isHindi) {
                                            "Firestore DB: ${firebaseConfigStatus.firestoreDatabaseId}"
                                        } else {
                                            "Firestore DB: ${firebaseConfigStatus.firestoreDatabaseId}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldOnline
                                    )
                                }
                                if (firebaseConfigStatus.appCheckVerified != null) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (firebaseConfigStatus.appCheckVerified) {
                                            if (isHindi) "App Check स्थिति: लाइव सत्यापित ✓" else "App Check status: Live verified ✓"
                                        } else {
                                            if (isHindi) "App Check स्थिति: टोकन सत्यापन विफल (नीचे जाँचें)" else "App Check status: Verification failed (see diagnostics below)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (firebaseConfigStatus.appCheckVerified) EmeraldOnline else CrimsonError
                                    )
                                }
                                if (firebaseConfigStatus.appCheckProviderKind == AppCheckProviderKind.DEBUG_PROVIDER) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isHindi) {
                                            "Phone-Only Setup: नीचे दिए 'App Check Debug टूल' से UUID जनरेट/कॉपी करके Firebase Console → App Check → Manage debug tokens में जोड़ें।"
                                        } else {
                                            "Phone-Only Setup: Use the App Check Debug Setup card below to generate/save a UUID and register it in Firebase Console → App Check → Manage debug tokens."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            } else {
                                Text(
                                    text = "Missing: ${firebaseConfigStatus.missingItems.joinToString(", ")}. App Check mode: $providerLabel.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberWarning
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    AppCheckVariantDiagnosticsCard(
                        isHindi = isHindi,
                        onShowToast = onShowToast,
                        onVerificationResult = onAppCheckVerificationResult
                    )
                }
            }

            // 2. Companion FastAPI Backend Gateway
            item {
                val urlValidation = remember(editableBackendUrl) {
                    BackendUrlValidator.normalizeAndValidate(editableBackendUrl)
                }
                GlowCard(
                    highlightGlow = settings.useBackendGateway,
                    modifier = Modifier.testTag("settings_backend_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.backendSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }
                        if (backendHealthState is BackendHealthUiState.Healthy) {
                            PlanBadge(text = "ONLINE", color = EmeraldOnline)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.backendSectionDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editableBackendUrl,
                        onValueChange = {
                            editableBackendUrl = it
                            onSaveBackendUrl(it)
                        },
                        label = { Text(strings.backendUrlLabel) },
                        placeholder = { Text("https://api.yourdomain.com") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_backend_url_input")
                    )
                    if (editableBackendUrl.isNotBlank() && urlValidation.isFailure) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = urlValidation.exceptionOrNull()?.message.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonError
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
                                text = strings.backendGatewayToggleLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.backendGatewayToggleDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.useBackendGateway,
                            onCheckedChange = onToggleBackendGateway,
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldOnline),
                            modifier = Modifier.testTag("settings_backend_gateway_switch")
                        )
                    }

                    when (backendHealthState) {
                        is BackendHealthUiState.Healthy -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Connected • Model: ${backendHealthState.info.aiModel} • AI key configured: ${backendHealthState.info.providerConfigured} • Play API ready: ${backendHealthState.info.playBillingConfigured}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                        }
                        is BackendHealthUiState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = backendHealthState.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonError
                            )
                        }
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestBackendConnection,
                            enabled = backendHealthState !is BackendHealthUiState.Checking && editableBackendUrl.isNotBlank(),
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_backend_test_button")
                        ) {
                            Text(
                                text = if (backendHealthState is BackendHealthUiState.Checking) "..." else strings.backendTestButton,
                                color = palette.primaryAccent
                            )
                        }

                        Button(
                            onClick = onSyncBackendNow,
                            enabled = currentUser != null && urlValidation.isSuccess,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.secondaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_backend_sync_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.backendSyncButton, maxLines = 1)
                        }
                    }
                }
            }

            // 3. Appearance (Light / Dark + Accent Palettes)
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

            // 4. Language & Network Mode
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

            // 5. Voice, TTS & Quick-Launch Notification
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

            // 6. Privacy, Consent, Quota, Memory & Data Ownership
            item {
                val todayIso = remember { QuotaPolicy.currentIsoDate() }
                val quotaSnapshot = remember(settings, todayIso) {
                    QuotaPolicy.resolveEffectiveQuota(settings, todayIso)
                }
                val usedToday = quotaSnapshot.usedToday
                val dailyCap = quotaSnapshot.dailyLimit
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
                            text = "$usedToday / $dailyCap (${settings.verifiedTier.name})",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (quotaSnapshot.isLimitReached) AmberWarning else palette.primaryAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { quotaFraction },
                        color = if (quotaSnapshot.isLimitReached) AmberWarning else palette.primaryAccent,
                        trackColor = palette.elevatedCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    if (quotaSnapshot.isLimitReached) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isHindi) {
                                "आज की AI सीमा पूरी हो गई है (ऑफ़लाइन टूल्स उपलब्ध हैं)।"
                            } else {
                                "Daily AI limit reached (offline tools remain available)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }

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

            // 7. OMNIX Core (Free) + Response Style (All Free)
            item {
                GlowCard(highlightGlow = settings.verifiedTier == SubscriptionTier.FREE) {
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
                            "Gemini लाइव AI चैट, इमेज व PDF विश्लेषण",
                            "अंग्रेज़ी और हिंदी वॉइस इनपुट, मल्टी-वॉइस स्टाइल व TTS",
                            "ऑफ़लाइन कैलकुलेटर, यूनिट कन्वर्टर, नोट्स, मेमोरी व ऐप लॉन्चर",
                            "कस्टम AI उत्तर शैली (संक्षिप्त, संतुलित, विस्तृत)"
                        )
                    } else {
                        listOf(
                            "Live Gemini streaming chat, image & PDF analysis",
                            "English & Hindi voice input, multiple voice styles & TTS",
                            "Offline calculator, unit converter, notes, memory & app launcher",
                            "Custom AI Response Styles (Concise, Balanced, Detailed)"
                        )
                    }
                    freeFeatures.forEach { feature ->
                        PlanFeatureRow(text = feature, tint = palette.primaryAccent)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(strings.responseStyleLabel, style = MaterialTheme.typography.labelLarge, color = palette.primaryAccent)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResponseStyle.entries.forEach { style ->
                            val label = if (isHindi) style.labelHi else style.labelEn
                            FilterChip(
                                selected = settings.responseStyle == style,
                                onClick = { onSelectResponseStyle(style) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = palette.primaryAccent
                                ),
                                modifier = Modifier.testTag("settings_response_style_${style.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 8. OMNIX Pro — Authentic Google Play Billing + Server Verification
            item {
                val isVerifiedPro = settings.verifiedTier == SubscriptionTier.PRO
                GlowCard(
                    highlightGlow = isVerifiedPro,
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
                        PlanBadge(
                            text = if (isVerifiedPro) "PRO VERIFIED" else strings.premiumPlanBadge,
                            color = if (isVerifiedPro) EmeraldOnline else GoldPremium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val proFeatures = if (isHindi) {
                        listOf(
                            "500/दिन सर्वर-सत्यापित क्लाउड AI कोटा",
                            "Google Play बिलिंग और FastAPI सर्वर रसीद सत्यापन",
                            "प्राथमिकता के साथ क्रॉस-डिवाइस मेमोरी बैकएंड सिंक"
                        )
                    } else {
                        listOf(
                            "500/day server-enforced Cloud AI request quota",
                            "Real Google Play Billing with FastAPI Developer API receipt verification",
                            "Authenticated backend gateway profile & memory sync"
                        )
                    }
                    proFeatures.forEach { feature ->
                        PlanFeatureRow(text = feature, tint = GoldPremium)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    when (billingUiState) {
                        is PlayBillingUiState.ProductReady -> {
                            Text(
                                text = "${billingUiState.productTitle} — ${billingUiState.formattedPrice}",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldPremium
                            )
                        }
                        is PlayBillingUiState.Unavailable -> {
                            Text(
                                text = billingUiState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        }
                        is PlayBillingUiState.VerifyingOnServer -> {
                            Text(
                                text = if (isHindi) "सर्वर पर खरीद की पुष्टि हो रही है..." else "Verifying purchase on FastAPI backend...",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryAccent
                            )
                        }
                        is PlayBillingUiState.Error -> {
                            Text(
                                text = billingUiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonError
                            )
                        }
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (activity != null) onSubscribePro(activity)
                            },
                            enabled = activity != null && !isVerifiedPro &&
                                billingUiState is PlayBillingUiState.ProductReady,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPremium,
                                contentColor = Color(0xFF1A1400)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_play_subscribe_button")
                        ) {
                            Text(
                                text = if (isVerifiedPro) "Pro Active" else strings.playBillingSubscribeButton,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onRestorePlayPurchases,
                            border = BorderStroke(1.dp, GoldPremium.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_play_restore_button")
                        ) {
                            Text(strings.playBillingRestoreButton, color = GoldPremium, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.playBillingNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            // 9. Share App (URL)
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

            // 10. App Updates (GitHub Releases)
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

            // 11. App Package (APK) Export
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
