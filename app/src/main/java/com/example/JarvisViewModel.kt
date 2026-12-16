package com.example

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CloudGeminiBrain
import com.example.ai.JarvisCoreState
import com.example.ai.JarvisDecision
import com.example.ai.LocalOfflineBrain
import com.example.ai.PlannedStep
import com.example.ai.StepExecutionStatus
import com.example.automation.AndroidActionExecutor
import com.example.data.local.ConversationEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisSettings
import com.example.data.local.MemoryFactEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TaskHistoryEntity
import com.example.data.repository.JarvisMemoryRepository
import com.example.util.BitmapUtils
import com.example.util.NetworkMonitor
import com.example.voice.VoiceSpeechManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"

data class PendingPlanApproval(
    val taskId: Long,
    val userCommand: String,
    val decision: JarvisDecision
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val database = JarvisDatabase.getInstance(application)
    private val memoryRepository = JarvisMemoryRepository(
        conversationDao = database.conversationDao(),
        memoryDao = database.memoryDao(),
        taskHistoryDao = database.taskHistoryDao()
    )
    private val settingsStore = SettingsDataStore(application)
    private val cloudBrain = CloudGeminiBrain()
    private val localBrain = LocalOfflineBrain()
    private val actionExecutor = AndroidActionExecutor(application, memoryRepository)
    private val voiceManager = VoiceSpeechManager(application)
    private val networkMonitor = NetworkMonitor(application)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val partialTranscript: StateFlow<String> = voiceManager.partialTranscript
    val audioLevel: StateFlow<Float> = voiceManager.audioLevel
    val speechRecognitionAvailable: StateFlow<Boolean> = voiceManager.speechRecognitionAvailable
    val ttsAvailable: StateFlow<Boolean> = voiceManager.ttsAvailable
    val ttsPreferredLanguageSupported: StateFlow<Boolean> = voiceManager.ttsPreferredLanguageSupported
    val ttsLanguageStatusText: StateFlow<String> = voiceManager.ttsLanguageStatusText

    val settings: StateFlow<JarvisSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JarvisSettings()
    )

    val conversations: StateFlow<List<ConversationEntity>> = memoryRepository.conversations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val memories: StateFlow<List<MemoryFactEntity>> = memoryRepository.memories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val taskHistory: StateFlow<List<TaskHistoryEntity>> = memoryRepository.taskHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _coreState = MutableStateFlow(JarvisCoreState.IDLE)
    val coreState: StateFlow<JarvisCoreState> = _coreState.asStateFlow()

    private val _activeSteps = MutableStateFlow<List<PlannedStep>>(emptyList())
    val activeSteps: StateFlow<List<PlannedStep>> = _activeSteps.asStateFlow()

    private val _pendingApproval = MutableStateFlow<PendingPlanApproval?>(null)
    val pendingApproval: StateFlow<PendingPlanApproval?> = _pendingApproval.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<Uri?>(null)
    val attachedImageUri: StateFlow<Uri?> = _attachedImageUri.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeCommandJob: Job? = null
    private var handsFreeSessionActive = false
    private var isAppInForeground = true
    private var pausedHandsFreeForBackground = false

    init {
        observeVoiceEvents()
        observeSettingsAndConnectivity()
    }

    private fun defaultReadyState(online: Boolean = isOnline.value): JarvisCoreState {
        return when {
            _pendingApproval.value != null -> JarvisCoreState.AWAITING_CONFIRMATION
            online -> JarvisCoreState.IDLE
            else -> JarvisCoreState.OFFLINE_READY
        }
    }

    private fun observeSettingsAndConnectivity() {
        viewModelScope.launch {
            settingsStore.settingsFlow.collectLatest { s ->
                voiceManager.updateVoiceConfig(s.preferredLanguage, s.speechRate)
                if (!s.continuousListeningEnabled) {
                    handsFreeSessionActive = false
                    pausedHandsFreeForBackground = false
                }
            }
        }
        viewModelScope.launch {
            isOnline.collectLatest { online ->
                if (!online && _coreState.value == JarvisCoreState.IDLE) {
                    _coreState.value = JarvisCoreState.OFFLINE_READY
                } else if (online && _coreState.value == JarvisCoreState.OFFLINE_READY) {
                    _coreState.value = JarvisCoreState.IDLE
                }
            }
        }
        viewModelScope.launch {
            isListening.collectLatest { listening ->
                if (listening) {
                    _coreState.value = JarvisCoreState.LISTENING
                } else if (_coreState.value == JarvisCoreState.LISTENING) {
                    _coreState.value = defaultReadyState()
                }
            }
        }
        viewModelScope.launch {
            isSpeaking.collectLatest { speaking ->
                if (speaking) {
                    _coreState.value = JarvisCoreState.SPEAKING
                } else if (_coreState.value == JarvisCoreState.SPEAKING) {
                    _coreState.value = defaultReadyState()
                }
            }
        }
    }

    private fun observeVoiceEvents() {
        viewModelScope.launch {
            voiceManager.recognizedResults.collect { spokenText ->
                submitCommand(spokenText)
            }
        }
        viewModelScope.launch {
            voiceManager.voiceErrors.collect { err ->
                _statusBanner.value = err
                _coreState.value = defaultReadyState()
            }
        }
        viewModelScope.launch {
            voiceManager.speechFinished.collect {
                if (isAppInForeground &&
                    handsFreeSessionActive &&
                    settings.value.continuousListeningEnabled &&
                    _pendingApproval.value == null &&
                    activeCommandJob?.isActive != true
                ) {
                    startVoiceListening()
                }
            }
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        if (handsFreeSessionActive && settings.value.continuousListeningEnabled) {
            pausedHandsFreeForBackground = true
        }
        if (isListening.value) {
            voiceManager.stopListening()
        }
        if (isSpeaking.value) {
            voiceManager.stopSpeaking()
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
        val shouldResume = pausedHandsFreeForBackground &&
            settings.value.continuousListeningEnabled &&
            _pendingApproval.value == null &&
            activeCommandJob?.isActive != true
        pausedHandsFreeForBackground = false

        if (shouldResume) {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMicPermission) {
                startVoiceListening()
            }
        }
    }

    fun attachImage(uri: Uri?) {
        if (uri == null) {
            _attachedImageUri.value = null
            return
        }
        viewModelScope.launch {
            val cachedUri = BitmapUtils.persistImageToAppCache(getApplication(), uri)
            if (cachedUri != null) {
                _attachedImageUri.value = cachedUri
            } else {
                _statusBanner.value = "Seçilen görsel önbelleğe kopyalanamadı."
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun startVoiceListening() {
        if (!isAppInForeground) return
        _statusBanner.value = null
        pausedHandsFreeForBackground = false
        handsFreeSessionActive = settings.value.continuousListeningEnabled
        voiceManager.startListening(
            languageTag = settings.value.preferredLanguage,
            preferOffline = !isOnline.value
        )
    }

    fun stopVoiceListening() {
        handsFreeSessionActive = false
        pausedHandsFreeForBackground = false
        voiceManager.stopListening()
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun stopAllAutomation() {
        handsFreeSessionActive = false
        pausedHandsFreeForBackground = false
        activeCommandJob?.cancel()
        activeCommandJob = null
        voiceManager.stopListening()
        voiceManager.stopSpeaking()

        val pending = _pendingApproval.value
        if (pending != null) {
            _pendingApproval.value = null
            viewModelScope.launch {
                memoryRepository.updateTaskStatus(
                    pending.taskId,
                    "CANCELLED",
                    "Kullanıcı tarafından durduruldu."
                )
            }
        }
        _activeSteps.value = _activeSteps.value.map {
            if (it.status == StepExecutionStatus.PENDING ||
                it.status == StepExecutionStatus.RUNNING ||
                it.status == StepExecutionStatus.AWAITING_CONFIRMATION
            ) {
                it.copy(status = StepExecutionStatus.CANCELLED)
            } else {
                it
            }
        }
        _coreState.value = defaultReadyState()
        _statusBanner.value = "Otomasyon durduruldu."
    }

    private fun speakOrResetState(speechText: String, onlineNow: Boolean) {
        val queued = if (settings.value.voiceResponseEnabled) {
            voiceManager.speak(speechText)
        } else {
            false
        }
        if (!queued) {
            _coreState.value = defaultReadyState(onlineNow)
        }
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        val imageUri = _attachedImageUri.value
        if (text.isBlank() && imageUri == null) return

        val effectivePrompt = text.ifBlank { "Bu ekran görüntüsünü veya fotoğrafı analiz et." }
        _attachedImageUri.value = null
        _statusBanner.value = null
        voiceManager.stopSpeaking()

        activeCommandJob?.cancel()
        activeCommandJob = viewModelScope.launch {
            val onlineNow = isOnline.value
            val currentSettings = settings.value
            val modeLabel = if (onlineNow) "CLOUD" else "LOCAL"

            val durableImageUri = imageUri?.let { uri ->
                if (uri.scheme == "file") uri
                else BitmapUtils.persistImageToAppCache(getApplication(), uri) ?: uri
            }

            memoryRepository.addConversationMessage(
                role = "user",
                content = effectivePrompt,
                imageUri = durableImageUri?.toString(),
                mode = modeLabel
            )

            _coreState.value = JarvisCoreState.THINKING
            _activeSteps.value = emptyList()

            try {
                val recentHistory = memoryRepository.getRecentConversationPairs(limit = 10)
                val topMemories = memoryRepository.getTopMemoryFacts(limit = 20)

                val decision: JarvisDecision = if (onlineNow) {
                    val bitmap = durableImageUri?.let {
                        BitmapUtils.decodeScaledBitmap(getApplication(), it)
                    }
                    cloudBrain.processCommand(
                        userInput = effectivePrompt,
                        recentHistory = recentHistory,
                        memoryFacts = topMemories,
                        attachedImage = bitmap,
                        preferredLanguage = currentSettings.preferredLanguage,
                        customDirective = currentSettings.customSystemDirective,
                        primaryModelName = currentSettings.primaryModelName
                    )
                } else {
                    if (durableImageUri != null) {
                        JarvisDecision(
                            replyText = "Görsel analiz için internet bağlantısı ve Gemini bulut bağlantısı gerekiyor.",
                            speechText = "Görsel analiz için internet bağlantısı gerekiyor.",
                            steps = emptyList(),
                            executionMode = "LOCAL"
                        )
                    } else if (!currentSettings.offlineFallbackEnabled) {
                        JarvisDecision(
                            replyText = "İnternet bağlantısı yok ve yerel çevrimdışı mod ayarlarda kapalı.",
                            speechText = "İnternet bağlantısı yok.",
                            steps = emptyList(),
                            executionMode = "LOCAL"
                        )
                    } else {
                        localBrain.processOfflineCommand(effectivePrompt, topMemories)
                    }
                }

                // Save any learned personal memories locally in Room
                decision.memoryToSave.forEach { mem ->
                    memoryRepository.upsertMemoryFact(
                        category = mem.category,
                        key = mem.key,
                        value = mem.value,
                        source = decision.executionMode
                    )
                }

                if (decision.steps.isEmpty()) {
                    memoryRepository.addConversationMessage(
                        role = "jarvis",
                        content = decision.replyText,
                        mode = decision.executionMode
                    )
                    speakOrResetState(decision.speechText, onlineNow)
                    return@launch
                }

                val stepsSummary = decision.steps.joinToString(" → ") { it.title }
                val needsUserApproval = currentSettings.confirmSensitiveActions &&
                    decision.steps.any { it.requiresConfirmation }

                val taskId = memoryRepository.recordTask(
                    userCommand = effectivePrompt,
                    stepsSummary = stepsSummary,
                    stepCount = decision.steps.size,
                    status = if (needsUserApproval) "AWAITING_CONFIRMATION" else "RUNNING",
                    executionMode = decision.executionMode
                )

                if (needsUserApproval) {
                    _activeSteps.value = decision.steps.map {
                        if (it.requiresConfirmation) it.copy(status = StepExecutionStatus.AWAITING_CONFIRMATION)
                        else it
                    }
                    _pendingApproval.value = PendingPlanApproval(
                        taskId = taskId,
                        userCommand = effectivePrompt,
                        decision = decision
                    )
                    _coreState.value = JarvisCoreState.AWAITING_CONFIRMATION
                    memoryRepository.addConversationMessage(
                        role = "jarvis",
                        content = decision.replyText,
                        actionSummary = "Onay bekleniyor: $stepsSummary",
                        mode = decision.executionMode
                    )
                    speakOrResetState(decision.speechText, onlineNow)
                } else {
                    executePlan(taskId, decision)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                handleFailure("İstek zaman aşımına uğradı. Lütfen tekrar deneyin.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command processing failed", e)
                handleFailure(e.localizedMessage ?: "Komut işlenirken bir hata oluştu.")
            }
        }
    }

    fun approvePendingPlan() {
        val pending = _pendingApproval.value ?: return
        _pendingApproval.value = null
        activeCommandJob = viewModelScope.launch {
            executePlan(pending.taskId, pending.decision)
        }
    }

    fun cancelPendingPlan() {
        val pending = _pendingApproval.value ?: return
        _pendingApproval.value = null
        viewModelScope.launch {
            memoryRepository.updateTaskStatus(
                pending.taskId,
                "CANCELLED",
                "Kullanıcı onayı verilmedi."
            )
            _activeSteps.value = _activeSteps.value.map {
                it.copy(status = StepExecutionStatus.CANCELLED)
            }
            memoryRepository.addConversationMessage(
                role = "jarvis",
                content = "İşlem isteğiniz üzerine iptal edildi.",
                mode = pending.decision.executionMode
            )
            _coreState.value = defaultReadyState()
        }
    }

    private suspend fun executePlan(taskId: Long, decision: JarvisDecision) {
        _coreState.value = JarvisCoreState.EXECUTING
        val mutableSteps = decision.steps.toMutableList()
        _activeSteps.value = mutableSteps.toList()

        val resultNotes = mutableListOf<String>()
        var allSucceeded = true

        for (index in mutableSteps.indices) {
            mutableSteps[index] = mutableSteps[index].copy(status = StepExecutionStatus.RUNNING)
            _activeSteps.value = mutableSteps.toList()

            val result = actionExecutor.executeStep(mutableSteps[index])
            resultNotes.add(result.message)

            mutableSteps[index] = mutableSteps[index].copy(
                status = if (result.success) StepExecutionStatus.COMPLETED else StepExecutionStatus.FAILED,
                resultMessage = result.message
            )
            _activeSteps.value = mutableSteps.toList()

            if (!result.success) {
                allSucceeded = false
                break
            }
        }

        val combinedResult = resultNotes.joinToString("\n")
        memoryRepository.updateTaskStatus(
            taskId = taskId,
            status = if (allSucceeded) "COMPLETED" else "FAILED",
            resultDetail = combinedResult
        )

        val finalMessage = buildString {
            append(decision.replyText)
            if (combinedResult.isNotBlank()) {
                append("\n\n")
                append(combinedResult)
            }
        }

        memoryRepository.addConversationMessage(
            role = "jarvis",
            content = finalMessage,
            actionSummary = decision.steps.joinToString(" → ") { it.title },
            mode = decision.executionMode
        )

        val spoken = if (allSucceeded) decision.speechText else combinedResult
        speakOrResetState(spoken, isOnline.value)
    }

    private suspend fun handleFailure(errorMessage: String) {
        _coreState.value = JarvisCoreState.ERROR
        _statusBanner.value = errorMessage
        memoryRepository.addConversationMessage(
            role = "system",
            content = "Hata: $errorMessage",
            mode = if (isOnline.value) "CLOUD" else "LOCAL"
        )
    }

    // Memory Management
    fun addManualMemory(category: String, key: String, value: String) {
        viewModelScope.launch {
            memoryRepository.upsertMemoryFact(category, key, value, source = "USER")
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteMemoryFact(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepository.clearAllMemories()
        }
    }

    // History Management
    fun deleteTask(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteTask(id)
        }
    }

    fun clearTaskHistory() {
        viewModelScope.launch {
            memoryRepository.clearTaskHistory()
        }
    }

    fun clearConversations() {
        viewModelScope.launch {
            memoryRepository.clearConversations()
            BitmapUtils.clearAppMediaCache(getApplication())
        }
    }

    // Settings Updates
    fun setVoiceResponseEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVoiceResponseEnabled(enabled) }
    }

    fun setContinuousListeningEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setContinuousListeningEnabled(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsStore.setSpeechRate(rate) }
    }

    fun setPreferredLanguage(lang: String) {
        viewModelScope.launch { settingsStore.setPreferredLanguage(lang) }
    }

    fun setOfflineFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setOfflineFallbackEnabled(enabled) }
    }

    fun setConfirmSensitiveActions(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setConfirmSensitiveActions(enabled) }
    }

    fun setPrimaryModelName(modelName: String) {
        viewModelScope.launch { settingsStore.setPrimaryModelName(modelName) }
    }

    fun setCustomSystemDirective(directive: String) {
        viewModelScope.launch { settingsStore.setCustomSystemDirective(directive) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
        networkMonitor.release()
    }
}
