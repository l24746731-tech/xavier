package com.example.xavier.ui.screens.tasks

import androidx.lifecycle.ViewModel
import com.example.xavier.data.models.TaskCategory
import com.example.xavier.data.models.TaskItem
import com.example.xavier.data.models.TaskPriority
import com.example.xavier.data.models.TaskStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TasksUiState(
    val tasks: List<TaskItem> = listOf(
        TaskItem(
            title = "Autonomous Room Patrol",
            description = "Navigate waypoint grid A-1 through A-4, scanning for obstacles and recording thermal signatures.",
            category = TaskCategory.ROUTINE,
            durationEstimate = "25m",
            status = TaskStatus.IN_PROGRESS,
            progress = 0.65f,
            priority = TaskPriority.HIGH
        ),
        TaskItem(
            title = "ESP32 Docking & Charging",
            description = "Return to base charging station when battery level drops below 20%.",
            category = TaskCategory.ROUTINE,
            durationEstimate = "15m",
            status = TaskStatus.PENDING,
            progress = 0.0f,
            priority = TaskPriority.CRITICAL
        ),
        TaskItem(
            title = "8051 Interrupt Architecture Review",
            description = "Study IE and IP special function registers, vector addresses, and priority scheme.",
            category = TaskCategory.STUDY,
            durationEstimate = "45m",
            status = TaskStatus.COMPLETED,
            progress = 1.0f,
            priority = TaskPriority.HIGH
        ),
        TaskItem(
            title = "Implement FreeRTOS Task Queue in C",
            description = "Code inter-task message queues for sensor telemetry transfer between ESP32 Core 0 and Core 1.",
            category = TaskCategory.CODING,
            durationEstimate = "60m",
            status = TaskStatus.PENDING,
            progress = 0.0f,
            priority = TaskPriority.CRITICAL
        )
    ),
    val selectedCategory: TaskCategory = TaskCategory.ALL,
    val isGeneratingPlan: Boolean = false
)

class TasksViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TasksUiState())
    val uiState: StateFlow<TasksUiState> = _uiState.asStateFlow()

    fun selectCategory(category: TaskCategory) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
    }

    fun generateAiStudyPlan() {
        val aiTasks = listOf(
            TaskItem(
                title = "8051 Timer 0 Mode 1 Hands-on",
                description = "Calculate TH0/TL0 reload values for 1ms delay with 12MHz crystal and verify on logic analyzer.",
                category = TaskCategory.STUDY,
                durationEstimate = "40m",
                status = TaskStatus.PENDING,
                progress = 0.0f,
                priority = TaskPriority.HIGH
            ),
            TaskItem(
                title = "ESP32 UART DMA Receiver Buffer",
                description = "Configure ESP-IDF UART driver with circular ring buffer for high-speed packet ingestion.",
                category = TaskCategory.CODING,
                durationEstimate = "50m",
                status = TaskStatus.PENDING,
                progress = 0.0f,
                priority = TaskPriority.CRITICAL
            ),
            TaskItem(
                title = "Hardware Calibration & Battery Audit",
                description = "Measure voltage drop across motor drivers and recalibrate ADC sensor scale factors.",
                category = TaskCategory.ROUTINE,
                durationEstimate = "20m",
                status = TaskStatus.PENDING,
                progress = 0.0f,
                priority = TaskPriority.MEDIUM
            )
        )

        _uiState.value = _uiState.value.copy(
            tasks = aiTasks + _uiState.value.tasks
        )
    }

    fun createNewTask(
        title: String,
        description: String,
        category: TaskCategory = TaskCategory.STUDY,
        durationEstimate: String = "30m",
        priority: TaskPriority = TaskPriority.MEDIUM
    ) {
        val newTask = TaskItem(
            title = title,
            description = description,
            category = category,
            durationEstimate = durationEstimate,
            status = TaskStatus.PENDING,
            progress = 0f,
            priority = priority
        )
        _uiState.value = _uiState.value.copy(
            tasks = listOf(newTask) + _uiState.value.tasks
        )
    }

    fun toggleTaskStatus(taskId: String) {
        val updatedList = _uiState.value.tasks.map { task ->
            if (task.id == taskId) {
                val nextStatus = when (task.status) {
                    TaskStatus.PENDING -> TaskStatus.IN_PROGRESS
                    TaskStatus.IN_PROGRESS -> TaskStatus.COMPLETED
                    TaskStatus.COMPLETED -> TaskStatus.PENDING
                    TaskStatus.FAILED -> TaskStatus.PENDING
                }
                val nextProgress = if (nextStatus == TaskStatus.COMPLETED) 1.0f else if (nextStatus == TaskStatus.IN_PROGRESS) 0.5f else 0.0f
                task.copy(status = nextStatus, progress = nextProgress)
            } else task
        }
        _uiState.value = _uiState.value.copy(tasks = updatedList)
    }
}
