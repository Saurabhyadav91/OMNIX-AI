package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthHelper"

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data object NoSavedAccounts : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

object GoogleAuthHelper {

    fun currentFirebaseUser(context: Context): FirebaseUser? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) return null
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
    }

    suspend fun attemptAutoSignIn(activityContext: Context): FirebaseUser? {
        if (FirebaseApp.getApps(activityContext).isEmpty()) return null
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { return it }

        val webClientId = readWebClientId(activityContext)
        if (!isValidWebClientId(webClientId)) return null

        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                auth.signInWithCredential(firebaseCredential).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): GoogleSignInResult {
        if (FirebaseApp.getApps(activityContext).isEmpty()) {
            return GoogleSignInResult.Error("Firebase is not configured in this APK build (google-services.json missing).")
        }
        val webClientId = readWebClientId(activityContext)
        if (!isValidWebClientId(webClientId)) {
            return GoogleSignInResult.Error(
                "Valid Google OAuth Web Client ID is missing. Restore real google-services.json (with client_type: 3 web client) and enable Google Sign-In in Firebase Console."
            )
        }

        val auth = FirebaseAuth.getInstance()
        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken.idToken, null)
                val user = auth.signInWithCredential(firebaseCredential).await().user
                    ?: return GoogleSignInResult.Error("Google sign-in returned no Firebase user.")
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("Unexpected credential type returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInResult.NoSavedAccounts
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            GoogleSignInResult.Error(formatSignInException(e.localizedMessage))
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                if (FirebaseApp.getApps(context).isNotEmpty()) {
                    FirebaseAuth.getInstance().signOut()
                }
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseAuth signOut error", e)
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "CredentialManager clearCredentialState error", e)
            }
        }
    }

    fun isValidWebClientId(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return false
        val upper = clean.uppercase()
        if (upper.startsWith("YOUR_") || upper.contains("PLACEHOLDER") || upper.contains("REPLACE_ME")) {
            return false
        }
        return true
    }

    fun formatSignInException(rawMessage: String?): String {
        val clean = rawMessage?.trim().orEmpty()
        val lower = clean.lowercase()
        if (lower.contains("developer_error") ||
            lower.contains("10:") ||
            lower.contains("12500") ||
            lower.contains("sha") ||
            lower.contains("reauth")
        ) {
            return "$clean\n\nFix: Add your APK signing SHA-1 & SHA-256 fingerprints in Firebase Console → Project Settings → Android app, enable Google Sign-In, and rebuild with the updated google-services.json."
        }
        return clean.ifBlank { "Google Sign-In failed." }
    }

    private fun readWebClientId(context: Context): String {
        return try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId).trim() else ""
        } catch (_: Exception) {
            ""
        }
    }
}
