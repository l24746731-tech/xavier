package com.example.xavier.domain.engine

import com.example.xavier.data.repository.ConversationRepository
import com.example.xavier.data.repository.MemoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Interface for Local AI LLM Processing Engine.
 */
interface LocalAiEngine {
    val isModelLoaded: StateFlow<Boolean>
    suspend fun loadModel(modelPath: String)
    suspend fun generateResponse(prompt: String): String
    fun streamResponse(prompt: String): Flow<String>
    suspend fun unload() {}
    suspend fun cancelProcess() {}
}

/**
 * Llama.cpp backed implementation of [LocalAiEngine] for Qwen3.5-2B GGUF Models.
 * @deprecated Legacy simulated engine. Use [LiteRtLocalAiEngine] for official LiteRT-LM Gemma on-device inference.
 */
@Deprecated("Simulated engine. Use LiteRtLocalAiEngine for official Google LiteRT-LM Gemma inference.")
class LlamaCppLocalAiEngine(
    private val memoryRepository: MemoryRepository,
    private val conversationRepository: ConversationRepository,
    private val scope: CoroutineScope
) : LocalAiEngine {

    private val _isModelLoaded = MutableStateFlow(false)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    // Stub for actual Llama.cpp JNI wrapper pointer
    private var llamaContextPointer: Long = 0L

    override suspend fun loadModel(modelPath: String) {
        // Here we would call the JNI library: LlamaCpp.loadModel(modelPath)
        delay(1200) // Simulate memory mapping
        _isModelLoaded.value = true
    }

    override suspend fun generateResponse(prompt: String): String {
        if (!_isModelLoaded.value) return "Error: Model not loaded."

        // 1. Retrieve contextual memory
        val memories = memoryRepository.searchMemories(prompt)
        val context = memories.joinToString(separator = "\n") { "${it.key}: ${it.value}" }

        // 2. Construct ChatML prompt for Qwen3.5
        val systemPrompt = "You are XAVIER, an advanced AI system. Keep answers short and technical. Use the following memory context if helpful:\n$context"
        val augmentedPrompt = "<|im_start|>system\n$systemPrompt<|im_end|>\n<|im_start|>user\n$prompt<|im_end|>\n<|im_start|>assistant\n"

        // Simulate local LLM inference
        delay(1500)
        return "XAVIER Local Engine (Qwen3.5) Response: System nominal. Data retrieved from ${memories.size} memory sources."
    }

    override fun streamResponse(prompt: String): Flow<String> = flow {
        val tokens = listOf(
            "XAVIER ", "engine ", "processing ", "via ", "Llama.cpp ", "(Qwen3.5): ", "'", prompt, "'. ",
            "Local ", "inference ", "complete."
        )
        for (token in tokens) {
            delay(100)
            emit(token)
        }
    }
}

/**
 * Placeholder default implementation of [LocalAiEngine] used in unit tests.
 * @deprecated Test mock. Use [LiteRtLocalAiEngine] in production for official LiteRT-LM Gemma inference.
 */
@Deprecated("Test mock. Use LiteRtLocalAiEngine in production for official Google LiteRT-LM Gemma inference.")
class DefaultLocalAiEngine : LocalAiEngine {
    private val _isModelLoaded = MutableStateFlow(true)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    override suspend fun loadModel(modelPath: String) {
        _isModelLoaded.value = true
    }

    override suspend fun generateResponse(prompt: String): String {
        delay(600) // Simulate local LLM inference latency
        return if (prompt.contains("plan", ignoreCase = true)) {
            "XAVIER Microcontroller Study Plan:\n- [ ] Review ESP32 Pinout & GPIO Matrix\n- [ ] Study 8051 Timer/Counter Registers (TMOD, TCON)\n- [ ] Test UART Serial Communication at 115200 Baud"
        } else {
            "XAVIER AI Response to '$prompt': All systems operational. Hardware telemetry online."
        }
    }

    override fun streamResponse(prompt: String): Flow<String> = flow {
        val response = generateResponse(prompt)
        val tokens = response.split(" ")
        for (i in tokens.indices) {
            val token = if (i == tokens.size - 1) tokens[i] else tokens[i] + " "
            delay(20)
            emit(token)
        }
    }
}
