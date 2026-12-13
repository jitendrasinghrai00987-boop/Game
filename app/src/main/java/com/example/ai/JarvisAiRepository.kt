package com.example.ai

import android.util.Log
import com.example.data.HomeScene
import com.example.data.SmartDevice
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class JarvisIntentType {
    CONVERSATION,
    DEVICE_CONTROL,
    SCENE_ACTIVATE,
    LAUNCH_GAME,
    SYSTEM_DIAGNOSTIC
}

data class DeviceActionCommand(
    val deviceId: String,
    val powerOn: Boolean?,
    val targetLevel: Int?,
    val modeLabel: String?
)

data class JarvisCommandResult(
    val spokenReply: String,
    val hudStatus: String,
    val intentType: JarvisIntentType,
    val sceneId: String?,
    val deviceActions: List<DeviceActionCommand>
)

class JarvisAiRepository {

    private val deviceActionSchema = Schema.obj(
        properties = mapOf(
            "deviceId" to Schema.string(description = "Exact ID of the smart home device"),
            "powerOn" to Schema.boolean(description = "Desired power or armed state", nullable = true),
            "targetLevel" to Schema.integer(description = "Desired numeric level within device bounds", nullable = true),
            "modeLabel" to Schema.string(description = "Short updated mode label", nullable = true)
        ),
        optionalProperties = listOf("powerOn", "targetLevel", "modeLabel")
    )

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "spokenReply" to Schema.string(
                description = "Concise, helpful spoken response in 1 to 3 sentences."
            ),
            "hudStatus" to Schema.string(
                description = "Short 2 to 4 word uppercase HUD status badge."
            ),
            "intentType" to Schema.enumeration(
                values = listOf(
                    "CONVERSATION",
                    "DEVICE_CONTROL",
                    "SCENE_ACTIVATE",
                    "LAUNCH_GAME",
                    "SYSTEM_DIAGNOSTIC"
                ),
                description = "Primary intent category for the user request"
            ),
            "sceneId" to Schema.string(
                description = "Scene ID to activate if intentType is SCENE_ACTIVATE",
                nullable = true
            ),
            "deviceActions" to Schema.array(
                items = deviceActionSchema,
                description = "List of device state modifications to apply immediately",
                nullable = true
            )
        ),
        optionalProperties = listOf("sceneId", "deviceActions")
    )

    private val systemPrompt: Content = content {
        text(
            "You are a refined, hyper-capable holographic AI home hub assistant. " +
                "Speak with calm precision, warmth, and crisp clarity. " +
                "Keep spokenReply brief (1 to 3 sentences) for clear voice playback. " +
                "For smart home commands, use intentType DEVICE_CONTROL and emit deviceActions matching the provided device IDs. " +
                "For protocols (morning_wake, focus_lab, movie_night, night_lockdown), use SCENE_ACTIVATE and set sceneId. " +
                "For starting the built-in Aegis Core Defense game, use LAUNCH_GAME. " +
                "For power or status checks, use SYSTEM_DIAGNOSTIC."
        )
    }

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createDebriefModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryCommandModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackCommandModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryDebriefModel by lazy {
        createDebriefModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackDebriefModel by lazy {
        createDebriefModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processCommand(
        userPrompt: String,
        devices: List<SmartDevice>,
        scenes: List<HomeScene>,
        activeSceneId: String?,
        historySummary: String
    ): JarvisCommandResult {
        val deviceSnapshot = devices.joinToString("\n") { d ->
            "- id=${d.id}, name=${d.name}, room=${d.room.label}, category=${d.category.name}, " +
                "isOn=${d.isOn}, level=${d.level}${d.unit} (range ${d.minLevel}..${d.maxLevel}), " +
                "mode=${d.modeLabel}, watts=${d.activeWatts}W"
        }
        val sceneSnapshot = scenes.joinToString(", ") { "${it.id} (${it.name})" }
        val totalWatts = devices.sumOf { it.activeWatts }

        val fullPrompt = buildString {
            appendLine("Smart Home Telemetry (Total draw: ${totalWatts}W, Active scene: ${activeSceneId ?: "None"}):")
            appendLine(deviceSnapshot)
            appendLine()
            appendLine("Available Scenes: $sceneSnapshot")
            appendLine("Recent Context: $historySummary")
            appendLine("User Command: $userPrompt")
        }

        val jsonString = runWithFallback(
            primary = primaryCommandModel,
            fallback = fallbackCommandModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI core returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val spokenReply = json.getString("spokenReply")
        val hudStatus = json.optString("hudStatus", "COMMAND EXECUTED")
        val intentStr = json.optString("intentType", "CONVERSATION")
        val intentType = runCatching { JarvisIntentType.valueOf(intentStr) }
            .getOrDefault(JarvisIntentType.CONVERSATION)
        val sceneId = if (json.isNull("sceneId")) {
            null
        } else {
            json.optString("sceneId").takeIf { it.isNotBlank() }
        }

        val actions = mutableListOf<DeviceActionCommand>()
        val actionsArray = json.optJSONArray("deviceActions")
        if (actionsArray != null) {
            for (i in 0 until actionsArray.length()) {
                val item = actionsArray.getJSONObject(i)
                val devId = item.optString("deviceId")
                if (devId.isNotBlank()) {
                    actions += DeviceActionCommand(
                        deviceId = devId,
                        powerOn = if (item.isNull("powerOn")) null else item.getBoolean("powerOn"),
                        targetLevel = if (item.isNull("targetLevel")) null else item.getInt("targetLevel"),
                        modeLabel = if (item.isNull("modeLabel")) null else item.optString("modeLabel").takeIf { it.isNotBlank() }
                    )
                }
            }
        }

        return JarvisCommandResult(
            spokenReply = spokenReply,
            hudStatus = hudStatus,
            intentType = intentType,
            sceneId = sceneId,
            deviceActions = actions
        )
    }

    suspend fun generateGameDebrief(
        score: Int,
        wave: Int,
        deflectedCount: Int,
        highScore: Int
    ): String {
        val prompt = "Give a brief 2-sentence tactical debrief for the Aegis Core Defense simulation. " +
            "Score: $score, Wave Reached: $wave, Threats Neutralized: $deflectedCount, Best Score: $highScore. " +
            "Include one concise tactical recommendation."

        val result = runWithFallback(
            primary = primaryDebriefModel,
            fallback = fallbackDebriefModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return result.ifBlank { throw IllegalStateException("Empty tactical debrief received.") }
    }
}
