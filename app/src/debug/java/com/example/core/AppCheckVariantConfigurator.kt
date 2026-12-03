package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckDebug"

object AppCheckVariantConfigurator {
    val providerKind: AppCheckProviderKind = AppCheckProviderKind.DEBUG_PROVIDER

    @Volatile
    private var providerInstalled: Boolean = false

    @Volatile
    private var lastIntentSecretProvided: Boolean = false

    fun install(context: Context, intent: Intent?): AppCheckStatus {
        val debugToken = AppCheckContract.extractDebugToken(
            intent?.getStringExtra(AppCheckContract.DEBUG_TOKEN_EXTRA)
        )

        if (debugToken != null) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                AppCheckContract.debugStoreName(persistenceKey),
                Context.MODE_PRIVATE
            )
            // Synchronous commit() ensures the debug secret is persisted before DebugAppCheckProviderFactory reads it.
            prefs.edit()
                .putString(AppCheckContract.DEBUG_SECRET_KEY, debugToken)
                .commit()
            lastIntentSecretProvided = true
            Log.d(TAG, "App Check debug secret configured from launch intent.")

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            providerInstalled = true
            Log.d(TAG, "DebugAppCheckProviderFactory installed with launch intent debug secret.")
        } else if (!providerInstalled) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            providerInstalled = true
            Log.i(
                TAG,
                "DebugAppCheckProviderFactory installed. For physical devices, register your DebugAppCheckProvider UUID in Firebase Console."
            )
        }

        return AppCheckStatus(
            providerKind = providerKind,
            initialized = providerInstalled,
            hasIntentDebugSecret = lastIntentSecretProvided
        )
    }

    /**
     * Persists a valid UUID debug secret into the local debug SharedPreferences contract and
     * refreshes DebugAppCheckProviderFactory immediately (debug builds only, never logged).
     */
    fun applyLocalDebugToken(context: Context, rawUuid: String): Result<String> {
        val normalized = AppCheckContract.normalizeUuidToken(rawUuid)
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid UUID (e.g. xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx).")
            )

        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isEmpty()) {
                return Result.failure(
                    IllegalStateException("FirebaseApp is not initialized (google-services.json missing in APK).")
                )
            }
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                AppCheckContract.debugStoreName(persistenceKey),
                Context.MODE_PRIVATE
            )
            val saved = prefs.edit()
                .putString(AppCheckContract.DEBUG_SECRET_KEY, normalized)
                .commit()
            if (!saved) {
                return Result.failure(IllegalStateException("Failed to write local debug token preference."))
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            providerInstalled = true
            lastIntentSecretProvided = true
            AppCheckStatusRegistry.currentStatus = AppCheckStatus(
                providerKind = providerKind,
                initialized = true,
                hasIntentDebugSecret = true
            )
            Log.d(TAG, "Local debug token updated and DebugAppCheckProviderFactory refreshed.")
            Result.success(normalized)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update local App Check debug token", e)
            Result.failure(e)
        }
    }

    fun generateAndApplyDebugToken(context: Context): Result<String> =
        applyLocalDebugToken(context, UUID.randomUUID().toString())

    /**
     * Uses the official public FirebaseAppCheck.getAppCheckToken(true) API to test whether
     * Firebase accepts this device's current debug attestation without exposing any raw JWT.
     */
    fun verifyLiveToken(
        context: Context,
        onResult: (AppCheckVerificationState) -> Unit
    ) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            onResult(
                AppCheckVerificationState.Failed(
                    errorMessage = "FirebaseApp is not configured (google-services.json missing).",
                    checkedAtMillis = System.currentTimeMillis()
                )
            )
            return
        }
        onResult(AppCheckVerificationState.Checking)
        try {
            FirebaseAppCheck.getInstance()
                .getAppCheckToken(true)
                .addOnSuccessListener { tokenResult ->
                    onResult(
                        AppCheckVerificationState.Verified(
                            expireTimeMillis = tokenResult.expireTimeMillis,
                            checkedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
                .addOnFailureListener { exc ->
                    onResult(
                        AppCheckVerificationState.Failed(
                            errorMessage = exc.localizedMessage ?: "App Check token request failed.",
                            checkedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
        } catch (e: Exception) {
            onResult(
                AppCheckVerificationState.Failed(
                    errorMessage = e.localizedMessage ?: "Unable to verify App Check token.",
                    checkedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }
}
