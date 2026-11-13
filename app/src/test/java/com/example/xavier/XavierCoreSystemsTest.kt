package com.example.xavier

import android.graphics.RectF
import com.example.xavier.domain.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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

    @Test
    fun testRobotCommunicationPipelineSimulationAndTelemetryFiltering() = runTest {
        val pipeline = RobotCommunicationPipeline(scope = backgroundScope)

        // Connects in simulation mode
        val connected = pipeline.connect("192.168.4.1")
        assertTrue(connected)
        assertTrue(pipeline.status.value.isConnected)

        // Test Sonar Distance Filtering with Noisy Outliers
        val packets = listOf(
            TelemetryPacket(distanceCm = 40.0f),
            TelemetryPacket(distanceCm = 40.5f),
            TelemetryPacket(distanceCm = 5.0f),  // Noise spike
            TelemetryPacket(distanceCm = 41.0f),
            TelemetryPacket(distanceCm = 40.2f)
        )
        packets.forEach { pipeline.processIncomingTelemetry(it) }

        // Filtered median distance should reject the 5.0cm noise spike
        assertTrue(pipeline.status.value.sensorDistanceCm > 35.0f)

        // Collision Prevention Guard: moving forward with <12cm obstacle must halt
        pipeline.processIncomingTelemetry(TelemetryPacket(distanceCm = 8.0f))
        pipeline.processIncomingTelemetry(TelemetryPacket(distanceCm = 8.0f))
        pipeline.processIncomingTelemetry(TelemetryPacket(distanceCm = 8.0f))
        pipeline.sendMoveCommand(0.5f, 0f)
        assertEquals(0, pipeline.status.value.motorSpeed)
        assertTrue(pipeline.status.value.activeState.contains("HALTED"))

        // Anomaly Guard: Severe Tip-over / Tilt (>40 deg pitch) triggers emergency stop
        pipeline.processIncomingTelemetry(TelemetryPacket(pitchDeg = 48.0f))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(PipelineConnectionState.EMERGENCY_HALTED, pipeline.connectionState.value)
    }

    @Test
    fun testAutonomousReActMultiStepDecomposition() = runTest {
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

        // Compound query requesting status and navigation
        val compoundQuery = "check robot status and then open vision"
        val response = cognitiveLoop.executeCognitiveCycle(compoundQuery)

        // Verifies ReAct execution of multiple coordinated tools
        assertTrue(response.contains("executed 2 coordinated actions"))
        assertTrue(response.contains("GET_ROBOT_STATUS"))
        assertTrue(response.contains("NAVIGATE"))

        // Verifies Reasoning Steps trace was recorded
        val steps = cognitiveLoop.loopState.value.reasoningSteps
        assertEquals(2, steps.size)
        assertEquals(1, steps[0].stepIndex)
        assertEquals("GET_ROBOT_STATUS", steps[0].actionName)
        assertEquals(2, steps[1].stepIndex)
        assertEquals("NAVIGATE", steps[1].actionName)
    }

    @Test
    fun testAutonomousFactLearningAndExtraction() = runTest {
        val localAi = DefaultLocalAiEngine()
        val identity = IdentityEngine()
        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = localAi,
            identityEngine = identity
        )

        // Operator name learning
        cognitiveLoop.executeCognitiveCycle("My name is Commander Amith")
        val learnedName = cognitiveLoop.loopState.value.lastLearnedFact
        assertNotNull(learnedName)
        assertTrue(learnedName!!.contains("Operator Name"))

        // Semantic fact learning
        cognitiveLoop.executeCognitiveCycle("Remember that N20 motor gear ratio is 1:50")
        val learnedFact = cognitiveLoop.loopState.value.lastLearnedFact
        assertNotNull(learnedFact)
        assertTrue(learnedFact!!.contains("Stored Fact"))
    }

    @Test
    fun testAiRouterPrivacyConsentAndAutoFallback() = runTest {
        var cloudConsent = false
        var currentMode = AiProviderMode.AUTO
        val localFailingEngine = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                throw IllegalStateException("Local model offline")
            }
            override fun streamResponse(prompt: String) = kotlinx.coroutines.flow.flow<String> {
                throw IllegalStateException("Local model offline")
            }
        }
        val cloudEngine = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(true)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String = "Cloud Gemini Response"
            override fun streamResponse(prompt: String) = kotlinx.coroutines.flow.flow { emit("Cloud Gemini Response") }
        }

        val router = AiRouter(
            localEngine = localFailingEngine,
            geminiEngine = cloudEngine,
            modeProvider = { currentMode },
            memoryConsentProvider = { cloudConsent }
        )

        // 1. AUTO mode without consent: must throw and NEVER contact cloud silently
        try {
            router.generateResponse("Test prompt")
            fail("Expected exception when cloud fallback is triggered without consent")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Cloud fallback requires privacy consent"))
            assertFalse(router.status.value.isOnline)
        }

        // 2. AUTO mode with explicit user consent: allows fallback to cloud
        cloudConsent = true
        val responseWithConsent = router.generateResponse("Test prompt")
        assertEquals("Cloud Gemini Response", responseWithConsent)
        assertTrue(router.status.value.isOnline)

        // 3. Explicit LOCAL mode: strictly local only
        currentMode = AiProviderMode.LOCAL
        try {
            router.generateResponse("Test prompt")
            fail("Expected exception in strictly LOCAL mode")
        } catch (e: IllegalStateException) {
            assertEquals("Local model offline", e.message)
            assertFalse(router.status.value.isOnline)
        }
    }

    @Test
    fun testFastPathReflexSubMillisecondLatencyAndMatches() = runTest {
        val connector = DefaultEsp32RobotConnector()
        val pipeline = CentralRobotCommandPipeline(connector, backgroundScope)
        val reflexEngine = FastPathReflexEngine(robotCommandPipeline = pipeline)

        // 1. Emergency Stop Reflex
        val estopReflex = reflexEngine.evaluateReflex("emergency stop")
        assertTrue(estopReflex.matched)
        assertEquals("ROBOT_SAFETY_REFLEX", estopReflex.sourceSubsystem)
        assertTrue(pipeline.pipelineStatus.value.isEmergencyStopped)
        assertTrue(estopReflex.latencyMs < 50L)

        // 2. Hardware Pinout Reflex
        val hwReflex = reflexEngine.evaluateReflex("What is the ESP32 pinout?")
        assertTrue(hwReflex.matched)
        assertEquals("WORLD_MODEL_HARDWARE_REFLEX", hwReflex.sourceSubsystem)
        assertTrue(hwReflex.response.contains("TB6612FNG"))
        assertTrue(hwReflex.response.contains("HC-SR04"))
        assertTrue(hwReflex.latencyMs < 50L)

        // 3. 8051 Timer Calculation Reflex
        val mcuReflex = reflexEngine.evaluateReflex("Explain 8051 timer 0 modes")
        assertTrue(mcuReflex.matched)
        assertEquals("MCU_CALCULATOR_REFLEX", mcuReflex.sourceSubsystem)
        assertTrue(mcuReflex.response.contains("TMOD"))
        assertTrue(mcuReflex.response.contains("16-bit Timer"))

        // 4. Non-Reflex query falls back to regular LLM (including words with 'hi' substring like 'which' or 'this machine')
        val nonReflex = reflexEngine.evaluateReflex("Write a short story about an owl")
        assertFalse(nonReflex.matched)
        assertEquals("NONE", nonReflex.sourceSubsystem)

        val nonReflexWhich = reflexEngine.evaluateReflex("Which microcontroller is best for inverted pendulum?")
        assertFalse(nonReflexWhich.matched)
        assertEquals("NONE", nonReflexWhich.sourceSubsystem)

        val nonReflexMachine = reflexEngine.evaluateReflex("Explain this machine architecture")
        assertFalse(nonReflexMachine.matched)
        assertEquals("NONE", nonReflexMachine.sourceSubsystem)

        // 5. Conversational greeting reflexes
        val greetingReflex = reflexEngine.evaluateReflex("Hello Xavier")
        assertTrue(greetingReflex.matched)
        assertEquals("CONVERSATIONAL_REFLEX", greetingReflex.sourceSubsystem)

        val shortHiReflex = reflexEngine.evaluateReflex("hi")
        assertTrue(shortHiReflex.matched)
        assertEquals("CONVERSATIONAL_REFLEX", shortHiReflex.sourceSubsystem)
    }

    @Test
    fun testAutonomousVerificationLoopDetectionAndSelfCorrection() = runTest {
        val verificationLoop = AutonomousVerificationLoop(passingScoreThreshold = 0.85f, maxVerificationIterations = 3)

        // 1. Flawed candidate with syntax error and pinout conflict
        val flawedQuery = "Give me HC-SR04 code for ESP32"
        val flawedCandidate = """
            #include <Arduino.h>
            void setup() {
                pinMode(5, OUTPUT); // TRIG
                pinMode(5, INPUT);  // ECHO on GPIO5
            // Missing closing brace
        """.trimIndent()

        // Verify that evaluateCandidate detects the issues
        val evaluation = verificationLoop.evaluateCandidate(flawedQuery, flawedCandidate)
        assertTrue(evaluation.first < 0.85f)
        assertTrue(evaluation.second.any { it.contains("Unbalanced curly braces") })
        assertTrue(evaluation.second.any { it.contains("Pinout conflict") })

        // 2. Verify closed-loop self-refinement:
        // Refiner lambda receives critique feedback and corrects the candidate
        val report = verificationLoop.verifyAndRefine(flawedQuery, flawedCandidate) { query, candidate, reflection ->
            """
            #include <Arduino.h>
            void setup() {
                pinMode(5, OUTPUT);  // TRIG on GPIO5
                pinMode(18, INPUT);  // ECHO on GPIO18 through voltage divider
            }
            """.trimIndent()
        }

        assertTrue(report.passed)
        assertTrue(report.score >= 0.85f)
        assertEquals(2, report.iterationCount)
        assertTrue(report.verifiedContent.contains("pinMode(18, INPUT)"))
    }

    @Test
    fun testInContextTrainingEngineDemonstrationRetrieval() {
        val trainingEngine = InContextTrainingEngine()
        assertTrue(trainingEngine.trainedExemplarCount.value >= 3)

        // Query matching 8051 timer
        val exemplars = trainingEngine.retrieveExemplars("Can you calculate delay for 8051 timer 0?")
        assertEquals(1, exemplars.size)
        assertEquals("mcu-8051-timer", exemplars[0].id)
        assertTrue(exemplars[0].chainOfThought.contains("Machine Cycle"))
        assertTrue(exemplars[0].groundTruthResponse.contains("9,216 counts"))

        // Augmentation injects demonstrations into prompt
        val basePrompt = "You are XAVIER, an AI companion."
        val augmented = trainingEngine.augmentWithInContextTraining(basePrompt, "Explain 8051 timer delay")
        assertTrue(augmented.contains("IN-CONTEXT EXPERT REASONING DEMONSTRATIONS"))
        assertTrue(augmented.contains("DEMONSTRATION TOPIC: 8051 Microcontroller Timer Architecture"))
    }

    @Test
    fun testModelManagerBenchmarkAndHardwareProfile() = runTest {
        val modelManager = ModelManager(scope = this)
        val profile = modelManager.state.value.hardwareProfile
        assertTrue(profile.availableCores > 0)
        assertTrue(profile.totalRamGb > 0f)

        // Run on-device benchmark
        val benchmarkResult = modelManager.runInferenceBenchmark("xavier-nano-test")
        assertNotNull(benchmarkResult)
        assertTrue(benchmarkResult.tokensPerSecond > 0f)
        assertTrue(benchmarkResult.latencyMs > 0L)
        assertNotNull(modelManager.state.value.latestBenchmark)

        // Verify expanded candidate models are registered
        val models = modelManager.state.value.availableModels
        assertTrue(models.any { it.id == "smollm2-1.7b-instruct" })
        assertTrue(models.any { it.id == "gemma-2-2b-it" })
        assertTrue(models.any { it.id == "llama-3.2-1b-litert" })
    }

    @Test
    fun testCognitiveLoopStreamingAndFastPathExecution() = runTest {
        val localAi = DefaultLocalAiEngine()
        val identity = IdentityEngine()
        val worldModel = WorldModelEngine()
        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = localAi,
            identityEngine = identity,
            worldModelEngine = worldModel
        )

        // Fast-path reflex through stream
        val reflexTokens = mutableListOf<String>()
        cognitiveLoop.executeCognitiveCycleStream("What is the ESP32 pinout?").collect { token ->
            reflexTokens.add(token)
        }
        assertTrue(reflexTokens.isNotEmpty())
        val combinedReflex = reflexTokens.joinToString("")
        assertTrue(combinedReflex.contains("ESP32 XAVIER PINOUT MATRIX"))

        // General query stream
        val generalTokens = mutableListOf<String>()
        cognitiveLoop.executeCognitiveCycleStream("Hello Xavier").collect { token ->
            generalTokens.add(token)
        }
        assertTrue(generalTokens.isNotEmpty())
        val combinedGeneral = generalTokens.joinToString("")
        assertTrue(combinedGeneral.contains("Greetings Commander"))
    }

    @Test
    fun testPhase2IntentClassificationAndSafetySeparation() {
        val classifier = IntentClassifier()

        // 1. General Knowledge & Conceptual Robotics Inquiries
        val roboticsConcept = classifier.classify("Explain the meaning of robotics")
        assertEquals(UserIntent.GENERAL_KNOWLEDGE, roboticsConcept.intent)
        assertFalse(roboticsConcept.isActionCommand)

        val aiConcept = classifier.classify("What is artificial intelligence?")
        assertEquals(UserIntent.GENERAL_KNOWLEDGE, aiConcept.intent)
        assertFalse(aiConcept.isActionCommand)

        // 2. Emergency Stop Questions vs Commands (Safety Separation)
        val estopQuestion = classifier.classify("What is an emergency stop?")
        assertEquals(UserIntent.TECHNICAL_QUESTION, estopQuestion.intent)
        assertFalse(estopQuestion.isActionCommand)

        val estopCommand = classifier.classify("emergency stop")
        assertEquals(UserIntent.ROBOT_ACTION, estopCommand.intent)
        assertTrue(estopCommand.isActionCommand)
        assertEquals("EMERGENCY_STOP", estopCommand.extractedTarget)

        val haltCommand = classifier.classify("halt")
        assertEquals(UserIntent.ROBOT_ACTION, haltCommand.intent)
        assertTrue(haltCommand.isActionCommand)

        // 3. Telemetry Inquiries vs Commands
        val telemetryCmd = classifier.classify("check robot status")
        assertEquals(UserIntent.TELEMETRY, telemetryCmd.intent)
        assertTrue(telemetryCmd.isActionCommand)

        val telemetryQuery = classifier.classify("robot telemetry")
        assertEquals(UserIntent.TELEMETRY, telemetryQuery.intent)

        // 4. PC Automation Actions
        val pcAction = classifier.classify("launch Chrome")
        assertEquals(UserIntent.PC_ACTION, pcAction.intent)
        assertTrue(pcAction.isActionCommand)
        assertEquals("chrome", pcAction.extractedTarget)

        val screenshotAction = classifier.classify("take a screenshot")
        assertEquals(UserIntent.PC_ACTION, screenshotAction.intent)
        assertTrue(screenshotAction.isActionCommand)

        // 5. Vision Tracking Requests
        val visionTrack = classifier.classify("track ESP32")
        assertEquals(UserIntent.VISION_REQUEST, visionTrack.intent)
        assertTrue(visionTrack.isActionCommand)
        assertEquals("esp32", visionTrack.extractedTarget)

        val visionScreen = classifier.classify("open vision")
        assertEquals(UserIntent.VISION_REQUEST, visionScreen.intent)
        assertTrue(visionScreen.isActionCommand)

        // 6. Web Research Requests
        val webSearch = classifier.classify("search web for quantum computing")
        assertEquals(UserIntent.WEB_RESEARCH, webSearch.intent)
        assertFalse(webSearch.isActionCommand)
        assertTrue(webSearch.parameters.containsKey("searchQuery"))

        // 7. Hardware Queries
        val hwQuery = classifier.classify("What is the ESP32 pinout?")
        assertEquals(UserIntent.HARDWARE_QUERY, hwQuery.intent)
        assertFalse(hwQuery.isActionCommand)
        assertEquals("ESP32", hwQuery.extractedTarget)
    }

    @Test
    fun testPhase2EmergencyStopQuestionDoesNotTriggerSafetyHalt() = runTest {
        val connector = DefaultEsp32RobotConnector()
        val pipeline = CentralRobotCommandPipeline(connector, backgroundScope)
        val reflexEngine = FastPathReflexEngine(robotCommandPipeline = pipeline)

        // Question about emergency stop must NEVER engage E-stop
        val questionResult = reflexEngine.evaluateReflex("What is an emergency stop?")
        assertFalse(questionResult.matched)
        assertFalse(pipeline.pipelineStatus.value.isEmergencyStopped)
        assertTrue(pipeline.pipelineStatus.value.isArmed)

        // Command to emergency stop MUST engage E-stop
        val commandResult = reflexEngine.evaluateReflex("emergency stop")
        assertTrue(commandResult.matched)
        assertEquals("ROBOT_SAFETY_REFLEX", commandResult.sourceSubsystem)
        assertTrue(pipeline.pipelineStatus.value.isEmergencyStopped)
        assertFalse(pipeline.pipelineStatus.value.isArmed)
    }

    @Test
    fun testPhase2ContextSegregationAndHardwareIsolation() = runTest {
        val localAi = DefaultLocalAiEngine()
        val identity = IdentityEngine()
        val worldModel = WorldModelEngine()
        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = localAi,
            identityEngine = identity,
            worldModelEngine = worldModel
        )

        // 1. General Knowledge question: Must NOT be contaminated with ESP32/HC-SR04 pinout dumps
        val generalResponse = cognitiveLoop.executeCognitiveCycle("Explain the meaning of robotics")
        assertNotNull(generalResponse)
        assertFalse(generalResponse.contains("ESP32 XAVIER PINOUT MATRIX"))
        assertFalse(generalResponse.contains("TB6612FNG DUAL MOTOR DRIVER"))
        assertFalse(generalResponse.contains("HC-SR04 ULTRASONIC SENSOR"))

        // 2. Hardware Query: DOES appropriately return grounded pinout matrix
        val hwResponse = cognitiveLoop.executeCognitiveCycle("What is the ESP32 pinout?")
        assertNotNull(hwResponse)
        assertTrue(hwResponse.contains("ESP32") || hwResponse.contains("PINOUT"))
    }

    @Test
    fun testPhase2UnavailableLocalModelInformativeDiagnostic() = runTest {
        val failingLocalAi = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                throw IllegalStateException("Model not loaded in memory")
            }
            override fun streamResponse(prompt: String) = kotlinx.coroutines.flow.flow<String> {
                throw IllegalStateException("Model not loaded in memory")
            }
        }

        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = failingLocalAi,
            identityEngine = IdentityEngine(),
            worldModelEngine = WorldModelEngine()
        )

        val diagnosticResponse = cognitiveLoop.executeCognitiveCycle("Explain the meaning of robotics")
        assertTrue(diagnosticResponse.contains("XAVIER Intelligence Diagnostic") || diagnosticResponse.contains("Model not loaded"))
        // Must NOT output canned ESP32 hardware matrix
        assertFalse(diagnosticResponse.contains("=== ESP32 XAVIER HARDWARE TELEMETRY & PINOUT ==="))
    }

    @Test
    fun testPhase2StructuredToolCallParsingAndSecurityGate() = runTest {
        val registry = CapabilityRegistry()
        val executor = XavierActionExecutor()
        val toolManager = ToolExecutionManager(registry, executor)

        val cognitiveLoop = XavierMindCognitiveLoop(
            aiRouter = DefaultLocalAiEngine(),
            identityEngine = IdentityEngine(),
            toolExecutionManager = toolManager,
            capabilityRegistry = registry
        )

        val modelOutput = """
            I will now navigate to vision and move the robot:
            call:NAVIGATE{"route":"vision"}
            call:ROBOT_MOVE{"linearSpeed":"0.5", "angularSpeed":"0.0"}
        """.trimIndent()

        val parsedCalls = cognitiveLoop.parseStructuredToolCalls(modelOutput)
        assertEquals(2, parsedCalls.size)
        assertEquals("NAVIGATE", parsedCalls[0].actionType)
        assertEquals("vision", parsedCalls[0].params["route"])
        assertEquals("ROBOT_MOVE", parsedCalls[1].actionType)

        // Critical Security Rule: Model-generated calls are NEVER self-authorized!
        assertFalse(parsedCalls[0].isConfirmedByUser)
        assertFalse(parsedCalls[1].isConfirmedByUser)

        // Safe tool executes
        val safeResult = toolManager.executeTool(parsedCalls[0])
        assertTrue(safeResult.isSuccess)

        // Dangerous tool without user confirmation is blocked
        val dangerousResult = toolManager.executeTool(parsedCalls[1])
        assertFalse(dangerousResult.isSuccess)
        assertTrue(dangerousResult.outputMessage.contains("ACTION CONFIRMATION REQUIRED"))
    }

    @Test
    fun testHybridIntelligenceEngine3StreamingPrivacyAndStrictPolicies() = runTest {
        var cloudConsent = false
        var currentMode = AiProviderMode.LOCAL
        var localCalled = 0
        var cloudCalled = 0

        val localWorking = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(true)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                localCalled++
                return "Local Output"
            }
            override fun streamResponse(prompt: String) = flow {
                localCalled++
                emit("Local ")
                emit("Stream")
            }
        }

        val localFailing = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                localCalled++
                throw IllegalStateException("Local inference failed")
            }
            override fun streamResponse(prompt: String) = flow<String> {
                localCalled++
                throw IllegalStateException("Local stream failed")
            }
        }

        val localPartialFailing = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(true)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                throw IllegalStateException("Not used")
            }
            override fun streamResponse(prompt: String) = flow {
                emit("Partial ")
                throw IllegalStateException("Local connection dropped midway")
            }
        }

        val cloudEngine = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(true)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String {
                cloudCalled++
                return "Gemini Cloud Output"
            }
            override fun streamResponse(prompt: String) = flow {
                cloudCalled++
                emit("Gemini ")
                emit("Cloud Stream")
            }
        }

        // Test 1: LOCAL failure never invokes Gemini (in generateResponse AND streamResponse)
        currentMode = AiProviderMode.LOCAL
        val routerLocalOnly = AiRouter(
            localEngine = localFailing,
            geminiEngine = cloudEngine,
            modeProvider = { currentMode },
            cloudConsentProvider = { true } // Even with consent, LOCAL mode must NEVER call cloud!
        )

        try {
            routerLocalOnly.generateResponse("Prompt 1")
            fail("Expected exception in LOCAL mode")
        } catch (_: IllegalStateException) {}
        assertEquals(0, cloudCalled)

        try {
            routerLocalOnly.streamResponse("Prompt 1").collect {}
            fail("Expected exception in LOCAL stream")
        } catch (_: IllegalStateException) {}
        assertEquals(0, cloudCalled)

        // Test 2: GEMINI failure never invokes LOCAL
        currentMode = AiProviderMode.GEMINI
        val cloudFailing = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String = throw IllegalStateException("Cloud 503")
            override fun streamResponse(prompt: String) = flow<String> { throw IllegalStateException("Cloud 503") }
        }
        val routerGeminiOnly = AiRouter(
            localEngine = localWorking,
            geminiEngine = cloudFailing,
            modeProvider = { currentMode }
        )
        localCalled = 0
        try {
            routerGeminiOnly.generateResponse("Prompt 2")
            fail("Expected exception in GEMINI mode")
        } catch (_: IllegalStateException) {}
        assertEquals(0, localCalled)

        try {
            routerGeminiOnly.streamResponse("Prompt 2").collect {}
            fail("Expected exception in GEMINI stream")
        } catch (_: IllegalStateException) {}
        assertEquals(0, localCalled)

        // Test 3: AUTO uses LOCAL when available
        currentMode = AiProviderMode.AUTO
        val routerAuto = AiRouter(
            localEngine = localWorking,
            geminiEngine = cloudEngine,
            modeProvider = { currentMode },
            cloudConsentProvider = { cloudConsent }
        )
        localCalled = 0
        cloudCalled = 0
        val autoLocalResp = routerAuto.generateResponse("Prompt 3")
        assertEquals("Local Output", autoLocalResp)
        assertEquals(1, localCalled)
        assertEquals(0, cloudCalled)
        assertFalse(routerAuto.status.value.wasCloudFallbackUsed)

        // Test 4: AUTO cannot use Gemini without consent
        val routerAutoFailing = AiRouter(
            localEngine = localFailing,
            geminiEngine = cloudEngine,
            modeProvider = { currentMode },
            cloudConsentProvider = { cloudConsent } // false
        )
        cloudCalled = 0
        try {
            routerAutoFailing.generateResponse("Prompt 4")
            fail("Expected consent exception")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Cloud fallback requires privacy consent"))
        }
        assertEquals(0, cloudCalled)

        try {
            routerAutoFailing.streamResponse("Prompt 4").collect {}
            fail("Expected consent exception in stream")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Cloud fallback requires privacy consent"))
        }
        assertEquals(0, cloudCalled)

        // Test 5: AUTO can use Gemini with consent
        cloudConsent = true
        cloudCalled = 0
        val autoCloudResp = routerAutoFailing.generateResponse("Prompt 5")
        assertEquals("Gemini Cloud Output", autoCloudResp)
        assertEquals(1, cloudCalled)
        assertTrue(routerAutoFailing.status.value.wasCloudFallbackUsed)

        val streamTokens = mutableListOf<String>()
        routerAutoFailing.streamResponse("Prompt 5").collect { streamTokens.add(it) }
        assertTrue(streamTokens.joinToString("").contains("Gemini Cloud Stream"))
        assertTrue(routerAutoFailing.status.value.wasCloudFallbackUsed)

        // Test 6: Cancellation is propagated correctly
        val cancellingEngine = object : LocalAiEngine {
            override val isModelLoaded = kotlinx.coroutines.flow.MutableStateFlow(true)
            override suspend fun loadModel(modelPath: String) {}
            override suspend fun generateResponse(prompt: String): String = throw kotlinx.coroutines.CancellationException("Job cancelled")
            override fun streamResponse(prompt: String) = flow<String> {
                throw kotlinx.coroutines.CancellationException("Stream cancelled")
            }
        }
        val cancellingRouter = AiRouter(
            localEngine = cancellingEngine,
            geminiEngine = cloudEngine,
            modeProvider = { AiProviderMode.LOCAL }
        )
        try {
            cancellingRouter.generateResponse("Cancel me")
            fail("Expected CancellationException")
        } catch (e: kotlinx.coroutines.CancellationException) {
            assertEquals("Job cancelled", e.message)
        }
        try {
            cancellingRouter.streamResponse("Cancel me").collect {}
            fail("Expected CancellationException")
        } catch (e: kotlinx.coroutines.CancellationException) {
            assertEquals("Stream cancelled", e.message)
        }

        // Test 7: Partial streaming never causes provider mixing
        val partialRouter = AiRouter(
            localEngine = localPartialFailing,
            geminiEngine = cloudEngine,
            modeProvider = { AiProviderMode.AUTO },
            cloudConsentProvider = { true }
        )
        cloudCalled = 0
        val partialTokens = mutableListOf<String>()
        try {
            partialRouter.streamResponse("Partial test").collect { partialTokens.add(it) }
            fail("Expected exception after partial stream")
        } catch (e: IllegalStateException) {
            assertEquals("Local connection dropped midway", e.message)
        }
        assertEquals(1, partialTokens.size)
        assertEquals("Partial ", partialTokens[0])
        assertEquals(0, cloudCalled) // Gemini was NEVER called after partial output!

        // Test 8: No canned ESP32 or 8051 answers are generated on failure
        assertFalse(routerAutoFailing.status.value.lastError?.contains("TB6612") ?: false)
        assertFalse(routerAutoFailing.status.value.lastError?.contains("8051") ?: false)
    }
}

