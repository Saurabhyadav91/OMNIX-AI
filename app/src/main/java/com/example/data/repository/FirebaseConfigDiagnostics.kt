package com.example.data.repository

import android.content.Context
import com.example.core.AppCheckProviderKind
import com.example.core.AppCheckStatusRegistry
import com.google.firebase.FirebaseApp

data class FirebaseConfigStatus(
    val firebaseAppInitialized: Boolean,
    val googleWebClientConfigured: Boolean,
    val firestoreDatabaseConfigured: Boolean,
    val appCheckProviderKind: AppCheckProviderKind,
    val appCheckInitialized: Boolean,
    val missingItems: List<String>
)

object FirebaseConfigDiagnostics {

    fun inspect(context: Context): FirebaseConfigStatus {
        val appInit = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
        val webClient = readStringRes(context, "default_web_client_id").isNotBlank()
        val firestoreId = readStringRes(context, "firestore_database_id").isNotBlank()
        val appCheckStatus = AppCheckStatusRegistry.currentStatus

        val missing = buildList {
            if (!appInit) add("google-services.json (FirebaseApp not initialized)")
            if (!webClient) add("default_web_client_id (OAuth Web Client ID in google-services.json)")
            if (!firestoreId) add("firestore_database_id (firebase_applet_config.xml)")
            if (appInit && !appCheckStatus.initialized) {
                add("Firebase App Check provider (${appCheckStatus.providerKind.name})")
            }
        }

        return FirebaseConfigStatus(
            firebaseAppInitialized = appInit,
            googleWebClientConfigured = webClient,
            firestoreDatabaseConfigured = firestoreId,
            appCheckProviderKind = appCheckStatus.providerKind,
            appCheckInitialized = appCheckStatus.initialized,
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
