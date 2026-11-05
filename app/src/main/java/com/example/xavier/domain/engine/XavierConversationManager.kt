package com.example.xavier.domain.engine

import com.example.xavier.data.models.ChatMessage
import com.example.xavier.data.models.MessageSender
import com.example.xavier.data.repository.ConversationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class ConversationSessionState(
    val sessionId: String = UUID.randomUUID().toString(),
    val messages: List<ChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val currentTopic: String = "General Assistant"
)

/**
 * Dedicated Manager for Multi-Turn JARVIS-Style Conversational Engine.
 */
class XavierConversationManager(
    private val aiRouter: LocalAiEngine,
    private val conversationRepository: ConversationRepository? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    private val _sessionState = MutableStateFlow(ConversationSessionState())
    val sessionState: StateFlow<ConversationSessionState> = _sessionState.asStateFlow()

    private var activeGenerationJob: Job? = null

    init {
        conversationRepository?.let { repo ->
            scope.launch {
                repo.getAllMessages().collect { msgs ->
                    if (msgs.isNotEmpty()) {
                        _sessionState.value = _sessionState.value.copy(messages = msgs)
                    }
                }
            }
        }
    }

    fun processUserPrompt(promptText: String, onResponseComplete: ((String) -> Unit)? = null) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty()) return

        val userMessage = ChatMessage(
            sender = MessageSender.USER,
            text = trimmed
        )

        val updatedMessages = _sessionState.value.messages + userMessage
        _sessionState.value = _sessionState.value.copy(
            messages = updatedMessages,
            isGenerating = true
        )

        scope.launch {
            conversationRepository?.insertMessage(userMessage)
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = scope.launch {
            try {
                // Construct multi-turn contextual prompt
                val contextPrompt = buildContextualPrompt(trimmed, _sessionState.value.messages)
                val aiResponseText = aiRouter.generateResponse(contextPrompt)

                val aiMessage = ChatMessage(
                    sender = MessageSender.XAVIER,
                    text = aiResponseText
                )

                val finalMessages = _sessionState.value.messages + aiMessage
                _sessionState.value = _sessionState.value.copy(
                    messages = finalMessages,
                    isGenerating = false
                )

                conversationRepository?.insertMessage(aiMessage)
                onResponseComplete?.invoke(aiResponseText)
            } catch (e: Exception) {
                val errorMessage = ChatMessage(
                    sender = MessageSender.SYSTEM,
                    text = "Conversation Error: ${e.message ?: "Failed to generate response"}"
                )
                _sessionState.value = _sessionState.value.copy(
                    messages = _sessionState.value.messages + errorMessage,
                    isGenerating = false
                )
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        _sessionState.value = _sessionState.value.copy(isGenerating = false)
    }

    fun startNewSession() {
        _sessionState.value = ConversationSessionState(
            sessionId = UUID.randomUUID().toString(),
            messages = emptyList()
        )
    }

    private fun buildContextualPrompt(newPrompt: String, history: List<ChatMessage>): String {
        if (history.size <= 1) return newPrompt

        val recentTurns = history.takeLast(6)
            .joinToString(separator = "\n") { "${it.sender.name}: ${it.text}" }

        return "Recent Conversation Context:\n$recentTurns\n\nUser: $newPrompt\nXavier:"
    }
}
