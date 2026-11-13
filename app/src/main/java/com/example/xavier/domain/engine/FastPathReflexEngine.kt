package com.example.xavier.domain.engine

import kotlin.system.measureTimeMillis

/**
 * Result of a Fast-Path Reflex query execution.
 */
data class ReflexResult(
    val matched: Boolean,
    val response: String,
    val latencyMs: Long,
    val sourceSubsystem: String,
    val confidence: Float = 1.0f
)

/**
 * High-Speed Reflex & Fast-Path Inference Accelerator.
 * Provides deterministic sub-5ms responses for hardware pinouts, microcontroller calculations,
 * robot telemetry, and critical navigation commands, eliminating cold-start LLM delays.
 *
 * @author XAVIER Autonomous AI Team
 */
class FastPathReflexEngine(
    private val worldModelEngine: WorldModelEngine? = null,
    private val robotCommandPipeline: CentralRobotCommandPipeline? = null
) {

    /**
     * Attempts to resolve the query via sub-millisecond deterministic evaluation.
     * Returns a [ReflexResult] indicating whether a high-confidence match was handled.
     */
    fun evaluateReflex(rawQuery: String): ReflexResult {
        var resultText: String? = null
        var subsystem = "UNKNOWN"

        val latency = measureTimeMillis {
            val query = rawQuery.lowercase().trim()

            val isQuestion = query.endsWith("?") ||
                    query.startsWith("what") || query.startsWith("how") ||
                    query.startsWith("why") || query.startsWith("explain") ||
                    query.startsWith("describe") || query.startsWith("tell me") ||
                    query.contains("meaning of") || query.contains("definition of")

            // 1. Emergency Stop Reflex (Priority 0 - Action Commands Only; Never triggers on questions)
            if (!isQuestion && (query == "emergency stop" || query == "halt" || query == "e-stop" || query == "stop motors")) {
                robotCommandPipeline?.emergencyStop()
                resultText = "⚡ [EMERGENCY STOP ENGAGED] All robot motor actuators disarmed. Central pipeline disengaged immediately."
                subsystem = "ROBOT_SAFETY_REFLEX"
            }
            // 2. Hardware Pinout & Wiring Reflex (Strictly for wiring & pinout inquiries)
            else if (query.contains("pinout") || query.contains("wiring") || query.contains("pin diagram") || query.contains("pin mapping") ||
                (query.contains("pins") && (query.contains("esp32") || query.contains("sensor") || query.contains("hc-sr04") || query.contains("tb6612") || query.contains("mpu6050")))) {
                resultText = evaluateHardwareReflex(query)
                if (resultText != null) subsystem = "WORLD_MODEL_HARDWARE_REFLEX"
            }
            // 3. Microcontroller / 8051 SFR & Timer Calculations
            else if (query.contains("8051") || query.contains("tmod") || query.contains("tcon") || query.contains("sfr")) {
                resultText = evaluateMcuReflex(query)
                if (resultText != null) subsystem = "MCU_CALCULATOR_REFLEX"
            }
            // 4. Robot Telemetry & Battery Reflex
            else if (query == "robot status" || query == "check robot" || query == "telemetry") {
                val status = robotCommandPipeline?.pipelineStatus?.value
                resultText = if (status != null) {
                    """
                    === XAVIER ROBOT PLATFORM TELEMETRY ===
                    - Pipeline Mode: ${status.activeMode}
                    - Armed State: ${if (status.isArmed) "ARMED" else "DISARMED"}
                    - E-Stop Engaged: ${status.isEmergencyStopped}
                    - Active Linear Speed: ${status.activeLinearSpeed} m/s
                    - Max Speed Multiplier: ${status.maxSpeedMultiplier}x
                    - Safety Status: ${status.safetyStatusText}
                    """.trimIndent()
                } else {
                    "=== XAVIER ROBOT TELEMETRY ===\n- Status: Standby / Simulator Mode Active\n- Communication Bus: OkHttp WebSocket Ready\n- Watchdog: 1500ms Active"
                }
                subsystem = "ROBOT_TELEMETRY_REFLEX"
            }
            // 5. Common Conversational Reflex (Instant Greetings with word-boundary match and max 4 tokens)
            else if (query == "xavier" || (query.split(Regex("\\s+")).count { it.isNotBlank() } <= 4 && Regex("""\b(hi|hello|hey|greetings)\b""").containsMatchIn(query))) {
                resultText = "Greetings Commander! XAVIER Autonomous Intelligence Core is fully operational, running local high-speed inference."
                subsystem = "CONVERSATIONAL_REFLEX"
            }
        }

        return if (resultText != null) {
            ReflexResult(
                matched = true,
                response = resultText,
                latencyMs = latency,
                sourceSubsystem = subsystem,
                confidence = 0.99f
            )
        } else {
            ReflexResult(
                matched = false,
                response = "",
                latencyMs = latency,
                sourceSubsystem = "NONE",
                confidence = 0.0f
            )
        }
    }

    private fun evaluateHardwareReflex(query: String): String? {
        return when {
            query.contains("esp32") -> {
                """
                === ESP32 XAVIER PINOUT MATRIX ===
                - MCU: ESP32-WROOM-32D (Dual Xtensa LX6 @ 240MHz)
                - TB6612FNG Motors: PWM1=GPIO25, PWM2=GPIO26, IN1=GPIO27, IN2=GPIO14
                - HC-SR04 Ultrasonic: TRIG=GPIO5, ECHO=GPIO18 (requires 5V to 3.3V voltage divider)
                - MPU6050 6-Axis IMU: SDA=GPIO21, SCL=GPIO22 (I2C 400kHz)
                - Head Servos: Pitch=GPIO13, Lift=GPIO12
                - Supply Rail: 7.4V 2S LiPo -> LM2596 5V Buck -> AMS1117 3.3V LDO
                """.trimIndent()
            }
            query.contains("hc-sr04") || query.contains("ultrasonic") || query.contains("sonar") -> {
                """
                === HC-SR04 ULTRASONIC SENSOR SPECIFICATION ===
                - Working Voltage: 5.0V DC
                - Working Current: 15mA
                - Ranging Distance: 2cm to 400cm (Accuracy: ±3mm)
                - Trigger Input: 10µs TTL pulse on TRIG (ESP32 GPIO5)
                - Echo Output: Pulse width proportional to distance on ECHO (ESP32 GPIO18)
                - Formula: Distance (cm) = (Echo Time (µs) × 0.0343) / 2
                - Guard Threshold: Forward motion auto-halt at <12cm
                """.trimIndent()
            }
            query.contains("tb6612") || query.contains("motor driver") -> {
                """
                === TB6612FNG DUAL MOTOR DRIVER PINOUT ===
                - Motor Supply (VM): 6V - 12V (N20 6V geared motors connected)
                - Logic Supply (VCC): 3.3V - 5V
                - Output Current: 1.2A continuous per channel (3.2A peak)
                - Motor A (Left): PWMA=GPIO25, AIN1=GPIO27, AIN2=GPIO14
                - Motor B (Right): PWMB=GPIO26, BIN1=GPIO32, BIN2=GPIO33
                - Standby (STBY): GPIO4 (Active HIGH to enable H-bridges)
                """.trimIndent()
            }
            query.contains("mpu6050") || query.contains("imu") -> {
                """
                === MPU6050 6-AXIS IMU (ACCEL + GYRO) ===
                - Interface: I2C (Address: 0x68 when AD0=GND)
                - Wiring: VCC=3.3V, GND=GND, SDA=GPIO21, SCL=GPIO22
                - Accelerometer Range: ±2g, ±4g, ±8g, ±16g
                - Gyroscope Range: ±250, ±500, ±1000, ±2000 °/s
                - Safety Pipeline Guard: E-Stop automatically disengages if tilt pitch/roll > 40°
                """.trimIndent()
            }
            else -> worldModelEngine?.getHardwareContext(query)?.takeIf { it.isNotBlank() }
        }
    }

    private fun evaluateMcuReflex(query: String): String? {
        return when {
            query.contains("timer 0") || query.contains("timer0") || (query.contains("8051") && query.contains("timer")) -> {
                """
                === 8051 TIMER 0 CONFIGURATION GUIDE ===
                - Register TMOD: Gate | C/T | M1 | M0 | Gate | C/T | M1 | M0
                  (Upper nibble: Timer 1, Lower nibble: Timer 0)
                - Mode 0: 13-bit Timer (M1=0, M0=0)
                - Mode 1: 16-bit Timer (M1=0, M0=1) -> Values: TH0 & TL0 (0000H to FFFFH)
                - Mode 2: 8-bit Auto-Reload (M1=1, M0=0) -> TL0 reloads from TH0 on overflow
                - Mode 3: Split Timer (M1=1, M0=1)

                * Delay Calculation (11.0592 MHz Crystal):
                  Machine Cycle = 12 / 11.0592 MHz = 1.085 µs
                  Count = (Target Delay / 1.085 µs)
                  Initial Register Value = 65536 - Count
                """.trimIndent()
            }
            query.contains("tmod") -> {
                """
                === 8051 TMOD REGISTER (ADDRESS 89H, NOT BIT ADDRESSABLE) ===
                - Bit 7: GATE (Timer 1 external INT1 gating)
                - Bit 6: C/T (Timer 1: 0=Internal Timer, 1=External Counter pin T1)
                - Bit 5-4: M1, M0 (Timer 1 Mode Select: 00=13bit, 01=16bit, 10=Auto-Reload, 11=Split)
                - Bit 3: GATE (Timer 0 external INT0 gating)
                - Bit 2: C/T (Timer 0: 0=Internal Timer, 1=External Counter pin T0)
                - Bit 1-0: M1, M0 (Timer 0 Mode Select)
                """.trimIndent()
            }
            query.contains("tcon") -> {
                """
                === 8051 TCON REGISTER (ADDRESS 88H, BIT ADDRESSABLE) ===
                - TF1 (Bit 7): Timer 1 Overflow Flag
                - TR1 (Bit 6): Timer 1 Run Control (1=Start, 0=Stop)
                - TF0 (Bit 5): Timer 0 Overflow Flag
                - TR0 (Bit 4): Timer 0 Run Control (1=Start, 0=Stop)
                - IE1 (Bit 3): External Interrupt 1 Edge Flag
                - IT1 (Bit 2): External Interrupt 1 Type (1=Falling Edge, 0=Low Level)
                - IE0 (Bit 1): External Interrupt 0 Edge Flag
                - IT0 (Bit 0): External Interrupt 0 Type (1=Falling Edge, 0=Low Level)
                """.trimIndent()
            }
            else -> null
        }
    }
}
