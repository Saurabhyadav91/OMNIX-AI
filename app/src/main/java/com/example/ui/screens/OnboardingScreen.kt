package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.ui.components.GlowCard
import com.example.ui.components.NeuralPulseOrb
import com.example.ui.theme.LocalOmnixPalette

@Composable
fun OnboardingScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    isAuthBusy: Boolean,
    isSignedIn: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignInGoogle: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmnixPalette.current
    val isHi = language == AppLanguage.HINDI

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            NeuralPulseOrb(isActive = true, size = 128.dp)

            Text(
                text = strings.onboardingWelcomeTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.onboardingSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )

            // Language selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = language == lang
                    Surface(
                        onClick = { onSelectLanguage(lang) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) palette.secondaryAccent.copy(alpha = 0.25f) else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.primaryAccent else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_lang_${lang.code}")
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

            GlowCard(highlightGlow = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OnboardingFeatureRow(
                        icon = Icons.Filled.AutoAwesome,
                        text = if (isHi) "ऑनलाइन Gemini AI + ऑफ़लाइन गणित, नोट्स, टूल्स व ऐप लॉन्चर"
                        else "Cloud Gemini AI + Offline math, notes, utilities & app launcher"
                    )
                    OnboardingFeatureRow(
                        icon = Icons.Filled.Mic,
                        text = if (isHi) "हिंदी व अंग्रेज़ी वॉइस असिस्टेंट, Quick Settings टाइल और शॉर्टकट"
                        else "Bilingual EN/HI Voice Orb, Quick Settings tile & launcher shortcuts"
                    )
                    OnboardingFeatureRow(
                        icon = Icons.Filled.Shield,
                        text = if (isHi) "कॉल, SMS और WhatsApp हमेशा आपकी स्पष्ट अनुमति के बाद खुलते हैं"
                        else "Privacy-first: calls, SMS & WhatsApp always require explicit confirmation"
                    )
                }
            }

            if (!isSignedIn) {
                OutlinedButton(
                    onClick = onSignInGoogle,
                    enabled = !isAuthBusy,
                    border = BorderStroke(1.dp, palette.primaryAccent),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_google_signin_button")
                ) {
                    if (isAuthBusy) {
                        CircularProgressIndicator(
                            color = palette.primaryAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.signInGoogleButton, color = palette.primaryAccent)
                    }
                }
            }

            Button(
                onClick = onCompleteOnboarding,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.secondaryAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_get_started_button")
            ) {
                Text(strings.onboardingGetStarted, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    val palette = LocalOmnixPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primaryAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary
        )
    }
}
