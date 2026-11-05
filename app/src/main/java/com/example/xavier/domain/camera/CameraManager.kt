package com.example.xavier.domain.camera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CameraManager {
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null

    private val _isCameraActive = MutableStateFlow(false)
    val isCameraActive: StateFlow<Boolean> = _isCameraActive.asStateFlow()

    private val _lensFacing = MutableStateFlow(CameraSelector.LENS_FACING_BACK)
    val lensFacing: StateFlow<Int> = _lensFacing.asStateFlow()

    private val _isFlashEnabled = MutableStateFlow(false)
    val isFlashEnabled: StateFlow<Boolean> = _isFlashEnabled.asStateFlow()

    fun bindCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        imageAnalysis: ImageAnalysis? = null
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()
            cameraProvider = provider

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(_lensFacing.value)
                .build()

            try {
                provider.unbindAll()
                camera = if (imageAnalysis != null) {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } else {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview
                    )
                }
                _isCameraActive.value = true
                applyFlashState()
            } catch (exc: Exception) {
                exc.printStackTrace()
                _isCameraActive.value = false
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun startCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        imageAnalysis: ImageAnalysis? = null
    ) {
        bindCamera(context, lifecycleOwner, previewView, imageAnalysis)
    }

    fun stopCamera() {
        cameraProvider?.unbindAll()
        camera = null
        _isCameraActive.value = false
        _isFlashEnabled.value = false
    }

    fun toggleCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        imageAnalysis: ImageAnalysis? = null
    ) {
        if (_isCameraActive.value) {
            stopCamera()
        } else {
            startCamera(context, lifecycleOwner, previewView, imageAnalysis)
        }
    }

    fun toggleLensFacing(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        imageAnalysis: ImageAnalysis? = null
    ) {
        val newLensFacing = if (_lensFacing.value == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        _lensFacing.value = newLensFacing
        if (_isCameraActive.value) {
            bindCamera(context, lifecycleOwner, previewView, imageAnalysis)
        }
    }

    fun toggleFlash() {
        val newFlashState = !_isFlashEnabled.value
        _isFlashEnabled.value = newFlashState
        applyFlashState()
    }

    private fun applyFlashState() {
        camera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(_isFlashEnabled.value)
            }
        }
    }

    fun unbindAll() {
        stopCamera()
    }
}
