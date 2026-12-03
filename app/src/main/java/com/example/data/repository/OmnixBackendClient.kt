package com.example.data.repository

import com.example.core.AppLanguage
import com.example.data.local.UserMemoryEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

data class BackendHealthInfo(
    val status: String,
    val aiProvider: String,
    val aiModel: String,
    val providerConfigured: Boolean,
    val playBillingConfigured: Boolean
)

data class BackendEntitlements(
    val userId: String,
    val tier: String,
    val dailyLimit: Int,
    val usedToday: Int,
    val remainingToday: Int,
    val usageDate: String
)

data class BackendUserProfile(
    val userId: String,
    val displayName: String,
    val tier: String,
    val preferredLanguage: String,
    val personaNote: String,
    val updatedAtMs: Long
)

data class BackendMemoryDto(
    val id: String,
    val category: String,
    val title: String,
    val content: String,
    val pinned: Boolean,
    val sensitive: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val conflictResolution: String = "applied"
)

data class BackendChatResponse(
    val reply: String,
    val model: String,
    val provider: String,
    val entitlements: BackendEntitlements
)

data class BackendBillingVerification(
    val verified: Boolean,
    val purchaseState: String,
    val expiryTimeMs: Long,
    val entitlements: BackendEntitlements
)

class BackendApiException(val statusCode: Int, message: String) : Exception(message)

object BackendUrlValidator {
    private val LOCAL_HOSTS = setOf("10.0.2.2", "127.0.0.1", "localhost")

    fun normalizeAndValidate(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().removeSuffix("/")
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backend URL is not configured."))
        }
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Invalid backend URL format."))
        }
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return Result.failure(IllegalArgumentException("Backend URL must include a valid host."))
        }
        if (!uri.userInfo.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Backend URL must not contain embedded credentials."))
        }
        if (scheme == "https") {
            return Result.success(trimmed)
        }
        if (scheme == "http" && host in LOCAL_HOSTS) {
            return Result.success(trimmed)
        }
        return Result.failure(
            IllegalArgumentException("HTTPS is required for remote backends (HTTP is permitted only for localhost/10.0.2.2).")
        )
    }
}

class OmnixBackendClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun getFirebaseIdToken(): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            user.getIdToken(false).await()?.token
        } catch (_: Exception) {
            null
        }
    }

    suspend fun checkHealth(rawBaseUrl: String): Result<BackendHealthInfo> = withContext(Dispatchers.IO) {
        val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        executeJsonRequest(
            url = "$baseUrl/health",
            method = "GET",
            idToken = null,
            bodyJson = null
        ).map { body ->
            val obj = JSONObject(body)
            BackendHealthInfo(
                status = obj.optString("status", "unknown"),
                aiProvider = obj.optString("ai_provider", "gemini"),
                aiModel = obj.optString("ai_model", "gemini-4-hydrogen"),
                providerConfigured = obj.optBoolean("provider_configured", false),
                playBillingConfigured = obj.optBoolean("play_billing_configured", false)
            )
        }
    }

    suspend fun fetchEntitlements(rawBaseUrl: String, idToken: String): Result<BackendEntitlements> =
        withContext(Dispatchers.IO) {
            val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            executeJsonRequest("$baseUrl/v1/entitlements", "GET", idToken, null).map { body ->
                parseEntitlements(JSONObject(body))
            }
        }

    suspend fun fetchProfile(rawBaseUrl: String, idToken: String): Result<BackendUserProfile> =
        withContext(Dispatchers.IO) {
            val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            executeJsonRequest("$baseUrl/v1/profile", "GET", idToken, null).map { body ->
                parseProfile(JSONObject(body))
            }
        }

    suspend fun syncProfile(
        rawBaseUrl: String,
        idToken: String,
        displayName: String,
        language: AppLanguage,
        personaNote: String
    ): Result<BackendUserProfile> = withContext(Dispatchers.IO) {
        val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val payload = JSONObject().apply {
            put("display_name", displayName.take(80))
            put("preferred_language", language.code)
            put("persona_note", personaNote.take(240))
        }.toString()
        executeJsonRequest("$baseUrl/v1/profile", "PUT", idToken, payload).map { body ->
            parseProfile(JSONObject(body))
        }
    }

    suspend fun listMemories(rawBaseUrl: String, idToken: String): Result<List<BackendMemoryDto>> =
        withContext(Dispatchers.IO) {
            val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            executeJsonRequest("$baseUrl/v1/memories", "GET", idToken, null).map { body ->
                val arr = JSONArray(body)
                (0 until arr.length()).map { idx -> parseMemory(arr.getJSONObject(idx)) }
            }
        }

    suspend fun upsertMemory(
        rawBaseUrl: String,
        idToken: String,
        memory: UserMemoryEntity,
        backendId: String
    ): Result<BackendMemoryDto> = withContext(Dispatchers.IO) {
        val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val payload = JSONObject().apply {
            if (backendId.isNotBlank()) put("id", backendId)
            put("category", memory.category)
            put("title", memory.title.take(120))
            put("content", memory.content.take(2000))
            put("pinned", memory.isPinned)
            put("sensitive", memory.isSensitive)
            put("client_updated_at_ms", memory.updatedAtMillis)
        }.toString()
        executeJsonRequest("$baseUrl/v1/memories", "POST", idToken, payload).map { body ->
            parseMemory(JSONObject(body))
        }
    }

    suspend fun deleteMemory(rawBaseUrl: String, idToken: String, memoryId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            executeJsonRequest("$baseUrl/v1/memories/$memoryId", "DELETE", idToken, null).map { Unit }
        }

    suspend fun sendChat(
        rawBaseUrl: String,
        idToken: String,
        prompt: String,
        language: AppLanguage,
        includeMemories: Boolean = true
    ): Result<BackendChatResponse> = withContext(Dispatchers.IO) {
        val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("language", language.code)
            put("include_memories", includeMemories)
        }.toString()
        executeJsonRequest("$baseUrl/v1/chat", "POST", idToken, payload).map { body ->
            val obj = JSONObject(body)
            BackendChatResponse(
                reply = obj.getString("reply"),
                model = obj.optString("model", ""),
                provider = obj.optString("provider", "gemini"),
                entitlements = parseEntitlements(obj.getJSONObject("entitlements"))
            )
        }
    }

    suspend fun verifyPlayPurchase(
        rawBaseUrl: String,
        idToken: String,
        productId: String,
        purchaseToken: String
    ): Result<BackendBillingVerification> = withContext(Dispatchers.IO) {
        val baseUrl = BackendUrlValidator.normalizeAndValidate(rawBaseUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val payload = JSONObject().apply {
            put("product_id", productId)
            put("purchase_token", purchaseToken)
        }.toString()
        executeJsonRequest("$baseUrl/v1/billing/verify-purchase", "POST", idToken, payload).map { body ->
            val obj = JSONObject(body)
            BackendBillingVerification(
                verified = obj.optBoolean("verified", false),
                purchaseState = obj.optString("purchase_state", ""),
                expiryTimeMs = obj.optLong("expiry_time_ms", 0L),
                entitlements = parseEntitlements(obj.getJSONObject("entitlements"))
            )
        }
    }

    private fun executeJsonRequest(
        url: String,
        method: String,
        idToken: String?,
        bodyJson: String?
    ): Result<String> {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (!idToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $idToken")
        }
        val reqBody = bodyJson?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> reqBuilder.get()
            "POST" -> reqBuilder.post(reqBody ?: "".toRequestBody(jsonMediaType))
            "PUT" -> reqBuilder.put(reqBody ?: "".toRequestBody(jsonMediaType))
            "DELETE" -> reqBuilder.delete(reqBody)
            else -> reqBuilder.method(method, reqBody)
        }
        return try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = try {
                        JSONObject(raw).optString("detail").takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                    Result.failure(
                        BackendApiException(
                            response.code,
                            detail ?: "Backend returned HTTP ${response.code}"
                        )
                    )
                } else {
                    Result.success(raw)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseEntitlements(obj: JSONObject): BackendEntitlements {
        return BackendEntitlements(
            userId = obj.optString("user_id", ""),
            tier = obj.optString("tier", "free"),
            dailyLimit = obj.optInt("daily_limit", 30),
            usedToday = obj.optInt("used_today", 0),
            remainingToday = obj.optInt("remaining_today", 30),
            usageDate = obj.optString("usage_date", "")
        )
    }

    private fun parseProfile(obj: JSONObject): BackendUserProfile {
        return BackendUserProfile(
            userId = obj.optString("user_id", ""),
            displayName = obj.optString("display_name", "OMNIX User"),
            tier = obj.optString("tier", "free"),
            preferredLanguage = obj.optString("preferred_language", "en"),
            personaNote = obj.optString("persona_note", ""),
            updatedAtMs = obj.optLong("updated_at_ms", 0L)
        )
    }

    private fun parseMemory(obj: JSONObject): BackendMemoryDto {
        return BackendMemoryDto(
            id = obj.getString("id"),
            category = obj.optString("category", "CONTEXT"),
            title = obj.optString("title", "Memory"),
            content = obj.optString("content", ""),
            pinned = obj.optBoolean("pinned", false),
            sensitive = obj.optBoolean("sensitive", false),
            createdAtMs = obj.optLong("created_at_ms", 0L),
            updatedAtMs = obj.optLong("updated_at_ms", 0L),
            conflictResolution = obj.optString("conflict_resolution", "applied")
        )
    }
}
