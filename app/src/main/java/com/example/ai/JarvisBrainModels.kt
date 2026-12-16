package com.example.ai

enum class JarvisCoreState {
    IDLE,
    LISTENING,
    THINKING,
    EXECUTING,
    SPEAKING,
    AWAITING_CONFIRMATION,
    OFFLINE_READY,
    ERROR
}

enum class JarvisActionType {
    OPEN_APP,
    PREPARE_MESSAGE,
    DIAL_NUMBER,
    SET_ALARM,
    SET_TIMER,
    OPEN_SETTINGS,
    WEB_SEARCH,
    OPEN_URL,
    SAVE_MEMORY,
    RECALL_MEMORY,
    NONE;

    companion object {
        fun fromString(raw: String?): JarvisActionType {
            return entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: NONE
        }
    }
}

enum class StepExecutionStatus {
    PENDING,
    AWAITING_CONFIRMATION,
    RUNNING,
    COMPLETED,
    CANCELLED,
    FAILED
}

data class PlannedStep(
    val stepIndex: Int,
    val actionType: JarvisActionType,
    val title: String,
    val target: String = "",
    val payload: String = "",
    val requiresConfirmation: Boolean = false,
    val status: StepExecutionStatus = StepExecutionStatus.PENDING,
    val resultMessage: String = ""
)

data class MemoryCandidate(
    val category: String,
    val key: String,
    val value: String
)

data class JarvisDecision(
    val replyText: String,
    val speechText: String,
    val steps: List<PlannedStep>,
    val memoryToSave: List<MemoryCandidate> = emptyList(),
    val executionMode: String = "CLOUD"
)
