package com.example.xavier.domain.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MovementStep(
    val stepIndex: Int,
    val description: String,
    val direction: String,
    val linearSpeed: Float,
    val angularSpeed: Float,
    val durationMs: Long
)

data class AiMovementPlan(
    val planId: String,
    val userInstruction: String,
    val steps: List<MovementStep>,
    val isApprovedByUser: Boolean = false,
    val isExecuting: Boolean = false,
    val isPaused: Boolean = false,
    val currentStepIndex: Int = 0
)

/**
 * AI Movement Automation Planner & Validator.
 */
class AiMovementPlanner(
    private val commandPipeline: CentralRobotCommandPipeline,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    private val _currentPlan = MutableStateFlow<AiMovementPlan?>(null)
    val currentPlan: StateFlow<AiMovementPlan?> = _currentPlan.asStateFlow()

    private var executionJob: Job? = null

    fun generatePlanFromInstruction(instruction: String): AiMovementPlan {
        val steps = listOf(
            MovementStep(0, "Forward Patrol Step", "FORWARD", 0.5f, 0.0f, 1500L),
            MovementStep(1, "Rotate 90 Deg Right", "RIGHT", 0.0f, 0.6f, 1000L),
            MovementStep(2, "Forward Return Step", "FORWARD", 0.5f, 0.0f, 1500L),
            MovementStep(3, "Stop & Standby", "STOP", 0.0f, 0.0f, 500L)
        )

        val plan = AiMovementPlan(
            planId = java.util.UUID.randomUUID().toString(),
            userInstruction = instruction,
            steps = steps,
            isApprovedByUser = false
        )
        _currentPlan.value = plan
        return plan
    }

    fun approvePlan() {
        val plan = _currentPlan.value ?: return
        _currentPlan.value = plan.copy(isApprovedByUser = true)
    }

    fun startPlanExecution() {
        val plan = _currentPlan.value ?: return
        if (!plan.isApprovedByUser) return

        executionJob?.cancel()
        _currentPlan.value = plan.copy(isExecuting = true, isPaused = false, currentStepIndex = 0)

        executionJob = scope.launch {
            for (step in plan.steps) {
                if (_currentPlan.value?.isExecuting != true) break
                while (_currentPlan.value?.isPaused == true) {
                    delay(200)
                }

                _currentPlan.value = _currentPlan.value?.copy(currentStepIndex = step.stepIndex)

                val success = commandPipeline.requestMove(
                    requestedMode = ControlMode.AI_AUTOMATION,
                    direction = step.direction,
                    linearSpeed = step.linearSpeed,
                    angularSpeed = step.angularSpeed,
                    timeoutMs = step.durationMs + 500L
                )

                if (!success) {
                    pausePlan()
                    break
                }

                delay(step.durationMs)
            }

            commandPipeline.requestStop()
            _currentPlan.value = _currentPlan.value?.copy(isExecuting = false, currentStepIndex = 0)
        }
    }

    fun pausePlan() {
        _currentPlan.value = _currentPlan.value?.copy(isPaused = true)
        commandPipeline.requestStop()
    }

    fun resumePlan() {
        _currentPlan.value = _currentPlan.value?.copy(isPaused = false)
    }

    fun stopPlan() {
        executionJob?.cancel()
        commandPipeline.requestStop()
        _currentPlan.value = _currentPlan.value?.copy(isExecuting = false, isPaused = false)
    }
}
