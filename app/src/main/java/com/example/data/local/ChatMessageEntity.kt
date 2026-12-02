package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user", "model", "error"
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val languageCode: String = "en"
)
