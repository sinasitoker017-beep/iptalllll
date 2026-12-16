package com.example

import com.example.ai.JarvisActionType
import com.example.ai.LocalOfflineBrain
import com.example.data.local.MemoryFactEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    private val brain = LocalOfflineBrain()

    @Test
    fun offlineAlarm_parsesHourAndMinuteWithConfirmation() {
        val decision = brain.processOfflineCommand("Sabah 07:30 için alarm kur", emptyList())
        assertEquals("LOCAL", decision.executionMode)
        assertEquals(1, decision.steps.size)
        val step = decision.steps.first()
        assertEquals(JarvisActionType.SET_ALARM, step.actionType)
        assertEquals("07:30", step.target)
        assertTrue(step.requiresConfirmation)
    }

    @Test
    fun offlineOpenApp_resolvesWhatsApp() {
        val decision = brain.processOfflineCommand("WhatsApp'ı aç", emptyList())
        assertEquals(1, decision.steps.size)
        assertEquals(JarvisActionType.OPEN_APP, decision.steps.first().actionType)
        assertEquals("whatsapp", decision.steps.first().target)
    }

    @Test
    fun offlineWifiSettings_opensWifiPanel() {
        val decision = brain.processOfflineCommand("Wi-Fi ayarlarını aç", emptyList())
        assertEquals(1, decision.steps.size)
        assertEquals(JarvisActionType.OPEN_SETTINGS, decision.steps.first().actionType)
        assertEquals("wifi", decision.steps.first().target)
    }

    @Test
    fun offlineMemoryLookup_surfacesStoredMemories() {
        val memories = listOf(
            MemoryFactEntity(id = 1, category = "preference", factKey = "Kahve", factValue = "Şekersiz")
        )
        val decision = brain.processOfflineCommand("Hafızamda ne var?", memories)
        assertTrue(decision.replyText.contains("Kahve"))
        assertTrue(decision.replyText.contains("Şekersiz"))
    }
}
