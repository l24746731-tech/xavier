package com.example.xavier.ui.screens.settings

import androidx.lifecycle.ViewModel
import com.example.xavier.domain.engine.AiProviderMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SettingsUiState(
    val aiProviderMode: AiProviderMode = AiProviderMode.LOCAL,
    val geminiApiKey: String = "",
    val geminiModelName: String = "gemini-2.0-flash",
    val allowMemorySharingWithGemini: Boolean = false,
    val allowCameraSharingWithCloud: Boolean = false,
    val personalityMode: String = "Balanced Companion",
    val ttsEngineStatus: String = "ACTIVE (On-Device Neural)",
    val voicePitch: Float = 1.0f,
    val voiceSpeed: Float = 1.0f,
    val aiModelName: String = "LiteRT-LM 1.5B",
    val quantizationMode: String = "INT4 (Fastest)",
    val maxTokens: Int = 1024,
    val esp32DefaultIp: String = "192.168.4.1",
    val isVoiceFeedbackEnabled: Boolean = true,
    val isGlowingEffectsEnabled: Boolean = true,
    val glowIntensity: Float = 0.8f,
    val isOledTrueBlack: Boolean = true,
    val isZeroCloudData: Boolean = true,
    val showResetConfirmDialog: Boolean = false,
    val diagnosticsLogs: List<String> = listOf(
        "[SYSTEM 14:02:01] Xavier OS Kernel v1.0 initialized",
        "[AI ROUTER] Hybrid Intelligence Gateway ready (LOCAL, GEMINI, AUTO)",
        "[AI ENGINE 14:02:02] LiteRT-LM 1.5B model weight loaded in local VRAM",
        "[HARDWARE 14:02:03] ESP32 Socket connected to 192.168.4.1:8080",
        "[PRIVACY 14:02:04] Local Encrypted Memory Store mounted. Zero Cloud Sync active.",
        "[TTS ENGINE 14:02:05] Offline On-Device Neural Synthesis ready"
    ),
    val appVersion: String = "v1.0.0-CYBER-BUILD",
    val systemStatus: String = "ALL MODULES OK"
)

class SettingsViewModel(private val context: android.content.Context? = null) : ViewModel() {
    private val prefs = context?.getSharedPreferences("xavier_local_ai_prefs", android.content.Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(SettingsUiState(
        aiProviderMode = prefs?.getString("ai_provider_mode", null)?.let {
            try { AiProviderMode.valueOf(it) } catch (_: Exception) { AiProviderMode.LOCAL }
        } ?: AiProviderMode.LOCAL,
        geminiApiKey = prefs?.getString("gemini_api_key", "") ?: "",
        allowMemorySharingWithGemini = prefs?.getBoolean("allow_memory_sharing", false) ?: false,
        isVoiceFeedbackEnabled = prefs?.getBoolean("voice_feedback", true) ?: true,
        isZeroCloudData = prefs?.getBoolean("zero_cloud_data", true) ?: true
    ))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun updateAiProviderMode(mode: AiProviderMode) {
        prefs?.edit()?.putString("ai_provider_mode", mode.name)?.apply()
        _uiState.value = _uiState.value.copy(
            aiProviderMode = mode,
            diagnosticsLogs = _uiState.value.diagnosticsLogs + "[AI ROUTER] Mode changed to $mode"
        )
    }

    fun updateGeminiApiKey(key: String) {
        prefs?.edit()?.putString("gemini_api_key", key)?.apply()
        _uiState.value = _uiState.value.copy(geminiApiKey = key)
    }

    fun updateGeminiModelName(model: String) {
        prefs?.edit()?.putString("gemini_model_name", model)?.apply()
        _uiState.value = _uiState.value.copy(geminiModelName = model)
    }

    fun toggleMemorySharingWithGemini(allow: Boolean) {
        prefs?.edit()?.putBoolean("allow_memory_sharing", allow)?.apply()
        _uiState.value = _uiState.value.copy(allowMemorySharingWithGemini = allow)
    }

    fun toggleCameraSharingWithCloud(allow: Boolean) {
        _uiState.value = _uiState.value.copy(allowCameraSharingWithCloud = allow)
    }

    fun updatePersonalityMode(mode: String) {
        _uiState.value = _uiState.value.copy(personalityMode = mode)
    }

    fun updateVoicePitch(pitch: Float) {
        _uiState.value = _uiState.value.copy(voicePitch = pitch)
    }

    fun updateVoiceSpeed(speed: Float) {
        _uiState.value = _uiState.value.copy(voiceSpeed = speed)
    }

    fun updateAiModel(model: String) {
        _uiState.value = _uiState.value.copy(aiModelName = model)
    }

    fun updateQuantizationMode(mode: String) {
        _uiState.value = _uiState.value.copy(quantizationMode = mode)
    }

    fun updateMaxTokens(tokens: Int) {
        _uiState.value = _uiState.value.copy(maxTokens = tokens)
    }

    fun updateEsp32Ip(ip: String) {
        _uiState.value = _uiState.value.copy(esp32DefaultIp = ip)
    }

    fun toggleVoiceFeedback(enabled: Boolean) {
        prefs?.edit()?.putBoolean("voice_feedback", enabled)?.apply()
        _uiState.value = _uiState.value.copy(isVoiceFeedbackEnabled = enabled)
    }

    fun toggleGlowEffects(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(isGlowingEffectsEnabled = enabled)
    }

    fun updateGlowIntensity(intensity: Float) {
        _uiState.value = _uiState.value.copy(glowIntensity = intensity)
    }

    fun toggleOledTrueBlack(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(isOledTrueBlack = enabled)
    }

    fun toggleZeroCloudData(enabled: Boolean) {
        prefs?.edit()?.putBoolean("zero_cloud_data", enabled)?.apply()
        _uiState.value = _uiState.value.copy(isZeroCloudData = enabled)
    }

    fun setResetConfirmDialogVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showResetConfirmDialog = visible)
    }

    fun resetAllData() {
        _uiState.value = SettingsUiState(
            diagnosticsLogs = _uiState.value.diagnosticsLogs + "[RESET] System settings restored to factory cyber defaults"
        )
    }
}
