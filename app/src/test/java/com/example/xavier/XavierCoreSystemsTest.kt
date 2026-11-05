package com.example.xavier

import android.graphics.RectF
import com.example.xavier.domain.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class XavierCoreSystemsTest {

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
    fun testCandidateModelMetadataAndVerification() {
        val candidateModels = ModelManager.CANDIDATE_MODELS
        assertTrue(candidateModels.isNotEmpty())

        val qwenGguf = candidateModels.find { it.id == "qwen-3.5-2b-q4km" }
        assertNotNull(qwenGguf)
        assertEquals("Qwen3.5-2B-Q4_K_M.gguf", qwenGguf!!.localFileName)
        assertEquals(1312165056L, qwenGguf.sizeBytes)
        assertEquals("a8b50de00b780c0f3c16f07cb041a1ecd678b6e22fd8cde91e57fe4b5031523b", qwenGguf.checksum)
        assertTrue(qwenGguf.downloadUrl.contains("SoAIHQ/Qwen3.5-2B-GGUF"))

        val qwenLiteRt = candidateModels.find { it.id == "qwen3-0.6b-litert" }
        assertNotNull(qwenLiteRt)
        assertEquals("LiteRT-LM", qwenLiteRt!!.format)
        assertTrue(qwenLiteRt.runtimeCompatibility.contains("LiteRT-LM"))
    }

    @Test
    fun testModelManagerFullLifecycleAndOfflineVerification() = runTest {
        val modelManager = ModelManager(scope = this)
        assertEquals(ModelState.NOT_DOWNLOADED, modelManager.state.value.currentModelState)

        // Install test model
        modelManager.downloadAndInstallModel("xavier-nano-test")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = modelManager.state.value
        assertEquals(ModelState.READY, state.currentModelState)
        assertTrue(state.isOfflineInferenceVerified)
        assertEquals("xavier-nano-test", state.activeModelId)
        assertNotNull(state.activeModelPath)

        // Unload
        modelManager.unloadModel()
        assertEquals(ModelState.UNLOADED, modelManager.state.value.currentModelState)
        assertNull(modelManager.state.value.activeModelId)

        // Delete
        modelManager.deleteModel("xavier-nano-test")
        assertEquals(ModelState.NOT_DOWNLOADED, modelManager.state.value.currentModelState)
    }

    @Test
    fun testContinuousObjectTrackingStateTransitions() {
        val tracker = ObjectTracker(iouThreshold = 0.2f, tentativeThresholdFrames = 2, maxLostFrames = 2, maxPruneFrames = 4)

        // Frame 1: Initial detection of an ESP32 board
        val frame1 = listOf(
            TrackedDetection(
                label = "ESP32 Board",
                category = "MCU",
                confidence = 0.95f,
                box = XavierRect(100f, 100f, 200f, 200f)
            )
        )
        val tracks1 = tracker.update(frame1, 0.033f)
        assertEquals(1, tracks1.size)
        val trackId = tracks1[0].trackId
        assertEquals(TrackingState.TENTATIVE, tracks1[0].state)

        // Frame 2: Same object moving right by 10px
        val frame2 = listOf(
            TrackedDetection(
                label = "ESP32 Board",
                category = "MCU",
                confidence = 0.97f,
                box = XavierRect(110f, 100f, 210f, 200f)
            )
        )
        val tracks2 = tracker.update(frame2, 0.033f)
        assertEquals(1, tracks2.size)
        assertEquals(trackId, tracks2[0].trackId)
        assertEquals(TrackingState.CONFIRMED, tracks2[0].state) // Met tentativeThresholdFrames
        assertTrue(tracks2[0].velocityX > 0f) // Positive X velocity estimated
        assertEquals(2, tracks2[0].trajectoryHistory.size)

        // Frame 3 & 4: Occluded / Missing object
        val tracks3 = tracker.update(emptyList(), 0.033f)
        assertEquals(1, tracks3.size)

        val tracks4 = tracker.update(emptyList(), 0.033f)
        assertEquals(1, tracks4.size)
        assertEquals(TrackingState.LOST, tracks4[0].state)

        // Frame 5: Target Reacquired near extrapolated position
        val frame5 = listOf(
            TrackedDetection(
                label = "ESP32 Board",
                category = "MCU",
                confidence = 0.94f,
                box = XavierRect(125f, 100f, 225f, 200f)
            )
        )
        val tracks5 = tracker.update(frame5, 0.033f)
        assertEquals(1, tracks5.size)
        assertEquals(trackId, tracks5[0].trackId)
        assertTrue(tracks5[0].state == TrackingState.REACQUIRED || tracks5[0].state == TrackingState.CONFIRMED)

        // Target Lock Selection
        tracker.setSelectedTarget(trackId)
        assertTrue(tracker.getActiveTracks().first().isSelectedTarget)
    }

    @Test
    fun testWorldModelProvenanceAndPinMappings() {
        val worldModel = WorldModelEngine()
        val objects = worldModel.knownObjects.value
        assertTrue(objects.size >= 5)

        // Verified hardware existence
        val esp32 = objects.find { it.name.contains("ESP32") }
        assertNotNull(esp32)
        assertFalse(esp32!!.isPhysicalObservation) // Starts as general knowledge

        val sonar = objects.find { it.name.contains("HC-SR04") }
        assertNotNull(sonar)

        // Record real physical observation from camera
        worldModel.recordObservation("HC-SR04 Ultrasonic Sensor", "SENSOR", "CAMERA_OPTICAL")
        val updatedSonar = worldModel.knownObjects.value.find { it.name.contains("HC-SR04") }
        assertTrue(updatedSonar!!.isPhysicalObservation)
        assertEquals("CAMERA_OPTICAL", updatedSonar.observationSource)

        // Pinout Context Query
        val context = worldModel.getHardwareContext("HC-SR04")
        assertTrue(context.contains("TRIG"))
        assertTrue(context.contains("ECHO"))
        assertTrue(context.contains("GPIO 4"))
    }

    @Test
    fun testCapabilityRegistryAndPermissionEnforcement() = runTest {
        val registry = CapabilityRegistry()
        val tools = registry.getAvailableTools()
        assertTrue(tools.size >= 10)

        val navigateTool = registry.getToolSchema("NAVIGATE")
        assertNotNull(navigateTool)
        assertEquals(ToolPermissionLevel.SAFE, navigateTool!!.permissionLevel)

        val robotMoveTool = registry.getToolSchema("ROBOT_MOVE")
        assertNotNull(robotMoveTool)
        assertEquals(ToolPermissionLevel.DANGEROUS, robotMoveTool!!.permissionLevel)

        // Test Tool Execution Manager Safety Gate
        val executor = XavierActionExecutor()
        val manager = ToolExecutionManager(registry, executor)

        // Safe tool executes without explicit user confirmation flag
        val safeResult = manager.executeTool(ActionRequest("NAVIGATE", mapOf("route" to "vision")))
        assertTrue(safeResult.isSuccess)

        // Dangerous tool without user confirmation is blocked
        val dangerousUnconfirmed = manager.executeTool(
            ActionRequest("ROBOT_MOVE", mapOf("linearSpeed" to "0.5", "angularSpeed" to "0.0"), isConfirmedByUser = false)
        )
        assertFalse(dangerousUnconfirmed.isSuccess)
        assertTrue(dangerousUnconfirmed.outputMessage.contains("ACTION CONFIRMATION REQUIRED"))
    }

    @Test
    fun testCuriosityEngineKnowledgeGapsAndFeatureProposals() {
        val registry = CapabilityRegistry()
        val curiosityEngine = CuriosityEngine(registry)

        // Evaluates knowledge gap for ambiguous tracking request
        val gap1 = curiosityEngine.evaluateKnowledgeGaps("Please track this", "")
        assertNotNull(gap1)
        assertEquals("TARGET_OBJECT_LABEL", gap1!!.missingContextType)

        // Evaluates missing pinout specification
        val gap2 = curiosityEngine.evaluateKnowledgeGaps("Connect the ultrasonic sensor", "")
        assertNotNull(gap2)
        assertEquals("HARDWARE_PINOUT_SPECIFICATION", gap2!!.missingContextType)

        // Discovers feature proposals
        curiosityEngine.discoverFeatures()
        val suggestions = curiosityEngine.activeSuggestions.value
        assertTrue(suggestions.isNotEmpty())
        val wakeWordSuggestion = suggestions.find { it.featureName.contains("Wake Word") }
        assertNotNull(wakeWordSuggestion)
        assertEquals("MEDIUM", wakeWordSuggestion!!.complexity)
        assertTrue(wakeWordSuggestion.implementationPlan.isNotEmpty())
    }

    @Test
    fun testXavierMindCognitiveLoopExecution() = runTest {
        val localAi = DefaultLocalAiEngine()
        val identity = IdentityEngine()
        val worldModel = WorldModelEngine()
        val registry = CapabilityRegistry()
        val executor = XavierActionExecutor()
        val toolManager = ToolExecutionManager(registry, executor)

        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = localAi,
            identityEngine = identity,
            worldModelEngine = worldModel,
            toolExecutionManager = toolManager
        )

        // Tool Intent dispatching directly through Cognitive Loop
        val toolResponse = cognitiveLoop.executeCognitiveCycle("open vision")
        assertTrue(toolResponse.contains("Navigated to screen 'vision'"))

        // Reasoning with hardware grounding
        val hardwareResponse = cognitiveLoop.executeCognitiveCycle("What is the pinout for HC-SR04?")
        assertNotNull(hardwareResponse)
        assertTrue(hardwareResponse.isNotEmpty())
    }

    @Test
    fun testCentralRobotCommandPipelineSafetyRules() = runTest {
        val connector = DefaultEsp32RobotConnector()
        val pipeline = CentralRobotCommandPipeline(connector, backgroundScope)

        // Initial state
        assertEquals(ControlMode.REMOTE_CONTROL, pipeline.pipelineStatus.value.activeMode)
        assertTrue(pipeline.pipelineStatus.value.isArmed)
        assertFalse(pipeline.pipelineStatus.value.isEmergencyStopped)

        // Reject move command if mode does not match
        val aiMoveRejected = pipeline.requestMove(ControlMode.AI_AUTOMATION, "FORWARD", 0.8f, 0f)
        assertFalse(aiMoveRejected)

        // Valid Remote Control move with speed limiter
        pipeline.setMaxSpeedMultiplier(0.5f)
        val validMove = pipeline.requestMove(ControlMode.REMOTE_CONTROL, "FORWARD", 1.0f, 0.0f, timeoutMs = 1500L)
        assertTrue(validMove)
        assertEquals(0.5f, pipeline.pipelineStatus.value.activeLinearSpeed, 0.01f)

        // Safety Watchdog: Advance time past 1500ms timeout -> auto-stop triggers
        testDispatcher.scheduler.advanceTimeBy(1600L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(0.0f, pipeline.pipelineStatus.value.activeLinearSpeed, 0.001f)
        assertTrue(pipeline.pipelineStatus.value.safetyStatusText.contains("COMMAND_TIMEOUT"))

        // Send new command
        pipeline.requestMove(ControlMode.REMOTE_CONTROL, "FORWARD", 1.0f, 0.0f, timeoutMs = 1500L)
        assertEquals(0.5f, pipeline.pipelineStatus.value.activeLinearSpeed, 0.01f)

        // Emergency Stop Override
        pipeline.emergencyStop()
        assertTrue(pipeline.pipelineStatus.value.isEmergencyStopped)
        assertFalse(pipeline.pipelineStatus.value.isArmed)
        assertEquals(0f, pipeline.pipelineStatus.value.activeLinearSpeed, 0.001f)

        // Move attempts while emergency stopped are rejected
        val rejectedDuringEStop = pipeline.requestMove(ControlMode.REMOTE_CONTROL, "FORWARD", 0.5f, 0f)
        assertFalse(rejectedDuringEStop)

        // Rearm and Mode Switching
        pipeline.rearmPipeline()
        assertTrue(pipeline.pipelineStatus.value.isArmed)
        assertFalse(pipeline.pipelineStatus.value.isEmergencyStopped)

        // Switch to AI Automation
        val switched = pipeline.switchMode(ControlMode.AI_AUTOMATION)
        assertTrue(switched)
        assertEquals(ControlMode.AI_AUTOMATION, pipeline.pipelineStatus.value.activeMode)

        // AI mode move now succeeds
        val aiMoveSuccess = pipeline.requestMove(ControlMode.AI_AUTOMATION, "PATROL_FORWARD", 0.6f, 0f)
        assertTrue(aiMoveSuccess)
        assertEquals(0.3f, pipeline.pipelineStatus.value.activeLinearSpeed, 0.01f) // 0.6 * 0.5 max multiplier
    }

    @Test
    fun testVoiceControllerLifecycle() = runTest {
        val voiceController = DefaultVoiceController()
        assertFalse(voiceController.isListening.value)
        assertFalse(voiceController.isSpeaking.value)

        // Start and stop listening
        voiceController.startListening()
        assertTrue(voiceController.isListening.value)

        voiceController.stopListening()
        assertFalse(voiceController.isListening.value)
        assertTrue(voiceController.lastRecognizedSpeech.value.isNotEmpty())

        // Speech output lifecycle
        voiceController.speak("Greetings, Commander.")
        assertFalse(voiceController.isSpeaking.value) // Default finishes after delay
    }
}
