package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalOmnixPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val FIREBASE_APPCHECK_CONSOLE_URL = "https://console.firebase.google.com/project/_/appcheck/apps"

@Composable
fun AppCheckVariantDiagnosticsCard(
    isHindi: Boolean,
    onShowToast: (String) -> Unit,
    onVerificationResult: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current

    var verificationState by remember { mutableStateOf<AppCheckVerificationState>(AppCheckVerificationState.Idle) }
    var uuidInput by remember { mutableStateOf("") }
    var activeSessionUuid by remember { mutableStateOf<String?>(null) }
    var revealUuid by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.primaryAccent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appcheck_debug_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHindi) {
                        "App Check Debug टूल (केवल Debug APK)"
                    } else {
                        "App Check Debug Setup (Phone-Only)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
            }

            Text(
                text = if (isHindi) {
                    "Firebase SDK बिना PC/Logcat के आंतरिक टोकन वापस नहीं पढ़ता। केवल अपने फ़ोन से ठीक करने के लिए:\n1) Firebase Console खोलें → Apps → ⋮ → Manage debug tokens → Add debug token।\n2) या तो Console में \"Generate token\" दबाकर नीचे पेस्ट करें, या नीचे \"Generate Debug UUID\" दबाकर UUID कॉपी करें और Console में Save करें।\n3) फिर \"Test App Check\" दबाएँ।"
                } else {
                    "Firebase's SDK does not expose its internal auto-generated UUID via a public getter without PC Logcat. To fix it using only your phone:\n1) Open Firebase Console → App Check → Apps → ⋮ → Manage debug tokens → Add debug token.\n2) Either tap \"Generate token\" in Console and paste it below, OR tap \"Generate Debug UUID\" below, copy it into Console, and Save.\n3) Tap \"Test App Check\" below to verify."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            // Live Verification Result Banner
            when (val st = verificationState) {
                is AppCheckVerificationState.Idle -> Unit
                is AppCheckVerificationState.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "App Check टोकन की जांच हो रही है..." else "Checking live App Check token...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                is AppCheckVerificationState.Verified -> {
                    val expiryFormatted = remember(st.expireTimeMillis) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(st.expireTimeMillis))
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldOnline.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldOnline,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) {
                                    "App Check सत्यापित! (वैध टोकन प्राप्त, समाप्ति: $expiryFormatted)"
                                } else {
                                    "App Check verified! Valid token obtained (expires $expiryFormatted)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldOnline
                            )
                        }
                    }
                }
                is AppCheckVerificationState.Failed -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CrimsonError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = st.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonError
                            )
                        }
                    }
                }
            }

            // Action Row: Test App Check & Open Firebase Console
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        AppCheckVariantConfigurator.verifyLiveToken(context) { newState ->
                            verificationState = newState
                            when (newState) {
                                is AppCheckVerificationState.Verified -> onVerificationResult(true)
                                is AppCheckVerificationState.Failed -> onVerificationResult(false)
                                else -> Unit
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("appcheck_test_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "Test App Check" else "Test App Check")
                }

                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FIREBASE_APPCHECK_CONSOLE_URL)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            onShowToast(
                                if (isHindi) "ब्राउज़र नहीं खुल सका।" else "Unable to open browser."
                            )
                        }
                    },
                    border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("appcheck_open_console_button")
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindi) "Firebase Console" else "Firebase Console",
                        color = palette.primaryAccent
                    )
                }
            }

            // Local Debug UUID Field (Masked by default)
            OutlinedTextField(
                value = uuidInput,
                onValueChange = { uuidInput = it },
                singleLine = true,
                label = {
                    Text(
                        if (isHindi) "Debug Token UUID पेस्ट या जनरेट करें"
                        else "Paste or Generate Debug Token UUID"
                    )
                },
                placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                visualTransformation = if (revealUuid) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { revealUuid = !revealUuid },
                        modifier = Modifier.testTag("appcheck_reveal_toggle")
                    ) {
                        Icon(
                            imageVector = if (revealUuid) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (revealUuid) "Hide debug UUID" else "Reveal debug UUID",
                            tint = palette.textSecondary
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primaryAccent,
                    unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.4f),
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appcheck_token_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        AppCheckVariantConfigurator.generateAndApplyDebugToken(context)
                            .onSuccess { generated ->
                                uuidInput = generated
                                activeSessionUuid = generated
                                verificationState = AppCheckVerificationState.Idle
                                onShowToast(
                                    if (isHindi) {
                                        "नया Debug UUID बन गया! इसे कॉपी करके Firebase Console में Save करें।"
                                    } else {
                                        "Generated & activated local UUID! Copy it and register it in Firebase Console."
                                    }
                                )
                            }
                            .onFailure { err ->
                                onShowToast(err.localizedMessage ?: "Failed to generate debug UUID.")
                            }
                    },
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("appcheck_generate_uuid_button")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindi) "Generate UUID" else "Generate UUID",
                        color = AmberWarning
                    )
                }

                Button(
                    onClick = {
                        AppCheckVariantConfigurator.applyLocalDebugToken(context, uuidInput)
                            .onSuccess { saved ->
                                uuidInput = saved
                                activeSessionUuid = saved
                                verificationState = AppCheckVerificationState.Idle
                                onShowToast(
                                    if (isHindi) {
                                        "Debug टोकन सेव हो गया! अब 'Test App Check' दबाएँ।"
                                    } else {
                                        "Debug token saved! Tap 'Test App Check' to verify."
                                    }
                                )
                            }
                            .onFailure { err ->
                                onShowToast(err.localizedMessage ?: "Invalid UUID format.")
                            }
                    },
                    enabled = uuidInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldOnline,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("appcheck_save_token_button")
                ) {
                    Text(if (isHindi) "Save & Activate" else "Save & Activate")
                }
            }

            val copyTarget = activeSessionUuid ?: AppCheckContract.normalizeUuidToken(uuidInput)
            if (copyTarget != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.textSecondary.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (revealUuid) copyTarget else AppCheckContract.maskDebugToken(copyTarget),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("OMNIX App Check Debug UUID", copyTarget))
                                onShowToast(
                                    if (isHindi) "Debug UUID क्लिपबोर्ड पर कॉपी हो गया।"
                                    else "Debug UUID copied to clipboard."
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("appcheck_copy_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "Copy UUID" else "Copy UUID")
                        }
                    }
                }
            }
        }
    }
}
