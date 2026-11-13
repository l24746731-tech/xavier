package com.example.xavier.domain.engine

import com.example.xavier.data.local.CognitiveMemoryDao
import com.example.xavier.data.models.CognitiveMemoryEntity
import com.example.xavier.data.models.MemoryLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An expert few-shot reasoning demonstration used for in-context model training.
 */
data class ReasoningExemplar(
    val id: String,
    val topic: String,
    val userQuery: String,
    val chainOfThought: String,
    val groundTruthResponse: String,
    val keywords: List<String>
)

/**
 * On-Device In-Context Training & Continuous Learning Engine.
 * Dynamically distills expert reasoning trajectories into the model's active context window,
 * training the model in-context for superior logical deduction, code synthesis, and robotics kinematics.
 *
 * @author XAVIER Autonomous AI Team
 */
class InContextTrainingEngine(
    private val cognitiveMemoryDao: CognitiveMemoryDao? = null
) {
    private val _trainedExemplarCount = MutableStateFlow(0)
    val trainedExemplarCount: StateFlow<Int> = _trainedExemplarCount.asStateFlow()

    companion object {
        val CORE_EXEMPLARS = listOf(
            ReasoningExemplar(
                id = "mcu-8051-timer",
                topic = "8051 Microcontroller Timer Architecture",
                userQuery = "Calculate delay for 8051 Timer 0 in Mode 1 for 10ms with 11.0592 MHz crystal",
                chainOfThought = "1. Crystal frequency = 11.0592 MHz. 2. 8051 divides crystal by 12: Machine Cycle = 12 / 11.0592 MHz = 1.085 µs. 3. Number of counts for 10ms = 10,000 µs / 1.085069 µs = 9216 counts. 4. Mode 1 is 16-bit timer (max 65536 counts). 5. Initial register load value = 65536 - 9216 = 56320 (0xDC00). 6. TH0 = 0xDC, TL0 = 0x00.",
                groundTruthResponse = "For 10ms delay at 11.0592 MHz in Mode 1 (16-bit):\n- Machine Cycle: 1.085 µs\n- Count: 9,216 counts (10ms / 1.085µs)\n- Initial Value: 65536 - 9216 = 56,320 = 0xDC00\n- Load: TH0 = 0xDC, TL0 = 0x00\n- Start: SETB TR0; Poll: JNB TF0, $; Stop: CLR TR0; Clear: CLR TF0.",
                keywords = listOf("8051", "timer", "delay", "crystal", "mode 1", "tmod", "th0", "tl0")
            ),
            ReasoningExemplar(
                id = "robotics-esp32-kinematics",
                topic = "ESP32 Motor Control & Ultrasonic Collision Prevention",
                userQuery = "How to implement reactive obstacle avoidance on ESP32 robot with HC-SR04?",
                chainOfThought = "1. Sonar sensor reading has acoustic noise; must apply median filter over 5 samples. 2. Safety constraint: Stop threshold is 12cm, turn threshold is 25cm. 3. Motor driver TB6612FNG requires PWM duty cycle for speed control. 4. When distance < 12cm, emergency brake (IN1=0, IN2=0, PWM=0). 5. When 12cm <= distance < 25cm, slow down and rotate in place.",
                groundTruthResponse = "Reactive Collision Prevention Architecture:\n1. Sonar Sampling: Measure distance every 50ms using 10µs trigger pulse on GPIO5; read echo on GPIO18 through 5V->3.3V divider.\n2. Digital Filtering: Apply 5-sample sliding median filter to reject false acoustic spikes.\n3. Safety Bounds:\n   - Distance < 12cm: Immediate Motor Brake (STBY=HIGH, IN1=0, IN2=0, PWM=0)\n   - 12cm <= Distance < 25cm: Spin Left/Right at 40% speed\n   - Distance >= 25cm: Cruise forward at cruise speed (max 70% clamped).",
                keywords = listOf("esp32", "obstacle", "avoidance", "ultrasonic", "hc-sr04", "motor", "tb6612", "collision")
            ),
            ReasoningExemplar(
                id = "logic-deduction-compound",
                topic = "Compound Multi-Step Logical Deduction",
                userQuery = "If sensor reading is 18cm and motor speed is 0.8, what actions must be taken?",
                chainOfThought = "1. Current speed = 0.8 (80%). Current distance = 18cm. 2. 18cm is below the safe cruise threshold (25cm) but above emergency halt (12cm). 3. Operating at 0.8 at 18cm distance provides insufficient stopping distance at 0.5 m/s. 4. Mandatory action: Decelerate immediately to 0.35, scan left/right, and prepare alternate heading.",
                groundTruthResponse = "Decision Matrix Evaluation:\n- Condition: Distance = 18cm (< 25cm caution boundary), Speed = 0.8 (exceeds caution limit).\n- Action Plan:\n  1. Throttle Reduction: Clamp linear speed from 0.8 -> 0.35 immediately.\n  2. Sonar Verification: Confirm reading stability with next 2 telemetry packets.\n  3. Path Deviation: Prepare 30° heading deflection to clear the approaching obstacle safely.",
                keywords = listOf("sensor", "speed", "logic", "action", "decelerate", "threshold", "decision")
            )
        )
    }

    init {
        _trainedExemplarCount.value = CORE_EXEMPLARS.size
    }

    /**
     * Retrieves the most semantically relevant reasoning exemplars for the given query.
     */
    fun retrieveExemplars(query: String, maxCount: Int = 1): List<ReasoningExemplar> {
        val lowerQuery = query.lowercase()

        return CORE_EXEMPLARS
            .map { exemplar ->
                val matchScore = exemplar.keywords.count { keyword -> lowerQuery.contains(keyword) }
                Pair(exemplar, matchScore)
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(maxCount)
            .map { it.first }
    }

    /**
     * Augments a prompt with expert few-shot reasoning demonstrations (In-Context Training).
     */
    fun augmentWithInContextTraining(systemPrompt: String, userQuery: String): String {
        val exemplars = retrieveExemplars(userQuery, maxCount = 1)
        if (exemplars.isEmpty()) return systemPrompt

        val sb = StringBuilder(systemPrompt)
        sb.append("\n\n=== IN-CONTEXT EXPERT REASONING DEMONSTRATIONS (ON-DEVICE TRAINING) ===\n")
        exemplars.forEach { ex ->
            sb.append("DEMONSTRATION TOPIC: ${ex.topic}\n")
            sb.append("EXAMPLE OPERATOR QUERY: ${ex.userQuery}\n")
            sb.append("XAVIER THOUGHT PROCESS: ${ex.chainOfThought}\n")
            sb.append("XAVIER VERIFIED ANSWER: ${ex.groundTruthResponse}\n\n")
        }
        sb.append("Follow the same rigorous chain of thought and exact mathematical/pinout precision for the following query.")
        return sb.toString()
    }

    /**
     * Reinforces model learning by consolidating positive / corrected user feedback into cognitive memory.
     */
    suspend fun recordFeedback(query: String, response: String, isPositive: Boolean, correction: String? = null) {
        if (isPositive) {
            cognitiveMemoryDao?.insertMemory(
                CognitiveMemoryEntity(
                    layerType = MemoryLayer.EPISODIC,
                    key = "VERIFIED_REASONING_${query.take(20).trim()}",
                    value = "Query: $query -> Verified Answer: ${response.take(150)}",
                    source = "REINFORCEMENT_FEEDBACK_POSITIVE"
                )
            )
        } else if (correction != null) {
            cognitiveMemoryDao?.insertMemory(
                CognitiveMemoryEntity(
                    layerType = MemoryLayer.SEMANTIC,
                    key = "CORRECTION_${query.take(20).trim()}",
                    value = "Pitfall avoided for '$query': Correction = $correction",
                    source = "REINFORCEMENT_FEEDBACK_CORRECTION"
                )
            )
        }
    }
}

