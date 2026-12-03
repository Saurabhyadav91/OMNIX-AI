package com.example.data.repository

import android.content.Context
import com.example.auth.GoogleAuthHelper
import com.example.core.AppCheckProviderKind
import com.example.core.AppCheckStatusRegistry
import com.google.firebase.FirebaseApp

data class FirebaseConfigStatus(
    val firebaseAppInitialized: Boolean,
    val googleWebClientConfigured: Boolean,
    val firestoreDatabaseConfigured: Boolean,
    val firestoreDatabaseId: String = "",
    val appCheckProviderKind: AppCheckProviderKind,
    val appCheckInitialized: Boolean,
    val appCheckVerified: Boolean? = null,
    val missingItems: List<String>
)

object FirebaseConfigDiagnostics {

    fun inspect(
        context: Context,
        appCheckVerified: Boolean? = null
    ): FirebaseConfigStatus {
        val appInit = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
        val webClientRaw = readStringRes(context, "default_web_client_id")
        val firestoreIdRaw = readStringRes(context, "firestore_database_id")
        val appCheckStatus = AppCheckStatusRegistry.currentStatus

        return inspectValues(
            firebaseAppInitialized = appInit,
            webClientIdRaw = webClientRaw,
            firestoreDatabaseIdRaw = firestoreIdRaw,
            appCheckProviderKind = appCheckStatus.providerKind,
            appCheckInitialized = appCheckStatus.initialized,
            appCheckVerified = appCheckVerified
        )
    }

    internal fun inspectValues(
        firebaseAppInitialized: Boolean,
        webClientIdRaw: String,
        firestoreDatabaseIdRaw: String,
        appCheckProviderKind: AppCheckProviderKind,
        appCheckInitialized: Boolean,
        appCheckVerified: Boolean? = null
    ): FirebaseConfigStatus {
        val webClientValid = GoogleAuthHelper.isValidWebClientId(webClientIdRaw)
        val firestoreClean = firestoreDatabaseIdRaw.trim()
        val firestoreValid = firestoreClean.isNotBlank() &&
            !firestoreClean.equals("(default)", ignoreCase = true)

        val missing = buildList {
            if (!firebaseAppInitialized) add("google-services.json (FirebaseApp not initialized)")
            if (!webClientValid) add("default_web_client_id (OAuth Web Client ID in google-services.json)")
            if (!firestoreValid) add("firestore_database_id (custom database ID in firebase_applet_config.xml)")
            if (firebaseAppInitialized && !appCheckInitialized) {
                add("Firebase App Check provider (${appCheckProviderKind.name})")
            }
        }

        return FirebaseConfigStatus(
            firebaseAppInitialized = firebaseAppInitialized,
            googleWebClientConfigured = webClientValid,
            firestoreDatabaseConfigured = firestoreValid,
            firestoreDatabaseId = firestoreClean,
            appCheckProviderKind = appCheckProviderKind,
            appCheckInitialized = appCheckInitialized,
            appCheckVerified = appCheckVerified,
            missingItems = missing
        )
    }

    private fun readStringRes(context: Context, name: String): String {
        return try {
            val id = context.resources.getIdentifier(name, "string", context.packageName)
            if (id != 0) context.getString(id).trim() else ""
        } catch (_: Exception) {
            ""
        }
    }
}
