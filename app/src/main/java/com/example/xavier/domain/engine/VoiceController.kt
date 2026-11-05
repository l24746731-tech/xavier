package com.example.xavier.domain.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Interface for Voice Speech-to-Text and Text-to-Speech Controller.
 */
interface VoiceController {
    val isListening: StateFlow<Boolean>
    val isSpeaking: StateFlow<Boolean>
    val lastRecognizedSpeech: StateFlow<String>
    fun startListening()
    fun stopListening()
    suspend fun speak(text: String)
}

/**
 * Placeholder default implementation of [VoiceController].
 */
class DefaultVoiceController : VoiceController {
    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastRecognizedSpeech = MutableStateFlow("")
    override val lastRecognizedSpeech: StateFlow<String> = _lastRecognizedSpeech.asStateFlow()

    override fun startListening() {
        _isListening.value = true
    }

    override fun stopListening() {
        _isListening.value = false
        _lastRecognizedSpeech.value = "Initiate autonomous patrol mode."
    }

    override suspend fun speak(text: String) {
        _isSpeaking.value = true
        delay(1000)
        _isSpeaking.value = false
    }
}
