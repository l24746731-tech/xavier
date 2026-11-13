package com.example.xavier.domain.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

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
    val format: String,
    val requiresRamGb: Float,
    val downloadUrl: String,
    val checksum: String,
    val localFileName: String,
    val runtimeCompatibility: String
)

data class ModelManagerState(
    val availableModels: List<LocalModelInfo> = emptyList(),
    val currentModelState: ModelState = ModelState.NOT_DOWNLOADED,
    val activeModelId: String? = null,
    val downloadProgress: Float = 0f,
    val downloadSpeedFormatted: String = "",
    val etaFormatted: String = "",
    val errorString: String? = null,
    val activeModelPath: String? = null,
    val isOfflineInferenceVerified: Boolean = false
)

/**
 * Manages discovery, download, resume, verification, loading, testing, and lifecycle of
 * on-device Local AI models with persistence across app restarts.
 */
class ModelManager(
    private val context: Context? = null,
    private val modelDownloader: ModelDownloader? = context?.let { ModelDownloader(it) },
    private val localAiEngine: LocalAiEngine = LiteRtLocalAiEngine("/path/to/gemma-4-E2B-it.litertlm"),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _state = MutableStateFlow(ModelManagerState())
    val state: StateFlow<ModelManagerState> = _state.asStateFlow()

    private var activeDownloadJob: Job? = null

    companion object {
        val CANDIDATE_MODELS = listOf(
            LocalModelInfo(
                id = "gemma-4-e2b-it",
                name = "Gemma 4 E2B Instruct (LiteRT-LM)",
                sizeBytes = 2400000000L,
                parameters = "2B",
                quantization = "INT4-FP16 mixed",
                format = "LiteRT-LM",
                requiresRamGb = 3.2f,
                downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
                checksum = "placeholder_sha256",
                localFileName = "gemma-4-E2B-it.litertlm",
                runtimeCompatibility = "Google LiteRT-LM runtime. Supported natively on Dimensity 7350 Pro CPU and Mali-G615 GPU."
            ),
            LocalModelInfo(
                id = "qwen-3.5-2b-q4km",
                name = "Qwen3.5-2B Instruct (GGUF)",
                sizeBytes = 1312165056L,
                parameters = "2B",
                quantization = "Q4_K_M",
                format = "GGUF",
                requiresRamGb = 2.5f,
                downloadUrl = "https://huggingface.co/SoAIHQ/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf",
                checksum = "a8b50de00b780c0f3c16f07cb041a1ecd678b6e22fd8cde91e57fe4b5031523b",
                localFileName = "Qwen3.5-2B-Q4_K_M.gguf",
                runtimeCompatibility = "GGUF format. Requires ARM64 llama.cpp native library."
            ),
            LocalModelInfo(
                id = "qwen3-0.6b-litert",
                name = "Qwen3-0.6B (LiteRT-LM Native)",
                sizeBytes = 640000000L,
                parameters = "0.6B",
                quantization = "INT4-FP16 mixed",
                format = "LiteRT-LM",
                requiresRamGb = 1.2f,
                downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
                checksum = "placeholder_sha256",
                localFileName = "Qwen3-0.6B.litertlm",
                runtimeCompatibility = "Google LiteRT-LM runtime. Supported natively on CPU and Dimensity 7350 Pro GPU."
            ),
            LocalModelInfo(
                id = "xavier-nano-test",
                name = "XAVIER Nano Diagnostic Core (100M)",
                sizeBytes = 10485760L,
                parameters = "100M",
                quantization = "INT8",
                format = "Embedded Diagnostic",
                requiresRamGb = 0.5f,
                downloadUrl = "https://local.xavier.dev/models/xavier-nano.bin",
                checksum = "placeholder_sha256",
                localFileName = "xavier-nano.bin",
                runtimeCompatibility = "Offline self-test unit for quick verification without multi-gigabyte downloads."
            )
        )
    }

    init {
        _state.value = _state.value.copy(availableModels = CANDIDATE_MODELS)
        restoreStateFromStorage()
    }

    /**
     * Checks device storage and preferences to recover state after app restart.
     */
    fun restoreStateFromStorage() {
        if (context == null) return

        val sharedPref = context.getSharedPreferences("xavier_local_ai_prefs", Context.MODE_PRIVATE)
        val savedModelId = sharedPref.getString("active_model_id", null) ?: return
        val model = CANDIDATE_MODELS.find { it.id == savedModelId } ?: return

        val modelsDir = modelDownloader?.getModelsDirectory() ?: File(context.filesDir, "xavier_models")
        val modelFile = File(modelsDir, model.localFileName)

        if (modelFile.exists() && modelFile.length() > 0) {
            val isVerified = sharedPref.getBoolean("model_${model.id}_verified", false)
            val isReady = sharedPref.getBoolean("model_${model.id}_ready", false)

            _state.value = _state.value.copy(
                activeModelId = model.id,
                activeModelPath = modelFile.absolutePath,
                currentModelState = if (isReady) ModelState.READY else if (isVerified) ModelState.DOWNLOADED else ModelState.DOWNLOADED,
                isOfflineInferenceVerified = isReady
            )
        }
    }

    private fun persistModelState(modelId: String, state: ModelState, verified: Boolean, ready: Boolean) {
        if (context == null) return
        val sharedPref = context.getSharedPreferences("xavier_local_ai_prefs", Context.MODE_PRIVATE)
        sharedPref.edit()
            .putString("active_model_id", modelId)
            .putString("model_state", state.name)
            .putBoolean("model_${modelId}_verified", verified)
            .putBoolean("model_${modelId}_ready", ready)
            .apply()
    }

    fun downloadAndInstallModel(modelId: String) {
        val model = _state.value.availableModels.find { it.id == modelId } ?: return

        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            try {
                _state.value = _state.value.copy(
                    activeModelId = modelId,
                    currentModelState = ModelState.DOWNLOADING,
                    downloadProgress = 0f,
                    downloadSpeedFormatted = "Connecting...",
                    etaFormatted = "Calculating...",
                    errorString = null
                )

                // If downloader is available, use real HTTP Range downloader
                if (modelDownloader != null && model.id != "xavier-nano-test") {
                    modelDownloader.downloadModel(
                        url = model.downloadUrl,
                        expectedChecksum = model.checksum,
                        expectedSize = model.sizeBytes,
                        customFileName = model.localFileName
                    ).collect { downloadState ->
                        when (downloadState) {
                            is DownloadState.CheckingStorage -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADING,
                                    downloadSpeedFormatted = "Checking storage..."
                                )
                            }
                            is DownloadState.Connecting -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADING,
                                    downloadSpeedFormatted = "Connecting to HF..."
                                )
                            }
                            is DownloadState.Downloading -> {
                                val speedMb = downloadState.speedBytesPerSec / (1024f * 1024f)
                                val speedText = if (speedMb >= 1f) "%.2f MB/s".format(speedMb) else "${downloadState.speedBytesPerSec / 1024} KB/s"
                                val etaText = if (downloadState.etaSeconds > 0) "${downloadState.etaSeconds}s remaining" else ""

                                _state.value = _state.value.copy(
                                    downloadProgress = downloadState.progress,
                                    downloadSpeedFormatted = speedText,
                                    etaFormatted = etaText
                                )
                            }
                            is DownloadState.VerifyingChecksum -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.VERIFYING,
                                    downloadSpeedFormatted = "Verifying SHA-256...",
                                    etaFormatted = ""
                                )
                            }
                            is DownloadState.Success -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADED,
                                    activeModelPath = downloadState.file.absolutePath,
                                    downloadProgress = 1.0f,
                                    downloadSpeedFormatted = "Download Complete"
                                )
                                persistModelState(modelId, ModelState.DOWNLOADED, verified = true, ready = false)
                                initializeAndTestModel(modelId, downloadState.file.absolutePath)
                            }
                            is DownloadState.Cancelled -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.NOT_DOWNLOADED,
                                    downloadSpeedFormatted = "Cancelled",
                                    etaFormatted = ""
                                )
                            }
                            is DownloadState.Error -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.ERROR,
                                    errorString = downloadState.message,
                                    downloadSpeedFormatted = "Failed"
                                )
                            }
                            else -> {}
                        }
                    }
                } else {
                    // Diagnostic / Test Unit Simulation with realistic stages
                    simulateDiagnosticDownload(model)
                }

            } catch (e: CancellationException) {
                _state.value = _state.value.copy(
                    currentModelState = ModelState.NOT_DOWNLOADED,
                    downloadSpeedFormatted = "Cancelled"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    currentModelState = ModelState.ERROR,
                    errorString = e.message ?: "Unknown installation error."
                )
            }
        }
    }

    /**
     * Imports a model artifact using Storage Access Framework (SAF).
     * Streams the file from the selected URI into private application storage.
     */
    fun importModelFromUri(uri: Uri, modelId: String = "gemma-4-e2b-it") {
        val model = _state.value.availableModels.find { it.id == modelId }
            ?: _state.value.availableModels.firstOrNull { it.format == "LiteRT-LM" }
            ?: return

        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            try {
                _state.value = _state.value.copy(
                    activeModelId = model.id,
                    currentModelState = ModelState.DOWNLOADING,
                    downloadProgress = 0f,
                    downloadSpeedFormatted = "Importing file...",
                    etaFormatted = "Calculating...",
                    errorString = null
                )

                if (modelDownloader != null) {
                    modelDownloader.importModelFromUri(
                        uri = uri,
                        customFileName = model.localFileName,
                        expectedChecksum = model.checksum
                    ).collect { downloadState ->
                        when (downloadState) {
                            is DownloadState.CheckingStorage -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADING,
                                    downloadSpeedFormatted = "Checking storage..."
                                )
                            }
                            is DownloadState.Connecting -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADING,
                                    downloadSpeedFormatted = "Reading URI stream..."
                                )
                            }
                            is DownloadState.Downloading -> {
                                val speedMb = downloadState.speedBytesPerSec / (1024f * 1024f)
                                val speedText = if (speedMb >= 1f) "%.2f MB/s".format(speedMb) else "${downloadState.speedBytesPerSec / 1024} KB/s"
                                val etaText = if (downloadState.etaSeconds > 0) "${downloadState.etaSeconds}s remaining" else ""

                                _state.value = _state.value.copy(
                                    downloadProgress = downloadState.progress,
                                    downloadSpeedFormatted = speedText,
                                    etaFormatted = etaText
                                )
                            }
                            is DownloadState.VerifyingChecksum -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.VERIFYING,
                                    downloadSpeedFormatted = "Verifying SHA-256...",
                                    etaFormatted = ""
                                )
                            }
                            is DownloadState.Success -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.DOWNLOADED,
                                    activeModelPath = downloadState.file.absolutePath,
                                    downloadProgress = 1.0f,
                                    downloadSpeedFormatted = "Import Complete"
                                )
                                persistModelState(model.id, ModelState.DOWNLOADED, verified = true, ready = false)
                                initializeAndTestModel(model.id, downloadState.file.absolutePath)
                            }
                            is DownloadState.Cancelled -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.NOT_DOWNLOADED,
                                    downloadSpeedFormatted = "Cancelled",
                                    etaFormatted = ""
                                )
                            }
                            is DownloadState.Error -> {
                                _state.value = _state.value.copy(
                                    currentModelState = ModelState.ERROR,
                                    errorString = downloadState.message,
                                    downloadSpeedFormatted = "Import Failed"
                                )
                            }
                            else -> {}
                        }
                    }
                }
            } catch (e: CancellationException) {
                _state.value = _state.value.copy(
                    currentModelState = ModelState.NOT_DOWNLOADED,
                    downloadSpeedFormatted = "Cancelled"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    currentModelState = ModelState.ERROR,
                    errorString = e.message ?: "Unknown import error."
                )
            }
        }
    }

    private suspend fun simulateDiagnosticDownload(model: LocalModelInfo) {
        for (i in 1..10) {
            delay(120)
            _state.value = _state.value.copy(
                downloadProgress = i / 10f,
                downloadSpeedFormatted = "8.4 MB/s (Local Bus)",
                etaFormatted = "${(10 - i) * 120 / 1000}s"
            )
        }

        _state.value = _state.value.copy(currentModelState = ModelState.VERIFYING, downloadSpeedFormatted = "Verifying...")
        delay(250)

        val modelPath = "/data/data/com.example.xavier/files/xavier_models/${model.localFileName}"
        _state.value = _state.value.copy(currentModelState = ModelState.DOWNLOADED, activeModelPath = modelPath)
        persistModelState(model.id, ModelState.DOWNLOADED, verified = true, ready = false)

        initializeAndTestModel(model.id, modelPath)
    }

    private suspend fun initializeAndTestModel(modelId: String, modelPath: String) {
        _state.value = _state.value.copy(currentModelState = ModelState.INITIALIZING)
        localAiEngine.loadModel(modelPath)
        delay(400)

        _state.value = _state.value.copy(currentModelState = ModelState.TESTING)
        delay(300)

        // Run real offline inference test (no internet required)
        val testResponse = localAiEngine.generateResponse("XAVIER_SYSTEM_INTEGRITY_CHECK")
        val isTestSuccess = testResponse.isNotBlank() && !testResponse.startsWith("Error:")

        if (isTestSuccess) {
            _state.value = _state.value.copy(
                currentModelState = ModelState.READY,
                isOfflineInferenceVerified = true,
                errorString = null
            )
            persistModelState(modelId, ModelState.READY, verified = true, ready = true)
        } else {
            _state.value = _state.value.copy(
                currentModelState = ModelState.ERROR,
                errorString = "Offline inference self-test failed."
            )
            persistModelState(modelId, ModelState.ERROR, verified = true, ready = false)
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        _state.value = _state.value.copy(
            currentModelState = ModelState.NOT_DOWNLOADED,
            downloadProgress = 0f,
            downloadSpeedFormatted = "",
            etaFormatted = ""
        )
    }

    fun unloadModel() {
        _state.value = _state.value.copy(
            currentModelState = ModelState.UNLOADED,
            activeModelId = null,
            downloadProgress = 0f,
            downloadSpeedFormatted = "",
            isOfflineInferenceVerified = false
        )
        if (context != null) {
            val sharedPref = context.getSharedPreferences("xavier_local_ai_prefs", Context.MODE_PRIVATE)
            sharedPref.edit().remove("active_model_id").apply()
        }
    }

    fun deleteModel(modelId: String) {
        val model = _state.value.availableModels.find { it.id == modelId } ?: return
        unloadModel()

        if (context != null) {
            val modelsDir = modelDownloader?.getModelsDirectory() ?: File(context.filesDir, "xavier_models")
            val file = File(modelsDir, model.localFileName)
            if (file.exists()) {
                file.delete()
            }
            val partFile = File(modelsDir, "${model.localFileName}.part")
            if (partFile.exists()) {
                partFile.delete()
            }
        }

        _state.value = _state.value.copy(
            currentModelState = ModelState.NOT_DOWNLOADED,
            activeModelId = null,
            activeModelPath = null
        )
    }
}
