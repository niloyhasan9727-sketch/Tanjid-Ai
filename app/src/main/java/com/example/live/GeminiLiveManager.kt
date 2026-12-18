package com.example.live

import android.annotation.SuppressLint
import android.util.Log
import com.example.automation.ActionExecutionResult
import com.example.automation.DeviceActionExecutor
import com.example.data.model.MemoryItem
import com.example.data.model.OrbPhase
import com.example.data.model.SoulConfig
import com.example.data.repository.AiContentRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Transcription
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val TAG = "GeminiLiveManager"
private const val LIVE_MODEL_NAME = "gemini-2.5-flash-native-audio-preview-12-2025"

@OptIn(PublicPreviewAPI::class)
class GeminiLiveManager(
    private val actionExecutor: DeviceActionExecutor,
    private val onTranscriptTurn: (role: String, text: String) -> Unit,
    private val onActionExecuted: (ActionExecutionResult) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var session: LiveSession? = null
    private var sessionJob: Job? = null
    private var pulseResetJob: Job? = null

    private val _phase = MutableStateFlow(OrbPhase.STANDBY)
    val phase: StateFlow<OrbPhase> = _phase.asStateFlow()

    private val _inputTranscript = MutableStateFlow("")
    val inputTranscript: StateFlow<String> = _inputTranscript.asStateFlow()

    private val _outputTranscript = MutableStateFlow("")
    val outputTranscript: StateFlow<String> = _outputTranscript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val inputBuffer = StringBuilder()
    private val outputBuffer = StringBuilder()

    private val functionDeclarations = listOf(
        FunctionDeclaration(
            name = "sendWhatsAppMessage",
            description = "Send a WhatsApp message to a contact name or phone number.",
            parameters = mapOf(
                "recipient" to Schema.string("Contact display name or phone number with country code"),
                "message" to Schema.string("The message content to send via WhatsApp"),
            ),
        ),
        FunctionDeclaration(
            name = "setAlarm",
            description = "Set an alarm on the user's Android device.",
            parameters = mapOf(
                "hour" to Schema.integer("Hour in 24-hour format from 0 to 23"),
                "minute" to Schema.integer("Minute from 0 to 59"),
                "label" to Schema.string("Short label for the alarm"),
            ),
            optionalParameters = listOf("label"),
        ),
        FunctionDeclaration(
            name = "openCamera",
            description = "Open the device camera app.",
            parameters = emptyMap(),
        ),
        FunctionDeclaration(
            name = "openApp",
            description = "Open an installed Android app such as Settings, Clock, WhatsApp, Maps, or Chrome.",
            parameters = mapOf(
                "appName" to Schema.string("Name of the app to launch"),
            ),
        ),
        FunctionDeclaration(
            name = "createTask",
            description = "Create a new daily task in Today Tasks.",
            parameters = mapOf(
                "title" to Schema.string("Short title of the task"),
                "priority" to Schema.string("Priority level: HIGH, NORMAL, or LOW"),
            ),
            optionalParameters = listOf("priority"),
        ),
        FunctionDeclaration(
            name = "saveMemory",
            description = "Remember an important personal fact or user preference in long-term memory.",
            parameters = mapOf(
                "fact" to Schema.string("The fact or preference to remember"),
                "category" to Schema.string("Category: PREFERENCE, PERSONAL, WORK, or CONTEXT"),
            ),
            optionalParameters = listOf("category"),
        ),
    )

    @SuppressLint("MissingPermission")
    fun startSession(soul: SoulConfig, memories: List<MemoryItem>) {
        if (sessionJob?.isActive == true) return
        _errorMessage.value = null
        _phase.value = OrbPhase.CONNECTING
        inputBuffer.clear()
        outputBuffer.clear()
        _inputTranscript.value = ""
        _outputTranscript.value = ""

        sessionJob = scope.launch {
            try {
                val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = LIVE_MODEL_NAME,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(soul.voiceName))
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                    },
                    tools = listOf(Tool.functionDeclarations(functionDeclarations)),
                    systemInstruction = AiContentRepository.buildSystemInstruction(soul, memories),
                )

                val activeSession = liveModel.connect()
                session = activeSession
                _phase.value = OrbPhase.LISTENING
                _amplitude.value = 0.35f

                activeSession.startAudioConversation(
                    functionCallHandler = ::handleFunctionCall,
                    transcriptHandler = ::handleTranscription,
                    goAwayHandler = ::handleGoAway,
                    enableInterruptions = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live session failed", e)
                _errorMessage.value = e.localizedMessage ?: "Live voice connection failed."
                _phase.value = OrbPhase.ERROR
                _amplitude.value = 0f
                cleanupSession()
            }
        }
    }

    fun stopSession() {
        flushTranscriptBuffers()
        sessionJob?.cancel()
        sessionJob = null
        pulseResetJob?.cancel()
        val currentSession = session
        session = null
        _phase.value = OrbPhase.STANDBY
        _amplitude.value = 0f
        if (currentSession != null) {
            scope.launch {
                try {
                    currentSession.stopAudioConversation()
                } catch (e: Exception) {
                    Log.w(TAG, "Error stopping audio conversation", e)
                }
                try {
                    currentSession.close()
                } catch (e: Exception) {
                    Log.w(TAG, "Error closing live session", e)
                }
            }
        }
    }

    suspend fun sendVideoFrame(jpegBytes: ByteArray) {
        val currentSession = session ?: return
        if (currentSession.isClosed()) return
        try {
            currentSession.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stream video frame to LiveSession", e)
        }
    }

    suspend fun sendTextToLiveSession(text: String): Boolean {
        val currentSession = session ?: return false
        if (currentSession.isClosed()) return false
        return try {
            _phase.value = OrbPhase.THINKING
            currentSession.send(text)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending text to live session", e)
            false
        }
    }

    private fun handleTranscription(input: Transcription?, output: Transcription?) {
        val inText = input?.text
        if (!inText.isNullOrEmpty()) {
            if (outputBuffer.isNotEmpty()) {
                val modelReply = outputBuffer.toString().trim()
                outputBuffer.clear()
                if (modelReply.isNotEmpty()) onTranscriptTurn("ASSISTANT", modelReply)
            }
            inputBuffer.append(inText)
            _inputTranscript.value = inputBuffer.toString().trim()
            _phase.value = OrbPhase.LISTENING
            triggerPulse(0.65f, OrbPhase.LISTENING)
        }

        val outText = output?.text
        if (!outText.isNullOrEmpty()) {
            if (inputBuffer.isNotEmpty()) {
                val userSpoken = inputBuffer.toString().trim()
                inputBuffer.clear()
                if (userSpoken.isNotEmpty()) onTranscriptTurn("USER", userSpoken)
            }
            outputBuffer.append(outText)
            _outputTranscript.value = outputBuffer.toString().trim()
            _phase.value = OrbPhase.SPEAKING
            triggerPulse(0.9f, OrbPhase.SPEAKING)
        }
    }

    private fun triggerPulse(level: Float, activePhase: OrbPhase) {
        _amplitude.value = level
        pulseResetJob?.cancel()
        pulseResetJob = scope.launch {
            delay(1400L)
            if (_phase.value == activePhase && session != null) {
                _phase.value = OrbPhase.LISTENING
                _amplitude.value = 0.25f
                if (activePhase == OrbPhase.SPEAKING && outputBuffer.isNotEmpty()) {
                    val reply = outputBuffer.toString().trim()
                    outputBuffer.clear()
                    if (reply.isNotEmpty()) onTranscriptTurn("ASSISTANT", reply)
                }
            }
        }
    }

    private fun handleGoAway(goAway: LiveServerGoAway) {
        Log.w(TAG, "LiveServerGoAway received: timeLeft=${goAway.timeLeft}")
        _errorMessage.value = "Voice session nearing server limit; tap orb to reconnect."
    }

    private fun handleFunctionCall(functionCall: FunctionCallPart): FunctionResponsePart {
        _phase.value = OrbPhase.THINKING
        val args = functionCall.args
        val execResult = runBlocking(Dispatchers.IO) {
            when (functionCall.name) {
                "sendWhatsAppMessage" -> {
                    val recipient = args["recipient"]?.jsonPrimitive?.content.orEmpty()
                    val message = args["message"]?.jsonPrimitive?.content.orEmpty()
                    actionExecutor.sendWhatsAppMessage(recipient, message)
                }
                "setAlarm" -> {
                    val hour = args["hour"]?.jsonPrimitive?.intOrNull ?: -1
                    val minute = args["minute"]?.jsonPrimitive?.intOrNull ?: 0
                    val label = args["label"]?.jsonPrimitive?.content
                    actionExecutor.setAlarm(hour, minute, label)
                }
                "openCamera" -> actionExecutor.openCamera()
                "openApp" -> {
                    val appName = args["appName"]?.jsonPrimitive?.content.orEmpty()
                    actionExecutor.openApp(appName)
                }
                "createTask" -> {
                    val title = args["title"]?.jsonPrimitive?.content.orEmpty()
                    val priority = args["priority"]?.jsonPrimitive?.content ?: "NORMAL"
                    actionExecutor.createTask(title, priority)
                }
                "saveMemory" -> {
                    val fact = args["fact"]?.jsonPrimitive?.content.orEmpty()
                    val category = args["category"]?.jsonPrimitive?.content ?: "PREFERENCE"
                    actionExecutor.saveMemory(fact, category, "VOICE")
                }
                else -> ActionExecutionResult(
                    success = false,
                    actionName = functionCall.name,
                    message = "Unknown tool: ${functionCall.name}",
                )
            }
        }

        onActionExecuted(execResult)
        val json = JsonObject(
            mapOf(
                "success" to JsonPrimitive(execResult.success),
                "message" to JsonPrimitive(execResult.message),
            )
        )
        return FunctionResponsePart(functionCall.name, json, functionCall.id)
    }

    private fun flushTranscriptBuffers() {
        val userText = inputBuffer.toString().trim()
        inputBuffer.clear()
        if (userText.isNotEmpty()) onTranscriptTurn("USER", userText)

        val modelText = outputBuffer.toString().trim()
        outputBuffer.clear()
        if (modelText.isNotEmpty()) onTranscriptTurn("ASSISTANT", modelText)
    }

    private suspend fun cleanupSession() {
        val current = session
        session = null
        try {
            current?.stopAudioConversation()
        } catch (_: Exception) {
        }
        try {
            current?.close()
        } catch (_: Exception) {
        }
    }
}
