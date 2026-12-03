package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private const val TAG = "AppCheckRelease"

object AppCheckVariantConfigurator {
    val providerKind: AppCheckProviderKind = AppCheckProviderKind.PLAY_INTEGRITY_PROVIDER

    @Volatile
    private var providerInstalled: Boolean = false

    fun install(context: Context, intent: Intent?): AppCheckStatus {
        if (!providerInstalled) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
            providerInstalled = true
            Log.i(TAG, "PlayIntegrityAppCheckProviderFactory installed.")
        }
        return AppCheckStatus(
            providerKind = providerKind,
            initialized = providerInstalled,
            hasIntentDebugSecret = false
        )
    }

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
                .getAppCheckToken(false)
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
                            errorMessage = exc.localizedMessage ?: "Play Integrity verification failed.",
                            checkedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
        } catch (e: Exception) {
            onResult(
                AppCheckVerificationState.Failed(
                    errorMessage = e.localizedMessage ?: "Unable to verify Play Integrity token.",
                    checkedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }
}
