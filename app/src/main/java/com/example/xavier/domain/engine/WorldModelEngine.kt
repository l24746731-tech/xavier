package com.example.xavier.domain.engine

import com.example.xavier.data.models.HardwarePinMapping
import com.example.xavier.data.models.SpatialRelationship
import com.example.xavier.data.models.WorldObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * XAVIER World Model Engine.
 * Builds and queries the structured environmental and robotics hardware model.
 * Maintains explicit distinction between theoretical knowledge and verified physical observations.
 */
class WorldModelEngine {

    private val _knownObjects = MutableStateFlow<List<WorldObject>>(emptyList())
    val knownObjects: StateFlow<List<WorldObject>> = _knownObjects.asStateFlow()

    private val _spatialRelationships = MutableStateFlow<List<SpatialRelationship>>(emptyList())
    val spatialRelationships: StateFlow<List<SpatialRelationship>> = _spatialRelationships.asStateFlow()

    private val _pinMappings = MutableStateFlow<List<HardwarePinMapping>>(emptyList())
    val pinMappings: StateFlow<List<HardwarePinMapping>> = _pinMappings.asStateFlow()

    init {
        seedHardwareKnowledge()
    }

    private fun seedHardwareKnowledge() {
        _knownObjects.value = listOf(
            WorldObject(
                name = "ESP32-WROOM-32",
                category = "MICROCONTROLLER",
                functionDescription = "Central embedded compute node running FreeRTOS with Wi-Fi/BLE telemetry.",
                interfaceType = "Wi-Fi 802.11 b/g/n, BLE 4.2, 36 GPIOs, Dual 240MHz Xtensa LX6",
                controllerRelationship = "Master Controller",
                relatedProject = "Project XAVIER Mobile Robot",
                properties = mapOf("Voltage" to "3.3V Logic", "ClockSpeed" to "240MHz", "Flash" to "4MB"),
                isPhysicalObservation = false,
                observationSource = "GENERAL_KNOWLEDGE"
            ),
            WorldObject(
                name = "HC-SR04 Ultrasonic Sensor",
                category = "SENSOR",
                functionDescription = "Non-contact distance measurement using 40kHz acoustic pulses.",
                interfaceType = "GPIO Trigger (10us pulse) & Echo (pulse-width proportional to distance)",
                controllerRelationship = "Connected to ESP32 GPIO 4 (Trig) & GPIO 5 (Echo via resistor divider)",
                relatedProject = "Obstacle Avoidance Subsystem",
                properties = mapOf("Range" to "2cm - 400cm", "OperatingVoltage" to "5V VCC"),
                isPhysicalObservation = false,
                observationSource = "GENERAL_KNOWLEDGE"
            ),
            WorldObject(
                name = "TB6612FNG Motor Driver",
                category = "MOTOR_DRIVER",
                functionDescription = "Dual H-Bridge MOSFET driver controlling dual DC geared motors.",
                interfaceType = "PWM speed control + IN1/IN2 directional logic + STBY enable",
                controllerRelationship = "Connected to ESP32 PWM channels 0 & 1, GPIOs 18, 19, 21, 22",
                relatedProject = "Differential Drive Subsystem",
                properties = mapOf("MaxVM" to "15V", "ContinuousCurrent" to "1.2A per channel"),
                isPhysicalObservation = false,
                observationSource = "GENERAL_KNOWLEDGE"
            ),
            WorldObject(
                name = "N20 Geared DC Motors",
                category = "ACTUATOR",
                functionDescription = "Micro metal gear motors driving left and right differential drive wheels.",
                interfaceType = "Two-wire DC terminal from TB6612FNG outputs (AO1/AO2, BO1/BO2)",
                controllerRelationship = "Driven via TB6612FNG H-Bridge",
                relatedProject = "Robot Chassis Locomotion",
                properties = mapOf("RatedVoltage" to "6V DC", "RatedSpeed" to "300 RPM", "Shaft" to "D-shaft 3mm"),
                isPhysicalObservation = false,
                observationSource = "GENERAL_KNOWLEDGE"
            ),
            WorldObject(
                name = "MPU6050 IMU",
                category = "SENSOR",
                functionDescription = "6-axis motion tracking sensor with 3-axis accelerometer and 3-axis gyroscope.",
                interfaceType = "I2C Bus (SDA GPIO 21, SCL GPIO 22, Address 0x68)",
                controllerRelationship = "Connected to ESP32 Hardware I2C",
                relatedProject = "Inertial Odometry & Tilt Safety",
                properties = mapOf("GyroRange" to "±2000°/s", "AccelRange" to "±16g"),
                isPhysicalObservation = false,
                observationSource = "GENERAL_KNOWLEDGE"
            )
        )

        _pinMappings.value = listOf(
            HardwarePinMapping("HC-SR04", "TRIG", "GPIO 4", "DIGITAL_OUT", "Requires 10us trigger pulse"),
            HardwarePinMapping("HC-SR04", "ECHO", "GPIO 5", "DIGITAL_IN", "Level shifted 5V -> 3.3V via 1k/2k divider"),
            HardwarePinMapping("TB6612FNG", "PWMA", "GPIO 12", "PWM", "Left motor speed control"),
            HardwarePinMapping("TB6612FNG", "AIN1", "GPIO 14", "DIGITAL_OUT", "Left motor forward"),
            HardwarePinMapping("TB6612FNG", "AIN2", "GPIO 27", "DIGITAL_OUT", "Left motor reverse"),
            HardwarePinMapping("TB6612FNG", "PWMB", "GPIO 13", "PWM", "Right motor speed control"),
            HardwarePinMapping("TB6612FNG", "BIN1", "GPIO 26", "DIGITAL_OUT", "Right motor forward"),
            HardwarePinMapping("TB6612FNG", "BIN2", "GPIO 25", "DIGITAL_OUT", "Right motor reverse"),
            HardwarePinMapping("MPU6050", "SDA", "GPIO 21", "I2C_SDA", "4.7k pull-up to 3.3V"),
            HardwarePinMapping("MPU6050", "SCL", "GPIO 22", "I2C_SCL", "4.7k pull-up to 3.3V")
        )

        _spatialRelationships.value = listOf(
            SpatialRelationship("HC-SR04", "ESP32-WROOM-32", "WIRED_TO", "Trigger on GPIO 4, Echo on GPIO 5"),
            SpatialRelationship("TB6612FNG", "ESP32-WROOM-32", "WIRED_TO", "PWM and logic lines connected to ESP32"),
            SpatialRelationship("N20 Geared DC Motors", "TB6612FNG", "POWERED_BY", "Motor leads connected to driver outputs"),
            SpatialRelationship("MPU6050", "ESP32-WROOM-32", "WIRED_TO", "Connected to shared I2C bus")
        )
    }

    /**
     * Registers or updates a real physical observation (e.g. from CameraX or user confirmation).
     */
    fun recordObservation(
        name: String,
        category: String,
        source: String = "CAMERA_OPTICAL",
        confidence: Float = 0.95f
    ) {
        val existingIndex = _knownObjects.value.indexOfFirst { it.name.contains(name, ignoreCase = true) }
        val now = System.currentTimeMillis()

        if (existingIndex >= 0) {
            val updated = _knownObjects.value.toMutableList()
            val current = updated[existingIndex]
            updated[existingIndex] = current.copy(
                isPhysicalObservation = true,
                observationSource = source,
                confidence = confidence,
                lastObservedTimestamp = now
            )
            _knownObjects.value = updated
        } else {
            val newObj = WorldObject(
                name = name,
                category = category,
                functionDescription = "Observed electronic component in user's physical workspace.",
                interfaceType = "Unverified hardware interface",
                controllerRelationship = "Awaiting verification with ESP32",
                isPhysicalObservation = true,
                observationSource = source,
                confidence = confidence,
                lastObservedTimestamp = now
            )
            _knownObjects.value = _knownObjects.value + newObj
        }
    }

    /**
     * Queries the World Model to build grounded context for LLM prompts.
     */
    fun getHardwareContext(query: String): String {
        val matchedObjects = _knownObjects.value.filter {
            it.name.contains(query, ignoreCase = true) ||
                    query.contains(it.name, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true) ||
                    query.contains(it.category, ignoreCase = true) ||
                    it.properties.keys.any { prop -> query.contains(prop, ignoreCase = true) }
        }

        if (matchedObjects.isEmpty()) return ""

        val sb = StringBuilder("=== XAVIER WORLD MODEL (GROUNDED HARDWARE CONTEXT) ===\n")
        matchedObjects.forEach { obj ->
            sb.append("• ${obj.name} [Category: ${obj.category}]:\n")
            sb.append("   Function: ${obj.functionDescription}\n")
            sb.append("   Interface: ${obj.interfaceType}\n")
            sb.append("   Controller Link: ${obj.controllerRelationship}\n")
            sb.append("   Provenance: ${if (obj.isPhysicalObservation) "PHYSICALLY OBSERVED via ${obj.observationSource}" else "GENERAL FACTUAL KNOWLEDGE"}\n")
        }

        val relevantPins = _pinMappings.value.filter { pin ->
            matchedObjects.any { it.name.contains(pin.componentName, ignoreCase = true) }
        }
        if (relevantPins.isNotEmpty()) {
            sb.append("\nPinout & Signal Wiring:\n")
            relevantPins.forEach { pin ->
                sb.append("   [${pin.componentName} ${pin.pinLabel}] -> ${pin.microcontrollerPin} (${pin.signalType}) ${pin.notes}\n")
            }
        }

        return sb.toString()
    }
}
