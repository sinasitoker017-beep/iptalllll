package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisDatabase
import com.example.data.repository.JarvisMemoryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisRoomDatabaseTest {

    private lateinit var database: JarvisDatabase
    private lateinit var repository: JarvisMemoryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = JarvisMemoryRepository(
            conversationDao = database.conversationDao(),
            memoryDao = database.memoryDao(),
            taskHistoryDao = database.taskHistoryDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun memoryUpsert_preservesIdAndCreatedAt_whenUpdatingSameKey() = runTest {
        repository.upsertMemoryFact("preference", "Kahve", "Şekersiz", source = "USER")
        val initialList = repository.memories.first()
        assertEquals(1, initialList.size)
        val initial = initialList.first()

        delay(15)

        // Update with same factKey (case-insensitive)
        repository.upsertMemoryFact("habit", "kahve", "Orta şekerli", source = "AI")
        val updatedList = repository.memories.first()
        assertEquals(1, updatedList.size)
        val updated = updatedList.first()

        assertEquals(initial.id, updated.id)
        assertEquals(initial.createdAt, updated.createdAt)
        assertEquals("Orta şekerli", updated.factValue)
        assertEquals("habit", updated.category)
        assertEquals("AI", updated.source)
        assertTrue(updated.updatedAt >= initial.updatedAt)
    }

    @Test
    fun memoryCrud_searchDeleteAndClearAllWorkCorrectly() = runTest {
        repository.upsertMemoryFact("contact", "Ahmet", "05551112233", "USER")
        repository.upsertMemoryFact("rule", "Onay", "Mesaj öncesi her zaman sor", "USER")

        val searchResults = repository.searchMemories("ahmet")
        assertEquals(1, searchResults.size)
        assertEquals("05551112233", searchResults.first().factValue)

        repository.deleteMemoryFact(searchResults.first().id)
        assertEquals(1, repository.memories.first().size)

        repository.clearAllMemories()
        assertTrue(repository.memories.first().isEmpty())
    }

    @Test
    fun conversations_writeReadRecentAndClearAll() = runTest {
        repository.addConversationMessage("user", "Merhaba JARVIS", mode = "CLOUD")
        repository.addConversationMessage("jarvis", "Merhaba, nasıl yardımcı olabilirim?", mode = "CLOUD")

        val all = repository.conversations.first()
        assertEquals(2, all.size)
        assertEquals("user", all[0].role)
        assertEquals("jarvis", all[1].role)

        val recent = repository.getRecentConversationPairs(limit = 1)
        assertEquals(1, recent.size)
        assertEquals("Merhaba, nasıl yardımcı olabilirim?", recent.first().content)

        repository.clearConversations()
        assertTrue(repository.conversations.first().isEmpty())
    }

    @Test
    fun taskHistory_writeUpdateDeleteAndClear() = runTest {
        val id = repository.recordTask(
            userCommand = "WhatsApp'ı aç",
            stepsSummary = "WhatsApp'ı aç",
            stepCount = 1,
            status = "RUNNING",
            executionMode = "LOCAL"
        )
        repository.updateTaskStatus(id, "COMPLETED", "WhatsApp açıldı.")

        val tasks = repository.taskHistory.first()
        assertEquals(1, tasks.size)
        assertEquals("COMPLETED", tasks.first().status)
        assertEquals("WhatsApp açıldı.", tasks.first().resultDetail)

        repository.deleteTask(id)
        assertTrue(repository.taskHistory.first().isEmpty())
    }
}
