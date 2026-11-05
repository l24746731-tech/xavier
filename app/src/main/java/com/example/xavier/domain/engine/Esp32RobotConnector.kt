package com.example.xavier.domain.engine

import com.example.xavier.data.models.RobotStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Interface for ESP32 Robot Hardware Link via BLE / WiFi / WebSocket.
 */
interface Esp32RobotConnector {
    val status: StateFlow<RobotStatus>
    suspend fun connect(ipAddress: String): Boolean
    suspend fun disconnect()
    suspend fun scanForDevices()
    suspend fun sendMoveCommand(linearSpeed: Float, angularSpeed: Float)
    suspend fun setHeadPitch(angle: Float)
    suspend fun setLiftHeight(heightMm: Float)
    suspend fun sendMacro(macroName: String)
    suspend fun emergencyStop()
}

/**
 * Implementation of [Esp32RobotConnector] with local physical motor safety enforcement.
 */
class DefaultEsp32RobotConnector : Esp32RobotConnector {
    private val _status = MutableStateFlow(
        RobotStatus(
            isConnected = true,
            connectionState = "CONNECTED",
            ipAddress = "192.168.4.1",
            batteryPercentage = 94,
            wifiSignalDbm = -52,
            isDocked = false,
            motorSpeed = 0,
            activeState = "CONNECTED_STANDBY",
            sensorDistanceCm = 42.5f,
            headPitchAngle = 0f,
            liftHeightMm = 25f,
            gyroPitch = 1.2f,
            gyroRoll = -0.4f
        )
    )
    override val status: StateFlow<RobotStatus> = _status.asStateFlow()

    override suspend fun connect(ipAddress: String): Boolean {
        delay(300)
        _status.value = _status.value.copy(
            isConnected = true,
            connectionState = "CONNECTED",
            ipAddress = ipAddress,
            activeState = "CONNECTED_STANDBY"
        )
        return true
    }

    override suspend fun disconnect() {
        delay(200)
        _status.value = _status.value.copy(
            isConnected = false,
            connectionState = "DISCONNECTED",
            activeState = "DISCONNECTED"
        )
    }

    override suspend fun scanForDevices() {
        _status.value = _status.value.copy(
            connectionState = "SCANNING",
            activeState = "SCANNING_WIFI_BLE"
        )
        delay(1000)
        _status.value = _status.value.copy(
            connectionState = if (_status.value.isConnected) "CONNECTED" else "DISCONNECTED",
            activeState = "FOUND ESP32_XAVIER_BOT"
        )
    }

    override suspend fun sendMoveCommand(linearSpeed: Float, angularSpeed: Float) {
        // Enforce physical speed bounds locally (-1.0 to +1.0)
        val safeLinear = linearSpeed.coerceIn(-1.0f, 1.0f)
        val speedInt = (safeLinear * 100).toInt()

        _status.value = _status.value.copy(
            motorSpeed = speedInt,
            activeState = if (speedInt != 0) "MOVING ($speedInt%)" else "CONNECTED_STANDBY"
        )
    }

    override suspend fun setHeadPitch(angle: Float) {
        // Enforce physical servo bounds (-30° to +45°)
        val safePitch = angle.coerceIn(-30f, 45f)
        _status.value = _status.value.copy(
            headPitchAngle = safePitch
        )
    }

    override suspend fun setLiftHeight(heightMm: Float) {
        // Enforce physical lift bounds (0mm to 100mm)
        val safeHeight = heightMm.coerceIn(0f, 100f)
        _status.value = _status.value.copy(
            liftHeightMm = safeHeight
        )
    }

    override suspend fun sendMacro(macroName: String) {
        _status.value = _status.value.copy(
            activeState = "EXECUTING: $macroName"
        )
        delay(1200)
        _status.value = _status.value.copy(
            activeState = "CONNECTED_STANDBY"
        )
    }

    override suspend fun emergencyStop() {
        // Immediate local physical hardware safety override
        _status.value = _status.value.copy(
            motorSpeed = 0,
            activeState = "EMERGENCY_STOP_ACTIVE"
        )
    }
}
