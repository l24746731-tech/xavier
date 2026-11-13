package com.example.xavier.data.models

import java.util.UUID

/**
 * Structured World Model Entities.
 * Maintains environmental, device, and physical hardware understanding while
 * strictly preserving provenance and distinguishing general technical facts
 * from physical observations.
 */
data class WorldObject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String, // SENSOR, MICROCONTROLLER, MOTOR_DRIVER, ACTUATOR, POWER, TOOL
    val functionDescription: String,
    val interfaceType: String, // GPIO, I2C, SPI, UART, PWM, POWER
    val controllerRelationship: String, // e.g. "Connected to ESP32 GPIO 4 & 5"
    val relatedProject: String? = null,
    val properties: Map<String, String> = emptyMap(),
    val isPhysicalObservation: Boolean = false, // false = theoretical knowledge, true = detected on user's desk/robot
    val observationSource: String = "GENERAL_KNOWLEDGE", // "CAMERA_OPTICAL", "USER_INPUT", "GENERAL_KNOWLEDGE"
    val confidence: Float = 1.0f,
    val lastObservedTimestamp: Long = System.currentTimeMillis()
)

data class HardwarePinMapping(
    val componentName: String,
    val pinLabel: String,
    val microcontrollerPin: String,
    val signalType: String, // DIGITAL_IN, DIGITAL_OUT, PWM, I2C_SDA, I2C_SCL, VCC, GND
    val notes: String = ""
)

data class SpatialRelationship(
    val sourceObjectName: String,
    val targetObjectName: String,
    val relationshipType: String, // "WIRED_TO", "MOUNTED_ON", "POWERED_BY", "OBSERVED_NEXT_TO"
    val details: String,
    val confidence: Float = 1.0f
)
