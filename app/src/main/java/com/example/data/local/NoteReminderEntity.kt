package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ItemPriority(val labelEn: String, val labelHi: String) {
    NORMAL("Normal", "सामान्य"),
    HIGH("High", "उच्च"),
    URGENT("Urgent", "अत्यावश्यक")
}

@Entity(tableName = "notes_reminders")
data class NoteReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val isReminder: Boolean,
    val reminderAtMillis: Long? = null,
    val priority: String = ItemPriority.NORMAL.name,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
