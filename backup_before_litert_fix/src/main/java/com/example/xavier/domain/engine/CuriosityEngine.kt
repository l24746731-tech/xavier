package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class InitiativeLevel {
    OFF,
    LOW,
    NORMAL,
    HIGH
}

data class FeatureSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val featureName: String,
    val capabilityGap: String,
    val userBenefit: String,
    val technicalExplanation: String,
    val dependencies: List<String>,
    val complexity: String, // "LOW", "MEDIUM", "HIGH"
    val risks: String,
    val implementationPlan: List<String>,
    val isDraftBacklogItem: Boolean = true
)

data class KnowledgeGap(
    val missingContextType: String,
    val contextualQuestion: String,
    val relatedDomain: String = "GENERAL"
)

/**
 * XAVIER Curiosity & Initiative Engine.
 * Proactively identifies knowledge gaps during user interaction and discovers
 * high-value capability enhancements across the robotics, vision, and AI platform.
 */
class CuriosityEngine(
    private val capabilityRegistry: CapabilityRegistry
) {
    private val _initiativeLevel = MutableStateFlow(InitiativeLevel.NORMAL)
    val initiativeLevel: StateFlow<InitiativeLevel> = _initiativeLevel.asStateFlow()

    private val _activeSuggestions = MutableStateFlow<List<FeatureSuggestion>>(emptyList())
    val activeSuggestions: StateFlow<List<FeatureSuggestion>> = _activeSuggestions.asStateFlow()

    fun setInitiativeLevel(level: InitiativeLevel) {
        _initiativeLevel.value = level
    }

    /**
     * Inspects current prompt and context to identify meaningful knowledge gaps.
     */
    fun evaluateKnowledgeGaps(prompt: String, activeContext: String): KnowledgeGap? {
        if (_initiativeLevel.value == InitiativeLevel.OFF) return null

        val lowerPrompt = prompt.lowercase()

        // 1. Robotics Sensor or Hardware query lacking pin specification
        if ((lowerPrompt.contains("sonar") || lowerPrompt.contains("ultrasonic") || lowerPrompt.contains("sensor")) &&
            !activeContext.contains("gpio", ignoreCase = true) && !lowerPrompt.contains("pin")
        ) {
            return KnowledgeGap(
                missingContextType = "HARDWARE_PINOUT_SPECIFICATION",
                contextualQuestion = "Are we using the standard GPIO 4 (Trig) and GPIO 5 (Echo) pin configuration for this sensor, Commander?",
                relatedDomain = "ROBOTICS_HARDWARE"
            )
        }

        // 2. Tracking command without target
        if (lowerPrompt.contains("track") && !lowerPrompt.contains("object") && !lowerPrompt.contains("esp32") && !lowerPrompt.contains("sensor")) {
            return KnowledgeGap(
                missingContextType = "TARGET_OBJECT_LABEL",
                contextualQuestion = "Continuous tracking is online, but which hardware component should I lock focus on?",
                relatedDomain = "COMPUTER_VISION"
            )
        }

        // 3. Project note without project title
        if (lowerPrompt.contains("remember this") && !activeContext.contains("project", ignoreCase = true)) {
            return KnowledgeGap(
                missingContextType = "PROJECT_CONTEXT",
                contextualQuestion = "Would you like me to associate this fact with your Mobile Robot project or general engineering memory?",
                relatedDomain = "MEMORY_MANAGEMENT"
            )
        }

        // 4. Undefined task criteria
        if (lowerPrompt.contains("task") && (lowerPrompt.contains("create") || lowerPrompt.contains("add")) &&
            !lowerPrompt.contains("test") && !lowerPrompt.contains("done")
        ) {
            if (_initiativeLevel.value == InitiativeLevel.HIGH || _initiativeLevel.value == InitiativeLevel.NORMAL) {
                return KnowledgeGap(
                    missingContextType = "TASK_COMPLETION_CRITERIA",
                    contextualQuestion = "Shall I define concrete completion verification criteria for this new task?",
                    relatedDomain = "AUTONOMOUS_PLANNING"
                )
            }
        }

        return null
    }

    /**
     * Discovers genuine architecture improvements and produces structured backlog proposals.
     */
    fun discoverFeatures() {
        if (_initiativeLevel.value == InitiativeLevel.OFF || _initiativeLevel.value == InitiativeLevel.LOW) return

        val tools = capabilityRegistry.getAvailableTools()
        val suggestions = mutableListOf<FeatureSuggestion>()

        // Suggestion 1: Real-time Audio Wake-Word Engine
        if (tools.none { it.toolId == "WAKE_WORD" }) {
            suggestions.add(
                FeatureSuggestion(
                    featureName = "On-Device Offline Wake Word Detection",
                    capabilityGap = "Hands-free voice interaction currently requires tapping the mic button.",
                    userBenefit = "Enables natural conversational wake up ('Hey XAVIER') when working on physical hardware breadboards.",
                    technicalExplanation = "Lightweight on-device acoustic keyword spotter using Porcupine or ONNX wake model running on low-power audio thread.",
                    dependencies = listOf("RECORD_AUDIO permission", "Keyword spotting DSP library"),
                    complexity = "MEDIUM",
                    risks = "Battery consumption if active continuously without audio gating. Mitigate with energy duty cycling.",
                    implementationPlan = listOf(
                        "1. Configure low-overhead circular audio buffer",
                        "2. Train acoustic model for 'Hey Xavier'",
                        "3. Integrate with AndroidVoiceController speech recognition loop"
                    )
                )
            )
        }

        // Suggestion 2: Bluetooth LE Telemetry Gateway for ESP32
        if (tools.none { it.toolId == "BLE_TELEMETRY" }) {
            suggestions.add(
                FeatureSuggestion(
                    featureName = "BLE High-Frequency Telemetry Pipeline",
                    capabilityGap = "Current robot link relies primarily on Wi-Fi sockets which may have hotspot dependency.",
                    userBenefit = "Instant pairing and low-latency motor control even in field environments without a local Wi-Fi router.",
                    technicalExplanation = "Nordic UART Service (NUS) GATT client on Android transmitting 20Hz telemetry packets (IMU, battery, encoder).",
                    dependencies = listOf("BLUETOOTH_CONNECT permission", "BLE GATT Client Architecture"),
                    complexity = "MEDIUM",
                    risks = "Throughput limited compared to Wi-Fi. Reserved for low-bandwidth telemetry and emergency halt.",
                    implementationPlan = listOf(
                        "1. Implement BLE Scanner and GATT callback handler",
                        "2. Define binary command packet structure",
                        "3. Wire into CentralRobotCommandPipeline as redundant safety channel"
                    )
                )
            )
        }

        _activeSuggestions.value = suggestions
    }
}
