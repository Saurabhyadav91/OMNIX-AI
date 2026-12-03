package com.example.data.repository

import com.example.data.local.MemoryCategory
import com.example.data.local.UserMemoryEntity

data class RemoteMemorySnapshot(
    val remoteId: String,
    val category: String,
    val title: String,
    val content: String,
    val isPinned: Boolean,
    val isSensitive: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class MemorySyncPlan(
    val toInsertLocally: List<UserMemoryEntity>,
    val toUpdateLocally: List<UserMemoryEntity>,
    val toPushToRemote: List<UserMemoryEntity>
)

object MemoryConflictResolver {

    /**
     * Last-Write-Wins (LWW) bidirectional reconciliation:
     * - Sensitive local memories stay strictly device-local and are never queued for remote push.
     * - Remote updates win only when remote.updatedAtMillis is strictly newer than local.updatedAtMillis.
     * - Local non-sensitive updates win when cloudDocId is missing or local.updatedAtMillis > remote.updatedAtMillis.
     */
    fun reconcile(
        localMemories: List<UserMemoryEntity>,
        remoteMemories: List<RemoteMemorySnapshot>
    ): MemorySyncPlan {
        val localByDocId = localMemories
            .filter { it.cloudDocId.isNotBlank() }
            .associateBy { it.cloudDocId }

        val toInsert = mutableListOf<UserMemoryEntity>()
        val toUpdateLocal = mutableListOf<UserMemoryEntity>()
        val handledLocalIds = mutableSetOf<Long>()

        for (remote in remoteMemories) {
            if (remote.remoteId.isBlank() || remote.sensitiveSkip()) continue
            val matchedLocal = localByDocId[remote.remoteId]
                ?: localMemories.firstOrNull {
                    it.id !in handledLocalIds &&
                        it.cloudDocId.isBlank() &&
                        !it.isSensitive &&
                        it.category == MemoryCategory.fromName(remote.category).name &&
                        it.title.equals(remote.title, ignoreCase = true)
                }

            if (matchedLocal == null) {
                toInsert += UserMemoryEntity(
                    category = MemoryCategory.fromName(remote.category).name,
                    title = remote.title.take(120),
                    content = remote.content.take(2000),
                    isPinned = remote.isPinned,
                    isSensitive = false,
                    syncToCloud = true,
                    cloudDocId = remote.remoteId,
                    createdAtMillis = remote.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    updatedAtMillis = remote.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            } else {
                handledLocalIds += matchedLocal.id
                if (!matchedLocal.isSensitive && remote.updatedAtMillis > matchedLocal.updatedAtMillis) {
                    val contentChanged = matchedLocal.title != remote.title ||
                        matchedLocal.content != remote.content ||
                        matchedLocal.category != MemoryCategory.fromName(remote.category).name ||
                        matchedLocal.isPinned != remote.isPinned ||
                        matchedLocal.cloudDocId != remote.remoteId ||
                        !matchedLocal.syncToCloud
                    if (contentChanged) {
                        toUpdateLocal += matchedLocal.copy(
                            category = MemoryCategory.fromName(remote.category).name,
                            title = remote.title.take(120),
                            content = remote.content.take(2000),
                            isPinned = remote.isPinned,
                            syncToCloud = true,
                            cloudDocId = remote.remoteId,
                            updatedAtMillis = remote.updatedAtMillis
                        )
                    }
                } else if (!matchedLocal.isSensitive && (matchedLocal.cloudDocId != remote.remoteId || !matchedLocal.syncToCloud)) {
                    toUpdateLocal += matchedLocal.copy(
                        syncToCloud = true,
                        cloudDocId = remote.remoteId
                    )
                }
            }
        }

        val remoteById = remoteMemories.associateBy { it.remoteId }
        val toPush = mutableListOf<UserMemoryEntity>()
        for (local in localMemories) {
            if (local.isSensitive) continue
            val remote = if (local.cloudDocId.isNotBlank()) remoteById[local.cloudDocId] else null
            if (remote == null) {
                if (local.cloudDocId.isBlank()) {
                    toPush += local
                }
            } else if (local.updatedAtMillis > remote.updatedAtMillis) {
                toPush += local
            }
        }

        return MemorySyncPlan(
            toInsertLocally = toInsert,
            toUpdateLocally = toUpdateLocal,
            toPushToRemote = toPush
        )
    }

    private fun RemoteMemorySnapshot.sensitiveSkip(): Boolean = isSensitive

    fun exportMemoriesToJson(memories: List<UserMemoryEntity>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"app\": \"OMNIX\",\n")
        sb.append("  \"type\": \"memories_export\",\n")
        sb.append("  \"exportedAtMillis\": ").append(System.currentTimeMillis()).append(",\n")
        sb.append("  \"count\": ").append(memories.size).append(",\n")
        sb.append("  \"memories\": [\n")
        memories.forEachIndexed { idx, m ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(m.id).append(",\n")
            sb.append("      \"category\": ").append(jsonString(m.category)).append(",\n")
            sb.append("      \"title\": ").append(jsonString(m.title)).append(",\n")
            sb.append("      \"content\": ").append(jsonString(m.content)).append(",\n")
            sb.append("      \"isPinned\": ").append(m.isPinned).append(",\n")
            sb.append("      \"isSensitive\": ").append(m.isSensitive).append(",\n")
            sb.append("      \"syncToCloud\": ").append(m.syncToCloud).append(",\n")
            sb.append("      \"cloudDocId\": ").append(jsonString(m.cloudDocId)).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(m.createdAtMillis).append(",\n")
            sb.append("      \"updatedAtMillis\": ").append(m.updatedAtMillis).append("\n")
            sb.append("    }")
            if (idx < memories.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    private fun jsonString(value: String): String {
        val escaped = buildString(value.length + 8) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        return "\"$escaped\""
    }
}
