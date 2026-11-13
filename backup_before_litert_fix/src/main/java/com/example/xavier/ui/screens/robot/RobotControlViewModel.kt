package com.example.xavier.ui.screens.robot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xavier.data.models.RobotStatus
import com.example.xavier.domain.engine.CentralRobotCommandPipeline
import com.example.xavier.domain.engine.CommandPipelineStatus
import com.example.xavier.domain.engine.ControlMode
import com.example.xavier.domain.engine.DefaultEsp32RobotConnector
import com.example.xavier.domain.engine.Esp32RobotConnector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RobotControlUiState(
    val status: RobotStatus = RobotStatus(),
    val pipelineStatus: CommandPipelineStatus = CommandPipelineStatus(),
    val targetIp: String = "192.168.4.1",
    val isConnecting: Boolean = false,
    val activeDirection: String = "STOP",
    val maxSpeedMultiplier: Float = 0.8f,
    val activeRoutine: String = "NONE"
)

class RobotControlViewModel(
    private val robotConnector: Esp32RobotConnector = DefaultEsp32RobotConnector(),
    val commandPipeline: CentralRobotCommandPipeline = CentralRobotCommandPipeline(robotConnector)
) : ViewModel() {

    private val _uiState = MutableStateFlow(RobotControlUiState())
    val uiState: StateFlow<RobotControlUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            robotConnector.status.collect { robotStat ->
                _uiState.value = _uiState.value.copy(status = robotStat)
            }
        }
        viewModelScope.launch {
            commandPipeline.pipelineStatus.collect { pipeStat ->
                _uiState.value = _uiState.value.copy(
                    pipelineStatus = pipeStat,
                    activeDirection = pipeStat.lastDirection
                )
            }
        }
        commandPipeline.setMaxSpeedMultiplier(0.8f)
    }

    fun onTargetIpChanged(ip: String) {
        _uiState.value = _uiState.value.copy(targetIp = ip)
    }

    fun switchControlMode(mode: ControlMode) {
        commandPipeline.switchMode(mode)
    }

    fun setMaxSpeedMultiplier(multiplier: Float) {
        _uiState.value = _uiState.value.copy(maxSpeedMultiplier = multiplier)
        commandPipeline.setMaxSpeedMultiplier(multiplier)
    }

    fun onJoystickMoved(direction: String, normX: Float, normY: Float) {
        commandPipeline.requestMove(
            requestedMode = ControlMode.REMOTE_CONTROL,
            direction = direction,
            linearSpeed = normY, // UP is +1 linear speed
            angularSpeed = normX // RIGHT is +1 angular speed
        )
    }

    fun onJoystickReleased() {
        commandPipeline.requestStop()
    }

    fun emergencyStop() {
        commandPipeline.emergencyStop()
    }

    fun rearmSafety() {
        commandPipeline.rearmPipeline()
    }

    fun connectRobot() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isConnecting = true)
            robotConnector.connect(_uiState.value.targetIp)
            _uiState.value = _uiState.value.copy(isConnecting = false)
        }
    }

    fun disconnectRobot() {
        viewModelScope.launch {
            commandPipeline.requestStop()
            robotConnector.disconnect()
        }
    }

    fun scanForDevices() {
        viewModelScope.launch {
            robotConnector.scanForDevices()
        }
    }

    fun setHeadPitch(angle: Float) {
        viewModelScope.launch {
            robotConnector.setHeadPitch(angle)
        }
    }

    fun setLiftHeight(heightMm: Float) {
        viewModelScope.launch {
            robotConnector.setLiftHeight(heightMm)
        }
    }

    fun executeMacro(routineName: String) {
        _uiState.value = _uiState.value.copy(activeRoutine = routineName)
        viewModelScope.launch {
            robotConnector.sendMacro(routineName)
        }
    }
}

class RobotControlViewModelFactory(
    private val robotConnector: Esp32RobotConnector,
    private val commandPipeline: CentralRobotCommandPipeline
) : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return RobotControlViewModel(robotConnector, commandPipeline) as T
    }
}
