package com.example.xavier.domain.engine

import com.example.xavier.data.models.OperationalState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * XAVIER CORE — CENTRAL UNIFIED COGNITIVE SYSTEM
 * Coordinates identity, personality, reasoning, capability registry, perception,
 * world model, and curiosity engine into one technological intelligence.
 */
class XavierCore(
    val identityEngine: IdentityEngine = IdentityEngine(),
    val personalityEngine: XavierPersonalityEngine = XavierPersonalityEngine(),
    val aiRouter: AiRouter,
    val cognitiveLoop: XavierMindCognitiveLoop,
    val conversationManager: XavierConversationManager,
    val curiosityEngine: CuriosityEngine,
    val capabilityRegistry: CapabilityRegistry = CapabilityRegistry(),
    val worldModelEngine: WorldModelEngine = WorldModelEngine(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    init {
        // Synchronize Holographic Core States with Cognitive Loop Phases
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
     * Entry point for user queries entering XAVIER's central intelligence.
     */
    suspend fun processQuery(query: String): String {
        personalityEngine.onUserSpeechStart()

        // 1. Evaluate for Curiosity & Meaningful Knowledge Gaps
        val knowledgeGap = curiosityEngine.evaluateKnowledgeGaps(query, "ActiveProjectContext")
        if (knowledgeGap != null) {
            personalityEngine.setOperationalState(OperationalState.SPEAKING)
            val gapQuestion = knowledgeGap.contextualQuestion
            conversationManager.processUserPrompt(query)
            return gapQuestion
        }

        // 2. Pass into Cognitive Cycle (PERCEIVE -> UNDERSTAND -> RECALL -> REASON -> PLAN -> ACT -> LEARN)
        personalityEngine.onAiThinkingStart()
        val response = cognitiveLoop.executeCognitiveCycle(query)

        // 3. Complete response turn
        personalityEngine.setOperationalState(OperationalState.SPEAKING)
        return response
    }
}
