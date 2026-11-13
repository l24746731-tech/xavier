package com.example.xavier

import com.example.xavier.data.models.OperationalState
import com.example.xavier.data.models.TaskCategory
import com.example.xavier.ui.screens.chat.ChatViewModel
import com.example.xavier.ui.screens.home.HomeViewModel
import com.example.xavier.ui.screens.memory.MemoryViewModel
import com.example.xavier.ui.screens.robot.RobotControlViewModel
import com.example.xavier.ui.screens.settings.SettingsViewModel
import com.example.xavier.ui.screens.tasks.TasksViewModel
import com.example.xavier.ui.screens.vision.VisionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testHomeViewModelStateAndExpressions() = runTest {
        val viewModel = HomeViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val initialState = viewModel.uiState.value
        assertNotNull(initialState)
        assertEquals(OperationalState.IDLE, initialState.operationalState)
        assertFalse(initialState.isListening)
        assertEquals("GREETINGS COMMANDER", initialState.greetingText)

        // Test mic click toggling listening
        viewModel.onMicClicked()
        testDispatcher.scheduler.advanceUntilIdle()
        var state = viewModel.uiState.value
        assertTrue(state.isListening)
        assertEquals(OperationalState.LISTENING, state.operationalState)
        assertTrue(state.greetingSubtext.contains("Listening"))

        viewModel.onMicClicked() // Toggles off
        testDispatcher.scheduler.advanceUntilIdle()
        state = viewModel.uiState.value
        assertFalse(state.isListening)
        assertEquals(OperationalState.IDLE, state.operationalState)

        // Test setting specific expression
        viewModel.setOperationalState(OperationalState.THINKING)
        testDispatcher.scheduler.advanceUntilIdle()
        state = viewModel.uiState.value
        assertEquals(OperationalState.THINKING, state.operationalState)
        assertTrue(state.greetingSubtext.contains("Processing"))

        viewModel.setOperationalState(OperationalState.ERROR)
        testDispatcher.scheduler.advanceUntilIdle()
        state = viewModel.uiState.value
        assertEquals(OperationalState.ERROR, state.operationalState)

        // Test cycling expressions
        viewModel.setOperationalState(OperationalState.IDLE)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.cycleOperationalState()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(OperationalState.LISTENING, viewModel.uiState.value.operationalState)

        viewModel.cycleOperationalState()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(OperationalState.THINKING, viewModel.uiState.value.operationalState)

        viewModel.setOperationalState(OperationalState.IDLE)

        // Test quick navigation handlers
        var navigatedRoute = ""
        viewModel.onKeyboardClicked { navigatedRoute = it }
        assertEquals("chat", navigatedRoute)

        viewModel.onCameraClicked { navigatedRoute = it }
        assertEquals("vision", navigatedRoute)
    }

    @Test
    fun testChatViewModelSendMessage() = runTest {
        val viewModel = ChatViewModel()
        viewModel.onInputTextChanged("Hello XAVIER")
        assertEquals("Hello XAVIER", viewModel.uiState.value.inputText)

        viewModel.sendMessage()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("", viewModel.uiState.value.inputText)
        assertTrue(viewModel.uiState.value.messages.size >= 3)
    }

    @Test
    fun testChatViewModelSuggestionsAndChecklist() = runTest {
        val viewModel = ChatViewModel()
        
        // Suggestion click
        viewModel.onSuggestionClicked("plan")
        assertTrue(viewModel.uiState.value.inputText.contains("plan", ignoreCase = true))

        // Send message with plan
        viewModel.sendMessage()
        testDispatcher.scheduler.advanceUntilIdle()

        val lastMsg = viewModel.uiState.value.messages.last()
        assertTrue(lastMsg.checklistItems.isNotEmpty())

        val firstItemId = lastMsg.checklistItems.first().id
        val initialCheckedState = lastMsg.checklistItems.first().isChecked

        viewModel.toggleChecklistItem(lastMsg.id, firstItemId)
        val updatedLastMsg = viewModel.uiState.value.messages.last()
        assertEquals(!initialCheckedState, updatedLastMsg.checklistItems.first().isChecked)
    }

    @Test
    fun testVisionViewModelDetectionsAndFlash() = runTest {
        val viewModel = VisionViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.detections)
        assertTrue(viewModel.uiState.value.detections.isNotEmpty())

        assertFalse(viewModel.uiState.value.isFlashOn)
        viewModel.toggleFlash()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isFlashOn)
    }

    @Test
    fun testTasksViewModelTaskCreationCategoryAndPlan() = runTest {
        val viewModel = TasksViewModel()
        val initialCount = viewModel.uiState.value.tasks.size

        viewModel.createNewTask("Scan Battery", "Check ESP32 power rail")
        assertEquals(initialCount + 1, viewModel.uiState.value.tasks.size)

        // Category Selection
        viewModel.selectCategory(TaskCategory.CODING)
        assertEquals(TaskCategory.CODING, viewModel.uiState.value.selectedCategory)

        // AI Plan Generation
        val countBeforePlan = viewModel.uiState.value.tasks.size
        viewModel.generateAiStudyPlan()
        assertEquals(countBeforePlan + 3, viewModel.uiState.value.tasks.size)
    }

    @Test
    fun testMemoryViewModelCategorySearchAndClear() = runTest {
        val viewModel = MemoryViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val initialCount = viewModel.uiState.value.memories.size
        assertTrue(initialCount > 0)

        // Add Memory
        viewModel.addMemory("Test Key", "Test Value Content", "USER_PROFILE")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(initialCount + 1, viewModel.uiState.value.memories.size)

        // Category Filter
        viewModel.onCategorySelected("USER_PROFILE")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("USER_PROFILE", viewModel.uiState.value.selectedCategory)
        assertTrue(viewModel.uiState.value.filteredMemories.all { it.category == "USER_PROFILE" })

        // Search Query
        viewModel.onCategorySelected("ALL")
        viewModel.onSearchQueryChanged("Test Key")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.filteredMemories.size)

        // Dialog State Toggles
        viewModel.setAddDialogVisible(true)
        assertTrue(viewModel.uiState.value.showAddDialog)
        viewModel.setAddDialogVisible(false)
        assertFalse(viewModel.uiState.value.showAddDialog)

        viewModel.setClearConfirmDialogVisible(true)
        assertTrue(viewModel.uiState.value.showClearConfirmDialog)

        // Delete Single Item
        val itemToDelete = viewModel.uiState.value.memories.first()
        viewModel.deleteMemory(itemToDelete.id)
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.memories.any { it.id == itemToDelete.id })

        // Clear All Memories
        viewModel.clearAllMemories()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.memories.isEmpty())
        assertFalse(viewModel.uiState.value.showClearConfirmDialog)
    }

    @Test
    fun testRobotControlViewModelServosAndConnection() = runTest {
        val viewModel = RobotControlViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Change Target IP
        viewModel.onTargetIpChanged("192.168.4.10")
        assertEquals("192.168.4.10", viewModel.uiState.value.targetIp)

        // Disconnect & Connect
        viewModel.disconnectRobot()
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.status.isConnected)

        viewModel.connectRobot()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.status.isConnected)

        // Scan Devices
        viewModel.scanForDevices()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("FOUND ESP32_XAVIER_BOT", viewModel.uiState.value.status.activeState)

        // Drive Command
        viewModel.switchControlMode(com.example.xavier.domain.engine.ControlMode.REMOTE_CONTROL)
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onJoystickMoved("FORWARD", 0f, 0.8f)
        testDispatcher.scheduler.advanceTimeBy(100) // Advance enough for Flow to emit but less than 1500ms timeout
        assertEquals("FORWARD", viewModel.uiState.value.activeDirection)

        // Servo Controls
        viewModel.setHeadPitch(15f)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(15f, viewModel.uiState.value.status.headPitchAngle, 0.1f)

        viewModel.setLiftHeight(50f)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(50f, viewModel.uiState.value.status.liftHeightMm, 0.1f)

        // Autonomous Routines Macro
        viewModel.executeMacro("PATROL_GRID")
        assertEquals("PATROL_GRID", viewModel.uiState.value.activeRoutine)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun testSettingsViewModelFullPreferencesAndReset() = runTest {
        val viewModel = SettingsViewModel(mockk(relaxed = true))

        // Personality Profile
        viewModel.updatePersonalityMode("JARVIS Professional")
        assertEquals("JARVIS Professional", viewModel.uiState.value.personalityMode)

        // Voice Controls
        viewModel.updateVoicePitch(1.2f)
        assertEquals(1.2f, viewModel.uiState.value.voicePitch, 0.01f)
        viewModel.updateVoiceSpeed(1.1f)
        assertEquals(1.1f, viewModel.uiState.value.voiceSpeed, 0.01f)

        // Local AI Engine Config
        viewModel.updateAiModel("LiteRT-LM 3B")
        assertEquals("LiteRT-LM 3B", viewModel.uiState.value.aiModelName)
        viewModel.updateQuantizationMode("INT8 (Balanced)")
        assertEquals("INT8 (Balanced)", viewModel.uiState.value.quantizationMode)
        viewModel.updateMaxTokens(2048)
        assertEquals(2048, viewModel.uiState.value.maxTokens)

        // Visual Effects Config
        viewModel.toggleGlowEffects(enabled = false)
        assertFalse(viewModel.uiState.value.isGlowingEffectsEnabled)
        viewModel.updateGlowIntensity(0.9f)
        assertEquals(0.9f, viewModel.uiState.value.glowIntensity, 0.01f)
        viewModel.toggleOledTrueBlack(false)
        assertFalse(viewModel.uiState.value.isOledTrueBlack)

        // Privacy & Reset
        viewModel.toggleZeroCloudData(true)
        assertTrue(viewModel.uiState.value.isZeroCloudData)

        viewModel.setResetConfirmDialogVisible(true)
        assertTrue(viewModel.uiState.value.showResetConfirmDialog)

        viewModel.resetAllData()
        assertEquals("Balanced Companion", viewModel.uiState.value.personalityMode)
        assertEquals("LiteRT-LM 1.5B", viewModel.uiState.value.aiModelName)
        assertFalse(viewModel.uiState.value.showResetConfirmDialog)
    }
}
