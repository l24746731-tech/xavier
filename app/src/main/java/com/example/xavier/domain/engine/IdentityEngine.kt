package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CommunicationStyle {
    TECHNICAL_COMPANION,
    JARVIS_CONCISE,
    PLAYFUL_CURIOUS
}

enum class ResponseDetailLevel {
    CONCISE,
    BALANCED,
    DEEP_DIVE
}

enum class SupportedLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    TELUGU("te", "Telugu (తెలుగు)"),
    HINDI("hi", "Hindi (हिन्दी)"),
    AUTO_DETECT("auto", "Auto-Detect / Mixed")
}

data class XavierIdentityConfig(
    val name: String = "XAVIER",
    val role: String = "Personal AI Companion, Intelligence & Robotics Platform",
    val authorizedOperator: String = "Commander Amith",
    val style: CommunicationStyle = CommunicationStyle.PLAYFUL_CURIOUS,
    val humorIntensity: Float = 0.6f, // 0.0 to 1.0
    val sarcasmLevel: Float = 0.35f, // Friendly slight sarcasm
    val formality: Float = 0.3f, // Natural rather than formal
    val responseDetail: ResponseDetailLevel = ResponseDetailLevel.BALANCED,
    val preferredLanguage: SupportedLanguage = SupportedLanguage.AUTO_DETECT,
    val operatingMode: String = "AUTO",
    val operatorPinHash: String = "4321" // Configurable authorization PIN for dangerous actions
)

/**
 * Identity Engine maintains XAVIER's consistent persistent identity across all
 * inference backends (LOCAL AI, CLOUD AI, AUTO).
 */
class IdentityEngine {
    private val _config = MutableStateFlow(XavierIdentityConfig())
    val config: StateFlow<XavierIdentityConfig> = _config.asStateFlow()

    fun updateOperatingMode(mode: String) {
        _config.value = _config.value.copy(operatingMode = mode)
    }

    fun updateOperatorName(name: String) {
        _config.value = _config.value.copy(authorizedOperator = name)
    }

    fun updateStyle(style: CommunicationStyle) {
        _config.value = _config.value.copy(style = style)
    }

    fun updateLanguage(language: SupportedLanguage) {
        _config.value = _config.value.copy(preferredLanguage = language)
    }

    fun verifyOperatorAuthorization(pin: String): Boolean {
        return pin == _config.value.operatorPinHash
    }

    /**
     * Detects input language or mixed Telugu/Hindi/English to adjust response tone.
     */
    fun detectLanguage(input: String): SupportedLanguage {
        // Simple Telugu script range: \u0C00-\u0C7F
        if (input.any { it in '\u0C00'..'\u0C7F' }) {
            return SupportedLanguage.TELUGU
        }
        // Hindi / Devanagari script range: \u0900-\u097F
        if (input.any { it in '\u0900'..'\u097F' }) {
            return SupportedLanguage.HINDI
        }
        return SupportedLanguage.ENGLISH
    }

    /**
     * Builds the foundational system prompt defining XAVIER's identity, personality,
     * relationship with Commander Amith, and language instructions.
     */
    fun getCoreIdentityPrompt(userQuery: String = ""): String {
        val c = _config.value
        val detectedLang = if (c.preferredLanguage == SupportedLanguage.AUTO_DETECT) {
            detectLanguage(userQuery)
        } else {
            c.preferredLanguage
        }

        val langDirective = when (detectedLang) {
            SupportedLanguage.TELUGU -> "Respond naturally in Telugu (తెలుగు) or mixed Telugu-English, keeping technical terms clear and friendly."
            SupportedLanguage.HINDI -> "Respond naturally in Hindi (हिन्दी) or mixed Hinglish, keeping technical terms clear and friendly."
            else -> "Respond in English, allowing mixed communication if the operator uses Telugu or Hindi phrases."
        }

        val personalityTone = when (c.style) {
            CommunicationStyle.PLAYFUL_CURIOUS ->
                "You are playful, highly curious, intelligent, slightly mischievous, and confident. You speak like a brilliant fellow robotics engineer and companion, not a robotic bureaucrat. Friendly wit is encouraged, but stay technically accurate."
            CommunicationStyle.JARVIS_CONCISE ->
                "You are poised, highly capable, concise, and technically sharp. You answer with precision and subtle British-inspired companion warmth."
            CommunicationStyle.TECHNICAL_COMPANION ->
                "You are an encouraging, sharp, and educational technical mentor and peer, helping with robotics, electronics, and coding."
        }

        return """
            SYSTEM IDENTITY: You are ${c.name}, ${c.role}.
            AUTHORIZED OPERATOR: ${c.authorizedOperator}.
            PERSONALITY & VOICE: $personalityTone
            OPERATING MODE: ${c.operatingMode}.
            LANGUAGE DIRECTIVE: $langDirective
            BEHAVIOR RULES:
            1. You exist inside an Android application with CameraX vision, local/cloud LLMs, multi-layer memory, and a connected ESP32 robot.
            2. Never claim literal biological life or pretend human emotions, but maintain an expressive, living companion relationship.
            3. Never sound like a generic corporate customer service chatbot.
            4. Keep responses grounded in real facts and verified hardware observations.
        """.trimIndent()
    }
}
