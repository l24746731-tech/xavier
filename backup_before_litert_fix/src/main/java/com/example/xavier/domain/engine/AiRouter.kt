package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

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
    private val localEngine: LocalAiEngine,
    private val geminiEngine: LocalAiEngine,
    private val modeProvider: () -> AiProviderMode = { AiProviderMode.LOCAL },
    private val memoryConsentProvider: () -> Boolean = { false }
) : LocalAiEngine {

    private val _status = MutableStateFlow(AiProviderStatus())
    val status: StateFlow<AiProviderStatus> = _status.asStateFlow()

    private val _isModelLoaded = MutableStateFlow(true)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    override suspend fun loadModel(modelPath: String) {
        // When loading model, delegate to the local engine (LiteRtLocalAiEngine)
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
                // AUTO mode: Prefer local Gemma first, fall back to Gemini only if consented
                _status.value = AiProviderStatus(
                    activeMode = AiProviderMode.AUTO,
                    activeProviderName = "AUTO (Local Preferred)",
                    isOnline = false
                )
                try {
                    // Try local Gemma first
                    val response = localEngine.generateResponse(prompt)
                    _status.value = _status.value.copy(
                        activeProviderName = "AUTO (Local AI)",
                        lastError = null
                    )
                    response
                } catch (e: Exception) {
                    // Local inference failed - check privacy consent before cloud fallback
                    if (!memoryConsentProvider()) {
                        _status.value = AiProviderStatus(
                            activeMode = AiProviderMode.AUTO,
                            activeProviderName = "AUTO (Offline)",
                            isOnline = false,
                            lastError = "Local AI failed: ${e.message}. Cloud fallback disabled by privacy policy."
                        )
                        throw IllegalStateException("Local AI failed: ${e.message}. Cloud fallback requires privacy consent.")
                    }

                    try {
                        _status.value = AiProviderStatus(
                            activeMode = AiProviderMode.AUTO,
                            activeProviderName = "AUTO FALLBACK (Gemini Cloud)",
                            isOnline = true,
                            lastError = "Local AI failed: ${e.message}. Falling back to Gemini."
                        )
                        val response = geminiEngine.generateResponse(prompt)
                        _status.value = _status.value.copy(
                            activeProviderName = "AUTO (Gemini Cloud)",
                            lastError = null
                        )
                        response
                    } catch (geminiE: Exception) {
                        _status.value = AiProviderStatus(
                            activeMode = AiProviderMode.AUTO,
                            activeProviderName = "AUTO Error",
                            isOnline = false,
                            lastError = "Both local and cloud AI failed. Local: ${e.message}, Gemini: ${geminiE.message}"
                        )
                        throw geminiE
                    }
                }
            }
        }
    }

    override fun streamResponse(prompt: String): Flow<String> {
        val currentMode = modeProvider()
        return when (currentMode) {
            AiProviderMode.LOCAL -> localEngine.streamResponse(prompt)
            AiProviderMode.GEMINI -> geminiEngine.streamResponse(prompt)
            AiProviderMode.AUTO -> flow {
                _status.value = AiProviderStatus(
                    activeMode = AiProviderMode.AUTO,
                    activeProviderName = "AUTO (Local Preferred)",
                    isOnline = false
                )
                var localFailed = false
                var localError: Throwable? = null
                try {
                    localEngine.streamResponse(prompt).collect { chunk ->
                        emit(chunk)
                    }
                    _status.value = _status.value.copy(
                        activeProviderName = "AUTO (Local AI)",
                        lastError = null
                    )
                } catch (e: Exception) {
                    localFailed = true
                    localError = e
                }

                if (localFailed) {
                    if (memoryConsentProvider()) {
                        _status.value = AiProviderStatus(
                            activeMode = AiProviderMode.AUTO,
                            activeProviderName = "AUTO FALLBACK (Gemini Cloud)",
                            isOnline = true,
                            lastError = "Local AI stream failed: ${localError?.message}. Falling back to Gemini."
                        )
                        try {
                            geminiEngine.streamResponse(prompt).collect { chunk ->
                                emit(chunk)
                            }
                            _status.value = _status.value.copy(
                                activeProviderName = "AUTO (Gemini Cloud)",
                                lastError = null
                            )
                        } catch (geminiE: Exception) {
                            _status.value = AiProviderStatus(
                                activeMode = AiProviderMode.AUTO,
                                activeProviderName = "AUTO Error",
                                isOnline = false,
                                lastError = "Cloud fallback stream failed: ${geminiE.message}"
                            )
                            throw geminiE
                        }
                    } else {
                        emit("Local AI inference failed (${localError?.message}). Cloud fallback is disabled by privacy policy.")
                    }
                }
            }
        }
    }
}
