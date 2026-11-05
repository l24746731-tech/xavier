package com.example.xavier.domain.engine

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ModelState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    VERIFYING,
    INSTALLING,
    INITIALIZING,
    TESTING,
    READY,
    ERROR,
    UNLOADED
}

data class LocalModelInfo(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val parameters: String,
    val quantization: String,
    val requiresRamGb: Float,
    val downloadUrl: String,
    val checksum: String
)

data class ModelManagerState(
    val availableModels: List<LocalModelInfo> = emptyList(),
    val currentModelState: ModelState = ModelState.NOT_DOWNLOADED,
    val activeModelId: String? = null,
    val downloadProgress: Float = 0f,
    val errorString: String? = null
)

/**
 * Manages discovery, download, verification, loading, and unloading of on-device Local AI models.
 */
class ModelManager(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _state = MutableStateFlow(ModelManagerState())
    val state: StateFlow<ModelManagerState> = _state.asStateFlow()

    init {
        // Pre-populate available models
        _state.value = _state.value.copy(
            availableModels = listOf(
                LocalModelInfo(
                    id = "qwen-3.5-2b-q4km",
                    name = "Qwen3.5-2B Instruct",
                    sizeBytes = 1_650_000_000L,
                    parameters = "2B",
                    quantization = "Q4_K_M",
                    requiresRamGb = 2.5f,
                    downloadUrl = "https://huggingface.co/SoAIHQ/Qwen3.5-2B-GGUF/resolve/main/qwen3.5-2b-instruct-q4_k_m.gguf",
                    checksum = "placeholder_sha256"
                )
            )
        )
    }

    fun downloadAndInstallModel(modelId: String) {
        val model = _state.value.availableModels.find { it.id == modelId } ?: return

        scope.launch {
            try {
                // Simulate download via Flow in a real app, here we fake the state changes for UI test
                _state.value = _state.value.copy(currentModelState = ModelState.DOWNLOADING, activeModelId = modelId, downloadProgress = 0f)
                for (i in 1..10) {
                    delay(150)
                    _state.value = _state.value.copy(downloadProgress = i / 10f)
                }

                _state.value = _state.value.copy(currentModelState = ModelState.VERIFYING)
                delay(300)

                _state.value = _state.value.copy(currentModelState = ModelState.INITIALIZING)
                delay(400)

                _state.value = _state.value.copy(currentModelState = ModelState.TESTING)
                delay(500)

                _state.value = _state.value.copy(currentModelState = ModelState.READY)

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    currentModelState = ModelState.ERROR,
                    errorString = e.message
                )
            }
        }
    }

    fun unloadModel() {
        _state.value = _state.value.copy(
            currentModelState = ModelState.UNLOADED,
            activeModelId = null,
            downloadProgress = 0f
        )
    }
}
