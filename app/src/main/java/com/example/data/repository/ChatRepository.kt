package com.example.data.repository

import android.util.Log
import com.example.core.AppLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.OmnixDao
import com.example.data.preferences.ResponseStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout

private const val TAG = "ChatRepository"
private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"

sealed interface StreamChunkResult {
    data class Partial(val accumulatedText: String) : StreamChunkResult
    data class Completed(val finalText: String) : StreamChunkResult
    data class Error(val message: String) : StreamChunkResult
}

class ChatRepository(private val dao: OmnixDao) {

    private val systemPromptText =
        "You are OMNIX, a sleek, intelligent, helpful Android personal assistant. " +
            "Tagline: 'One Intelligence. Every Possibility.' " +
            "Be clear, accurate, respectful, and helpful. " +
            "Never claim to have placed calls, sent SMS messages, or modified external systems directly—instead, inform the user that OMNIX will open the system app only after their confirmation. " +
            "Respond cleanly without unnecessary filler."

    private val baseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            systemInstruction = content { text(systemPromptText) }
        )
    }

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            systemInstruction = content { text(systemPromptText) }
        )
    }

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

    suspend fun clearHistory() {
        dao.clearChatMessages()
    }

    fun streamAssistantReply(
        userPrompt: String,
        language: AppLanguage,
        responseStyle: ResponseStyle,
        proPreviewEnabled: Boolean
    ): Flow<StreamChunkResult> = flow {
        val accumulated = StringBuilder()
        try {
            val pastMessages = dao.getAllChatMessagesOnce()
                .filter { it.role == "user" || it.role == "model" }
                .dropLast(1) // Exclude the just-saved current user prompt

            val sanitizedHistory = buildAlternatingHistory(pastMessages).takeLast(12)

            val styleInstruction = when {
                proPreviewEnabled && responseStyle == ResponseStyle.DETAILED ->
                    "Provide a thorough, structured, high-clarity response with actionable steps."
                proPreviewEnabled && responseStyle == ResponseStyle.CONCISE ->
                    "Keep the answer crisp, concise, and direct in 2-4 sentences or short bullets."
                else ->
                    "Provide a well-balanced, clear, and practical response."
            }

            val languageInstruction = when (language) {
                AppLanguage.HINDI -> "Respond primarily in natural, clear Hindi (Devanagari script), keeping technical terms readable if helpful."
                AppLanguage.ENGLISH -> "Respond in clear, natural English."
            }

            val enrichedPrompt = buildString {
                append("[Preferences: ")
                append(languageInstruction)
                append(" ")
                append(styleInstruction)
                append("]\n\n")
                append(userPrompt)
            }

            val requestContents = sanitizedHistory + content(role = "user") {
                text(enrichedPrompt)
            }

            var streamTimedOutWithNoData = false
            try {
                withTimeout(40_000L) {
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
                    Log.w(TAG, "Stream hit 40s window after receiving partial response; finalizing.")
                } else {
                    Log.w(TAG, "Primary stream timed out at 40s with no chunks; trying unary fallback.", e)
                    streamTimedOutWithNoData = true
                }
            }

            if (streamTimedOutWithNoData) {
                val fallbackResponse = withTimeout(20_000L) {
                    fastFallbackModel.generateContent(requestContents)
                }
                val fallbackText = fallbackResponse.text?.trim().orEmpty()
                if (fallbackText.isNotEmpty()) {
                    emit(StreamChunkResult.Completed(fallbackText))
                    return@flow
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
            val rawDetail = e.localizedMessage.orEmpty()
            val detail = if (rawDetail.contains("Default FirebaseApp is not initialized", ignoreCase = true)) {
                if (language == AppLanguage.HINDI) {
                    "इस APK बिल्ड में Firebase कॉन्फ़िगरेशन (google-services.json) शामिल नहीं है। कृपया GitHub repo में app/google-services.json जोड़कर नया APK बिल्ड करें।"
                } else {
                    "Firebase configuration (google-services.json) is missing in this APK build. Add app/google-services.json to your GitHub repo and rebuild the APK."
                }
            } else {
                rawDetail.takeIf { it.isNotBlank() } ?: "Unable to reach OMNIX AI service."
            }
            emit(StreamChunkResult.Error(detail))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateSingleReply(
        prompt: String,
        language: AppLanguage
    ): Result<String> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val langHint = if (language == AppLanguage.HINDI) {
            "Respond naturally in Hindi (or Hinglish if the incoming message is Hinglish), concise and polite, ready to send as a reply or SMS without extra quotes."
        } else {
            "Respond concisely, politely, and naturally, ready to send directly as a reply or SMS without extra quotes."
        }
        val fullPrompt = "[$langHint]\n\n$prompt"
        try {
            val response = withTimeout(25_000L) {
                baseModel.generateContent(fullPrompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                return@withContext Result.success(text)
            }
        } catch (_: Exception) {
        }
        return@withContext try {
            val fallback = withTimeout(20_000L) {
                fastFallbackModel.generateContent(fullPrompt)
            }
            val text = fallback.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("Empty AI response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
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
