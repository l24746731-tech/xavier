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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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
    val attachedUri: String? = null,
    val attachedType: String? = null,
    val attachedName: String? = null,
    val isDeepThinkEnabled: Boolean = false,
    val isSearchEnabled: Boolean = false,
    val isLocalAiOnly: Boolean = false,
    val isVisionTrackEnabled: Boolean = false,
    val isAiThinking: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val latestReasoningSteps: List<AgentThoughtStep> = emptyList(),
    val currentProviderMode: AiProviderMode = AiProviderMode.LOCAL
)

class ChatViewModel(
    private val conversationRepository: ConversationRepository? = null,
    private val memoryRepository: MemoryRepository? = null,
    private val aiEngine: LocalAiEngine = DefaultLocalAiEngine(),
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

        viewModelScope.launch {
            voiceController.lastRecognizedSpeech.collect { speech ->
                if (_uiState.value.isListening) {
                    _uiState.value = _uiState.value.copy(inputText = speech)
                }
            }
        }
    }

    fun onInputTextChanged(newText: String) {
        _uiState.value = _uiState.value.copy(inputText = newText)
    }

    fun toggleDeepThink() {
        _uiState.value = _uiState.value.copy(isDeepThinkEnabled = !_uiState.value.isDeepThinkEnabled)
    }

    fun toggleSearch() {
        _uiState.value = _uiState.value.copy(isSearchEnabled = !_uiState.value.isSearchEnabled)
    }

    fun toggleLocalAi() {
        _uiState.value = _uiState.value.copy(isLocalAiOnly = !_uiState.value.isLocalAiOnly)
    }

    fun toggleVisionTrack() {
        _uiState.value = _uiState.value.copy(isVisionTrackEnabled = !_uiState.value.isVisionTrackEnabled)
    }

    fun setAttachment(uri: String, type: String, name: String) {
        _uiState.value = _uiState.value.copy(
            attachedUri = uri,
            attachedType = type,
            attachedName = name
        )
    }

    fun clearAttachment() {
        _uiState.value = _uiState.value.copy(
            attachedUri = null,
            attachedType = null,
            attachedName = null
        )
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
        val attUri = _uiState.value.attachedUri
        val attType = _uiState.value.attachedType
        val attName = _uiState.value.attachedName

        if (text.isEmpty() && attUri == null) return

        val userMsgText = if (text.isEmpty()) "Uploaded attachment: ${attName ?: "media"}" else text

        val userMsg = ChatMessage(
            sender = MessageSender.USER,
            text = userMsgText,
            attachmentUri = attUri,
            attachmentType = attType,
            attachmentName = attName
        )

        val isDeepThink = _uiState.value.isDeepThinkEnabled
        val isSearch = _uiState.value.isSearchEnabled
        val isVision = _uiState.value.isVisionTrackEnabled

        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMsg,
            inputText = "",
            attachedUri = null,
            attachedType = null,
            attachedName = null,
            isAiThinking = true
        )

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            conversationRepository?.insertMessage(userMsg)

            // Construct effective system-guided prompt
            val promptBuilder = StringBuilder()
            if (isDeepThink) {
                promptBuilder.append("[DEEP THINKING (R1) MODE ACTIVE: Perform step-by-step logic and allocate expanded reasoning token budget.]\n")
            }
            if (isSearch) {
                promptBuilder.append("[SEARCH / KNOWLEDGE RETRIEVAL MODE ACTIVE: Cross-reference external knowledge context.]\n")
            }
            if (isVision) {
                promptBuilder.append("[VISION TRACK MODE ACTIVE: Synthesize spatial sensor and camera telemetry.]\n")
            }
            if (attUri != null) {
                promptBuilder.append("[ATTACHMENT: Name=${attName ?: "file"}, Type=${attType ?: "media"}, URI=$attUri]\n")
            }
            promptBuilder.append(userMsgText)

            val fullPrompt = promptBuilder.toString()
            val aiMsgId = UUID.randomUUID().toString()

            val placeholderAiMsg = ChatMessage(
                id = aiMsgId,
                sender = MessageSender.XAVIER,
                text = "..."
            )

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    messages = _uiState.value.messages + placeholderAiMsg
                )
            }

            var accumulatedText = ""
            try {
                if (cognitiveLoop != null) {
                    cognitiveLoop.executeCognitiveCycleStream(fullPrompt).collect { tokenChunk ->
                        accumulatedText += tokenChunk
                        val currentText = accumulatedText
                        withContext(Dispatchers.Main) {
                            _uiState.value = _uiState.value.copy(
                                messages = _uiState.value.messages.map { m ->
                                    if (m.id == aiMsgId) m.copy(text = currentText) else m
                                }
                            )
                        }
                    }
                } else {
                    aiEngine.streamResponse(fullPrompt).collect { tokenChunk ->
                        accumulatedText += tokenChunk
                        val currentText = accumulatedText
                        withContext(Dispatchers.Main) {
                            _uiState.value = _uiState.value.copy(
                                messages = _uiState.value.messages.map { m ->
                                    if (m.id == aiMsgId) m.copy(text = currentText) else m
                                }
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(isAiThinking = false)
                }
                return@launch
            } catch (e: Exception) {
                accumulatedText = "Error generating response: ${e.message}"
            }

            val responseContent = accumulatedText.ifEmpty { "System processing complete." }
            val checklist = createChecklistForPrompt(responseContent)

            val finalAiMsg = ChatMessage(
                id = aiMsgId,
                sender = MessageSender.XAVIER,
                text = responseContent,
                checklistItems = checklist
            )

            conversationRepository?.insertMessage(finalAiMsg)

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    messages = _uiState.value.messages.map { m ->
                        if (m.id == aiMsgId) finalAiMsg else m
                    },
                    isAiThinking = false
                )
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        viewModelScope.launch {
            aiEngine.cancelProcess()
        }
        _uiState.value = _uiState.value.copy(isAiThinking = false)
    }

    fun sendVoiceMessage(spokenText: String) {
        onInputTextChanged(spokenText)
        sendMessage()
    }

    fun clearChatHistory() {
        generationJob?.cancel()
        viewModelScope.launch {
            conversationRepository?.clearAllMessages()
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

            val checklist = createChecklistForPrompt(responseText)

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

    private fun createChecklistForPrompt(responseText: String): List<ChecklistItem> {
        val checklist = mutableListOf<ChecklistItem>()
        val lines = responseText.split("\n")
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("- [ ]") || trimmed.startsWith("* [ ]")) {
                checklist.add(ChecklistItem(title = trimmed.substring(5).trim(), isChecked = false))
            } else if (trimmed.startsWith("- [x]") || trimmed.startsWith("* [x]") || trimmed.startsWith("- [X]")) {
                checklist.add(ChecklistItem(title = trimmed.substring(5).trim(), isChecked = true))
            }
        }
        return checklist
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
