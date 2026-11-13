package com.example.xavier.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.xavier.data.models.OperationalState
import com.example.xavier.domain.engine.XavierCore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeInteractiveState(
    val operationalState: OperationalState = OperationalState.IDLE,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val greetingText: String = "GREETINGS COMMANDER",
    val greetingSubtext: String = "XAVIER Local Intelligence Operational",
    val isScanning: Boolean = false
)

data class HomeUiState(
    val operationalState: OperationalState = OperationalState.IDLE,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val greetingText: String = "GREETINGS COMMANDER",
    val greetingSubtext: String = "XAVIER Local Intelligence Operational",
    val activeTasksCount: Int = 3,
    val totalMemoriesCount: Int = 12,
    val systemStatusText: String = "ONLINE"
)

class HomeViewModel(
    private val xavierCore: XavierCore? = null,
    private val memoryStore: com.example.xavier.domain.engine.MemoryStore? = null
) : ViewModel() {

    private val _interactiveState = MutableStateFlow(HomeInteractiveState())
    private val _activeTasks = MutableStateFlow(4)
    private val _memoriesCount = MutableStateFlow(0)

    init {
        xavierCore?.let { core ->
            viewModelScope.launch {
                core.personalityEngine.currentOperationalState.collect { opState ->
                    setOperationalState(opState)
                }
            }
        }
        memoryStore?.let { store ->
            viewModelScope.launch {
                store.memories.collect { list ->
                    _memoriesCount.value = list.size
                }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _interactiveState,
        _activeTasks,
        _memoriesCount
    ) { interactive, tasks, memories ->
        HomeUiState(
            operationalState = interactive.operationalState,
            isListening = interactive.isListening,
            isSpeaking = interactive.isSpeaking,
            greetingText = interactive.greetingText,
            greetingSubtext = interactive.greetingSubtext,
            activeTasksCount = tasks,
            totalMemoriesCount = memories,
            systemStatusText = if (interactive.isListening) "LISTENING" else "ONLINE"
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    fun onMicClicked() {
        _interactiveState.update { state ->
            val nextListening = !state.isListening
            val nextState = if (nextListening) OperationalState.LISTENING else OperationalState.IDLE
            val nextSubtext = if (nextListening) "Listening for voice instructions..." else "XAVIER System Online & Ready"
            state.copy(
                isListening = nextListening,
                operationalState = nextState,
                greetingSubtext = nextSubtext
            )
        }
    }

    fun setOperationalState(state: OperationalState) {
        _interactiveState.update { currentState ->
            val subtext = when (state) {
                OperationalState.IDLE -> "Standing by. Optical sensors online."
                OperationalState.LISTENING -> "Listening for voice commands..."
                OperationalState.THINKING -> "Processing neural query & context..."
                OperationalState.SPEAKING -> "Synthesizing vocal response..."
                OperationalState.OBSERVING -> "Examining optical target..."
                OperationalState.TRACKING -> "Active tracking engaged."
                OperationalState.EXECUTING -> "Executing requested operations."
                OperationalState.WAITING_FOR_PERMISSION -> "Awaiting user authorization."
                OperationalState.DOWNLOADING_MODEL -> "Downloading intelligence module..."
                OperationalState.LOADING_MODEL -> "Initializing cognitive core..."
                OperationalState.OFFLINE -> "Core Offline / Disconnected."
                OperationalState.ERROR -> "Cognitive processing error."
            }
            currentState.copy(
                operationalState = state,
                isListening = (state == OperationalState.LISTENING),
                greetingSubtext = subtext
            )
        }
    }

    fun cycleOperationalState() {
        val current = _interactiveState.value.operationalState
        val states = OperationalState.entries
        val nextIndex = (current.ordinal + 1) % states.size
        setOperationalState(states[nextIndex])
    }

    fun onKeyboardClicked(onNavigateToRoute: (String) -> Unit) {
        onNavigateToRoute("chat")
    }

    fun onCameraClicked(onNavigateToRoute: (String) -> Unit) {
        onNavigateToRoute("vision")
    }

    fun triggerSystemScan() {
        _interactiveState.update { it.copy(isScanning = true) }
    }
}

class HomeViewModelFactory(
    private val xavierCore: XavierCore,
    private val memoryStore: com.example.xavier.domain.engine.MemoryStore? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HomeViewModel(xavierCore, memoryStore) as T
    }
}
