package com.example.xavier.domain.engine

import com.example.xavier.data.local.CognitiveMemoryDao
import com.example.xavier.data.models.CognitiveMemoryEntity
import com.example.xavier.data.models.MemoryLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CognitiveCyclePhase {
    IDLE,
    PERCEIVE,
    UNDERSTAND,
    RECALL,
    REASON,
    PLAN,
    ACT,
    EVALUATE,
    LEARN
}

data class CognitiveLoopState(
    val currentPhase: CognitiveCyclePhase = CognitiveCyclePhase.IDLE,
    val activeIntent: String = "STANDBY",
    val recalledMemoriesCount: Int = 0,
    val lastLearnedFact: String? = null
)

/**
 * XAVIER MIND Cognitive Processing Engine.
 */
class XavierMindCognitiveLoop(
    private val aiRouter: LocalAiEngine,
    private val cognitiveMemoryDao: CognitiveMemoryDao? = null
) {
    private val _loopState = MutableStateFlow(CognitiveLoopState())
    val loopState: StateFlow<CognitiveLoopState> = _loopState.asStateFlow()

    suspend fun executeCognitiveCycle(rawInput: String): String {
        // 1. PERCEIVE
        _loopState.value = CognitiveLoopState(CognitiveCyclePhase.PERCEIVE, activeIntent = "Ingesting Input")

        // 2. UNDERSTAND
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.UNDERSTAND, activeIntent = "Intent Parsing")
        val parsedTopic = parseTopic(rawInput)

        // 3. RECALL
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.RECALL, activeIntent = "Searching Multi-Layer Memory")
        val recalledMemories = cognitiveMemoryDao?.searchCognitiveMemories(parsedTopic) ?: emptyList()
        val memoryContext = recalledMemories.joinToString(separator = "\n") { "${it.layerType}: ${it.key} = ${it.value}" }

        _loopState.value = _loopState.value.copy(recalledMemoriesCount = recalledMemories.size)

        // 4. REASON
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.REASON, activeIntent = "AI Provider Inference")
        val augmentedPrompt = if (memoryContext.isNotEmpty()) {
            "Recalled Context Memory:\n$memoryContext\n\nInput Query: $rawInput"
        } else {
            rawInput
        }

        val aiResponse = aiRouter.generateResponse(augmentedPrompt)

        // 5. PLAN & 6. ACT
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.PLAN, activeIntent = "Action Planning & Execution")

        // 7. EVALUATE & 8. LEARN
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.EVALUATE, activeIntent = "Evaluation & Learning")

        // Auto-extract personal facts to learn
        if (rawInput.contains("my name is", ignoreCase = true) || rawInput.contains("i prefer", ignoreCase = true)) {
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.LEARN, activeIntent = "Storing Personal Memory")
            val newMemory = CognitiveMemoryEntity(
                layerType = MemoryLayer.PERSONAL,
                key = "User Preference Note",
                value = rawInput,
                source = "USER_DIRECT_INPUT"
            )
            cognitiveMemoryDao?.insertMemory(newMemory)
            _loopState.value = _loopState.value.copy(lastLearnedFact = rawInput)
        }

        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
        return aiResponse
    }

    private fun parseTopic(input: String): String {
        val keywords = listOf("robot", "esp32", "study", "8051", "memory", "task", "code", "timer")
        return keywords.firstOrNull { input.contains(it, ignoreCase = true) } ?: input.take(15)
    }
}
