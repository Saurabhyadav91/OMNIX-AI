package com.example.data.repository

import com.example.data.local.MemoryCategory
import com.example.data.local.OmnixDao
import com.example.data.local.UserMemoryEntity
import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val dao: OmnixDao) {

    val allMemories: Flow<List<UserMemoryEntity>> = dao.observeAllMemories()

    suspend fun getMemoriesSnapshot(): List<UserMemoryEntity> = dao.getAllMemoriesOnce()

    suspend fun addMemory(
        category: MemoryCategory,
        title: String,
        content: String,
        isPinned: Boolean = false,
        isSensitive: Boolean = false,
        syncToCloud: Boolean = false,
        cloudDocId: String = ""
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insertMemory(
            UserMemoryEntity(
                category = category.name,
                title = title.trim(),
                content = content.trim(),
                isPinned = isPinned,
                isSensitive = isSensitive,
                syncToCloud = syncToCloud,
                cloudDocId = cloudDocId,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun updateMemory(memory: UserMemoryEntity) {
        dao.updateMemory(memory.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun insertFromSync(memory: UserMemoryEntity): Long {
        return dao.insertMemory(memory)
    }

    suspend fun updateFromSyncPreservingTimestamp(memory: UserMemoryEntity) {
        dao.updateMemory(memory)
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemoryById(id)
    }

    suspend fun clearAllMemories() {
        dao.clearAllMemories()
    }
}
