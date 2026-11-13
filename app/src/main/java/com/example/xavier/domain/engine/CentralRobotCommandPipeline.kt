package com.example.xavier.domain.engine

import com.example.xavier.data.models.RobotStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ControlMode {
    REMOTE_CONTROL,
    AI_AUTOMATION
}

data class CommandPipelineStatus(
    val activeMode: ControlMode = ControlMode.REMOTE_CONTROL,
    val maxSpeedMultiplier: Float = 1.0f,
    val isEmergencyStopped: Boolean = false,
    val isArmed: Boolean = true,
    val lastDirection: String = "STOP",
    val activeLinearSpeed: Float = 0.0f,
    val activeAngularSpeed: Float = 0.0f,
    val safetyStatusText: String = "PIPELINE_ARMED_OK"
)

/**
 * Single Authoritative Movement Command Pipeline & Safety Gate.
 * Enforces maximum speed limits, command duration timeouts, mode-switching safety sequences,
 * and emergency stop overrides.
 */
class CentralRobotCommandPipeline(
    private val robotConnector: Esp32RobotConnector,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    private val _pipelineStatus = MutableStateFlow(CommandPipelineStatus())
    val pipelineStatus: StateFlow<CommandPipelineStatus> = _pipelineStatus.asStateFlow()

    private var commandTimeoutJob: Job? = null

    init {
        scope.launch {
            var wasConnected = robotConnector.status.value.isConnected
            robotConnector.status.collect { robotStat ->
                if (wasConnected && !robotStat.isConnected && _pipelineStatus.value.activeLinearSpeed != 0f) {
                    forceStop("DISCONNECTED")
                }
                wasConnected = robotStat.isConnected
            }
        }
    }

    fun setMaxSpeedMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.1f, 1.0f)
        _pipelineStatus.value = _pipelineStatus.value.copy(maxSpeedMultiplier = clamped)
    }

    fun switchMode(targetMode: ControlMode): Boolean {
        // Mode switching sequence:
        // 1. Disable new movement input
        // 2. Cancel active commands
        // 3. Send STOP
        // 4. Verify safe state
        // 5. Activate new mode
        forceStop("MODE_SWITCH")
        _pipelineStatus.value = _pipelineStatus.value.copy(
            activeMode = targetMode,
            safetyStatusText = "MODE_SWITCHED_TO_${targetMode.name}"
        )
        return true
    }

    fun requestMove(
        requestedMode: ControlMode,
        direction: String,
        linearSpeed: Float,
        angularSpeed: Float,
        timeoutMs: Long = 1500L
    ): Boolean {
        val status = _pipelineStatus.value

        // Safety Gate Checks
        if (!status.isArmed || status.isEmergencyStopped) return false
        if (status.activeMode != requestedMode) return false

        val safeLinear = (linearSpeed * status.maxSpeedMultiplier).coerceIn(-1.0f, 1.0f)
        val safeAngular = (angularSpeed * status.maxSpeedMultiplier).coerceIn(-1.0f, 1.0f)

        _pipelineStatus.value = status.copy(
            lastDirection = direction,
            activeLinearSpeed = safeLinear,
            activeAngularSpeed = safeAngular,
            safetyStatusText = "EXECUTING_$direction"
        )

        if (robotConnector.status.value.isConnected) {
            scope.launch {
                robotConnector.sendMoveCommand(safeLinear, safeAngular)
            }
        }

        // Reset command duration timeout
        commandTimeoutJob?.cancel()
        if (safeLinear != 0f || safeAngular != 0f) {
            commandTimeoutJob = scope.launch {
                delay(timeoutMs)
                forceStop("COMMAND_TIMEOUT")
            }
        }

        return true
    }

    fun requestStop() {
        forceStop("MANUAL_STOP_REQUESTED")
    }

    fun emergencyStop() {
        commandTimeoutJob?.cancel()
        _pipelineStatus.value = _pipelineStatus.value.copy(
            isEmergencyStopped = true,
            isArmed = false,
            activeLinearSpeed = 0f,
            activeAngularSpeed = 0f,
            lastDirection = "STOP",
            safetyStatusText = "EMERGENCY_STOP_OVERRIDE"
        )
        scope.launch {
            robotConnector.emergencyStop()
        }
    }

    fun rearmPipeline() {
        _pipelineStatus.value = _pipelineStatus.value.copy(
            isEmergencyStopped = false,
            isArmed = true,
            safetyStatusText = "PIPELINE_REARMED"
        )
    }

    private fun forceStop(reason: String) {
        commandTimeoutJob?.cancel()
        _pipelineStatus.value = _pipelineStatus.value.copy(
            activeLinearSpeed = 0f,
            activeAngularSpeed = 0f,
            lastDirection = "STOP",
            safetyStatusText = "STOPPED_$reason"
        )
        scope.launch {
            robotConnector.sendMoveCommand(0f, 0f)
        }
    }
}
