package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" | "jarvis" | "system"
    val content: String,
    val imageUri: String? = null,
    val actionSummary: String? = null,
    val mode: String = "CLOUD", // "CLOUD" | "LOCAL"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "memory_facts",
    indices = [Index(value = ["factKey"], unique = true)]
)
data class MemoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "preference" | "habit" | "contact" | "app_usage" | "rule"
    val factKey: String,
    val factValue: String,
    val source: String = "AI", // "AI" | "USER" | "LOCAL"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_history")
data class TaskHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userCommand: String,
    val stepsSummary: String,
    val stepCount: Int,
    val status: String, // "COMPLETED" | "CANCELLED" | "FAILED" | "AWAITING_CONFIRMATION"
    val executionMode: String, // "CLOUD" | "LOCAL"
    val resultDetail: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
