package com.example.core

import androidx.compose.runtime.Composable

/**
 * Release builds intentionally omit all debug-token generation, editing, and clipboard tools.
 * Play Integrity attestation runs automatically in release builds.
 */
@Composable
fun AppCheckVariantDiagnosticsCard(
    isHindi: Boolean,
    onShowToast: (String) -> Unit,
    onVerificationResult: (Boolean) -> Unit = {}
) {
    // No debug token diagnostics UI in release builds.
}
