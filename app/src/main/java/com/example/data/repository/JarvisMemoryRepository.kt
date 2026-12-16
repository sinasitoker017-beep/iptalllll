package com.example.data.repository

import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryFactEntity
import com.example.data.local.TaskHistoryDao
import com.example.data.local.TaskHistoryEntity
import kotlinx.coroutines.flow.Flow

class JarvisMemoryRepository(
    private val conversationDao: ConversationDao,
    private val memoryDao: MemoryDao,
    private val taskHistoryDao: TaskHistoryDao
) {
    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeConversations()
    val memories: Flow<List<MemoryFactEntity>> = memoryDao.observeMemories()
    val taskHistory: Flow<List<TaskHistoryEntity>> = taskHistoryDao.observeTasks()

    suspend fun addConversationMessage(
        role: String,
        content: String,
        imageUri: String? = null,
        actionSummary: String? = null,
        mode: String = "CLOUD"
    ): Long {
        return conversationDao.insertMessage(
            ConversationEntity(
                role = role,
                content = content,
                imageUri = imageUri,
                actionSummary = actionSummary,
                mode = mode
            )
        )
    }

    suspend fun getRecentConversationPairs(limit: Int = 10): List<ConversationEntity> {
        return conversationDao.getRecentConversations(limit).reversed()
    }

    suspend fun clearConversations() {
        conversationDao.clearAll()
    }

    suspend fun upsertMemoryFact(
        category: String,
        key: String,
        value: String,
        source: String = "AI"
    ) {
        val cleanKey = key.trim()
        val cleanValue = value.trim()
        if (cleanKey.isBlank() || cleanValue.isBlank()) return
        memoryDao.upsertPreservingMetadata(
            category = category.trim().ifBlank { "preference" },
            factKey = cleanKey,
            factValue = cleanValue,
            source = source
        )
    }

    suspend fun searchMemories(query: String): List<MemoryFactEntity> {
        return memoryDao.searchMemories(query)
    }

    suspend fun getTopMemoryFacts(limit: Int = 20): List<MemoryFactEntity> {
        return memoryDao.getTopMemories(limit)
    }

    suspend fun deleteMemoryFact(id: Long) {
        memoryDao.deleteMemoryById(id)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAll()
    }

    suspend fun recordTask(
        userCommand: String,
        stepsSummary: String,
        stepCount: Int,
        status: String,
        executionMode: String,
        resultDetail: String = ""
    ): Long {
        return taskHistoryDao.insertTask(
            TaskHistoryEntity(
                userCommand = userCommand,
                stepsSummary = stepsSummary,
                stepCount = stepCount,
                status = status,
                executionMode = executionMode,
                resultDetail = resultDetail
            )
        )
    }

    suspend fun updateTaskStatus(taskId: Long, status: String, resultDetail: String) {
        taskHistoryDao.updateTaskStatus(taskId, status, resultDetail)
    }

    suspend fun deleteTask(id: Long) {
        taskHistoryDao.deleteTaskById(id)
    }

    suspend fun clearTaskHistory() {
        taskHistoryDao.clearAll()
    }
}
