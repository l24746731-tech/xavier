package com.example.xavier.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Data model for interactive checklist item inside chat messages or tasks.
 */
data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isChecked: Boolean = false
)

/**
 * Data model for Chat Message.
 */
@Entity(tableName = "conversation_history")
data class ChatMessage(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isVoice: Boolean = false,
    val checklistItems: List<ChecklistItem> = emptyList(),
    val attachmentUri: String? = null,
    val attachmentType: String? = null,
    val attachmentName: String? = null
)

enum class MessageSender {
    USER,
    XAVIER,
    SYSTEM
}

/**
 * Data model for Vision Object Detection result.
 */
data class VisionDetection(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val confidence: Float,
    val boundingBox: String, // e.g. "[x, y, w, h]"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Task Categories for Study & Task Planner.
 */
enum class TaskCategory {
    ALL,
    STUDY,
    CODING,
    ROUTINE
}

/**
 * Data model for Task item.
 */
data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val category: TaskCategory = TaskCategory.STUDY,
    val durationEstimate: String = "30m",
    val status: TaskStatus = TaskStatus.PENDING,
    val progress: Float = 0f,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val timestamp: Long = System.currentTimeMillis()
)

enum class TaskStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED
}

enum class TaskPriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}

/**
 * Data model for Vector / Context Memory Item.
 */
@Entity(tableName = "memory_items")
data class MemoryItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val key: String,
    val value: String,
    val category: String = "KNOWLEDGE",
    val relevanceScore: Float = 0.95f,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Data model for ESP32 Robot Telemetry & Status.
 */
data class RobotStatus(
    val isConnected: Boolean = true,
    val connectionState: String = "CONNECTED", // "CONNECTED", "DISCONNECTED", "SCANNING"
    val ipAddress: String = "192.168.4.1",
    val batteryPercentage: Int = 88,
    val wifiSignalDbm: Int = -52,
    val isDocked: Boolean = false,
    val motorSpeed: Int = 0,
    val activeState: String = "IDLE",
    val sensorDistanceCm: Float = 42.5f,
    val headPitchAngle: Float = 0f, // -30° to +45°
    val liftHeightMm: Float = 25f, // 0 to 100mm
    val gyroPitch: Float = 1.2f,
    val gyroRoll: Float = -0.4f,
    val lastPingMs: Long = 12
)

/**
 * Advanced Operational States for the Holographic AI Core.
 */
enum class OperationalState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    OBSERVING,
    TRACKING,
    EXECUTING,
    WAITING_FOR_PERMISSION,
    DOWNLOADING_MODEL,
    LOADING_MODEL,
    OFFLINE,
    ERROR
}
