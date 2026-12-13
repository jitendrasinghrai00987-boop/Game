package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.jarvisDataStore by preferencesDataStore(name = "jarvis_hub_prefs")

data class PersistedHubState(
    val devices: List<SmartDevice> = DefaultSmartHomeData.initialDevices,
    val activeSceneId: String? = null,
    val highScore: Int = 0,
    val bestWave: Int = 1,
    val autoListenEnabled: Boolean = false,
    val ttsEnabled: Boolean = true,
    val speechRate: Float = 1.05f
)

class JarvisPreferencesRepository(private val context: Context) {

    private object Keys {
        val DEVICES_JSON = stringPreferencesKey("smart_devices_json")
        val ACTIVE_SCENE_ID = stringPreferencesKey("active_scene_id")
        val GAME_HIGH_SCORE = intPreferencesKey("game_high_score")
        val GAME_BEST_WAVE = intPreferencesKey("game_best_wave")
        val AUTO_LISTEN = booleanPreferencesKey("auto_listen_enabled")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
    }

    val persistedState: Flow<PersistedHubState> = context.jarvisDataStore.data.map { prefs ->
        val rawDevices = prefs[Keys.DEVICES_JSON]
        val devices = if (rawDevices.isNullOrBlank()) {
            DefaultSmartHomeData.initialDevices
        } else {
            deserializeDevices(rawDevices)
        }
        PersistedHubState(
            devices = devices,
            activeSceneId = prefs[Keys.ACTIVE_SCENE_ID]?.takeIf { it.isNotBlank() },
            highScore = prefs[Keys.GAME_HIGH_SCORE] ?: 0,
            bestWave = prefs[Keys.GAME_BEST_WAVE] ?: 1,
            autoListenEnabled = prefs[Keys.AUTO_LISTEN] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.05f
        )
    }

    suspend fun saveDevicesAndScene(devices: List<SmartDevice>, activeSceneId: String?) {
        val array = JSONArray()
        devices.forEach { d ->
            array.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("isOn", d.isOn)
                    put("level", d.level)
                    put("modeLabel", d.modeLabel)
                }
            )
        }
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.DEVICES_JSON] = array.toString()
            prefs[Keys.ACTIVE_SCENE_ID] = activeSceneId.orEmpty()
        }
    }

    suspend fun updateGameRecords(score: Int, wave: Int) {
        context.jarvisDataStore.edit { prefs ->
            val currentHigh = prefs[Keys.GAME_HIGH_SCORE] ?: 0
            val currentWave = prefs[Keys.GAME_BEST_WAVE] ?: 1
            if (score > currentHigh) {
                prefs[Keys.GAME_HIGH_SCORE] = score
            }
            if (wave > currentWave) {
                prefs[Keys.GAME_BEST_WAVE] = wave
            }
        }
    }

    suspend fun updateVoiceSettings(
        autoListen: Boolean? = null,
        ttsEnabled: Boolean? = null,
        speechRate: Float? = null
    ) {
        context.jarvisDataStore.edit { prefs ->
            autoListen?.let { prefs[Keys.AUTO_LISTEN] = it }
            ttsEnabled?.let { prefs[Keys.TTS_ENABLED] = it }
            speechRate?.let { prefs[Keys.SPEECH_RATE] = it }
        }
    }

    private fun deserializeDevices(raw: String): List<SmartDevice> {
        return try {
            val array = JSONArray(raw)
            val overrides = mutableMapOf<String, Triple<Boolean, Int, String>>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                overrides[obj.getString("id")] = Triple(
                    obj.getBoolean("isOn"),
                    obj.getInt("level"),
                    obj.optString("modeLabel", "")
                )
            }
            DefaultSmartHomeData.initialDevices.map { base ->
                val override = overrides[base.id]
                if (override != null) {
                    base.copy(
                        isOn = override.first,
                        level = override.second.coerceIn(base.minLevel, base.maxLevel),
                        modeLabel = override.third.ifBlank { base.modeLabel }
                    )
                } else {
                    base
                }
            }
        } catch (_: Exception) {
            DefaultSmartHomeData.initialDevices
        }
    }
}
