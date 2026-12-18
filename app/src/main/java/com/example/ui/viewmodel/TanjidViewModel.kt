package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.ActionExecutionResult
import com.example.automation.DeviceActionExecutor
import com.example.data.model.AppFunctionInfo
import com.example.data.model.ChatMessage
import com.example.data.model.HeadlineItem
import com.example.data.model.LiveSessionStatus
import com.example.data.model.MemoryItem
import com.example.data.model.OrbPhase
import com.example.data.model.SoulConfig
import com.example.data.model.TaskItem
import com.example.data.model.UiState
import com.example.data.repository.AiContentRepository
import com.example.data.repository.TanjidRepository
import com.example.live.GeminiLiveManager
import com.example.vision.ScreenShareBridge
import com.example.vision.ScreenShareService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TanjidViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class TanjidViewModel(
    private val repository: TanjidRepository,
    private val aiRepository: AiContentRepository,
    private val actionExecutor: DeviceActionExecutor,
    val currentUserId: String,
) : ViewModel() {

    val soulState: StateFlow<UiState<SoulConfig>> = repository.observeSoul(currentUserId)
        .map<SoulConfig, UiState<SoulConfig>> { UiState.Success(it) }
        .catch { error -> emit(unwrapStreamError(error, "Failed to load Soul configuration")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = repository.observeMemories(currentUserId)
        .map<List<MemoryItem>, UiState<List<MemoryItem>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapStreamError(error, "Failed to load memories")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeMessages(currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapStreamError(error, "Failed to load conversation log")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val tasksState: StateFlow<UiState<List<TaskItem>>> = repository.observeTasks(currentUserId)
        .map<List<TaskItem>, UiState<List<TaskItem>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapStreamError(error, "Failed to load tasks")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val headlinesState: StateFlow<UiState<List<HeadlineItem>>> = repository.observeHeadlines(currentUserId)
        .map<List<HeadlineItem>, UiState<List<HeadlineItem>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapStreamError(error, "Failed to load headlines")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _cameraActive = MutableStateFlow(false)
    val cameraActive: StateFlow<Boolean> = _cameraActive.asStateFlow()

    private val _useFrontCamera = MutableStateFlow(false)
    val useFrontCamera: StateFlow<Boolean> = _useFrontCamera.asStateFlow()

    private val _latestCameraBitmap = MutableStateFlow<Bitmap?>(null)
    val latestCameraBitmap: StateFlow<Bitmap?> = _latestCameraBitmap.asStateFlow()

    private val _lastActionBanner = MutableStateFlow<String?>(null)
    private val _streamingChatReply = MutableStateFlow<String?>(null)
    val streamingChatReply: StateFlow<String?> = _streamingChatReply.asStateFlow()

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    private val _isBriefingLoading = MutableStateFlow(false)
    val isBriefingLoading: StateFlow<Boolean> = _isBriefingLoading.asStateFlow()

    private val _transientError = MutableStateFlow<String?>(null)
    val transientError: StateFlow<String?> = _transientError.asStateFlow()

    val registeredAppFunctions: List<AppFunctionInfo> = actionExecutor.registeredFunctions

    private val liveManager = GeminiLiveManager(
        actionExecutor = actionExecutor,
        onTranscriptTurn = { role, text ->
            viewModelScope.launch {
                val mode = when {
                    _cameraActive.value || ScreenShareBridge.isActive.value -> "VISION"
                    else -> "VOICE"
                }
                repository.addMessage(currentUserId, role, text, mode)
            }
        },
        onActionExecuted = { result ->
            viewModelScope.launch {
                _lastActionBanner.value = "${result.actionName}: ${result.message}"
                repository.addMessage(
                    userId = currentUserId,
                    role = "ACTION",
                    content = result.message,
                    inputMode = "SYSTEM",
                    actionName = result.actionName,
                )
            }
        },
    )

    val liveStatus: StateFlow<LiveSessionStatus> = combine<Any?, LiveSessionStatus>(
        liveManager.phase,
        liveManager.amplitude,
        _cameraActive,
        ScreenShareBridge.isActive,
        liveManager.inputTranscript,
        liveManager.outputTranscript,
        _lastActionBanner,
        liveManager.errorMessage,
    ) { values ->
        LiveSessionStatus(
            phase = values[0] as OrbPhase,
            audioAmplitude = values[1] as Float,
            cameraActive = values[2] as Boolean,
            screenShareActive = values[3] as Boolean,
            liveInputTranscript = values[4] as String,
            liveOutputTranscript = values[5] as String,
            lastActionBanner = values[6] as String?,
            errorMessage = values[7] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LiveSessionStatus())

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfileAndSoul(user)
            }
        }
        ScreenShareBridge.onJpegFrame = { jpegBytes, _ ->
            viewModelScope.launch {
                liveManager.sendVideoFrame(jpegBytes)
            }
        }
    }

    fun toggleVoiceSession() {
        val phase = liveManager.phase.value
        if (phase == OrbPhase.STANDBY || phase == OrbPhase.ERROR) {
            startVoiceSession()
        } else {
            stopAiImmediately()
        }
    }

    fun startVoiceSession() {
        viewModelScope.launch {
            val soul = (soulState.value as? UiState.Success)?.data
                ?: SoulConfig(userId = currentUserId)
            val memories = (memoriesState.value as? UiState.Success)?.data
                ?: repository.getSnapshotMemories(currentUserId)
            liveManager.startSession(soul, memories)
        }
    }

    fun stopAiImmediately() {
        liveManager.stopSession()
    }

    fun setCameraActive(active: Boolean) {
        _cameraActive.value = active
        if (!active) _latestCameraBitmap.value = null
    }

    fun toggleCameraLens() {
        _useFrontCamera.value = !_useFrontCamera.value
    }

    fun onCameraFrameCaptured(jpegBytes: ByteArray, previewBitmap: Bitmap) {
        _latestCameraBitmap.value = previewBitmap
        viewModelScope.launch {
            liveManager.sendVideoFrame(jpegBytes)
        }
    }

    fun startScreenShare(context: Context, resultCode: Int, data: Intent) {
        ScreenShareService.start(context, resultCode, data)
    }

    fun stopScreenShare(context: Context) {
        ScreenShareService.stop(context)
    }

    fun sendTextChat(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isChatBusy.value) return

        viewModelScope.launch {
            _isChatBusy.value = true
            _transientError.value = null
            try {
                val activeBitmap = _latestCameraBitmap.value ?: ScreenShareBridge.latestFrame.value
                val mode = if (activeBitmap != null) "VISION" else "TEXT"
                repository.addMessage(currentUserId, "USER", clean, mode)

                val sentToLive = liveManager.sendTextToLiveSession(clean)
                if (sentToLive) {
                    _isChatBusy.value = false
                    return@launch
                }

                val soul = (soulState.value as? UiState.Success)?.data
                    ?: SoulConfig(userId = currentUserId)

                if (activeBitmap != null) {
                    _streamingChatReply.value = ""
                    val reply = aiRepository.analyzeFrame(activeBitmap, clean, soul)
                    _streamingChatReply.value = null
                    if (reply.isNotBlank()) {
                        repository.addMessage(currentUserId, "ASSISTANT", reply, "VISION")
                    }
                } else {
                    val memories = (memoriesState.value as? UiState.Success)?.data
                        ?: repository.getSnapshotMemories(currentUserId)
                    val history = (messagesState.value as? UiState.Success)?.data ?: emptyList()

                    _streamingChatReply.value = ""
                    val reply = aiRepository.streamTextChat(
                        userMessage = clean,
                        historyMessages = history,
                        soul = soul,
                        memories = memories,
                        onDelta = { partial -> _streamingChatReply.value = partial },
                    )
                    _streamingChatReply.value = null
                    if (reply.isNotBlank()) {
                        repository.addMessage(currentUserId, "ASSISTANT", reply, "TEXT")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _streamingChatReply.value = null
                _transientError.value = e.localizedMessage ?: "Failed to generate reply."
            } finally {
                _isChatBusy.value = false
            }
        }
    }

    fun refreshHeadlines() {
        if (_isBriefingLoading.value) return
        viewModelScope.launch {
            _isBriefingLoading.value = true
            _transientError.value = null
            try {
                val memories = (memoriesState.value as? UiState.Success)?.data
                    ?: repository.getSnapshotMemories(currentUserId)
                val soul = (soulState.value as? UiState.Success)?.data
                    ?: SoulConfig(userId = currentUserId)
                val generated = aiRepository.generateDailyBriefing(
                    userId = currentUserId,
                    memories = memories,
                    languageMode = soul.languageMode,
                )
                repository.replaceHeadlines(currentUserId, generated).onFailure { err ->
                    _transientError.value = err.localizedMessage ?: "Could not save headlines."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Briefing generation failed", e)
                _transientError.value = e.localizedMessage ?: "Failed to generate daily briefing."
            } finally {
                _isBriefingLoading.value = false
            }
        }
    }

    fun addTask(title: String, priority: String = "NORMAL", dueLabel: String? = null) {
        viewModelScope.launch {
            repository.addTask(currentUserId, title, priority, dueLabel).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to add task."
            }
        }
    }

    fun toggleTask(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(currentUserId, taskId, completed).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to update task."
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to delete task."
            }
        }
    }

    fun addMemory(fact: String, category: String) {
        viewModelScope.launch {
            repository.addMemory(currentUserId, fact, category, "MANUAL").onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to save memory."
            }
        }
    }

    fun updateMemory(memoryId: String, fact: String, category: String) {
        viewModelScope.launch {
            repository.updateMemory(currentUserId, memoryId, fact, category).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to update memory."
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(currentUserId, memoryId).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to delete memory."
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearMessages(currentUserId).onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to clear chat history."
            }
        }
    }

    fun updateSoul(
        assistantName: String,
        voiceName: String,
        languageMode: String,
        personaDirective: String,
        customInstructions: String,
        videoFps: Long,
    ) {
        viewModelScope.launch {
            repository.updateSoul(
                userId = currentUserId,
                assistantName = assistantName,
                voiceName = voiceName,
                languageMode = languageMode,
                personaDirective = personaDirective,
                customInstructions = customInstructions,
                videoFps = videoFps,
            ).onSuccess {
                _lastActionBanner.value = "SOUL MATRIX UPDATED · VOICE: $voiceName"
            }.onFailure { err ->
                _transientError.value = err.localizedMessage ?: "Failed to save Soul settings."
            }
        }
    }

    fun executeSampleAction(actionId: String) {
        viewModelScope.launch {
            val result = when (actionId) {
                "sendWhatsAppMessage" -> actionExecutor.sendWhatsAppMessage("Tanjid Contact", "Hello from Tanjid AI")
                "setAlarm" -> actionExecutor.setAlarm(7, 0, "Tanjid AI Briefing")
                "openCamera" -> actionExecutor.openCamera()
                "openApp" -> actionExecutor.openApp("Settings")
                "createTask" -> actionExecutor.createTask("Review Tanjid AI Telemetry", "HIGH")
                "saveMemory" -> actionExecutor.saveMemory("User prefers bilingual Bengali & English HUD", "PREFERENCE", "MANUAL")
                else -> ActionExecutionResult(false, actionId, "Unknown action")
            }
            _lastActionBanner.value = "${result.actionName}: ${result.message}"
        }
    }

    fun dismissBanner() {
        _lastActionBanner.value = null
        _transientError.value = null
    }

    private fun <T> unwrapStreamError(error: Throwable, fallbackMsg: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMsg, rootError)
        return UiState.Error(rootError.message ?: fallbackMsg)
    }

    override fun onCleared() {
        ScreenShareBridge.onJpegFrame = null
        liveManager.stopSession()
        super.onCleared()
    }
}
