package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OmnixDao {
    @Query("SELECT * FROM notes_reminders ORDER BY isCompleted ASC, createdAtMillis DESC")
    fun observeAllNotesAndReminders(): Flow<List<NoteReminderEntity>>

    @Query("SELECT * FROM notes_reminders WHERE isReminder = 1 AND isCompleted = 0 ORDER BY COALESCE(reminderAtMillis, createdAtMillis) ASC")
    fun observeActiveReminders(): Flow<List<NoteReminderEntity>>

    @Query("SELECT * FROM notes_reminders WHERE isReminder = 0 ORDER BY createdAtMillis DESC")
    fun observeNotesOnly(): Flow<List<NoteReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteReminder(item: NoteReminderEntity): Long

    @Update
    suspend fun updateNoteReminder(item: NoteReminderEntity)

    @Query("UPDATE notes_reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setNoteReminderCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM notes_reminders WHERE id = :id")
    suspend fun deleteNoteReminderById(id: Long)

    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC")
    suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()
}
