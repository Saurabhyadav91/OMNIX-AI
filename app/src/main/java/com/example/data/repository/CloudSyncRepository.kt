package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.core.AppLanguage
import com.example.data.local.MemoryCategory
import com.example.data.local.UserMemoryEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

private const val TAG = "CloudSyncRepository"

enum class FirestoreOperationType {
    CREATE, UPDATE, DELETE, GET, LIST
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMemoryItem(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.PREFERENCE.name,
    val title: String = "",
    val content: String = "",
    val pinned: Boolean = false,
    val sensitive: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(private val context: Context) {

    private val isFirebaseReady: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private fun firestoreOrNull(): FirebaseFirestore? {
        if (!isFirebaseReady) return null
        return try {
            val dbId = context.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        } catch (_: Exception) {
            null
        }
    }

    private fun currentUid(): String? {
        if (!isFirebaseReady) return null
        return try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
    }

    fun observeCloudMemories(uid: String): Flow<List<CloudMemoryItem>> {
        val db = firestoreOrNull() ?: return flowOf(emptyList())
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())

        val path = "users/$uid/memories"
        return db.collection("users").document(uid).collection("memories")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    try {
                        val item = doc.toObject(CloudMemoryItem::class.java) ?: return@mapNotNull null
                        val estUpdated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        val estCreated = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        item.copy(
                            docId = doc.id,
                            createdAt = estCreated ?: item.createdAt,
                            updatedAt = estUpdated ?: item.updatedAt
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Skipping malformed memory doc ${doc.id}", e)
                        null
                    }
                }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                if (cause is FirebaseFirestoreException) {
                    handleFirestoreError(cause, FirestoreOperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun syncUserProfile(
        uid: String,
        displayName: String,
        email: String?,
        photoUrl: String?,
        language: AppLanguage
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (currentUid() != uid) return Result.failure(IllegalStateException("User not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "OMNIX User" }.take(80)
            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "displayName" to safeName,
                    "preferredLanguage" to language.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) updates["email"] = email.trim().take(160)
                if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl.trim().take(500)
                docRef.update(updates).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to language.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) payload["email"] = email.trim().take(160)
                if (!photoUrl.isNullOrBlank()) payload["photoUrl"] = photoUrl.trim().take(500)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudMemory(uid: String, memory: UserMemoryEntity): Result<String> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (currentUid() != uid) return Result.failure(IllegalStateException("User not signed in"))

        val docId = memory.cloudDocId.ifBlank { "mem_${memory.id}" }
        val path = "users/$uid/memories/$docId"
        return try {
            val docRef = db.collection("users").document(uid).collection("memories").document(docId)
            val existing = docRef.get().await()
            val safeTitle = memory.title.trim().ifBlank { "Memory" }.take(120)
            val safeContent = memory.content.trim().take(2000)

            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "category" to memory.category,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "pinned" to memory.isPinned,
                    "sensitive" to memory.isSensitive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "category" to memory.category,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "pinned" to memory.isPinned,
                    "sensitive" to memory.isSensitive,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMemory(uid: String, docId: String): Result<Unit> {
        if (docId.isBlank()) return Result.success(Unit)
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (currentUid() != uid) return Result.failure(IllegalStateException("User not signed in"))
        val path = "users/$uid/memories/$docId"
        return try {
            db.collection("users").document(uid).collection("memories").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(uid: String): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.success(Unit)
        if (currentUid() != uid) return Result.failure(IllegalStateException("User not signed in"))
        val path = "users/$uid"
        return try {
            val memoriesSnap = db.collection("users").document(uid).collection("memories").get().await()
            val batch = db.batch()
            memoriesSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun handleFirestoreError(
        exception: Exception,
        operationType: FirestoreOperationType,
        path: String
    ) {
        val currentUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
        val errJson = JSONObject().apply {
            put("error", exception.localizedMessage ?: exception.toString())
            put("operationType", operationType.name)
            put("path", path)
            put("authInfo", JSONObject().apply {
                put("userId", currentUser?.uid)
                put("email", currentUser?.email)
            })
        }
        Log.e(TAG, "Firestore Error: $errJson", exception)
    }
}
