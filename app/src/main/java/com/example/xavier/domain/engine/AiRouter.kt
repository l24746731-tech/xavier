package com.example.xavier.domain.engine

import kotlinx.coroutines.CancellationException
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

/**
 * Detailed telemetry state for the active AI Provider.
 *
 * @property selectedMode Configured operational mode (LOCAL, GEMINI, AUTO)
 * @property activeProviderName Descriptive name of currently engaged provider
 * @property isProviderAvailable True if the selected provider is healthy and ready
 * @property isLoading True when an inference or streaming request is actively being processed
 * @property isOnline True if connected to an external cloud or network model
 * @property lastError Description of most recent error encountered, or null if nominal
 * @property wasCloudFallbackUsed True if AUTO mode fell back to Cloud AI due to local engine failure
 * @property activeMode Backward-compatible alias for selectedMode
 */
data class AiProviderStatus(
    val selectedMode: AiProviderMode = AiProviderMode.LOCAL,
    val activeProviderName: String = "LOCAL AI (LiteRT-LM)",
    val isProviderAvailable: Boolean = true,
    val isLoading: Boolean = false,
    val isOnline: Boolean = false,
    val lastError: String? = null,
    val wasCloudFallbackUsed: Boolean = false,
    val activeMode: AiProviderMode = selectedMode
)

/**
 * Central AI Gateway Router managing provider selection, fallbacks, streaming privacy, and consent boundaries.
 *
 * Guarantees:
 * 1. LOCAL: strictly LiteRT-LM. Never automatically switches to Cloud.
 * 2. GEMINI: strictly Gemini. Never silently switches to local.
 * 3. AUTO: prefers LiteRT-LM. Falls back to Gemini ONLY when explicit cloud-data consent is granted.
 * 4. Streaming Privacy: streamResponse() follows identical provider and privacy rules; never switches
 *    providers after partial output emission; re-throws CancellationException without swallowing.
 * 5. Heuristic Cleanliness: Zero fabricated or hardcoded pinout/timer responses. Informative diagnostics on failure.
 */
class AiRouter(
    private val localEngine: LocalAiEngine,
    private val geminiEngine: LocalAiEngine,
    private val modeProvider: () -> AiProviderMode = { AiProviderMode.LOCAL },
    private val cloudConsentProvider: CloudConsentProvider = CloudConsentProvider { false },
    private val memoryConsentProvider: MemoryConsentProvider = MemoryConsentProvider { false }
) : LocalAiEngine {

    /**
     * Backward-compatible secondary constructor for existing consumers passing memoryConsentProvider as lambda.
     */
    constructor(
        localEngine: LocalAiEngine,
        geminiEngine: LocalAiEngine,
        modeProvider: () -> AiProviderMode = { AiProviderMode.LOCAL },
        memoryConsentProvider: () -> Boolean
    ) : this(
        localEngine = localEngine,
        geminiEngine = geminiEngine,
        modeProvider = modeProvider,
        cloudConsentProvider = CloudConsentProvider { memoryConsentProvider() },
        memoryConsentProvider = MemoryConsentProvider { memoryConsentProvider() }
    )

    private val _status = MutableStateFlow(
        AiProviderStatus(
            selectedMode = modeProvider(),
            activeProviderName = if (modeProvider() == AiProviderMode.GEMINI) "Gemini Cloud" else "LiteRT-LM (Local)",
            isOnline = modeProvider() == AiProviderMode.GEMINI
        )
    )
    val status: StateFlow<AiProviderStatus> = _status.asStateFlow()

    val isCloudConsentGranted: Boolean
        get() = cloudConsentProvider.isCloudDataConsentGranted()

    val isMemoryConsentGranted: Boolean
        get() = memoryConsentProvider.isMemoryStorageConsentGranted()

    override val isModelLoaded: StateFlow<Boolean>
        get() = localEngine.isModelLoaded

    override suspend fun loadModel(modelPath: String) {
        localEngine.loadModel(modelPath)
    }

    override suspend fun unload() {
        localEngine.unload()
    }

    override suspend fun cancelProcess() {
        val currentMode = modeProvider()
        when (currentMode) {
            AiProviderMode.LOCAL -> localEngine.cancelProcess()
            AiProviderMode.GEMINI -> geminiEngine.cancelProcess()
            AiProviderMode.AUTO -> {
                // Cancel ONLY the currently active provider
                if (_status.value.wasCloudFallbackUsed) {
                    geminiEngine.cancelProcess()
                } else {
                    localEngine.cancelProcess()
                }
            }
        }
        _status.value = _status.value.copy(isLoading = false)
    }

    override suspend fun generateResponse(prompt: String): String {
        val currentMode = modeProvider()
        return when (currentMode) {
            AiProviderMode.LOCAL -> {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.LOCAL,
                    activeProviderName = "LiteRT-LM (Local)",
                    isLoading = true,
                    isOnline = false,
                    wasCloudFallbackUsed = false
                )
                try {
                    val response = localEngine.generateResponse(prompt)
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = true,
                        lastError = null
                    )
                    response
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (e: Exception) {
                    val errorMsg = e.message ?: "Local LiteRT-LM inference failed"
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = false,
                        lastError = errorMsg
                    )
                    // Policy: In LOCAL mode, NEVER switch to Gemini
                    throw e
                }
            }

            AiProviderMode.GEMINI -> {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.GEMINI,
                    activeProviderName = "Gemini Cloud",
                    isLoading = true,
                    isOnline = true,
                    wasCloudFallbackUsed = false
                )
                try {
                    val response = geminiEngine.generateResponse(prompt)
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = true,
                        lastError = null
                    )
                    response
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (e: Exception) {
                    val errorMsg = e.message ?: "Gemini Cloud Error"
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = false,
                        lastError = errorMsg
                    )
                    // Policy: In GEMINI mode, NEVER silently switch to Local AI
                    throw e
                }
            }

            AiProviderMode.AUTO -> {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.AUTO,
                    activeProviderName = "AUTO (LiteRT Preferred)",
                    isLoading = true,
                    isOnline = false,
                    wasCloudFallbackUsed = false
                )

                // 1. Prefer on-device LiteRT-LM
                try {
                    val localResponse = localEngine.generateResponse(prompt)
                    _status.value = _status.value.copy(
                        activeProviderName = "LiteRT-LM (Local)",
                        isLoading = false,
                        isProviderAvailable = true,
                        lastError = null,
                        wasCloudFallbackUsed = false
                    )
                    localResponse
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (localError: Exception) {
                    // 2. Local failed: Check explicit cloud data-sharing consent
                    if (!cloudConsentProvider.isCloudDataConsentGranted()) {
                        _status.value = _status.value.copy(
                            activeProviderName = "AUTO (Offline)",
                            isLoading = false,
                            isProviderAvailable = false,
                            isOnline = false,
                            lastError = "Local AI failed: ${localError.message}. Cloud fallback disabled without cloud-data consent.",
                            wasCloudFallbackUsed = false
                        )
                        throw IllegalStateException("Local AI failed: ${localError.message}. Cloud fallback requires privacy consent.")
                    }

                    // 3. Consent granted: Dispatch to Gemini
                    _status.value = _status.value.copy(
                        activeProviderName = "Gemini Cloud (AUTO Fallback)",
                        isLoading = true,
                        isOnline = true,
                        wasCloudFallbackUsed = true,
                        lastError = "Local AI failed: ${localError.message}. Using Gemini cloud fallback."
                    )

                    try {
                        val cloudResponse = geminiEngine.generateResponse(prompt)
                        _status.value = _status.value.copy(
                            isLoading = false,
                            isProviderAvailable = true,
                            lastError = null
                        )
                        cloudResponse
                    } catch (e: CancellationException) {
                        _status.value = _status.value.copy(isLoading = false)
                        throw e
                    } catch (cloudError: Exception) {
                        _status.value = _status.value.copy(
                            isLoading = false,
                            isProviderAvailable = false,
                            lastError = "Both local and cloud AI failed. Local: ${localError.message}, Gemini: ${cloudError.message}"
                        )
                        throw cloudError
                    }
                }
            }
        }
    }

    override fun streamResponse(prompt: String): Flow<String> {
        val currentMode = modeProvider()
        return when (currentMode) {
            AiProviderMode.LOCAL -> flow {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.LOCAL,
                    activeProviderName = "LiteRT-LM (Local)",
                    isLoading = true,
                    isOnline = false,
                    wasCloudFallbackUsed = false
                )
                try {
                    localEngine.streamResponse(prompt).collect { chunk ->
                        _status.value = _status.value.copy(isLoading = false, isProviderAvailable = true)
                        emit(chunk)
                    }
                    _status.value = _status.value.copy(isLoading = false, lastError = null)
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (e: Exception) {
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = false,
                        lastError = e.message ?: "Local LiteRT-LM stream failed"
                    )
                    // Policy: In LOCAL mode, NEVER switch to Gemini
                    throw e
                }
            }

            AiProviderMode.GEMINI -> flow {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.GEMINI,
                    activeProviderName = "Gemini Cloud",
                    isLoading = true,
                    isOnline = true,
                    wasCloudFallbackUsed = false
                )
                try {
                    geminiEngine.streamResponse(prompt).collect { chunk ->
                        _status.value = _status.value.copy(isLoading = false, isProviderAvailable = true)
                        emit(chunk)
                    }
                    _status.value = _status.value.copy(isLoading = false, lastError = null)
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (e: Exception) {
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isProviderAvailable = false,
                        lastError = e.message ?: "Gemini cloud stream failed"
                    )
                    // Policy: In GEMINI mode, NEVER switch to local AI
                    throw e
                }
            }

            AiProviderMode.AUTO -> flow {
                _status.value = _status.value.copy(
                    selectedMode = AiProviderMode.AUTO,
                    activeProviderName = "AUTO (LiteRT Preferred)",
                    isLoading = true,
                    isOnline = false,
                    wasCloudFallbackUsed = false
                )

                var emittedAnyChunk = false
                var localError: Exception? = null

                try {
                    localEngine.streamResponse(prompt).collect { chunk ->
                        emittedAnyChunk = true
                        _status.value = _status.value.copy(
                            activeProviderName = "LiteRT-LM (Local)",
                            isLoading = false,
                            isProviderAvailable = true
                        )
                        emit(chunk)
                    }
                    _status.value = _status.value.copy(isLoading = false, lastError = null)
                } catch (e: CancellationException) {
                    _status.value = _status.value.copy(isLoading = false)
                    throw e
                } catch (e: Exception) {
                    localError = e
                }

                if (localError != null) {
                    // PARTIAL STREAMING RULE: Do not switch providers after partial output
                    if (emittedAnyChunk) {
                        _status.value = _status.value.copy(
                            isLoading = false,
                            lastError = "Local stream interrupted after partial output: ${localError.message}"
                        )
                        throw localError
                    }

                    // PRIVACY RULE: Never send data to Gemini without consent
                    if (!cloudConsentProvider.isCloudDataConsentGranted()) {
                        _status.value = _status.value.copy(
                            activeProviderName = "AUTO (Offline)",
                            isLoading = false,
                            isProviderAvailable = false,
                            isOnline = false,
                            lastError = "Local AI failed: ${localError.message}. Cloud fallback disabled without cloud-data consent.",
                            wasCloudFallbackUsed = false
                        )
                        throw IllegalStateException("Local AI failed: ${localError.message}. Cloud fallback requires privacy consent.")
                    }

                    // Consent granted and zero partial output emitted: Safe to fall back to Gemini
                    _status.value = _status.value.copy(
                        activeProviderName = "Gemini Cloud (AUTO Fallback)",
                        isLoading = true,
                        isOnline = true,
                        wasCloudFallbackUsed = true,
                        lastError = "Local failed: ${localError.message}. Using Gemini cloud fallback."
                    )

                    try {
                        geminiEngine.streamResponse(prompt).collect { chunk ->
                            _status.value = _status.value.copy(isLoading = false, isProviderAvailable = true)
                            emit(chunk)
                        }
                        _status.value = _status.value.copy(isLoading = false, lastError = null)
                    } catch (e: CancellationException) {
                        _status.value = _status.value.copy(isLoading = false)
                        throw e
                    } catch (geminiE: Exception) {
                        _status.value = _status.value.copy(
                            isLoading = false,
                            isProviderAvailable = false,
                            lastError = "Both local and cloud AI failed. Local: ${localError.message}, Gemini: ${geminiE.message}"
                        )
                        throw geminiE
                    }
                }
            }
        }
    }
}
