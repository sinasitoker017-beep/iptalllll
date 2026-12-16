package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY timestamp ASC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentConversations(limit: Int = 12): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationEntity): Long

    @Query("DELETE FROM conversations")
    suspend fun clearAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getTopMemories(limit: Int = 25): List<MemoryFactEntity>

    @Query(
        "SELECT * FROM memory_facts WHERE LOWER(factKey) LIKE '%' || LOWER(:query) || '%' " +
            "OR LOWER(factValue) LIKE '%' || LOWER(:query) || '%' ORDER BY updatedAt DESC"
    )
    suspend fun searchMemories(query: String): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE LOWER(factKey) = LOWER(:key) LIMIT 1")
    suspend fun getByKey(key: String): MemoryFactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(fact: MemoryFactEntity): Long

    @Update
    suspend fun updateMemory(fact: MemoryFactEntity)

    @Transaction
    suspend fun upsertPreservingMetadata(
        category: String,
        factKey: String,
        factValue: String,
        source: String
    ): Long {
        val now = System.currentTimeMillis()
        val existing = getByKey(factKey)
        return if (existing != null) {
            updateMemory(
                existing.copy(
                    category = category,
                    factValue = factValue,
                    source = source,
                    updatedAt = now
                )
            )
            existing.id
        } else {
            insertMemory(
                MemoryFactEntity(
                    category = category,
                    factKey = factKey,
                    factValue = factValue,
                    source = source,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memory_facts")
    suspend fun clearAll()
}

@Dao
interface TaskHistoryDao {
    @Query("SELECT * FROM task_history ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<TaskHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskHistoryEntity): Long

    @Query("UPDATE task_history SET status = :status, resultDetail = :resultDetail WHERE id = :id")
    suspend fun updateTaskStatus(id: Long, status: String, resultDetail: String)

    @Query("DELETE FROM task_history WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM task_history")
    suspend fun clearAll()
}
