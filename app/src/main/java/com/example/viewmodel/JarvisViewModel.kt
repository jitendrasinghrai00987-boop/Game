package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DeviceActionCommand
import com.example.ai.JarvisAiRepository
import com.example.ai.JarvisCommandResult
import com.example.ai.JarvisIntentType
import com.example.data.ChatEntry
import com.example.data.CoreVisualState
import com.example.data.DefaultSmartHomeData
import com.example.data.HomeScene
import com.example.data.JarvisPreferencesRepository
import com.example.data.LogSource
import com.example.data.RoomType
import com.example.data.SmartDevice
import com.example.data.TelemetryLogEntry
import com.example.voice.VoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisViewModel"

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Processing : AiResponseState
    data class Ready(val text: String, val statusBadge: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

sealed interface GameDebriefState {
    data object Idle : GameDebriefState
    data object Loading : GameDebriefState
    data class Ready(val text: String) : GameDebriefState
    data class Error(val message: String) : GameDebriefState
}

data class JarvisUiState(
    val coreState: CoreVisualState = CoreVisualState.IDLE,
    val hudStatusBanner: String = "CORE ONLINE · STANDBY",
    val aiState: AiResponseState = AiResponseState.Idle,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceRms: Float = 0f,
    val partialTranscript: String = "",
    val voiceHint: String? = null,
    val isSpeechSupported: Boolean = true,
    val hasMicPermission: Boolean = false,
    val autoListenEnabled: Boolean = false,
    val ttsEnabled: Boolean = true,
    val speechRate: Float = 1.05f,
    val devices: List<SmartDevice> = DefaultSmartHomeData.initialDevices,
    val scenes: List<HomeScene> = DefaultSmartHomeData.scenes,
    val activeSceneId: String? = null,
    val selectedRoom: RoomType = RoomType.ALL,
    val chatFeed: List<ChatEntry> = listOf(
        ChatEntry(
            id = "boot_0",
            isUser = false,
            text = "Holographic core initialized. Smart home bridge and Aegis combat simulator are standing by.",
            hudBadge = "SYSTEMS NOMINAL",
            timestampLabel = currentTimeString()
        )
    ),
    val telemetryLogs: List<TelemetryLogEntry> = listOf(
        TelemetryLogEntry(
            id = "sys_boot",
            timestamp = currentTimeString(),
            source = LogSource.SYSTEM,
            title = "Core Matrix Online",
            detail = "8 smart home nodes synchronized · Gemini AI bridge armed"
        )
    ),
    val gameHighScore: Int = 0,
    val gameBestWave: Int = 1,
    val gameDebriefState: GameDebriefState = GameDebriefState.Idle
) {
    val totalWatts: Int get() = devices.sumOf { it.activeWatts }
    val activeDeviceCount: Int get() = devices.count { it.isOn }
    val indoorTemp: Int
        get() = devices.firstOrNull { it.id == "main_thermostat" }?.level ?: 70
    val perimeterSecured: Boolean
        get() = devices.filter { it.room == RoomType.PERIMETER }.all { it.isOn }
    val filteredDevices: List<SmartDevice>
        get() = if (selectedRoom == RoomType.ALL) devices else devices.filter { it.room == selectedRoom }
}

sealed interface JarvisNavEvent {
    data object OpenGame : JarvisNavEvent
    data object OpenSmartHome : JarvisNavEvent
}

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = JarvisPreferencesRepository(application.applicationContext)
    private val aiRepo = JarvisAiRepository()

    private val _uiState = MutableStateFlow(JarvisUiState())
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private val _navEvents = MutableSharedFlow<JarvisNavEvent>()
    val navEvents: SharedFlow<JarvisNavEvent> = _navEvents.asSharedFlow()

    private var pendingAutoRearm = false
    private var lastCommandText: String? = null

    private val voiceEngine = VoiceEngine(
        context = application.applicationContext,
        onFinalTranscript = { transcript ->
            submitCommand(transcript, fromVoice = true)
        },
        onSpeechFinished = {
            if (pendingAutoRearm && _uiState.value.autoListenEnabled && _uiState.value.hasMicPermission) {
                pendingAutoRearm = false
                viewModelScope.launch {
                    delay(450L)
                    if (_uiState.value.autoListenEnabled && !_uiState.value.isListening) {
                        startVoiceListening()
                    }
                }
            }
        },
        onVoiceError = { errorMsg ->
            pendingAutoRearm = false
            _uiState.update {
                it.copy(
                    voiceHint = errorMsg,
                    coreState = if (it.aiState is AiResponseState.Processing) CoreVisualState.THINKING else CoreVisualState.IDLE
                )
            }
            appendLog(LogSource.VOICE, "Voice Channel", errorMsg, isAlert = false)
        }
    )

    init {
        _uiState.update { it.copy(isSpeechSupported = voiceEngine.isRecognitionSupported) }

        viewModelScope.launch {
            prefsRepo.persistedState.collectLatest { persisted ->
                _uiState.update { current ->
                    current.copy(
                        devices = persisted.devices,
                        activeSceneId = persisted.activeSceneId,
                        gameHighScore = persisted.highScore,
                        gameBestWave = persisted.bestWave,
                        autoListenEnabled = persisted.autoListenEnabled,
                        ttsEnabled = persisted.ttsEnabled,
                        speechRate = persisted.speechRate
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                voiceEngine.isListening,
                voiceEngine.isSpeaking,
                voiceEngine.rmsNormalized,
                voiceEngine.partialText
            ) { listening, speaking, rms, partial ->
                Quad(listening, speaking, rms, partial)
            }.collectLatest { (listening, speaking, rms, partial) ->
                _uiState.update { state ->
                    val resolvedCore = when {
                        state.aiState is AiResponseState.Processing -> CoreVisualState.THINKING
                        listening -> CoreVisualState.LISTENING
                        speaking -> CoreVisualState.SPEAKING
                        !state.perimeterSecured -> CoreVisualState.ALERT
                        else -> CoreVisualState.IDLE
                    }
                    state.copy(
                        isListening = listening,
                        isSpeaking = speaking,
                        voiceRms = rms,
                        partialTranscript = partial,
                        coreState = resolvedCore
                    )
                }
            }
        }
    }

    fun updateMicPermission(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun toggleVoiceListening() {
        if (_uiState.value.isListening) {
            pendingAutoRearm = false
            voiceEngine.stopListening()
            appendLog(LogSource.VOICE, "Listening Paused", "Manual microphone standby")
        } else {
            startVoiceListening()
        }
    }

    fun startVoiceListening() {
        _uiState.update { it.copy(voiceHint = null) }
        voiceEngine.startListening()
        appendLog(LogSource.VOICE, "Voice Link Armed", "Awaiting vocal directive")
    }

    fun stopSpeaking() {
        pendingAutoRearm = false
        voiceEngine.stopSpeaking()
    }

    fun clearVoiceHint() {
        _uiState.update { it.copy(voiceHint = null) }
    }

    fun retryLastCommand() {
        val cmd = lastCommandText ?: return
        submitCommand(cmd, fromVoice = false)
    }

    fun submitCommand(rawText: String, fromVoice: Boolean = false) {
        val prompt = rawText.trim()
        if (prompt.isEmpty()) return
        lastCommandText = prompt
        voiceEngine.stopSpeaking()

        val userEntry = ChatEntry(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = prompt,
            hudBadge = if (fromVoice) "VOICE" else "DIRECT",
            timestampLabel = currentTimeString()
        )

        _uiState.update { state ->
            state.copy(
                chatFeed = (state.chatFeed + userEntry).takeLast(20),
                aiState = AiResponseState.Processing,
                coreState = CoreVisualState.THINKING,
                hudStatusBanner = "ANALYZING DIRECTIVE...",
                voiceHint = null
            )
        }
        appendLog(
            if (fromVoice) LogSource.VOICE else LogSource.AI,
            "Directive Received",
            prompt
        )

        viewModelScope.launch {
            try {
                val snapshot = _uiState.value
                val historySummary = snapshot.chatFeed.takeLast(6).joinToString(" | ") {
                    "${if (it.isUser) "User" else "Jarvis"}: ${it.text}"
                }

                val result = aiRepo.processCommand(
                    userPrompt = prompt,
                    devices = snapshot.devices,
                    scenes = snapshot.scenes,
                    activeSceneId = snapshot.activeSceneId,
                    historySummary = historySummary
                )

                applyAiCommandResult(result, fromVoice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI directive timed out", e)
                val msg = "Neural core request timed out. Please check connectivity and retry."
                handleAiFailure(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI directive failed", e)
                val msg = e.localizedMessage ?: "AI processing failed."
                handleAiFailure(msg)
            }
        }
    }

    private suspend fun applyAiCommandResult(result: JarvisCommandResult, fromVoice: Boolean) {
        var updatedDevices = _uiState.value.devices
        var updatedSceneId = _uiState.value.activeSceneId

        if (result.intentType == JarvisIntentType.SCENE_ACTIVATE && result.sceneId != null) {
            val applied = applySceneToDeviceList(updatedDevices, result.sceneId)
            if (applied != null) {
                updatedDevices = applied
                updatedSceneId = result.sceneId
            }
        }

        if (result.deviceActions.isNotEmpty()) {
            updatedDevices = applyDeviceActions(updatedDevices, result.deviceActions)
            if (result.intentType == JarvisIntentType.DEVICE_CONTROL) {
                updatedSceneId = null
            }
        }

        prefsRepo.saveDevicesAndScene(updatedDevices, updatedSceneId)

        val aiEntry = ChatEntry(
            id = UUID.randomUUID().toString(),
            isUser = false,
            text = result.spokenReply,
            hudBadge = result.hudStatus,
            timestampLabel = currentTimeString()
        )

        _uiState.update { state ->
            state.copy(
                devices = updatedDevices,
                activeSceneId = updatedSceneId,
                chatFeed = (state.chatFeed + aiEntry).takeLast(20),
                aiState = AiResponseState.Ready(result.spokenReply, result.hudStatus),
                hudStatusBanner = result.hudStatus,
                coreState = if (!updatedDevices.filter { it.room == RoomType.PERIMETER }.all { it.isOn }) {
                    CoreVisualState.ALERT
                } else {
                    CoreVisualState.IDLE
                }
            )
        }

        appendLog(LogSource.AI, result.hudStatus, result.spokenReply)

        if (_uiState.value.ttsEnabled) {
            pendingAutoRearm = fromVoice && _uiState.value.autoListenEnabled
            voiceEngine.speak(result.spokenReply, _uiState.value.speechRate)
        }

        when (result.intentType) {
            JarvisIntentType.LAUNCH_GAME -> _navEvents.emit(JarvisNavEvent.OpenGame)
            JarvisIntentType.SCENE_ACTIVATE, JarvisIntentType.DEVICE_CONTROL -> {
                if (result.deviceActions.isNotEmpty() || result.sceneId != null) {
                    appendLog(
                        LogSource.HOME,
                        "Smart Bridge Updated",
                        "Active nodes: ${updatedDevices.count { it.isOn }}/${updatedDevices.size} · ${updatedDevices.sumOf { it.activeWatts }}W"
                    )
                }
            }
            else -> Unit
        }
    }

    private fun handleAiFailure(message: String) {
        pendingAutoRearm = false
        _uiState.update { state ->
            state.copy(
                aiState = AiResponseState.Error(message),
                hudStatusBanner = "CORE LINK FAULT",
                coreState = CoreVisualState.ALERT
            )
        }
        appendLog(LogSource.SYSTEM, "AI Link Error", message, isAlert = true)
    }

    fun selectRoom(room: RoomType) {
        _uiState.update { it.copy(selectedRoom = room) }
    }

    fun toggleDevice(deviceId: String) {
        val updated = _uiState.value.devices.map { d ->
            if (d.id == deviceId) {
                val nextOn = !d.isOn
                val nextMode = when (d.category) {
                    com.example.data.DeviceCategory.SECURITY -> if (nextOn) "Secured" else "Unlocked"
                    else -> d.modeLabel
                }
                d.copy(isOn = nextOn, modeLabel = nextMode)
            } else {
                d
            }
        }
        persistDeviceChange(updated, activeSceneId = null, logTitle = "Node Toggled", deviceId = deviceId)
    }

    fun setDeviceLevel(deviceId: String, level: Int) {
        val updated = _uiState.value.devices.map { d ->
            if (d.id == deviceId) {
                val clamped = level.coerceIn(d.minLevel, d.maxLevel)
                val shouldBeOn = if (d.category == com.example.data.DeviceCategory.CLIMATE) d.isOn else clamped > 0
                d.copy(level = clamped, isOn = shouldBeOn)
            } else {
                d
            }
        }
        persistDeviceChange(updated, activeSceneId = null, logTitle = "Level Calibrated", deviceId = deviceId)
    }

    fun cycleClimateMode(deviceId: String) {
        val modes = listOf("Auto Eco", "Precision Cool", "Comfort Heat")
        val updated = _uiState.value.devices.map { d ->
            if (d.id == deviceId) {
                val nextIndex = (modes.indexOf(d.modeLabel) + 1) % modes.size
                d.copy(modeLabel = modes[nextIndex], isOn = true)
            } else {
                d
            }
        }
        persistDeviceChange(updated, activeSceneId = null, logTitle = "Climate Mode", deviceId = deviceId)
    }

    fun activateScene(sceneId: String) {
        val applied = applySceneToDeviceList(_uiState.value.devices, sceneId) ?: return
        val scene = _uiState.value.scenes.firstOrNull { it.id == sceneId }
        _uiState.update { state ->
            state.copy(
                devices = applied,
                activeSceneId = sceneId,
                hudStatusBanner = scene?.statusText ?: "SCENE ENGAGED"
            )
        }
        viewModelScope.launch {
            prefsRepo.saveDevicesAndScene(applied, sceneId)
        }
        appendLog(
            LogSource.HOME,
            "Protocol: ${scene?.name ?: sceneId}",
            scene?.subtitle ?: "Scene synchronized"
        )
    }

    private fun persistDeviceChange(
        updated: List<SmartDevice>,
        activeSceneId: String?,
        logTitle: String,
        deviceId: String
    ) {
        val target = updated.firstOrNull { it.id == deviceId }
        _uiState.update { state ->
            state.copy(
                devices = updated,
                activeSceneId = activeSceneId,
                coreState = if (!updated.filter { it.room == RoomType.PERIMETER }.all { it.isOn }) {
                    CoreVisualState.ALERT
                } else if (state.coreState == CoreVisualState.ALERT) {
                    CoreVisualState.IDLE
                } else {
                    state.coreState
                }
            )
        }
        viewModelScope.launch {
            prefsRepo.saveDevicesAndScene(updated, activeSceneId)
        }
        if (target != null) {
            appendLog(
                LogSource.HOME,
                "$logTitle · ${target.name}",
                if (target.isOn) "Online (${target.level}${target.unit})" else "Standby",
                isAlert = target.category == com.example.data.DeviceCategory.SECURITY && !target.isOn
            )
        }
    }

    fun setAutoListen(enabled: Boolean) {
        _uiState.update { it.copy(autoListenEnabled = enabled) }
        viewModelScope.launch { prefsRepo.updateVoiceSettings(autoListen = enabled) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        if (!enabled) voiceEngine.stopSpeaking()
        _uiState.update { it.copy(ttsEnabled = enabled) }
        viewModelScope.launch { prefsRepo.updateVoiceSettings(ttsEnabled = enabled) }
    }

    fun setSpeechRate(rate: Float) {
        _uiState.update { it.copy(speechRate = rate) }
        viewModelScope.launch { prefsRepo.updateVoiceSettings(speechRate = rate) }
    }

    fun recordGameResult(score: Int, wave: Int, neutralized: Int) {
        val prevHigh = _uiState.value.gameHighScore
        viewModelScope.launch {
            prefsRepo.updateGameRecords(score, wave)
        }
        appendLog(
            LogSource.GAME,
            if (score > prevHigh) "New Aegis Record: $score" else "Aegis Simulation Ended",
            "Wave $wave · $neutralized threats neutralized"
        )
    }

    fun requestGameDebrief(score: Int, wave: Int, neutralized: Int) {
        _uiState.update { it.copy(gameDebriefState = GameDebriefState.Loading) }
        viewModelScope.launch {
            try {
                val debrief = aiRepo.generateGameDebrief(
                    score = score,
                    wave = wave,
                    deflectedCount = neutralized,
                    highScore = maxOf(score, _uiState.value.gameHighScore)
                )
                _uiState.update { it.copy(gameDebriefState = GameDebriefState.Ready(debrief)) }
                if (_uiState.value.ttsEnabled) {
                    voiceEngine.speak(debrief, _uiState.value.speechRate)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Game debrief timed out", e)
                _uiState.update {
                    it.copy(gameDebriefState = GameDebriefState.Error("Debrief request timed out."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Game debrief failed", e)
                _uiState.update {
                    it.copy(
                        gameDebriefState = GameDebriefState.Error(
                            e.localizedMessage ?: "Unable to retrieve tactical debrief."
                        )
                    )
                }
            }
        }
    }

    fun resetGameDebrief() {
        _uiState.update { it.copy(gameDebriefState = GameDebriefState.Idle) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(telemetryLogs = emptyList()) }
    }

    private fun appendLog(
        source: LogSource,
        title: String,
        detail: String,
        isAlert: Boolean = false
    ) {
        val entry = TelemetryLogEntry(
            id = UUID.randomUUID().toString(),
            timestamp = currentTimeString(),
            source = source,
            title = title,
            detail = detail,
            isAlert = isAlert
        )
        _uiState.update { state ->
            state.copy(telemetryLogs = (listOf(entry) + state.telemetryLogs).take(40))
        }
    }

    private fun applyDeviceActions(
        devices: List<SmartDevice>,
        actions: List<DeviceActionCommand>
    ): List<SmartDevice> {
        val actionMap = actions.associateBy { it.deviceId }
        return devices.map { d ->
            val act = actionMap[d.id] ?: return@map d
            val nextLevel = act.targetLevel?.coerceIn(d.minLevel, d.maxLevel) ?: d.level
            val nextOn = act.powerOn ?: if (act.targetLevel != null && d.category != com.example.data.DeviceCategory.CLIMATE) {
                nextLevel > 0
            } else {
                d.isOn
            }
            d.copy(
                isOn = nextOn,
                level = nextLevel,
                modeLabel = act.modeLabel ?: d.modeLabel
            )
        }
    }

    private fun applySceneToDeviceList(devices: List<SmartDevice>, sceneId: String): List<SmartDevice>? {
        return when (sceneId) {
            "morning_wake" -> devices.map { d ->
                when (d.id) {
                    "living_lights" -> d.copy(isOn = true, level = 75, modeLabel = "Morning Daylight")
                    "main_thermostat" -> d.copy(isOn = true, level = 71, modeLabel = "Comfort Heat")
                    "bedroom_blinds" -> d.copy(isOn = true, level = 100, modeLabel = "Full Open")
                    "acoustic_core" -> d.copy(isOn = true, level = 35, modeLabel = "Ambient Briefing")
                    "front_lock" -> d.copy(isOn = true, modeLabel = "Secured")
                    else -> d
                }
            }
            "focus_lab" -> devices.map { d ->
                when (d.id) {
                    "workshop_lights" -> d.copy(isOn = true, level = 100, modeLabel = "Precision 5000K")
                    "living_lights" -> d.copy(isOn = true, level = 55, modeLabel = "Balanced")
                    "air_purifier" -> d.copy(isOn = true, level = 70, modeLabel = "Turbo Clean")
                    "acoustic_core" -> d.copy(isOn = false, level = 20, modeLabel = "Muted")
                    "main_thermostat" -> d.copy(isOn = true, level = 69, modeLabel = "Precision Cool")
                    else -> d
                }
            }
            "movie_night" -> devices.map { d ->
                when (d.id) {
                    "living_lights" -> d.copy(isOn = true, level = 15, modeLabel = "Cinema Dim")
                    "workshop_lights" -> d.copy(isOn = false, level = 0)
                    "bedroom_blinds" -> d.copy(isOn = false, level = 0, modeLabel = "Blackout")
                    "acoustic_core" -> d.copy(isOn = true, level = 65, modeLabel = "Surround Atmos")
                    "front_lock" -> d.copy(isOn = true, modeLabel = "Secured")
                    else -> d
                }
            }
            "night_lockdown" -> devices.map { d ->
                when (d.id) {
                    "living_lights" -> d.copy(isOn = false, level = 0)
                    "workshop_lights" -> d.copy(isOn = false, level = 0)
                    "acoustic_core" -> d.copy(isOn = false, level = 15, modeLabel = "Night Mute")
                    "bedroom_blinds" -> d.copy(isOn = false, level = 0, modeLabel = "Privacy Seal")
                    "main_thermostat" -> d.copy(isOn = true, level = 68, modeLabel = "Auto Eco")
                    "front_lock" -> d.copy(isOn = true, level = 100, modeLabel = "Deadbolt Locked")
                    "perimeter_sensors" -> d.copy(isOn = true, level = 100, modeLabel = "Armed")
                    "air_purifier" -> d.copy(isOn = true, level = 35, modeLabel = "Silent Flow")
                    else -> d
                }
            }
            else -> null
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.destroy()
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun currentTimeString(): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
}
