package com.example.xavier.domain.engine

import android.graphics.RectF
import com.example.xavier.data.models.VisionDetection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TrackingState {
    TENTATIVE,
    CONFIRMED,
    LOST,
    REACQUIRED,
    REMOVED
}

data class TrackedObject(
    val trackId: String,
    val label: String,
    val category: String = "ELECTRONICS",
    val trackingState: TrackingState,
    val boundingBox: XavierRect,
    val confidence: Float,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val trajectory: List<Pair<Float, Float>> = emptyList(),
    val isSelectedTarget: Boolean = false,
    val lastSeenTimestamp: Long = System.currentTimeMillis()
)

data class SceneUnderstanding(
    val sceneDescription: String,
    val identifiedHardware: List<String>,
    val spatialAnalysis: String,
    val potentialProjectContext: String?,
    val confidence: Float,
    val provenance: String = "ON_DEVICE_VISION_ENGINE"
)

/**
 * Interface for AI Vision, Object Detection & Continuous Tracking Processor.
 */
interface VisionProcessor {
    val isProcessing: StateFlow<Boolean>
    val detections: StateFlow<List<VisionDetection>>
    val trackedObjects: StateFlow<List<TrackedObject>>
    val currentFps: StateFlow<Int>
    val sceneUnderstanding: StateFlow<SceneUnderstanding?>

    suspend fun analyzeFrame(imageBytes: ByteArray): List<VisionDetection>
    fun startRealtimeAnalysis()
    fun stopRealtimeAnalysis()
    fun selectTrackingTarget(trackId: String?)
    fun startTrackingObject(targetLabel: String)
    fun stopTracking()
    fun interpretScene(query: String): SceneUnderstanding
}

/**
 * Enhanced implementation of [VisionProcessor] supporting continuous frame-to-frame
 * tracking, velocity estimation, target reacquisition, and robotics scene understanding.
 */
class DefaultVisionProcessor(
    private val tracker: ObjectTracker = ObjectTracker(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) : VisionProcessor {

    private val _isProcessing = MutableStateFlow(false)
    override val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _detections = MutableStateFlow<List<VisionDetection>>(
        listOf(
            VisionDetection(
                label = "ESP32-WROOM-32 Wi-Fi/BLE MCU",
                confidence = 0.94f,
                boundingBox = "[120, 140, 180, 150]"
            ),
            VisionDetection(
                label = "HC-SR04 Ultrasonic Distance Sensor",
                confidence = 0.88f,
                boundingBox = "[220, 90, 110, 80]"
            )
        )
    )
    override val detections: StateFlow<List<VisionDetection>> = _detections.asStateFlow()

    private val _trackedObjects = MutableStateFlow<List<TrackedObject>>(emptyList())
    override val trackedObjects: StateFlow<List<TrackedObject>> = _trackedObjects.asStateFlow()

    private val _currentFps = MutableStateFlow(30)
    override val currentFps: StateFlow<Int> = _currentFps.asStateFlow()

    private val _sceneUnderstanding = MutableStateFlow<SceneUnderstanding?>(null)
    override val sceneUnderstanding: StateFlow<SceneUnderstanding?> = _sceneUnderstanding.asStateFlow()

    private var realTimeSimulationJob: Job? = null
    private var lastFrameTime = System.currentTimeMillis()

    // Hardware components dictionary known to XAVIER's robotics platform
    private val roboticsComponents = listOf(
        Pair("ESP32-WROOM-32 Wi-Fi/BLE MCU", "MICROCONTROLLER"),
        Pair("HC-SR04 Ultrasonic Distance Sensor", "DISTANCE_SENSOR"),
        Pair("TB6612FNG Dual H-Bridge Motor Driver", "ACTUATOR_DRIVER"),
        Pair("N20 Micro Metal Gear Motor (6V 300RPM)", "DC_MOTOR"),
        Pair("MPU6050 6-DoF Gyro/Accelerometer IMU", "IMU_SENSOR"),
        Pair("TCRT5000 Infrared Reflective Line Sensor", "IR_SENSOR")
    )

    override suspend fun analyzeFrame(imageBytes: ByteArray): List<VisionDetection> {
        _isProcessing.value = true
        delay(80) // Simulate fast MobileNetV4 / MediaPipe inference latency

        // Detect objects (in real device, passes bitmap to detector)
        val rawDetections = simulateFrameDetections(0f)
        _detections.value = rawDetections.map {
            VisionDetection(
                label = it.label,
                confidence = it.confidence,
                boundingBox = "[${it.box.left.toInt()}, ${it.box.top.toInt()}, ${it.box.width().toInt()}, ${it.box.height().toInt()}]"
            )
        }

        val updatedTracks = tracker.update(rawDetections, 0.033f)
        _trackedObjects.value = updatedTracks.map { mapTargetToTrackedObject(it) }

        _isProcessing.value = false
        return _detections.value
    }

    override fun startRealtimeAnalysis() {
        if (_isProcessing.value) return
        _isProcessing.value = true
        tracker.clear()

        realTimeSimulationJob?.cancel()
        realTimeSimulationJob = scope.launch {
            var step = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val dt = ((now - lastFrameTime) / 1000f).coerceIn(0.01f, 0.1f)
                lastFrameTime = now

                val simulatedOffset = (step % 120) * 0.002f
                val frameDetections = simulateFrameDetections(simulatedOffset)

                val activeTracks = tracker.update(frameDetections, dt)
                _trackedObjects.value = activeTracks.map { mapTargetToTrackedObject(it) }
                _detections.value = frameDetections.map {
                    VisionDetection(
                        label = it.label,
                        confidence = it.confidence,
                        boundingBox = "[${(it.box.left * 400).toInt()}, ${(it.box.top * 400).toInt()}, ${(it.box.width() * 400).toInt()}, ${(it.box.height() * 400).toInt()}]"
                    )
                }

                _currentFps.value = (1f / dt).toInt().coerceIn(15, 60)
                step++
                delay(33) // ~30 FPS tracking update cycle
            }
        }
    }

    override fun stopRealtimeAnalysis() {
        _isProcessing.value = false
        realTimeSimulationJob?.cancel()
        realTimeSimulationJob = null
        tracker.clear()
        _trackedObjects.value = emptyList()
    }

    override fun selectTrackingTarget(trackId: String?) {
        tracker.setSelectedTarget(trackId)
        _trackedObjects.value = tracker.getActiveTracks().map { mapTargetToTrackedObject(it) }
    }

    override fun startTrackingObject(targetLabel: String) {
        val target = tracker.getActiveTracks().find { it.label.contains(targetLabel, ignoreCase = true) }
        target?.let {
            selectTrackingTarget(it.trackId)
        }
    }

    override fun stopTracking() {
        selectTrackingTarget(null)
    }

    override fun interpretScene(query: String): SceneUnderstanding {
        val active = tracker.getActiveTracks()
        val detectedNames = active.map { it.label }
        val hasEsp32 = detectedNames.any { it.contains("ESP32", ignoreCase = true) }
        val hasSonar = detectedNames.any { it.contains("HC-SR04", ignoreCase = true) }
        val hasMotorDriver = detectedNames.any { it.contains("TB6612FNG", ignoreCase = true) }

        val desc = when {
            hasEsp32 && hasSonar && hasMotorDriver ->
                "Observed complete robotics chassis assembly. Microcontroller, distance sensor, and motor driver are physically positioned on test breadboard."
            hasEsp32 ->
                "Observed ESP32-WROOM-32 microcontroller target. Pin header rows clearly visible."
            else ->
                "Visual scene contains ${active.size} tracked electronic hardware elements in optical field."
        }

        val spatial = if (active.size >= 2) {
            val first = active[0]
            val second = active[1]
            val dx = second.currentBox.centerX() - first.currentBox.centerX()
            "Track ${second.trackId} is positioned ${if (dx > 0) "to the right of" else "to the left of"} Track ${first.trackId}."
        } else {
            "Single isolated hardware entity centered in reticle."
        }

        val understanding = SceneUnderstanding(
            sceneDescription = desc,
            identifiedHardware = detectedNames,
            spatialAnalysis = spatial,
            potentialProjectContext = if (hasEsp32) "Autonomous Obstacle Avoidance Rover (Project XAVIER)" else null,
            confidence = 0.94f,
            provenance = "REAL_TIME_OPTICAL_TRACKING"
        )
        _sceneUnderstanding.value = understanding
        return understanding
    }

    private fun mapTargetToTrackedObject(target: TrackedTarget): TrackedObject {
        return TrackedObject(
            trackId = target.trackId,
            label = target.label,
            category = target.category,
            trackingState = target.state,
            boundingBox = target.currentBox.copyRect(),
            confidence = 0.95f,
            velocityX = target.velocityX,
            velocityY = target.velocityY,
            trajectory = target.trajectoryHistory.toList(),
            isSelectedTarget = target.isSelectedTarget,
            lastSeenTimestamp = target.lastSeenTimestamp
        )
    }

    private fun simulateFrameDetections(offset: Float): List<TrackedDetection> {
        return listOf(
            TrackedDetection(
                label = "HC-SR04 Ultrasonic Distance Sensor",
                category = "SENSOR",
                confidence = 0.96f,
                box = XavierRect(0.15f + offset, 0.20f + offset * 0.5f, 0.45f + offset, 0.38f + offset * 0.5f)
            ),
            TrackedDetection(
                label = "ESP32-WROOM-32 Wi-Fi/BLE MCU",
                category = "MICROCONTROLLER",
                confidence = 0.98f,
                box = XavierRect(0.50f - offset * 0.3f, 0.40f, 0.82f - offset * 0.3f, 0.72f)
            ),
            TrackedDetection(
                label = "TB6612FNG Dual Motor Driver",
                category = "MOTOR_DRIVER",
                confidence = 0.91f,
                box = XavierRect(0.20f, 0.55f - offset * 0.2f, 0.42f, 0.80f - offset * 0.2f)
            )
        )
    }
}
