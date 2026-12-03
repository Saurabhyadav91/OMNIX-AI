package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.core.AppLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.OmnixDao
import com.example.data.local.UserMemoryEntity
import com.example.data.preferences.ResponseStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "ChatRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface StreamChunkResult {
    data class Partial(val accumulatedText: String) : StreamChunkResult
    data class Completed(val finalText: String) : StreamChunkResult
    data class Error(val message: String) : StreamChunkResult
}

enum class AiStudioTool(val labelEn: String, val labelHi: String) {
    SUMMARIZE("Summarize", "सारांश"),
    TRANSLATE("Translate", "अनुवाद"),
    OCR_EXTRACT("Extract / OCR", "टेक्स्ट निकालें"),
    WRITING("Writing Pro", "लेखन सहायक"),
    STUDY("Study Tutor", "अध्ययन सहायता"),
    BUSINESS("Business Brief", "बिज़नेस ड्राफ्ट"),
    RESEARCH("Deep Research", "रिसर्च विश्लेषण")
}

class ChatRepository(private val dao: OmnixDao) {

    private val systemPromptText =
        "You are OMNIX, a sleek, intelligent, helpful Android personal assistant. " +
            "Tagline: 'One Intelligence. Every Possibility.' " +
            "Be clear, accurate, respectful, and helpful. " +
            "Never claim to have placed calls, sent SMS/WhatsApp messages, or modified external systems directly—instead, inform the user that OMNIX opens the system app only after their confirmation. " +
            "Never pretend offline features use live cloud data. Respond cleanly without unnecessary filler."

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPromptText) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val baseModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL; LOW keeps latency responsive.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fastFallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean =
        classifyTransientFailure(
            isTimeoutOrQuota = e is RequestTimeoutException || e is QuotaExceededException,
            isServerException = e is ServerException,
            rawMessage = e.message
        )

    val messagesFlow: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()

    suspend fun saveMessage(role: String, text: String, language: AppLanguage): Long {
        return dao.insertChatMessage(
            ChatMessageEntity(
                role = role,
                text = text,
                timestampMillis = System.currentTimeMillis(),
                languageCode = language.code
            )
        )
    }

    suspend fun searchMessages(query: String): List<ChatMessageEntity> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return dao.searchChatMessages(clean)
    }

    suspend fun clearHistory() {
        dao.clearChatMessages()
    }

    fun streamAssistantReply(
        userPrompt: String,
        language: AppLanguage,
        responseStyle: ResponseStyle,
        memories: List<UserMemoryEntity> = emptyList(),
        userPersonaNote: String = ""
    ): Flow<StreamChunkResult> = flow {
        val accumulated = StringBuilder()
        try {
            val pastMessages = dao.getAllChatMessagesOnce()
                .filter { it.role == "user" || it.role == "model" }
                .dropLast(1)

            val sanitizedHistory = buildAlternatingHistory(pastMessages).takeLast(12)

            val styleInstruction = when (responseStyle) {
                ResponseStyle.DETAILED ->
                    "Provide a thorough, structured, high-clarity response with actionable steps."
                ResponseStyle.CONCISE ->
                    "Keep the answer crisp, concise, and direct in 2-4 sentences or short bullets."
                ResponseStyle.BALANCED ->
                    "Provide a well-balanced, clear, and practical response."
            }

            val languageInstruction = when (language) {
                AppLanguage.HINDI -> "Respond primarily in natural, clear Hindi (Devanagari script), keeping technical terms readable if helpful."
                AppLanguage.ENGLISH -> "Respond in clear, natural English."
            }

            val memoryContext = buildMemoryContext(memories, userPersonaNote)

            val enrichedPrompt = buildString {
                append("[Preferences: ")
                append(languageInstruction)
                append(" ")
                append(styleInstruction)
                append("]\n")
                if (memoryContext.isNotBlank()) {
                    append(memoryContext)
                    append("\n")
                }
                append("\n")
                append(userPrompt)
            }

            val requestContents = sanitizedHistory + content(role = "user") {
                text(enrichedPrompt)
            }

            var shouldFallback = false
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    baseModel.generateContentStream(requestContents).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            emit(StreamChunkResult.Partial(accumulated.toString()))
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                if (accumulated.isNotBlank()) {
                    Log.w(TAG, "Primary stream hit timeout after receiving partial response; finalizing.")
                } else {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary stream timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over.", e)
                    shouldFallback = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (accumulated.isBlank() && isTransientAiFailure(e)) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary stream hit transient error; failing over to fallback model.", e)
                    shouldFallback = true
                } else {
                    throw e
                }
            }

            if (shouldFallback) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fastFallbackModel.generateContentStream(requestContents).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            emit(StreamChunkResult.Partial(accumulated.toString()))
                        }
                    }
                }
            }

            val finalResponse = accumulated.toString().trim()
            if (finalResponse.isNotEmpty()) {
                emit(StreamChunkResult.Completed(finalResponse))
            } else {
                emit(StreamChunkResult.Error("OMNIX received an empty response from the model."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            val msg = if (language == AppLanguage.HINDI) {
                "AI अनुरोध का समय समाप्त हो गया। कृपया नेटवर्क जांचें और पुनः प्रयास करें।"
            } else {
                "AI request timed out. Please check your connection and try again."
            }
            emit(StreamChunkResult.Error(msg))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            emit(StreamChunkResult.Error(mapAiErrorMessage(e, language)))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun analyzeImageOrDocument(
        prompt: String,
        bitmap: Bitmap?,
        attachmentBytes: ByteArray?,
        attachmentMimeType: String?,
        memories: List<UserMemoryEntity>,
        language: AppLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        val langHint = if (language == AppLanguage.HINDI) {
            "Respond in natural Hindi (Devanagari) with clear bullet points where appropriate."
        } else {
            "Respond in clear, structured English."
        }
        val memoryContext = buildMemoryContext(memories, "")
        val inputContent = content(role = "user") {
            if (bitmap != null) {
                image(bitmap)
            }
            if (attachmentBytes != null && !attachmentMimeType.isNullOrBlank()) {
                inlineData(attachmentBytes, attachmentMimeType)
            }
            text(
                buildString {
                    append("[$langHint]\n")
                    if (memoryContext.isNotBlank()) append("$memoryContext\n")
                    append(prompt.ifBlank { "Analyze this carefully and summarize key details." })
                }
            )
        }
        generateWithFallback(listOf(inputContent), language)
    }

    suspend fun runAiStudioTool(
        tool: AiStudioTool,
        inputText: String,
        targetLanguageLabel: String,
        bitmap: Bitmap?,
        attachmentBytes: ByteArray?,
        attachmentMimeType: String?,
        language: AppLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        val langHint = if (language == AppLanguage.HINDI) {
            "Respond clearly in Hindi unless translating to another specified language."
        } else {
            "Respond clearly in English unless translating to another specified language."
        }
        val toolInstruction = when (tool) {
            AiStudioTool.SUMMARIZE -> "Provide an executive summary followed by concise key takeaways:"
            AiStudioTool.TRANSLATE -> "Translate the content accurately and naturally into $targetLanguageLabel while preserving tone and meaning:"
            AiStudioTool.OCR_EXTRACT -> "Extract all readable text accurately from the attached image/document, preserving structure and cleaning noise:"
            AiStudioTool.WRITING -> "Polish, rewrite, and elevate the following text cleanly (offer 1 improved version + brief notes):"
            AiStudioTool.STUDY -> "Explain this concept step by step like a patient tutor with examples and a 3-point recap:"
            AiStudioTool.BUSINESS -> "Create a structured professional business brief, email, or action plan from the following:"
            AiStudioTool.RESEARCH -> "Analyze the topic deeply, compare perspectives, list verified reasoning steps, and highlight open questions:"
        }
        val multimodalContent = content(role = "user") {
            if (bitmap != null) image(bitmap)
            if (attachmentBytes != null && !attachmentMimeType.isNullOrBlank()) {
                inlineData(attachmentBytes, attachmentMimeType)
            }
            text("[$langHint]\n$toolInstruction\n\n${inputText.trim()}")
        }
        generateWithFallback(listOf(multimodalContent), language)
    }

    suspend fun generateSingleReply(
        prompt: String,
        language: AppLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        val langHint = if (language == AppLanguage.HINDI) {
            "Respond naturally in Hindi (or Hinglish if the incoming message is Hinglish), concise and polite, ready to send as a reply or SMS without extra quotes."
        } else {
            "Respond concisely, politely, and naturally, ready to send directly as a reply or SMS without extra quotes."
        }
        val fullPrompt = "[$langHint]\n\n$prompt"
        generateWithFallback(listOf(content(role = "user") { text(fullPrompt) }), language)
    }

    private suspend fun generateWithFallback(
        contents: List<Content>,
        language: AppLanguage
    ): Result<String> {
        var shouldFallback = false
        try {
            val response = withTimeout(PRIMARY_TIMEOUT_MS) {
                baseModel.generateContent(contents)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                return Result.success(text)
            }
            return Result.failure(IllegalStateException("OMNIX received an empty response from the model."))
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary unary request timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
            shouldFallback = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary unary request failed with non-transient error", e)
                return Result.failure(IllegalStateException(mapAiErrorMessage(e, language), e))
            }
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary unary request hit transient error; trying fallback", e)
            shouldFallback = true
        }

        if (!shouldFallback) {
            return Result.failure(IllegalStateException("Unable to complete AI request."))
        }

        return try {
            val fallback = withTimeout(FALLBACK_TIMEOUT_MS) {
                fastFallbackModel.generateContent(contents)
            }
            val text = fallback.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("Empty AI response"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Fallback AI request timed out", e)
            val msg = if (language == AppLanguage.HINDI) {
                "AI अनुरोध का समय समाप्त हो गया। कृपया पुनः प्रयास करें।"
            } else {
                "AI request timed out. Please try again."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallback AI request failed", e)
            Result.failure(IllegalStateException(mapAiErrorMessage(e, language), e))
        }
    }

    private fun buildMemoryContext(
        memories: List<UserMemoryEntity>,
        personaNote: String
    ): String {
        val pinnedAndRecent = memories
            .sortedWith(compareByDescending<UserMemoryEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
            .take(8)
        if (pinnedAndRecent.isEmpty() && personaNote.isBlank()) return ""
        return buildString {
            append("[User-Approved Personal Memory Context:\n")
            if (personaNote.isNotBlank()) {
                append("- User Persona: ").append(personaNote.trim()).append("\n")
            }
            pinnedAndRecent.forEach { m ->
                append("- [").append(m.category).append("] ").append(m.title).append(": ").append(m.content).append("\n")
            }
            append("Respect these preferences silently without repeating them unless asked.]")
        }
    }

    private fun mapAiErrorMessage(e: Exception, language: AppLanguage): String =
        formatAiErrorMessage(
            rawDetail = e.localizedMessage,
            language = language,
            isDebugBuild = BuildConfig.DEBUG
        )

    companion object {
        internal fun classifyTransientFailure(
            isTimeoutOrQuota: Boolean,
            isServerException: Boolean,
            rawMessage: String?
        ): Boolean {
            if (isTimeoutOrQuota) return true
            if (isServerException) {
                val message = rawMessage.orEmpty().lowercase()
                if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                    return false
                }
                return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
            }
            return false
        }

        internal fun formatAiErrorMessage(
            rawDetail: String?,
            language: AppLanguage,
            isDebugBuild: Boolean
        ): String {
            val clean = rawDetail.orEmpty().trim()
            if (clean.contains("Default FirebaseApp is not initialized", ignoreCase = true)) {
                return if (language == AppLanguage.HINDI) {
                    "इस APK बिल्ड में Firebase कॉन्फ़िगरेशन (google-services.json) शामिल नहीं है। GitHub Secrets में GOOGLE_SERVICES_JSON जोड़कर नया APK बनाएँ।"
                } else {
                    "Firebase configuration (google-services.json) is missing in this APK build. Add GOOGLE_SERVICES_JSON in GitHub Actions Secrets and rebuild."
                }
            }
            if (clean.contains("app check", ignoreCase = true) ||
                clean.contains("attestation", ignoreCase = true)
            ) {
                return if (isDebugBuild) {
                    if (language == AppLanguage.HINDI) {
                        "$clean\n\nPhone-Only Fix: Settings → App Check Debug टूल में 'Generate UUID' (या Console का टोकन) Save करें, फिर Firebase Console → App Check → Apps → Manage debug tokens में जोड़कर 'Test App Check' दबाएँ।"
                    } else {
                        "$clean\n\nPhone-Only Fix: Open Settings → App Check Debug Setup, generate or save a Debug UUID, register it in Firebase Console → App Check → Apps → Manage debug tokens, and tap 'Test App Check'."
                    }
                } else {
                    if (language == AppLanguage.HINDI) {
                        "$clean\n\nरिलीज़ बिल्ड में Play Integrity App Check सक्रिय है। कृपया जांचें कि Firebase Console में Play Integrity और रिलीज़ SHA-256 कॉन्फ़िगर हैं।"
                    } else {
                        "$clean\n\nRelease builds use Play Integrity App Check. Verify Play Integrity is enabled and your release SHA-256 is registered in Firebase Console."
                    }
                }
            }
            if (clean.contains("firebaseai", ignoreCase = true) ||
                clean.contains("generativeai", ignoreCase = true) ||
                clean.contains("PERMISSION_DENIED", ignoreCase = true)
            ) {
                return if (language == AppLanguage.HINDI) {
                    "$clean\n\nजांचें कि Firebase Console में Firebase AI Logic (Gemini API) सक्रिय है और App Check टोकन मान्य है।"
                } else {
                    "$clean\n\nVerify Firebase AI Logic (Gemini API) is enabled in your Firebase Console and App Check verification succeeds in Settings."
                }
            }
            return clean.ifBlank { "Unable to reach OMNIX AI service." }
        }
    }

    private fun buildAlternatingHistory(messages: List<ChatMessageEntity>): List<Content> {
        val paired = mutableListOf<Content>()
        var pendingUser: ChatMessageEntity? = null

        for (msg in messages) {
            when (msg.role) {
                "user" -> {
                    pendingUser = msg
                }
                "model" -> {
                    val userMsg = pendingUser
                    if (userMsg != null && msg.text.isNotBlank()) {
                        paired.add(content(role = "user") { text(userMsg.text) })
                        paired.add(content(role = "model") { text(msg.text) })
                        pendingUser = null
                    }
                }
            }
        }
        return paired
    }
}
