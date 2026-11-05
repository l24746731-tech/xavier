package com.example.xavier.domain.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class InitiativeLevel {
    OFF,
    LOW,
    NORMAL,
    HIGH
}

data class FeatureSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val featureName: String,
    val reason: String,
    val expectedBenefit: String,
    val securityConsiderations: String,
    val isDraftBacklogItem: Boolean = false
)

data class KnowledgeGap(
    val missingContextType: String,
    val contextualQuestion: String
)

/**
 * XAVIER Curiosity & Initiative Engine.
 * Allows the companion to identify missing information, ask proactive contextual questions,
 * and suggest features without becoming intrusive.
 */
class CuriosityEngine(
    private val capabilityRegistry: CapabilityRegistry
) {
    private val _initiativeLevel = MutableStateFlow(InitiativeLevel.NORMAL)
    val initiativeLevel: StateFlow<InitiativeLevel> = _initiativeLevel.asStateFlow()

    private val _activeSuggestions = MutableStateFlow<List<FeatureSuggestion>>(emptyList())
    val activeSuggestions: StateFlow<List<FeatureSuggestion>> = _activeSuggestions.asStateFlow()

    fun setInitiativeLevel(level: InitiativeLevel) {
        _initiativeLevel.value = level
    }

    /**
     * Inspects current prompt and context to identify knowledge gaps.
     * Returns a relevant question if critical information is missing.
     */
    fun evaluateKnowledgeGaps(prompt: String, activeContext: String): KnowledgeGap? {
        if (_initiativeLevel.value == InitiativeLevel.OFF) return null

        val lowerPrompt = prompt.lowercase()

        // Example logic:
        if (lowerPrompt.contains("track") && !lowerPrompt.contains("object") && !lowerPrompt.contains("person")) {
            return KnowledgeGap(
                missingContextType = "TARGET_OBJECT",
                contextualQuestion = "I can track objects, but I do not know which object you want me to prioritize. What should I look for?"
            )
        }

        if (lowerPrompt.contains("remember this project") && !activeContext.contains("project_title")) {
            return KnowledgeGap(
                missingContextType = "PROJECT_METADATA",
                contextualQuestion = "Would you like me to remember this project decision under a specific project name?"
            )
        }

        if (lowerPrompt.contains("task") && lowerPrompt.contains("add") && !lowerPrompt.contains("done") && !lowerPrompt.contains("complete")) {
            if (_initiativeLevel.value == InitiativeLevel.HIGH || _initiativeLevel.value == InitiativeLevel.NORMAL) {
                return KnowledgeGap(
                    missingContextType = "TASK_CRITERIA",
                    contextualQuestion = "I noticed this task has no completion criteria. Should we define them?"
                )
            }
        }

        return null
    }

    /**
     * Inspects capability registry for unused or missing tools to propose improvements.
     */
    fun discoverFeatures() {
        if (_initiativeLevel.value == InitiativeLevel.OFF || _initiativeLevel.value == InitiativeLevel.LOW) return

        val tools = capabilityRegistry.getAvailableTools()
        val suggestions = mutableListOf<FeatureSuggestion>()

        if (tools.none { it.toolId == "WAKE_WORD" }) {
            suggestions.add(
                FeatureSuggestion(
                    featureName = "Offline Wake Word",
                    reason = "Push-to-talk requires manual interaction.",
                    expectedBenefit = "Allows hands-free communication via 'Hey Xavier'.",
                    securityConsiderations = "Requires background microphone access. Local processing ensures privacy.",
                    isDraftBacklogItem = true
                )
            )
        }

        _activeSuggestions.value = suggestions
    }
}
