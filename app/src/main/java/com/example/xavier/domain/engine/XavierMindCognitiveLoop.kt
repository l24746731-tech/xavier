package com.example.xavier.domain.engine

import com.example.xavier.data.local.CognitiveMemoryDao
import com.example.xavier.data.models.CognitiveMemoryEntity
import com.example.xavier.data.models.MemoryLayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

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
 * Coordinates Intent Classification, Genuine Streaming, Context Segregation, Multi-Layer Memory Recall,
 * World Model grounding, Structured Tool Calling, and Continuous Fact Learning.
 */
class XavierMindCognitiveLoop(
    private val aiRouter: LocalAiEngine,
    private val identityEngine: IdentityEngine = IdentityEngine(),
    private val worldModelEngine: WorldModelEngine? = null,
    private val toolExecutionManager: ToolExecutionManager? = null,
    private val cognitiveMemoryDao: CognitiveMemoryDao? = null,
    private val fastPathReflexEngine: FastPathReflexEngine = FastPathReflexEngine(worldModelEngine),
    private val verificationLoop: AutonomousVerificationLoop = AutonomousVerificationLoop(worldModelEngine),
    private val inContextTrainingEngine: InContextTrainingEngine = InContextTrainingEngine(cognitiveMemoryDao),
    private val intentClassifier: IntentClassifier = IntentClassifier(),
    private val capabilityRegistry: CapabilityRegistry? = null
) {
    private val _loopState = MutableStateFlow(CognitiveLoopState())
    val loopState: StateFlow<CognitiveLoopState> = _loopState.asStateFlow()

    suspend fun executeCognitiveCycle(rawInput: String): String {
        try {
            val initialSteps = mutableListOf<AgentThoughtStep>()

            // 1. PERCEIVE & INTENT CLASSIFICATION
            _loopState.value = CognitiveLoopState(
                currentPhase = CognitiveCyclePhase.PERCEIVE,
                activeIntent = "Ingesting Query: $rawInput",
                activeGoal = rawInput
            )

            val classification = intentClassifier.classify(rawInput)

            // Fast-Path Deterministic Reflex (<5ms)
            // Safety rule: Questions about emergency stop or general concepts NEVER trigger reflex
            val isFastPathCandidate = (classification.intent == UserIntent.ROBOT_ACTION && classification.isActionCommand) ||
                    classification.intent == UserIntent.TELEMETRY ||
                    (classification.intent == UserIntent.HARDWARE_QUERY && rawInput.lowercase().contains("pinout")) ||
                    (classification.intent == UserIntent.TECHNICAL_QUESTION && (rawInput.contains("timer 0") || rawInput.contains("tmod") || rawInput.contains("tcon"))) ||
                    (classification.intent == UserIntent.SMALL_TALK && (rawInput.trim().lowercase() == "xavier" || rawInput.trim().lowercase() == "hello xavier" || rawInput.trim().lowercase() == "hi"))

            if (isFastPathCandidate) {
                val reflex = fastPathReflexEngine.evaluateReflex(rawInput)
                if (reflex.matched) {
                    val step = AgentThoughtStep(
                        stepIndex = 1,
                        thought = "Fast-path reflex evaluated in ${reflex.latencyMs}ms. Source: ${reflex.sourceSubsystem}",
                        actionName = "FAST_PATH_REFLEX",
                        observation = "Deterministic execution completed."
                    )
                    initialSteps.add(step)
                    _loopState.value = _loopState.value.copy(
                        currentPhase = CognitiveCyclePhase.EVALUATE,
                        activeIntent = "Fast-Path Reflex Response",
                        reasoningSteps = initialSteps.toList()
                    )
                    return reflex.response
                }
            }

            // 2. UNDERSTAND & GOAL DECOMPOSITION
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.UNDERSTAND,
                activeIntent = "Intent: ${classification.intent} (ActionCommand: ${classification.isActionCommand})"
            )
            val lowerInput = rawInput.lowercase().trim()

            // 3. RECALL & CONTEXT SEGREGATION (Do not leak hardware context into general queries)
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.RECALL,
                activeIntent = "Memory & Context Segregation"
            )

            val hardwareContext = if (classification.intent == UserIntent.HARDWARE_QUERY ||
                (classification.intent == UserIntent.TECHNICAL_QUESTION && containsSpecificHardwareIdentifier(rawInput))) {
                worldModelEngine?.getHardwareContext(rawInput) ?: ""
            } else {
                ""
            }

            val memoryContext = if (classification.intent != UserIntent.GENERAL_KNOWLEDGE && classification.intent != UserIntent.SMALL_TALK) {
                val topic = parseTopic(rawInput)
                val recalled = cognitiveMemoryDao?.searchCognitiveMemories(topic) ?: emptyList()
                recalled.joinToString(separator = "\n") { "${it.layerType}: ${it.key} = ${it.value}" }
            } else {
                ""
            }

            _loopState.value = _loopState.value.copy(recalledMemoriesCount = if (memoryContext.isNotEmpty()) memoryContext.lines().size else 0)

            // 4. CHECK FOR MULTI-STEP COMPOUND INTENTS (ReAct Agent Decomposition)
            val subGoals = decomposeIntoSubGoals(lowerInput)
            if (subGoals.size > 1 && toolExecutionManager != null) {
                val observationSummaries = mutableListOf<String>()

                subGoals.forEachIndexed { index, subGoal ->
                    val stepNum = index + 1
                    val subClassification = intentClassifier.classify(subGoal)
                    val toolRequest = if (subClassification.isActionCommand || subClassification.intent == UserIntent.TELEMETRY || subClassification.intent == UserIntent.VISION_REQUEST) checkDirectToolIntent(subGoal, subClassification) else null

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
                    return "Commander, executed ${observationSummaries.size} coordinated actions:\n" +
                            observationSummaries.joinToString("\n")
                }
            }

            // 5. SINGLE ACTION COMMAND EXECUTION
            val plannedToolRequest = if (classification.isActionCommand || classification.intent == UserIntent.TELEMETRY || classification.intent == UserIntent.VISION_REQUEST) checkDirectToolIntent(lowerInput, classification) else null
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

                return result.outputMessage
            }

            // 6. REASONING & IN-CONTEXT TRAINING
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.REASON,
                activeIntent = "Neural Model Reasoning (${classification.intent})"
            )
            val baseSystemPrompt = identityEngine.getCoreIdentityPrompt(rawInput)
            val trainedPrompt = if (classification.intent == UserIntent.TECHNICAL_QUESTION || classification.intent == UserIntent.HARDWARE_QUERY) {
                inContextTrainingEngine.augmentWithInContextTraining(baseSystemPrompt, rawInput)
            } else {
                baseSystemPrompt
            }

            val contextBuilder = StringBuilder()
            if (hardwareContext.isNotEmpty()) {
                val filteredHw = if (hardwareContext.length > 500) hardwareContext.take(500) + "..." else hardwareContext
                contextBuilder.append("\n[WORLD MODEL]:\n$filteredHw\n")
            }
            if (memoryContext.isNotEmpty()) {
                val limitedMemory = memoryContext.lines().take(5).joinToString("\n")
                contextBuilder.append("\n[RECALLED MEMORY CONTEXT]:\n$limitedMemory\n")
            }

            val augmentedPrompt = if (contextBuilder.isNotEmpty()) {
                "$trainedPrompt\n\n$contextBuilder\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
            } else {
                "$trainedPrompt\n\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
            }

            val thoughtText = "Synthesizing grounded response for ${classification.intent}."
            initialSteps.add(
                AgentThoughtStep(
                    stepIndex = initialSteps.size + 1,
                    thought = thoughtText,
                    actionName = "AI_INFERENCE",
                    observation = "Model reasoning completed."
                )
            )
            _loopState.value = _loopState.value.copy(reasoningSteps = initialSteps.toList())

            val candidateResponse = try {
                aiRouter.generateResponse(augmentedPrompt)
            } catch (e: Exception) {
                generateGroundedFallbackResponse(rawInput, e.message ?: "Engine Offline")
            }

            // 7. AUTONOMOUS VERIFICATION & REFINEMENT
            val aiResponse = if (classification.intent == UserIntent.TECHNICAL_QUESTION || classification.intent == UserIntent.HARDWARE_QUERY) {
                _loopState.value = _loopState.value.copy(
                    currentPhase = CognitiveCyclePhase.EVALUATE,
                    activeIntent = "Verification & Self-Correction Loop"
                )
                val verificationReport = verificationLoop.verifyAndRefine(rawInput, candidateResponse) { query, candidate, reflection ->
                    val refinementPrompt = "$augmentedPrompt\n\n$reflection\nXAVIER REFINED ANSWER:"
                    try {
                        aiRouter.generateResponse(refinementPrompt)
                    } catch (_: Exception) {
                        candidate
                    }
                }
                initialSteps.add(
                    AgentThoughtStep(
                        stepIndex = initialSteps.size + 1,
                        thought = "Verification Loop: Score ${(verificationReport.score * 100).toInt()}%. ${verificationReport.reflectionNotes}",
                        actionName = "VERIFICATION_LOOP",
                        observation = if (verificationReport.passed) "Verification PASSED" else "Advisory applied."
                    )
                )
                _loopState.value = _loopState.value.copy(reasoningSteps = initialSteps.toList())
                verificationReport.verifiedContent
            } else {
                candidateResponse
            }

            // 8. EVALUATE & LEARN (Autonomous Entity & Fact Extraction)
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.LEARN,
                activeIntent = "Learning & Memory Consolidation"
            )

            extractAndLearnFacts(rawInput)

            return aiResponse
        } finally {
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.IDLE,
                activeIntent = "STANDBY"
            )
        }
    }

    /**
     * Streams tokens genuinely in real time from the underlying AI router / LiteRT engine.
     * Fast-path deterministic responses and tool actions are handled instantly; neural responses stream directly.
     */
    fun executeCognitiveCycleStream(rawInput: String): Flow<String> = flow {
        val classification = intentClassifier.classify(rawInput)

        // 1. Fast-Path Deterministic Reflex Check (<5ms)
        val isFastPathCandidate = (classification.intent == UserIntent.ROBOT_ACTION && classification.isActionCommand) ||
                classification.intent == UserIntent.TELEMETRY ||
                (classification.intent == UserIntent.HARDWARE_QUERY && rawInput.lowercase().contains("pinout")) ||
                (classification.intent == UserIntent.TECHNICAL_QUESTION && (rawInput.contains("timer 0") || rawInput.contains("tmod") || rawInput.contains("tcon"))) ||
                (classification.intent == UserIntent.SMALL_TALK && (rawInput.trim().lowercase() == "xavier" || rawInput.trim().lowercase() == "hello xavier" || rawInput.trim().lowercase() == "hi"))

        if (isFastPathCandidate) {
            val reflex = fastPathReflexEngine.evaluateReflex(rawInput)
            if (reflex.matched) {
                val step = AgentThoughtStep(
                    stepIndex = 1,
                    thought = "Fast-path reflex executed in ${reflex.latencyMs}ms (${reflex.sourceSubsystem})",
                    actionName = "FAST_PATH_REFLEX",
                    observation = "Deterministic execution completed."
                )
                _loopState.value = _loopState.value.copy(
                    currentPhase = CognitiveCyclePhase.EVALUATE,
                    activeIntent = "Fast-Path Reflex Response",
                    reasoningSteps = listOf(step)
                )
                emit(reflex.response)
                _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
                return@flow
            }
        }

        // 2. Direct Action Command Execution
        val directToolRequest = if (classification.isActionCommand || classification.intent == UserIntent.TELEMETRY || classification.intent == UserIntent.VISION_REQUEST) checkDirectToolIntent(rawInput, classification) else null
        if (directToolRequest != null && toolExecutionManager != null) {
            val step = AgentThoughtStep(
                stepIndex = 1,
                thought = "Executing command action: ${directToolRequest.actionType}",
                actionName = directToolRequest.actionType,
                actionParams = directToolRequest.params,
                observation = "Action dispatched"
            )
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.ACT,
                activeIntent = "Executing Action: ${directToolRequest.actionType}",
                reasoningSteps = listOf(step)
            )
            val result = toolExecutionManager.executeTool(directToolRequest)
            _loopState.value = _loopState.value.copy(
                currentPhase = CognitiveCyclePhase.EVALUATE,
                lastExecutedTool = directToolRequest.actionType,
                reasoningSteps = listOf(step.copy(observation = result.outputMessage))
            )
            emit(result.outputMessage)
            _loopState.value = _loopState.value.copy(currentPhase = CognitiveCyclePhase.IDLE, activeIntent = "STANDBY")
            return@flow
        }

        // 3. Genuine Streaming from AI Engine
        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.REASON,
            activeIntent = "Neural Model Reasoning & Streaming",
            activeGoal = rawInput
        )

        val hardwareContext = if (classification.intent == UserIntent.HARDWARE_QUERY ||
            (classification.intent == UserIntent.TECHNICAL_QUESTION && containsSpecificHardwareIdentifier(rawInput))) {
            worldModelEngine?.getHardwareContext(rawInput) ?: ""
        } else {
            ""
        }

        val baseSystemPrompt = identityEngine.getCoreIdentityPrompt(rawInput)
        val contextBuilder = StringBuilder()
        if (hardwareContext.isNotEmpty()) {
            val filteredHw = if (hardwareContext.length > 500) hardwareContext.take(500) + "..." else hardwareContext
            contextBuilder.append("\n[WORLD MODEL]:\n$filteredHw\n")
        }

        val augmentedPrompt = if (contextBuilder.isNotEmpty()) {
            "$baseSystemPrompt\n\n$contextBuilder\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
        } else {
            "$baseSystemPrompt\n\nOPERATOR QUERY: $rawInput\nXAVIER RESPONSE:"
        }

        val tokenAccumulator = StringBuilder()
        try {
            aiRouter.streamResponse(augmentedPrompt).collect { chunk ->
                if (chunk.isNotEmpty()) {
                    tokenAccumulator.append(chunk)
                    emit(chunk)
                }
            }
        } catch (e: Exception) {
            val fallback = generateGroundedFallbackResponse(rawInput, e.message ?: "Engine Offline")
            tokenAccumulator.append(fallback)
            emit(fallback)
        }

        val fullOutput = tokenAccumulator.toString()

        // 4. Structured Tool Calls Parsing from Generated Output
        val structuredCalls = parseStructuredToolCalls(fullOutput)
        if (structuredCalls.isNotEmpty() && toolExecutionManager != null) {
            structuredCalls.forEach { req ->
                val result = toolExecutionManager.executeTool(req)
                emit("\n[TOOL EXECUTION (${req.actionType})]: ${result.outputMessage}")
            }
        }

        // 5. Extract Facts
        extractAndLearnFacts(rawInput)

        _loopState.value = _loopState.value.copy(
            currentPhase = CognitiveCyclePhase.IDLE,
            activeIntent = "STANDBY"
        )
    }

    /**
     * Parses structured tool-call directives from LLM output.
     * Pattern: call:TOOL_NAME{"param":"value"}
     */
    fun parseStructuredToolCalls(text: String): List<ActionRequest> {
        val toolCallRegex = Regex("""(?i)call:([A-Za-z0-9_]+)\s*\{([^}]*)\}""")
        val requests = mutableListOf<ActionRequest>()

        toolCallRegex.findAll(text).forEach { match ->
            val toolName = match.groupValues[1].uppercase()
            val paramBody = match.groupValues[2].trim()
            val params = mutableMapOf<String, String>()

            if (paramBody.isNotEmpty()) {
                val kvRegex = Regex(""""?([A-Za-z0-9_]+)"?\s*:\s*"?([^",}]+)"?""")
                kvRegex.findAll(paramBody).forEach { kv ->
                    params[kv.groupValues[1].trim()] = kv.groupValues[2].trim()
                }
            }

            // CRITICAL SECURITY RULE: Model-generated tool calls NEVER authorize themselves!
            // isConfirmedByUser is explicitly false for any model-generated call.
            val schema = capabilityRegistry?.getToolSchema(toolName)
            if (capabilityRegistry == null || (schema != null && schema.isAvailable)) {
                requests.add(ActionRequest(actionType = toolName, params = params, isConfirmedByUser = false))
            }
        }

        return requests
    }

    private fun generateGroundedFallbackResponse(rawInput: String, errorReason: String): String {
        return "XAVIER Intelligence Diagnostic: Neural inference model is offline or unavailable.\n\n" +
                "Query: '$rawInput'\n" +
                "Status: $errorReason\n\n" +
                "Action Required: Navigate to AI Hub to load an on-device model (e.g. Gemma 4 E2B / Qwen), connect to the laptop MA_BACKEND Ollama server, or enable cloud provider in Settings."
    }

    private fun containsSpecificHardwareIdentifier(input: String): Boolean {
        val lower = input.lowercase()
        val identifiers = listOf("esp32", "hc-sr04", "tb6612", "mpu6050", "n20", "pinout", "wiring", "gpio")
        return identifiers.any { lower.contains(it) }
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

    private fun checkDirectToolIntent(input: String, classification: IntentClassificationResult? = null): ActionRequest? {
        val clean = input.trim()

        if (classification != null && !classification.isActionCommand) {
            return null
        }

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
