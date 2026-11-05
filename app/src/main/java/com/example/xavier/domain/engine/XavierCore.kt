package com.example.xavier.domain.engine

import com.example.xavier.data.models.OperationalState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * XAVIER CORE — CENTRAL COGNITIVE SYSTEM
 * Coordinates identity, personality, reasoning, capability registry, and perception.
 */
class XavierCore(
    val identityEngine: IdentityEngine = IdentityEngine(),
    val personalityEngine: XavierPersonalityEngine = XavierPersonalityEngine(),
    val aiRouter: AiRouter,
    val cognitiveLoop: XavierMindCognitiveLoop,
    val conversationManager: XavierConversationManager,
    val curiosityEngine: CuriosityEngine,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    init {
        // Synchronize UI animations with Cognitive Loop States
        scope.launch {
            cognitiveLoop.loopState.collect { state ->
                when (state.currentPhase) {
                    CognitiveCyclePhase.IDLE -> personalityEngine.setOperationalState(OperationalState.IDLE)
                    CognitiveCyclePhase.PERCEIVE -> personalityEngine.onUserSpeechStart()
                    CognitiveCyclePhase.UNDERSTAND, CognitiveCyclePhase.RECALL, CognitiveCyclePhase.REASON, CognitiveCyclePhase.PLAN ->
                        personalityEngine.onAiThinkingStart()
                    CognitiveCyclePhase.ACT -> personalityEngine.setOperationalState(OperationalState.EXECUTING)
                    CognitiveCyclePhase.EVALUATE, CognitiveCyclePhase.LEARN ->
                        personalityEngine.setOperationalState(OperationalState.OBSERVING)
                }
            }
        }
    }

    fun onApplicationStart() {
        personalityEngine.setOperationalState(OperationalState.IDLE)
        curiosityEngine.discoverFeatures()
    }

    /**
     * Entry point for standard text/voice queries hitting the central intelligence.
     */
    suspend fun processQuery(query: String) {
        personalityEngine.onUserSpeechStart()

        // 1. Check for Curiosity/Knowledge Gaps
        val knowledgeGap = curiosityEngine.evaluateKnowledgeGaps(query, "activeContextPlaceholder")
        if (knowledgeGap != null) {
            personalityEngine.onErrorOrConfusion()
            conversationManager.processUserPrompt(query) // Add user query
            // Instead of reasoning, output the contextual question
            conversationManager.processUserPrompt(knowledgeGap.contextualQuestion) // Should ideally be injected as AI message
            personalityEngine.setOperationalState(OperationalState.SPEAKING)
            return
        }

        // 2. Inject core identity
        val identityContext = identityEngine.getCoreIdentityPrompt()

        personalityEngine.onAiThinkingStart()

        // 3. Pass through the cognitive loop (PERCEIVE -> REASON -> ACT)
        val response = cognitiveLoop.executeCognitiveCycle(query)

        // 4. Record to Conversation Manager
        conversationManager.processUserPrompt(query) // This handles passing to AI Router inside currently, but should just log.

        personalityEngine.setOperationalState(OperationalState.SPEAKING)
    }
}
