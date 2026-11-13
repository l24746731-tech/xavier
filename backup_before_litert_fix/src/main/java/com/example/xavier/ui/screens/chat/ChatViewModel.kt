package com.example.xavier.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.xavier.data.models.ChatMessage
import com.example.xavier.data.models.ChecklistItem
import com.example.xavier.data.models.MessageSender
import com.example.xavier.data.repository.ConversationRepository
import com.example.xavier.data.repository.MemoryRepository
import com.example.xavier.domain.engine.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            sender = MessageSender.SYSTEM,
            text = "XAVIER Local Intelligence System Ready. Type or speak to begin."
        ),
        ChatMessage(
            sender = MessageSender.XAVIER,
            text = "Greetings Commander! Hardware sensors linked. Here is your study roadmap for today:",
            checklistItems = listOf(
                ChecklistItem(title = "Review ESP32 Pinout & GPIO Matrix", isChecked = true),
                ChecklistItem(title = "Study 8051 Timer/Counter Registers (TMOD, TCON)", isChecked = false),
                ChecklistItem(title = "Test UART Serial Communication at 115200 Baud", isChecked = false)
            )
        )
    ),
    val inputText: String = "",
    val isAiThinking: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val latestReasoningSteps: List<AgentThoughtStep> = emptyList(),
    val currentProviderMode: AiProviderMode = AiProviderMode.LOCAL
)

class ChatViewModel(
    private val conversationRepository: ConversationRepository? = null,
    private val memoryRepository: MemoryRepository? = null,
    private val aiEngine: LocalAiEngine = LiteRtLocalAiEngine(),
    private val voiceController: VoiceController = DefaultVoiceController(),
    private val cognitiveLoop: XavierMindCognitiveLoop? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null

    init {
        conversationRepository?.let { repo ->
            viewModelScope.launch {
                repo.getAllMessages().collect { msgs ->
                    if (msgs.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(messages = msgs)
                    }
                }
            }
        }

        cognitiveLoop?.let { loop ->
            viewModelScope.launch {
                loop.loopState.collect { loopStat ->
                    _uiState.value = _uiState.value.copy(
                        latestReasoningSteps = loopStat.reasoningSteps,
                        isAiThinking = (loopStat.currentPhase != CognitiveCyclePhase.IDLE)
                    )
                }
            }
        }
    }

    fun onInputTextChanged(newText: String) {
        _uiState.value = _uiState.value.copy(inputText = newText)
    }

    fun onSuggestionClicked(suggestion: String) {
        val prompt = when (suggestion.lowercase()) {
            "explain" -> "Explain 8051 interrupt architecture and SFRs"
            "summarize" -> "Summarize current ESP32 memory & telemetry status"
            "plan" -> "Plan today's microcontroller study schedule"
            "code" -> "Code C example for 8051 Timer 0 in Mode 1"
            else -> suggestion
        }
        _uiState.value = _uiState.value.copy(inputText = prompt)
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return

        val userMsg = ChatMessage(sender = MessageSender.USER, text = text)

        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMsg,
            inputText = "",
            isAiThinking = true
        )

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            conversationRepository?.insertMessage(userMsg)

            val responseText = try {
                if (cognitiveLoop != null) {
                    cognitiveLoop.executeCognitiveCycle(text)
                } else {
                    aiEngine.generateResponse(text)
                }
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(isAiThinking = false)
                return@launch
            } catch (e: Exception) {
                "Error generating response: ${e.message}"
            }

            val checklist = createChecklistForPrompt(text)

            val aiMsg = ChatMessage(
                sender = MessageSender.XAVIER,
                text = responseText,
                checklistItems = checklist
            )

            conversationRepository?.insertMessage(aiMsg)
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + aiMsg,
                isAiThinking = false
            )
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        viewModelScope.launch {
            (aiEngine as? LiteRtLocalAiEngine)?.cancelProcess()
        }
        _uiState.value = _uiState.value.copy(isAiThinking = false)
    }

    fun sendVoiceMessage(spokenText: String) {
        onInputTextChanged(spokenText)
        sendMessage()
    }

    fun clearChatHistory() {
        generationJob?.cancel()
        _uiState.value = _uiState.value.copy(
            messages = listOf(
                ChatMessage(
                    sender = MessageSender.SYSTEM,
                    text = "XAVIER Session Cleared. Ready for new instructions."
                )
            ),
            isAiThinking = false
        )
    }

    fun switchAiMode(mode: AiProviderMode) {
        _uiState.value = _uiState.value.copy(currentProviderMode = mode)
    }

    fun regenerateLastResponse() {
        val messages = _uiState.value.messages
        val lastUserMsg = messages.lastOrNull { it.sender == MessageSender.USER } ?: return

        val trimmedMessages = if (messages.lastOrNull()?.sender == MessageSender.XAVIER) {
            messages.dropLast(1)
        } else {
            messages
        }

        _uiState.value = _uiState.value.copy(
            messages = trimmedMessages,
            isAiThinking = true
        )

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val responseText = try {
                if (cognitiveLoop != null) {
                    cognitiveLoop.executeCognitiveCycle(lastUserMsg.text)
                } else {
                    aiEngine.generateResponse(lastUserMsg.text)
                }
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(isAiThinking = false)
                return@launch
            } catch (e: Exception) {
                "Error generating response: ${e.message}"
            }

            val checklist = createChecklistForPrompt(lastUserMsg.text)

            val aiMsg = ChatMessage(
                sender = MessageSender.XAVIER,
                text = responseText,
                checklistItems = checklist
            )

            conversationRepository?.insertMessage(aiMsg)
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + aiMsg,
                isAiThinking = false
            )
        }
    }

    private fun createChecklistForPrompt(prompt: String): List<ChecklistItem> {
        return when {
            prompt.contains("plan", ignoreCase = true) || prompt.contains("study", ignoreCase = true) -> listOf(
                ChecklistItem(title = "Read Chapter 4: Interrupt Vectors", isChecked = false),
                ChecklistItem(title = "Simulate 8051 Code in Keil / Proteus", isChecked = false),
                ChecklistItem(title = "Flash ESP32 Firmware Update", isChecked = false)
            )
            prompt.contains("code", ignoreCase = true) -> listOf(
                ChecklistItem(title = "Configure TMOD = 0x01 (Timer 0 Mode 1)", isChecked = true),
                ChecklistItem(title = "Set TH0 and TL0 initial values", isChecked = false),
                ChecklistItem(title = "Enable TR0 and monitor TF0 flag", isChecked = false)
            )
            prompt.contains("explain", ignoreCase = true) -> listOf(
                ChecklistItem(title = "IE Register: EA, EX0, ET0, EX1, ET1, ES", isChecked = false),
                ChecklistItem(title = "IP Register: Interrupt Priority levels", isChecked = false)
            )
            else -> emptyList()
        }
    }

    fun toggleChecklistItem(messageId: String, checklistItemId: String) {
        val updatedMessages = _uiState.value.messages.map { msg ->
            if (msg.id == messageId) {
                val updatedItems = msg.checklistItems.map { item ->
                    if (item.id == checklistItemId) {
                        item.copy(isChecked = !item.isChecked)
                    } else item
                }
                msg.copy(checklistItems = updatedItems)
            } else msg
        }
        _uiState.value = _uiState.value.copy(messages = updatedMessages)
    }

    fun toggleVoiceListening() {
        val currentlyListening = _uiState.value.isListening
        if (currentlyListening) {
            voiceController.stopListening()
            _uiState.value = _uiState.value.copy(
                isListening = false,
                inputText = voiceController.lastRecognizedSpeech.value
            )
        } else {
            voiceController.startListening()
            _uiState.value = _uiState.value.copy(isListening = true)
        }
    }
}

class ChatViewModelFactory(
    private val conversationRepository: ConversationRepository,
    private val memoryRepository: MemoryRepository,
    private val aiEngine: LocalAiEngine,
    private val voiceController: VoiceController,
    private val cognitiveLoop: XavierMindCognitiveLoop? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ChatViewModel(conversationRepository, memoryRepository, aiEngine, voiceController, cognitiveLoop) as T
    }
}
