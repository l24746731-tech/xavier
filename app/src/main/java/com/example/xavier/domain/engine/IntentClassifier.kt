package com.example.xavier.domain.engine

/**
 * Standardized intent taxonomy for XAVIER Autonomous AI Companion.
 */
enum class UserIntent {
    GENERAL_KNOWLEDGE,
    TECHNICAL_QUESTION,
    HARDWARE_QUERY,
    ROBOT_ACTION,
    PC_ACTION,
    WEB_RESEARCH,
    VISION_REQUEST,
    TELEMETRY,
    SMALL_TALK,
    MEMORY_OPERATION
}

/**
 * Encapsulates the intent classification outcome.
 *
 * @property intent Primary high-level intent category
 * @property isActionCommand True ONLY if the prompt is an imperative action directive (e.g. "HALT", "MOVE FORWARD").
 *                           False for inquiries/questions about actions (e.g. "What is an emergency stop?").
 * @property confidence Classification confidence between 0.0 and 1.0
 * @property extractedTarget Entity target (e.g. "ESP32", "vision", "Chrome")
 * @property parameters Extracted action parameters
 * @property rawQuery Normalized query string
 */
data class IntentClassificationResult(
    val intent: UserIntent,
    val isActionCommand: Boolean,
    val confidence: Float = 0.95f,
    val extractedTarget: String? = null,
    val parameters: Map<String, String> = emptyMap(),
    val rawQuery: String
)

/**
 * Dedicated Intent Classifier for XAVIER Intelligence Engine 2.0.
 * Decouples action commands from conceptual/informational questions.
 */
class IntentClassifier {

    private val inquiryPattern = Regex(
        """(?i)^(what|why|how|who|where|when|explain|describe|tell\s+me\s+about|meaning\s+of|definition\s+of|can\s+you\s+explain)\b"""
    )

    private val inquiryPhrases = listOf(
        "what is", "what are", "how does", "how do", "how to", "why is", "why do",
        "tell me about", "explain the", "meaning of", "definition of", "concept of",
        "difference between", "can you tell me", "what does"
    )

    /**
     * Evaluates the raw input string and produces a structured [IntentClassificationResult].
     */
    fun classify(rawInput: String): IntentClassificationResult {
        val query = rawInput.trim()
        val lower = query.lowercase()

        val isQuestion = lower.endsWith("?") ||
                inquiryPattern.containsMatchIn(lower) ||
                inquiryPhrases.any { lower.contains(it) }

        // 1. SMALL_TALK (Instant greetings and conversational rapport)
        if (isSmallTalk(lower)) {
            return IntentClassificationResult(
                intent = UserIntent.SMALL_TALK,
                isActionCommand = false,
                confidence = 0.98f,
                rawQuery = query
            )
        }

        // 2. TELEMETRY (Robot & sensor diagnostics)
        if (isTelemetry(lower)) {
            val isImperative = lower.startsWith("check ") || lower.startsWith("get ") || lower == "telemetry" || lower == "robot status"
            return IntentClassificationResult(
                intent = UserIntent.TELEMETRY,
                isActionCommand = isImperative && !isQuestion,
                confidence = 0.95f,
                extractedTarget = "GET_ROBOT_STATUS",
                rawQuery = query
            )
        }

        // 3. MEMORY OPERATIONS (Explicit storage, retrieval, preference statements)
        val memoryResult = checkMemoryIntent(lower, query, isQuestion)
        if (memoryResult != null) return memoryResult

        // 4. HARDWARE PINOUT / WIRING QUERIES (Dedicated physical spec lookups)
        val hardwareResult = checkHardwareQueryIntent(lower, query)
        if (hardwareResult != null) return hardwareResult

        // 5. ROBOT PHYSICAL ACTIONS & SAFETY (Imperative vs Question)
        val robotActionResult = checkRobotActionIntent(lower, query, isQuestion)
        if (robotActionResult != null) return robotActionResult

        // 6. VISION & TRACKING REQUESTS
        val visionResult = checkVisionIntent(lower, query, isQuestion)
        if (visionResult != null) return visionResult

        // 7. PC AUTOMATION COMMANDS
        val pcResult = checkPcIntent(lower, query, isQuestion)
        if (pcResult != null) return pcResult

        // 8. WEB SEARCH / ONLINE RESEARCH
        val webResult = checkWebResearchIntent(lower, query)
        if (webResult != null) return webResult

        // 9. TECHNICAL QUESTIONS (Microcontrollers, programming, electronics, formulas)
        if (isTechnicalQuestion(lower)) {
            return IntentClassificationResult(
                intent = UserIntent.TECHNICAL_QUESTION,
                isActionCommand = false,
                confidence = 0.90f,
                rawQuery = query
            )
        }

        // 10. GENERAL KNOWLEDGE (Default fallback for conceptual, abstract, or domain inquiries)
        return IntentClassificationResult(
            intent = UserIntent.GENERAL_KNOWLEDGE,
            isActionCommand = false,
            confidence = 0.85f,
            rawQuery = query
        )
    }

    private fun isSmallTalk(lower: String): Boolean {
        val wordCount = lower.split(Regex("""\s+""")).count { it.isNotBlank() }
        if (lower == "xavier" || lower == "jarvis") return true

        if (wordCount <= 4 && Regex("""\b(hi|hello|hey|greetings|howdy|good\s+(morning|afternoon|evening))\b""").containsMatchIn(lower)) {
            return true
        }

        return lower == "who are you" || lower == "what are you" || lower == "how are you" ||
                lower == "thank you" || lower == "thanks" || lower == "what is your name"
    }

    private fun isTelemetry(lower: String): Boolean {
        return lower == "robot status" || lower == "check robot" || lower == "check robot status" ||
                lower == "get robot status" || lower == "telemetry" || lower == "battery level" ||
                lower == "battery percentage" || lower == "sensor distance" || lower == "robot telemetry" ||
                lower == "status report"
    }

    private fun checkMemoryIntent(lower: String, query: String, isQuestion: Boolean): IntentClassificationResult? {
        val triggers = listOf("remember that", "remember this", "remind me to", "save memory", "forget that", "delete memory")
        val statementTriggers = listOf("my name is", "call me", "i prefer", "i like")

        if (triggers.any { lower.contains(it) } || statementTriggers.any { lower.contains(it) }) {
            return IntentClassificationResult(
                intent = UserIntent.MEMORY_OPERATION,
                isActionCommand = !isQuestion,
                confidence = 0.92f,
                rawQuery = query
            )
        }

        if (lower.contains("what do you remember") || lower.contains("search memory") || lower.contains("list memories")) {
            return IntentClassificationResult(
                intent = UserIntent.MEMORY_OPERATION,
                isActionCommand = false,
                confidence = 0.90f,
                rawQuery = query
            )
        }

        return null
    }

    private fun checkHardwareQueryIntent(lower: String, query: String): IntentClassificationResult? {
        val isHardwareInquiry = lower.contains("pinout") || lower.contains("wiring") ||
                lower.contains("pin diagram") || lower.contains("pin mapping") ||
                (lower.contains("pins") && (lower.contains("esp32") || lower.contains("sensor") || lower.contains("hc-sr04") || lower.contains("tb6612") || lower.contains("mpu6050")))

        if (isHardwareInquiry) {
            val component = when {
                lower.contains("hc-sr04") || lower.contains("sonar") || lower.contains("ultrasonic") -> "HC-SR04"
                lower.contains("tb6612") || lower.contains("motor driver") -> "TB6612FNG"
                lower.contains("mpu6050") || lower.contains("imu") -> "MPU6050"
                else -> "ESP32"
            }
            return IntentClassificationResult(
                intent = UserIntent.HARDWARE_QUERY,
                isActionCommand = false,
                confidence = 0.95f,
                extractedTarget = component,
                parameters = mapOf("component" to component),
                rawQuery = query
            )
        }
        return null
    }

    private fun checkRobotActionIntent(lower: String, query: String, isQuestion: Boolean): IntentClassificationResult? {
        // Crucial safety rule: Questions about emergency stop (e.g. "What is an emergency stop?")
        // must NEVER be flagged as action commands!
        val isEmergencyStopKeyword = lower == "emergency stop" || lower == "halt" || lower == "e-stop" || lower == "stop motors"

        if (isEmergencyStopKeyword && !isQuestion) {
            return IntentClassificationResult(
                intent = UserIntent.ROBOT_ACTION,
                isActionCommand = true,
                confidence = 0.99f,
                extractedTarget = "EMERGENCY_STOP",
                rawQuery = query
            )
        }

        if (lower.contains("emergency stop") && isQuestion) {
            return IntentClassificationResult(
                intent = UserIntent.TECHNICAL_QUESTION,
                isActionCommand = false,
                confidence = 0.92f,
                rawQuery = query
            )
        }

        // Locomotion directives
        val isLocomotionCommand = lower.startsWith("move ") || lower.startsWith("drive ") ||
                lower == "turn left" || lower == "turn right" || lower == "forward" || lower == "backward"

        if (isLocomotionCommand && !isQuestion) {
            return IntentClassificationResult(
                intent = UserIntent.ROBOT_ACTION,
                isActionCommand = true,
                confidence = 0.90f,
                extractedTarget = "ROBOT_MOVE",
                rawQuery = query
            )
        }

        return null
    }

    private fun checkVisionIntent(lower: String, query: String, isQuestion: Boolean): IntentClassificationResult? {
        if (lower.contains("open vision") || lower.contains("go to vision") || lower == "vision") {
            return IntentClassificationResult(
                intent = UserIntent.VISION_REQUEST,
                isActionCommand = true,
                confidence = 0.95f,
                extractedTarget = "vision",
                parameters = mapOf("route" to "vision"),
                rawQuery = query
            )
        }

        if (lower.contains("stop tracking") && !isQuestion) {
            return IntentClassificationResult(
                intent = UserIntent.VISION_REQUEST,
                isActionCommand = true,
                confidence = 0.95f,
                extractedTarget = "STOP_OBJECT_TRACKING",
                rawQuery = query
            )
        }

        if ((lower.contains("start tracking") || lower.startsWith("track ")) && !isQuestion) {
            val target = lower.removePrefix("start tracking").removePrefix("track").trim().ifEmpty { "target" }
            return IntentClassificationResult(
                intent = UserIntent.VISION_REQUEST,
                isActionCommand = true,
                confidence = 0.95f,
                extractedTarget = target,
                parameters = mapOf("targetLabel" to target),
                rawQuery = query
            )
        }

        if ((lower.contains("scan camera") || lower.contains("scan with camera")) && !isQuestion) {
            return IntentClassificationResult(
                intent = UserIntent.VISION_REQUEST,
                isActionCommand = true,
                confidence = 0.95f,
                extractedTarget = "START_VISION_SCAN",
                rawQuery = query
            )
        }

        return null
    }

    private fun checkPcIntent(lower: String, query: String, isQuestion: Boolean): IntentClassificationResult? {
        val pcApps = listOf("chrome", "notepad", "calculator", "terminal", "cmd", "vscode", "vs code", "spotify", "discord")
        val isAppLaunch = (lower.startsWith("open ") || lower.startsWith("launch ")) && pcApps.any { lower.contains(it) }
        val isSystemAction = lower.contains("screenshot") || lower.contains("mute volume") || lower.contains("unmute volume")

        if ((isAppLaunch || isSystemAction) && !isQuestion) {
            val app = pcApps.firstOrNull { lower.contains(it) } ?: "system"
            return IntentClassificationResult(
                intent = UserIntent.PC_ACTION,
                isActionCommand = true,
                confidence = 0.90f,
                extractedTarget = app,
                parameters = mapOf("target" to app),
                rawQuery = query
            )
        }

        return null
    }

    private fun checkWebResearchIntent(lower: String, query: String): IntentClassificationResult? {
        val webTriggers = listOf("search web for", "search online for", "search for", "look up online", "web search", "google for", "latest news on")
        if (webTriggers.any { lower.contains(it) }) {
            val queryParam = webTriggers.fold(lower) { acc, trigger -> acc.replace(trigger, "") }.trim()
            return IntentClassificationResult(
                intent = UserIntent.WEB_RESEARCH,
                isActionCommand = false,
                confidence = 0.90f,
                parameters = mapOf("searchQuery" to queryParam),
                rawQuery = query
            )
        }
        return null
    }

    private fun isTechnicalQuestion(lower: String): Boolean {
        val techTerms = listOf(
            "8051", "timer 0", "tmod", "tcon", "sfr", "crystal", "machine cycle",
            "microcontroller", "pid", "pwm", "baud", "uart", "i2c", "spi", "gpio",
            "c code", "assembly", "circuit", "register", "kinematics", "voltage divider"
        )
        return techTerms.any { lower.contains(it) }
    }
}
