package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import java.util.UUID

private const val TAG = "AppCheckInit"

enum class AppCheckProviderKind {
    DEBUG_PROVIDER,
    PLAY_INTEGRITY_PROVIDER
}

data class AppCheckStatus(
    val providerKind: AppCheckProviderKind,
    val initialized: Boolean,
    val hasIntentDebugSecret: Boolean
)

sealed interface AppCheckVerificationState {
    data object Idle : AppCheckVerificationState
    data object Checking : AppCheckVerificationState
    data class Verified(val expireTimeMillis: Long, val checkedAtMillis: Long) : AppCheckVerificationState
    data class Failed(val errorMessage: String, val checkedAtMillis: Long) : AppCheckVerificationState
}

object AppCheckContract {
    const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
    const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
    const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

    fun extractDebugToken(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    fun normalizeUuidToken(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            val parsed = UUID.fromString(trimmed)
            val normalized = parsed.toString().lowercase()
            if (normalized.length == 36 && trimmed.equals(normalized, ignoreCase = true)) {
                normalized
            } else {
                null
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun maskDebugToken(token: String?): String {
        val clean = token?.trim().orEmpty()
        if (clean.length < 8) return "••••••••"
        return "••••••••-••••-••••-••••-••••••••${clean.takeLast(4)}"
    }

    fun debugStoreName(persistenceKey: String): String =
        "$DEBUG_STORE_PREFIX$persistenceKey"
}

object AppCheckStatusRegistry {
    @Volatile
    var currentStatus: AppCheckStatus = AppCheckStatus(
        providerKind = AppCheckVariantConfigurator.providerKind,
        initialized = false,
        hasIntentDebugSecret = false
    )
        internal set
}

/**
 * Initializes FirebaseApp (if needed) and installs the build-variant-specific App Check provider
 * before any Compose UI, ViewModels, Firebase Auth, Firestore, or Firebase AI services run.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            Log.w(TAG, "FirebaseApp is not configured (google-services.json missing); skipping App Check install.")
            AppCheckStatusRegistry.currentStatus = AppCheckStatus(
                providerKind = AppCheckVariantConfigurator.providerKind,
                initialized = false,
                hasIntentDebugSecret = false
            )
            return
        }

        val installedStatus = AppCheckVariantConfigurator.install(context, intent)
        AppCheckStatusRegistry.currentStatus = installedStatus
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckStatusRegistry.currentStatus = AppCheckStatus(
            providerKind = AppCheckVariantConfigurator.providerKind,
            initialized = false,
            hasIntentDebugSecret = false
        )
    }
}
