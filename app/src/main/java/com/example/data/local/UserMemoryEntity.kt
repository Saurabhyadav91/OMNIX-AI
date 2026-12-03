package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MemoryCategory(val labelEn: String, val labelHi: String) {
    PREFERENCE("Preference", "पसंद"),
    PERSONAL("Personal", "व्यक्तिगत"),
    INSTRUCTION("Instruction", "निर्देश"),
    CONTEXT("Context", "संदर्भ");

    companion object {
        fun fromName(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: PREFERENCE
    }
}

@Entity(tableName = "user_memories")
data class UserMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = MemoryCategory.PREFERENCE.name,
    val title: String,
    val content: String,
    val isPinned: Boolean = false,
    val isSensitive: Boolean = false,
    val syncToCloud: Boolean = false,
    val cloudDocId: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
