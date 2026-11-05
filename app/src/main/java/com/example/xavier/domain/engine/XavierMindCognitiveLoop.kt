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
    val lastLearnedFact: String? = null,
    val lastExecutedTool: String? = null
)

/**
 * XAVIER MIND Cognitive Processing Engine.
 * Coordinates Perception, Multi-Layer Memory Recall, World Model grounding,
 * Reasoning via AI Router, Tool Action Planning, and Fact Learning.
 */
class XavierMindCognitiveLoop(
    private val aiRouter: LocalAiEngine,
    private val identityEngine: IdentityEngine = IdentityEngine(),
    private val worldModelEngine: WorldModelEngine? = null,
    private val toolExecutionManager: ToolExecutionManager? = null,
    private val cognitiveMemoryDao: CognitiveMemoryDao? = null
) {
    private val _loopState = MutableStateFlow(CognitiveLoopState())
    val loopState: StateFlow<CognitiveLoopState> = _loopState.asStateFlow()

    suspend fun executeCognitiveCycle(rawInput: String): String {
        // 1. PERCEIVE
        _loopState.value = CognitiveLoopState(CognitiveCyclePhase.PERCEIVE, activeIntent = "Ingesting Query: $rawInput")

        // 2. UNDERSTAND & INTENT RECOGNITION
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.UNDERSTAND, activeIntent = "Intent Parsing")
        val lowerInput = rawInput.lowercase().trim()

        // Check if query is a direct tool action
        val plannedToolRequest = checkDirectToolIntent(lowerInput)

        // 3. RECALL & WORLD MODEL GROUNDING
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.RECALL, activeIntent = "Memory & World Model Recall")
        val parsedTopic = parseTopic(rawInput)
        val recalledMemories = cognitiveMemoryDao?.searchCognitiveMemories(parsedTopic) ?: emptyList()
        val memoryContext = recalledMemories.joinToString(separator = "\n") { "${it.layerType}: ${it.key} = ${it.value}" }
        val hardwareContext = worldModelEngine?.getHardwareContext(rawInput) ?: ""

        _loopState.value = _loopState.value.copy(recalledMemoriesCount = recalledMemories.size)

        // 4. PLAN & ACT (Execute Tool if Intent Planned)
        if (plannedToolRequest != null && toolExecutionManager != null) {
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.PLAN,
                activeIntent = "Executing Tool: ${plannedToolRequest.actionType}"
            )
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.ACT)

            val result = toolExecutionManager.executeTool(plannedToolRequest)
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.EVALUATE,
                lastExecutedTool = plannedToolRequest.actionType
            )

            // Auto-learn memory if action succeeded
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
            return result.outputMessage
        }

        // 5. REASON (Augment Prompt with Identity, Memory, and World Model)
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.REASON, activeIntent = "Provider Inference")
        val systemPrompt = identityEngine.getCoreIdentityPrompt(rawInput)

        val contextBuilder = StringBuilder()
        if (hardwareContext.isNotEmpty()) {
            contextBuilder.append("\n$hardwareContext\n")
        }
        if (memoryContext.isNotEmpty()) {
            contextBuilder.append("\n=== RECALLED MEMORY CONTEXT ===\n$memoryContext\n")
        }

        val augmentedPrompt = if (contextBuilder.isNotEmpty()) {
            "$systemPrompt\n\n$contextBuilder\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
        } else {
            "$systemPrompt\n\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
        }

        val aiResponse = aiRouter.generateResponse(augmentedPrompt)

        // 6. EVALUATE & 7. LEARN (Automatic Extraction of Personal & Hardware facts)
        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.EVALUATE, activeIntent = "Learning Extraction")

        if (lowerInput.contains("my name is") || lowerInput.contains("i prefer") || lowerInput.contains("remember that")) {
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.LEARN, activeIntent = "Storing Memory")
            val newMemory = CognitiveMemoryEntity(
                layerType = MemoryLayer.PERSONAL,
                key = "Operator Personal Fact",
                value = rawInput,
                source = "DIRECT_CONVERSATION"
            )
            cognitiveMemoryDao?.insertMemory(newMemory)
            _loopState.value = _loopState.value.copy(lastLearnedFact = rawInput)
        }

        _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
        return aiResponse
    }

    private fun checkDirectToolIntent(input: String): ActionRequest? {
        return when {
            input.contains("open vision") || input.contains("go to vision") || input == "vision" ->
                ActionRequest("NAVIGATE", mapOf("route" to "vision"))

            input.contains("open chat") || input == "chat" ->
                ActionRequest("NAVIGATE", mapOf("route" to "chat"))

            input.contains("open tasks") || input == "tasks" ->
                ActionRequest("NAVIGATE", mapOf("route" to "tasks"))

            input.contains("open memory") || input == "memory" ->
                ActionRequest("NAVIGATE", mapOf("route" to "memory"))

            input.contains("open ai hub") || input == "ai hub" || input == "aihub" ->
                ActionRequest("NAVIGATE", mapOf("route" to "aihub"))

            input.contains("emergency stop") || input == "halt" || input == "e-stop" ->
                ActionRequest("EMERGENCY_STOP")

            input.contains("stop tracking") ->
                ActionRequest("STOP_OBJECT_TRACKING")

            input.contains("start tracking") || input.startsWith("track ") -> {
                val target = input.removePrefix("start tracking").removePrefix("track").trim().ifEmpty { "target" }
                ActionRequest("START_OBJECT_TRACKING", mapOf("targetLabel" to target))
            }

            input.contains("scan camera") || input.contains("scan with camera") ->
                ActionRequest("START_VISION_SCAN")

            input.contains("model status") || input.contains("check model") ->
                ActionRequest("CHECK_MODEL_STATUS")

            input.contains("pinout") || input.contains("pins for") || input.contains("wiring for") -> {
                val component = when {
                    input.contains("hc-sr04") || input.contains("sonar") || input.contains("ultrasonic") -> "HC-SR04"
                    input.contains("tb6612") || input.contains("motor driver") -> "TB6612FNG"
                    input.contains("mpu6050") || input.contains("imu") -> "MPU6050"
                    else -> "ESP32"
                }
                ActionRequest("QUERY_HARDWARE_PINS", mapOf("component" to component))
            }

            else -> null
        }
    }

    private fun parseTopic(input: String): String {
        val keywords = listOf("robot", "esp32", "study", "8051", "memory", "task", "code", "timer", "pinout", "sensor", "motor")
        return keywords.firstOrNull { input.contains(it, ignoreCase = true) } ?: input.take(15)
    }
}
