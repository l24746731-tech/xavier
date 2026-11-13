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

data class AgentThoughtStep(
    val stepIndex: Int,
    val thought: String,
    val actionName: String? = null,
    val actionParams: Map<String, String> = emptyMap(),
    val observation: String? = null,
    val isCompleted: Boolean = true
)

data class CognitiveLoopState(
    val currentPhase: CognitiveCyclePhase = CognitiveCyclePhase.IDLE,
    val activeIntent: String = "STANDBY",
    val recalledMemoriesCount: Int = 0,
    val lastLearnedFact: String? = null,
    val lastExecutedTool: String? = null,
    val reasoningSteps: List<AgentThoughtStep> = emptyList(),
    val activeGoal: String? = null
)

/**
 * XAVIER MIND Cognitive Processing Engine with Autonomous Multi-Step ReAct Agent Loop.
 * Coordinates Perception, Multi-Step Goal Decomposition, ReAct Execution, Multi-Layer Memory Recall,
 * World Model grounding, Tool Action Execution, and Continuous Fact Learning.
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
        val initialSteps = mutableListOf<AgentThoughtStep>()
        _loopState.value = CognitiveLoopState(
            currentPhase = CognitiveCyclePhase.PERCEIVE,
            activeIntent = "Ingesting Query: $rawInput",
            activeGoal = rawInput
        )

        // 2. UNDERSTAND & GOAL DECOMPOSITION
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.UNDERSTAND,
            activeIntent = "Goal Decomposition & Intent Parsing"
        )
        val lowerInput = rawInput.lowercase().trim()

        // 3. RECALL & WORLD MODEL GROUNDING
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.RECALL,
            activeIntent = "Memory & World Model Recall"
        )
        val parsedTopic = parseTopic(rawInput)
        val recalledMemories = cognitiveMemoryDao?.searchCognitiveMemories(parsedTopic) ?: emptyList()
        val memoryContext = recalledMemories.joinToString(separator = "\n") { "${it.layerType}: ${it.key} = ${it.value}" }
        val hardwareContext = worldModelEngine?.getHardwareContext(rawInput) ?: ""

        _loopState.value = _loopState.value.copy(recalledMemoriesCount = recalledMemories.size)

        // 4. CHECK FOR MULTI-STEP COMPOUND INTENTS (ReAct Agent Decomposition)
        val subGoals = decomposeIntoSubGoals(lowerInput)
        if (subGoals.size > 1 && toolExecutionManager != null) {
            val observationSummaries = mutableListOf<String>()

            subGoals.forEachIndexed { index, subGoal ->
                val stepNum = index + 1
                val toolRequest = checkDirectToolIntent(subGoal)

                if (toolRequest != null) {
                    val thoughtText = "Step $stepNum: Decomposed sub-goal '$subGoal'. Executing tool ${toolRequest.actionType}."
                    _loopState.value = _loopState.value.copy(
                        currentPhase = CognitiveCyclePhase.PLAN,
                        activeIntent = thoughtText
                    )

                    _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.ACT)
                    val result = toolExecutionManager.executeTool(toolRequest)
                    val observationText = result.outputMessage

                    val step = AgentThoughtStep(
                        stepIndex = stepNum,
                        thought = thoughtText,
                        actionName = toolRequest.actionType,
                        actionParams = toolRequest.params,
                        observation = observationText
                    )
                    initialSteps.add(step)
                    observationSummaries.add("[$stepNum] ${toolRequest.actionType}: $observationText")

                    _loopState.value = _loopState.value.copy(
                        currentPhase = CognitiveCyclePhase.EVALUATE,
                        reasoningSteps = initialSteps.toList(),
                        lastExecutedTool = toolRequest.actionType
                    )
                }
            }

            if (observationSummaries.isNotEmpty()) {
                val synthesizedResponse = "Commander, executed ${observationSummaries.size} coordinated actions:\n" +
                        observationSummaries.joinToString("\n")
                _loopState.value = _loopState.value.copy(
                    currentPhase = CognitiveCyclePhase.IDLE,
                    activeIntent = "STANDBY",
                    reasoningSteps = initialSteps.toList()
                )
                return synthesizedResponse
            }
        }

        // 5. SINGLE TOOL INTENT EXECUTION
        val plannedToolRequest = checkDirectToolIntent(lowerInput)
        if (plannedToolRequest != null && toolExecutionManager != null) {
            val thoughtText = "Executing planned action: ${plannedToolRequest.actionType}"
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.PLAN,
                activeIntent = thoughtText
            )
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.ACT)

            val result = toolExecutionManager.executeTool(plannedToolRequest)
            val step = AgentThoughtStep(
                stepIndex = 1,
                thought = thoughtText,
                actionName = plannedToolRequest.actionType,
                actionParams = plannedToolRequest.params,
                observation = result.outputMessage
            )
            initialSteps.add(step)

            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.EVALUATE,
                lastExecutedTool = plannedToolRequest.actionType,
                reasoningSteps = initialSteps.toList()
            )

            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
            return result.outputMessage
        }

        // 6. REASONING & INFERENCE (Grounding with Identity, World Model & Memory)
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.REASON,
            activeIntent = "Neural Model Reasoning & Grounding"
        )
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

        val thoughtText = "Synthesizing grounded response using contextual memory and active world model."
        initialSteps.add(
            AgentThoughtStep(
                stepIndex = 1,
                thought = thoughtText,
                actionName = "AI_INFERENCE",
                observation = "Model reasoning completed with grounded hardware context."
            )
        )
        _loopState.value = _loopState.value.copy(reasoningSteps = initialSteps.toList())

        val aiResponse = aiRouter.generateResponse(augmentedPrompt)

        // 7. EVALUATE & LEARN (Autonomous Entity & Fact Extraction)
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.EVALUATE,
            activeIntent = "Learning & Memory Consolidation"
        )

        extractAndLearnFacts(rawInput)

        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.IDLE,
            activeIntent = "STANDBY"
        )
        return aiResponse
    }

    private fun decomposeIntoSubGoals(input: String): List<String> {
        val delimiters = listOf(" and then ", " then ", " after that ", " and also ")
        var subGoals = listOf(input)

        for (delimiter in delimiters) {
            if (input.contains(delimiter)) {
                subGoals = input.split(delimiter).map { it.trim() }.filter { it.isNotEmpty() }
                break
            }
        }
        return subGoals
    }

    private suspend fun extractAndLearnFacts(rawInput: String) {
        val lower = rawInput.lowercase().trim()

        when {
            lower.contains("my name is") -> {
                val idx = rawInput.indexOf("my name is", ignoreCase = true)
                val name = rawInput.substring(idx + "my name is".length).trim().take(30)
                if (name.isNotEmpty()) {
                    storeFact(MemoryLayer.PERSONAL, "Operator Name", name)
                }
            }

            lower.contains("call me") -> {
                val idx = rawInput.indexOf("call me", ignoreCase = true)
                val name = rawInput.substring(idx + "call me".length).trim().take(30)
                if (name.isNotEmpty()) {
                    storeFact(MemoryLayer.PERSONAL, "Operator Name", name)
                }
            }

            lower.contains("i prefer") || lower.contains("i like") -> {
                storeFact(MemoryLayer.PERSONAL, "Operator Preference", rawInput)
            }

            lower.contains("remember that") -> {
                val idx = rawInput.indexOf("remember that", ignoreCase = true)
                val fact = rawInput.substring(idx + "remember that".length).trim()
                if (fact.isNotEmpty()) {
                    storeFact(MemoryLayer.SEMANTIC, "Stored Fact", fact)
                }
            }

            lower.contains("remind me to") -> {
                val idx = rawInput.indexOf("remind me to", ignoreCase = true)
                val task = rawInput.substring(idx + "remind me to".length).trim()
                if (task.isNotEmpty()) {
                    storeFact(MemoryLayer.PROSPECTIVE, "Scheduled Task", task)
                }
            }

            lower.contains("todo:") -> {
                val idx = rawInput.indexOf("todo:", ignoreCase = true)
                val task = rawInput.substring(idx + "todo:".length).trim()
                if (task.isNotEmpty()) {
                    storeFact(MemoryLayer.PROSPECTIVE, "Scheduled Task", task)
                }
            }

            lower.contains("pinout of") -> {
                val idx = rawInput.indexOf("pinout of", ignoreCase = true)
                val hw = rawInput.substring(idx + "pinout of".length).trim()
                if (hw.isNotEmpty()) {
                    storeFact(MemoryLayer.SEMANTIC, "Hardware Spec Query", hw)
                }
            }

            lower.contains("wiring for") -> {
                val idx = rawInput.indexOf("wiring for", ignoreCase = true)
                val hw = rawInput.substring(idx + "wiring for".length).trim()
                if (hw.isNotEmpty()) {
                    storeFact(MemoryLayer.SEMANTIC, "Hardware Spec Query", hw)
                }
            }
        }
    }

    private suspend fun storeFact(layer: MemoryLayer, key: String, value: String) {
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.LEARN,
            activeIntent = "Learning: $key"
        )
        val entity = CognitiveMemoryEntity(
            layerType = layer,
            key = key,
            value = value,
            source = "DIRECT_CONVERSATION"
        )
        cognitiveMemoryDao?.insertMemory(entity)
        _loopState.value = _loopState.value.copy(lastLearnedFact = "$key: $value")
    }

    private fun checkDirectToolIntent(input: String): ActionRequest? {
        val clean = input.trim()
        return when {
            clean.contains("open vision") || clean.contains("go to vision") || clean == "vision" ->
                ActionRequest("NAVIGATE", mapOf("route" to "vision"))

            clean.contains("open chat") || clean == "chat" ->
                ActionRequest("NAVIGATE", mapOf("route" to "chat"))

            clean.contains("open tasks") || clean == "tasks" ->
                ActionRequest("NAVIGATE", mapOf("route" to "tasks"))

            clean.contains("open memory") || clean == "memory" ->
                ActionRequest("NAVIGATE", mapOf("route" to "memory"))

            clean.contains("open ai hub") || clean == "ai hub" || clean == "aihub" ->
                ActionRequest("NAVIGATE", mapOf("route" to "aihub"))

            clean.contains("emergency stop") || clean == "halt" || clean == "e-stop" ->
                ActionRequest("EMERGENCY_STOP")

            clean.contains("stop tracking") ->
                ActionRequest("STOP_OBJECT_TRACKING")

            clean.contains("start tracking") || clean.startsWith("track ") -> {
                val target = clean.removePrefix("start tracking").removePrefix("track").trim().ifEmpty { "target" }
                ActionRequest("START_OBJECT_TRACKING", mapOf("targetLabel" to target))
            }

            clean.contains("scan camera") || clean.contains("scan with camera") ->
                ActionRequest("START_VISION_SCAN")

            clean.contains("check robot") || clean.contains("robot status") ->
                ActionRequest("GET_ROBOT_STATUS")

            clean.contains("model status") || clean.contains("check model") ->
                ActionRequest("CHECK_MODEL_STATUS")

            clean.contains("pinout") || clean.contains("pins for") || clean.contains("wiring for") -> {
                val component = when {
                    clean.contains("hc-sr04") || clean.contains("sonar") || clean.contains("ultrasonic") -> "HC-SR04"
                    clean.contains("tb6612") || clean.contains("motor driver") -> "TB6612FNG"
                    clean.contains("mpu6050") || clean.contains("imu") -> "MPU6050"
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
