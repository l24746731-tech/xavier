package com.example.xavier.domain.engine

import com.example.xavier.data.models.OperationalState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Operational State Engine mapping application events to Holographic Core states.
 */
class XavierPersonalityEngine {
    private val _currentOperationalState = MutableStateFlow(OperationalState.IDLE)
    val currentOperationalState: StateFlow<OperationalState> = _currentOperationalState.asStateFlow()

    fun onUserSpeechStart() {
        _currentOperationalState.value = OperationalState.LISTENING
    }

    fun onAiThinkingStart() {
        _currentOperationalState.value = OperationalState.THINKING
    }

    fun onFaceDetected() {
        _currentOperationalState.value = OperationalState.OBSERVING
    }

    fun onObjectDetected() {
        _currentOperationalState.value = OperationalState.TRACKING
    }

    fun onTaskCompleted() {
        _currentOperationalState.value = OperationalState.IDLE
    }

    fun onErrorOrConfusion() {
        _currentOperationalState.value = OperationalState.ERROR
    }

    fun setOperationalState(state: OperationalState) {
        _currentOperationalState.value = state
    }
}
