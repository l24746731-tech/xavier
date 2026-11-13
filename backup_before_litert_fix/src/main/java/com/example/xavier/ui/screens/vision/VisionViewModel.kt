package com.example.xavier.ui.screens.vision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xavier.data.models.VisionDetection
import com.example.xavier.domain.engine.DefaultVisionProcessor
import com.example.xavier.domain.engine.SceneUnderstanding
import com.example.xavier.domain.engine.TrackedObject
import com.example.xavier.domain.engine.VisionProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VisionUiState(
    val isCameraActive: Boolean = true,
    val isProcessing: Boolean = false,
    val isFlashOn: Boolean = false,
    val detections: List<VisionDetection> = emptyList(),
    val trackedObjects: List<TrackedObject> = emptyList(),
    val frameRateFps: Int = 30,
    val selectedResolution: String = "1080p (60fps)",
    val selectedTargetId: String? = null,
    val sceneUnderstanding: SceneUnderstanding? = null
)

class VisionViewModel(
    private val visionProcessor: VisionProcessor = DefaultVisionProcessor()
) : ViewModel() {

    private val _isFlashOn = MutableStateFlow(false)
    private val _selectedTargetId = MutableStateFlow<String?>(null)

    // Combine tracking & detection streams
    private val trackingFlow = combine(
        visionProcessor.isProcessing,
        visionProcessor.detections,
        visionProcessor.trackedObjects,
        visionProcessor.currentFps
    ) { isProc, detectionList, tracks, fps ->
        Quad(isProc, detectionList, tracks, fps)
    }

    private val auxFlow = combine(
        visionProcessor.sceneUnderstanding,
        _isFlashOn,
        _selectedTargetId
    ) { scene, flash, targetId ->
        Triple(scene, flash, targetId)
    }

    val uiState: StateFlow<VisionUiState> = combine(
        trackingFlow,
        auxFlow
    ) { trackData, auxData ->
        val (isProc, detectionList, tracks, fps) = trackData
        val (scene, flash, targetId) = auxData

        VisionUiState(
            isCameraActive = true,
            isProcessing = isProc,
            isFlashOn = flash,
            detections = detectionList.ifEmpty {
                listOf(
                    VisionDetection(label = "8051 Microcontroller Chip", confidence = 0.98f, boundingBox = "[60, 100, 180, 140]"),
                    VisionDetection(label = "ESP32 Wi-Fi Chassis Target", confidence = 0.95f, boundingBox = "[260, 80, 120, 220]"),
                    VisionDetection(label = "Logic Analyzer Probe", confidence = 0.89f, boundingBox = "[40, 260, 100, 100]")
                )
            },
            trackedObjects = tracks,
            frameRateFps = fps,
            selectedTargetId = targetId,
            sceneUnderstanding = scene
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = VisionUiState(
            detections = listOf(
                VisionDetection(label = "8051 Microcontroller Chip", confidence = 0.98f, boundingBox = "[60, 100, 180, 140]"),
                VisionDetection(label = "ESP32 Wi-Fi Chassis Target", confidence = 0.95f, boundingBox = "[260, 80, 120, 220]"),
                VisionDetection(label = "Logic Analyzer Probe", confidence = 0.89f, boundingBox = "[40, 260, 100, 100]")
            )
        )
    )

    fun captureAndAnalyzeFrame() {
        viewModelScope.launch {
            visionProcessor.analyzeFrame(byteArrayOf())
        }
    }

    fun toggleFlash() {
        _isFlashOn.value = !_isFlashOn.value
    }

    fun toggleRealtimeAnalysis(enable: Boolean) {
        if (enable) {
            visionProcessor.startRealtimeAnalysis()
        } else {
            visionProcessor.stopRealtimeAnalysis()
        }
    }

    fun selectTargetTrack(trackId: String?) {
        _selectedTargetId.value = trackId
        visionProcessor.selectTrackingTarget(trackId)
    }

    fun requestSceneUnderstanding() {
        viewModelScope.launch {
            visionProcessor.interpretScene("ANALYZE_ROBOTICS_ENVIRONMENT")
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
