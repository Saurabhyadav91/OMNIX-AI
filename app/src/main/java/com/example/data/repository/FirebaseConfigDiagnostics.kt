package com.example.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp

data class FirebaseConfigStatus(
    val firebaseAppInitialized: Boolean,
    val googleWebClientConfigured: Boolean,
    val firestoreDatabaseConfigured: Boolean,
    val recaptchaConfigured: Boolean,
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
        val recaptchaKey = readStringRes(context, "recaptcha_site_key").isNotBlank()

        val missing = buildList {
            if (!appInit) add("google-services.json (FirebaseApp not initialized)")
            if (!webClient) add("default_web_client_id (OAuth Web Client ID in google-services.json)")
            if (!firestoreId) add("firestore_database_id (firebase_applet_config.xml)")
            if (!recaptchaKey) add("recaptcha_site_key (firebase_applet_config.xml)")
        }

        return FirebaseConfigStatus(
            firebaseAppInitialized = appInit,
            googleWebClientConfigured = webClient,
            firestoreDatabaseConfigured = firestoreId,
            recaptchaConfigured = recaptchaKey,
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
