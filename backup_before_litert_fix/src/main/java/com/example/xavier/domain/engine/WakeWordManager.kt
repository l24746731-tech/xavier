package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manager for optional local "Hey Xavier" wake-word detection.
 */
class WakeWordManager {
    private val _isWakeWordListening = MutableStateFlow(false)
    val isWakeWordListening: StateFlow<Boolean> = _isWakeWordListening.asStateFlow()

    private var onWakeWordTriggered: (() -> Unit)? = null

    fun enableWakeWord(onTriggered: () -> Unit) {
        onWakeWordTriggered = onTriggered
        _isWakeWordListening.value = true
    }

    fun disableWakeWord() {
        _isWakeWordListening.value = false
        onWakeWordTriggered = null
    }

    fun simulateWakeWordTrigger() {
        if (_isWakeWordListening.value) {
            onWakeWordTriggered?.invoke()
        }
    }
}
