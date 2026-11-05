package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AiProviderMode {
    LOCAL,
    GEMINI,
    AUTO
}

data class AiProviderStatus(
    val activeMode: AiProviderMode = AiProviderMode.LOCAL,
    val activeProviderName: String = "LOCAL AI (On-Device)",
    val isOnline: Boolean = false,
    val lastError: String? = null
)

/**
 * Central AI Gateway Router managing provider selection, fallbacks, and privacy.
 */
class AiRouter(
    private val localEngine: LocalAiEngine = DefaultLocalAiEngine(),
    private val geminiEngine: LocalAiEngine,
    private val modeProvider: () -> AiProviderMode = { AiProviderMode.LOCAL },
    private val memoryConsentProvider: () -> Boolean = { false }
) : LocalAiEngine {

    private val _status = MutableStateFlow(AiProviderStatus())
    val status: StateFlow<AiProviderStatus> = _status.asStateFlow()

    private val _isModelLoaded = MutableStateFlow(true)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    override suspend fun loadModel(modelPath: String) {
        localEngine.loadModel(modelPath)
    }

    override suspend fun generateResponse(prompt: String): String {
        val currentMode = modeProvider()
        return when (currentMode) {
            AiProviderMode.LOCAL -> {
                _status.value = AiProviderStatus(
                    activeMode = AiProviderMode.LOCAL,
                    activeProviderName = "LOCAL AI (Offline)",
                    isOnline = false
                )
                localEngine.generateResponse(prompt)
            }
            AiProviderMode.GEMINI -> {
                _status.value = AiProviderStatus(
                    activeMode = AiProviderMode.GEMINI,
                    activeProviderName = "GEMINI 2.0 FLASH (Online)",
                    isOnline = true
                )
                try {
                    geminiEngine.generateResponse(prompt)
                } catch (e: Exception) {
                    val errorMsg = e.message ?: "Gemini Cloud Error"
                    _status.value = _status.value.copy(lastError = errorMsg)
                    throw e
                }
            }
            AiProviderMode.AUTO -> {
                _status.value = AiProviderStatus(
                    activeMode = AiProviderMode.AUTO,
                    activeProviderName = "AUTO (Attempting Gemini)",
                    isOnline = true
                )
                try {
                    val response = geminiEngine.generateResponse(prompt)
                    _status.value = _status.value.copy(
                        activeProviderName = "AUTO (Gemini Cloud)",
                        lastError = null
                    )
                    response
                } catch (e: Exception) {
                    // Automatic Privacy & Quota Fallback to Local AI
                    val fallbackMsg = e.message ?: "Cloud unavailable"
                    _status.value = AiProviderStatus(
                        activeMode = AiProviderMode.AUTO,
                        activeProviderName = "AUTO FALLBACK (Local AI)",
                        isOnline = false,
                        lastError = "Gemini Failed: $fallbackMsg. Switched to Local AI."
                    )
                    localEngine.generateResponse(prompt)
                }
            }
        }
    }

    override fun streamResponse(prompt: String): Flow<String> {
        val currentMode = modeProvider()
        return if (currentMode == AiProviderMode.GEMINI || currentMode == AiProviderMode.AUTO) {
            geminiEngine.streamResponse(prompt)
        } else {
            localEngine.streamResponse(prompt)
        }
    }
}
