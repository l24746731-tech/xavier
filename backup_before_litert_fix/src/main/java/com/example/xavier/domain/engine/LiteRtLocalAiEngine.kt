package com.example.xavier.domain.engine

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * Lifecycle states for on-device LiteRT-LM execution.
 */
enum class LiteRtEngineState {
    UNINITIALIZED,
    LOADING,
    READY,
    GENERATING,
    ERROR,
    UNLOADED
}

/**
 * LiteRT-LM backed implementation of [LocalAiEngine] for Gemma 4 E2B Instruct model.
 * Uses Google's official LiteRT-LM Android runtime (com.google.ai.edge.litertlm:litertlm-android)
 * for on-device LLM inference.
 *
 * All operations on the native Engine and Conversation are strictly confined to a single background
 * executor thread to satisfy LiteRT-LM runtime threading mandates.
 *
 * @author XAVIER Project
 */
class LiteRtLocalAiEngine(
    private val defaultModelPath: String = "",
    private val backend: Backend = Backend.CPU(),
    private val conversationConfig: ConversationConfig = ConversationConfig(
        systemInstruction = Contents.of("You are XAVIER, an advanced on-device AI system."),
        samplerConfig = SamplerConfig(
            topK = 10,
            topP = 0.95,
            temperature = 0.8
        )
    ),
    private val cacheDir: String? = null
) : LocalAiEngine, AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val mutex = Mutex()

    private val _isModelLoaded = MutableStateFlow(value = false)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    private val _engineState = MutableStateFlow(LiteRtEngineState.UNINITIALIZED)
    val engineState: StateFlow<LiteRtEngineState> = _engineState.asStateFlow()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null

    /**
     * Initializes the LiteRT-LM Engine with the specified model.
     * Suspends until initialization completes on the dedicated background executor thread.
     *
     * @param modelPath Path to the .litertlm model file
     * @throws IllegalArgumentException if the model file does not exist or is invalid
     * @throws Exception if engine initialization or native compilation fails
     */
    override suspend fun loadModel(modelPath: String) {
        val targetPath = modelPath.ifBlank { defaultModelPath }
        val modelFile = File(targetPath)

        if ((!modelFile.exists()) || (modelFile.length() == 0L)) {
            _isModelLoaded.value = false
            _engineState.value = LiteRtEngineState.ERROR
            throw IllegalArgumentException("LiteRT-LM model artifact not found or empty at: $targetPath")
        }

        withContext(dispatcher) {
            mutex.withLock {
                if (targetPath == loadedModelPath && engine != null && _isModelLoaded.value) {
                    return@withContext
                }

                _engineState.value = LiteRtEngineState.LOADING
                internalRelease()

                try {
                    val config = EngineConfig(
                        modelPath = targetPath,
                        backend = backend,
                        cacheDir = cacheDir ?: modelFile.parentFile?.absolutePath
                    )

                    val newEngine = Engine(config)
                    newEngine.initialize()

                    // Store engine and create conversation only after initialize returns successfully
                    engine = newEngine
                    conversation = newEngine.createConversation(conversationConfig)
                    loadedModelPath = targetPath
                    _isModelLoaded.value = true
                    _engineState.value = LiteRtEngineState.READY
                } catch (e: Exception) {
                    _isModelLoaded.value = false
                    _engineState.value = LiteRtEngineState.ERROR
                    internalRelease()
                    throw e
                }
            }
        }
    }

    /**
     * Generates a blocking response for the given prompt using the active LiteRT-LM conversation.
     *
     * @param prompt User input text
     * @return Model response text
     * @throws IllegalStateException if model has not been loaded
     */
    override suspend fun generateResponse(prompt: String): String = withContext(dispatcher) {
        mutex.withLock {
            val conv = conversation
                ?: throw IllegalStateException("Model is not loaded. Call loadModel() before generateResponse().")

            _engineState.value = LiteRtEngineState.GENERATING
            try {
                val message = conv.sendMessage(prompt)
                _engineState.value = LiteRtEngineState.READY
                message.toString()
            } catch (e: Exception) {
                _engineState.value = LiteRtEngineState.ERROR
                throw e
            }
        }
    }

    /**
     * Streams tokens asynchronously for the given prompt using LiteRT-LM sendMessageAsync.
     *
     * @param prompt User input text
     * @return Flow of text chunks emitted as they are generated by the model
     * @throws IllegalStateException if model has not been loaded
     */
    override fun streamResponse(prompt: String): Flow<String> {
        val conv = conversation
            ?: throw IllegalStateException("Model is not loaded. Call loadModel() before streamResponse().")

        return flow {
            _engineState.value = LiteRtEngineState.GENERATING
            try {
                val replies = conv.sendMessageAsync(prompt)
                replies.collect { message ->
                    val chunk = message.toString()
                    if (chunk.isNotEmpty()) {
                        emit(chunk)
                    }
                }
            } finally {
                _engineState.value = LiteRtEngineState.READY
            }
        }.flowOn(dispatcher)
    }

    /**
     * Cancels an in-progress generation or processing loop.
     */
    suspend fun cancelProcess() {
        withContext(dispatcher) {
            mutex.withLock {
                conversation?.cancelProcess()
                _engineState.value = LiteRtEngineState.READY
            }
        }
    }

    private fun internalRelease() {
        _isModelLoaded.value = false
        try {
            conversation?.cancelProcess()
        } catch (_: Exception) {}
        try {
            conversation?.close()
        } catch (_: Exception) {}
        conversation = null

        try {
            engine?.close()
        } catch (_: Exception) {}
        engine = null
        loadedModelPath = null
        _engineState.value = LiteRtEngineState.UNLOADED
    }

    /**
     * Releases conversation and engine resources safely.
     */
    suspend fun release() {
        withContext(dispatcher) {
            mutex.withLock {
                internalRelease()
            }
        }
    }

    override fun close() {
        runBlocking {
            withContext(dispatcher) {
                mutex.withLock {
                    internalRelease()
                }
            }
        }
        executor.shutdown()
    }
}
