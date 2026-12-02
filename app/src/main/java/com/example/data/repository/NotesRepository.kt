package com.example.data.repository

import com.example.data.local.ItemPriority
import com.example.data.local.NoteReminderEntity
import com.example.data.local.OmnixDao
import kotlinx.coroutines.flow.Flow

class NotesRepository(private val dao: OmnixDao) {

    val allItems: Flow<List<NoteReminderEntity>> = dao.observeAllNotesAndReminders()
    val activeReminders: Flow<List<NoteReminderEntity>> = dao.observeActiveReminders()
    val notesOnly: Flow<List<NoteReminderEntity>> = dao.observeNotesOnly()

    suspend fun createItem(
        title: String,
        content: String,
        isReminder: Boolean,
        reminderAtMillis: Long? = null,
        priority: ItemPriority = ItemPriority.NORMAL
    ): Long {
        val entity = NoteReminderEntity(
            title = title.trim(),
            content = content.trim(),
            isReminder = isReminder,
            reminderAtMillis = reminderAtMillis,
            priority = priority.name,
            isCompleted = false,
            createdAtMillis = System.currentTimeMillis()
        )
        return dao.insertNoteReminder(entity)
    }

    suspend fun updateItem(item: NoteReminderEntity) {
        dao.updateNoteReminder(item)
    }

    suspend fun toggleCompleted(item: NoteReminderEntity) {
        dao.setNoteReminderCompleted(item.id, !item.isCompleted)
    }

    suspend fun deleteItem(id: Long) {
        dao.deleteNoteReminderById(id)
    }
}
