# XAVIER Development Roadmap

## Overview

Incremental, evidence-based roadmap derived from the codebase audit. Each phase is independently executable with clear boundaries. **Do not rewrite the application**; fix specific defects, wire missing connections, and incrementally expand capabilities.

---

## Phase 1: Architecture Stabilization & Dependency Validation

**Objective**: Confirm build integrity, fix known configuration issues, ensure all 28 tests continue passing, document the actual dependency graph.

**Required files**:
- `app/build.gradle.kts` — force-stdlib issue, LiteRT-LM version
- `gradle/libs.versions.toml` — version catalog
- All 28 test files under `app/src/test/`
- `DependencyProvider.kt` — verify singleton wiring

**New files, if necessary**: None — preserve existing; fix config issues

**Dependencies**: Existing Gradle config; no new dependencies

**Implementation tasks**:
1. Review and document the `configurations.all { resolutionStrategy { force("org.jetbrains.kotlin:kotlin-stdlib:2.2.10") } }` issue — assess if it conflicts with Compose 2024.09.00 / Kotlin 2.2.10
2. Verify `app:assembleDebug` still produces 0 errors, `app:testDebugUnitTest` passes all 28 tests
3. Document the exact dependency graph in CODEBASE_MAP.md (already done)
4. Check for any gradle cache or compilation issues

**Acceptance criteria**:
- `app:assembleDebug` compiles clean
- `app:testDebugUnitTest` runs all 28 tests, 100% passing
- Dependency graph documented in CODEBASE_MAP.md is accurate

**Automated tests**: `./gradlew :app:testDebugUnitTest`

**Build verification**: APK generated, tests green

**Completion conditions**: Build clean, tests pass, dependency map documented

---

## Phase 2: Intelligence Engine & Routing Reliability

**Objective**: Fix Memory screen to use real Room data; ensure Vision pipeline connects to CognitiveLoop; fix WorldModel observation recording; ensure AiRouter consent enforcement is robust.

**Required files to inspect**:
- `MemoryViewModel.kt` — currently uses DefaultMemoryStore; change to RoomMemoryStore
- `XavierMemoryScreen.kt` — currently shows fake data; connect to RoomMemoryStore flows
- `MemoryStore.kt` — verify RoomMemoryStore delegation is correct
- `WorldModelEngine.kt` — add callers for `recordObservation()` from vision pipeline
- `VisionProcessor.kt` — connect simulated detections to real flow, or document as simulated
- `AiRouter.kt` — verify consent enforcement paths; ensure privacy consent gate is unbreakable
- `data/local/ZenoDatabase.kt` — verify schema, check destructive migration risk

**New files, if necessary**:
- May need to add `clearAll` to `CognitiveMemoryDao` if memory consolidation requires it
- May need to add migration class if schema changes are needed (but policy: do not migrate databases without documented reason)

**Dependencies**: Room 2.7.0, MemoryRepository, MemoryDao

**Implementation tasks**:
1. **Fix MemoryViewModel** — change `memoryStore` source from `DefaultMemoryStore` to `RoomMemoryStore` (DependencyProvider-injected); ensure XavierMemoryScreen displays real Room memories
2. **Fix MemoryScreen UI** — ensure `getAllMemories`, `searchMemories`, `deleteMemory`, `clearAllMemories` operate on Room data, not hardcoded fakes
3. **Add `clearAll` to CognitiveMemoryDao** — FTS4 store needs clearAll for complete memory management
4. **Wire VisionProcessor observation recording** — have `DefaultVisionProcessor.recordObservation()` called from the vision screen (or document why it's not connected); `WorldModelEngine.recordObservation()` should receive camera observations
5. **Verify AiRouter consent enforcement** — all 7 test scenarios pass (AUTO without consent throws, AUTO with consent allows Gemini, LOCAL mode never calls cloud, GEMINI mode never calls local)
6. **Document WorldModel observation gap** — `recordObservation()` has zero callers; note as known limitation

**Acceptance criteria**:
- Memory screen displays real Room memories (not fake defaults)
- `clearAll` exists in CognitiveMemoryDao
- Vision screen can record observations to WorldModel (even if via simulated path)
- AiRouter consent tests all pass (7/7 scenarios)
- WorldModel has documented observation pipeline (even if initially simulated)

**Automated tests**: 
- `XavierCoreSystemsTest::testAiRouterPrivacyConsentAndAutoFallback`
- `XavierCoreSystemsTest::testWorldModelProvenanceAndPinMappings`
- `ViewModelsTest::testMemoryViewModelCategorySearchAndClear` (currently uses DefaultMemoryStore — will need update)
- Add new test: Memory screen loads real Room data

**Build verification**: `./gradlew :app:assembleDebug && ./gradlew :app:testDebugUnitTest`

**Completion conditions**: Memory uses real Room data; Vision can record observations; AiRouter consent is robust; all existing tests pass

---

## Phase 3: Local & Cloud AI Provider Integration

**Objective**: Ensure LiteRT-LM local inference works independently; verify cloud fallback requires consent; test partial streaming scenarios; model management UI functional.

**Required files to inspect**:
- `LiteRtLocalAiEngine.kt` — verify model caching, performance telemetry, preset configs
- `ModelManager.kt` — verify download/install lifecycle state machine; benchmark hardware profile
- `ModelDownloader.kt` — verify HTTP range-resume, SHA-256 integrity, StatFs space check
- `GeminiAiEngine.kt` — verify cloud adapter interface; ensure it implements LocalAiEngine
- `AiRouter.kt` — verify all 9 test scenarios from `testHybridIntelligenceEngine3StreamingPrivacyAndStrictPolicies`
- `XavierLocalAiScreen.kt` — model management UI
- `SettingsViewModel.kt` — AI model config, quantization, max tokens

**New files, if necessary**: None — existing code is functional; may add model compatibility checks

**Dependencies**: LiteRT-LM 0.19.1, ModelManager, Cache LRU implementation

**Implementation tasks**:
1. **Verify LiteRT-LM local inference** — run benchmark (`ModelManager.runInferenceBenchmark("xavier-nano-test")`); verify tokens/second > 0, latency > 0; verify hardware profile (cores, RAM)
2. **Verify model download lifecycle** — `ModelManager.downloadAndInstallModel("xavier-nano-test")` → state machine READY → `isModelLoaded` → unload → delete
3. **Verify model candidate metadata** — `ModelManager.CANDIDATE_MODELS` contains: qwen-3.5-2b-q4km, qwen3-0.6b-litert, smollm2-1.7b-instruct, gemma-2-2b-it, llama-3.2-1b-litert
4. **Verify AiRouter 9-test scenario suite** — all pass: LOCAL failure never calls Gemini; GEMINI failure never calls LOCAL; AUTO uses LOCAL when available; AUTO cannot use Gemini without consent; AUTO can use Gemini with consent; cancellation propagated; partial streaming never mixes providers; no canned ESP32/8051 answers on failure
5. **Verify SettingsViewModel AI config** — update AI model, quantization mode, max tokens all persist; zero-cloud-data toggle works
6. **Verify XavierLocalAiScreen model management** — download, install, delete, list models; format badges (GGUF vs LiteRT-LM); speed/ETA meters

**Acceptance criteria**:
- Local LiteRT-LM inference works offline; benchmark returns valid metrics
- Model download/install/lifecycle state machine functions end-to-end
- All 9 AiRouter hybrid intelligence tests pass
- Settings AI config persists; zero-cloud-data toggle functional
- Model management screen UI functional

**Automated tests**:
- `XavierCoreSystemsTest::testModelManagerBenchmarkAndHardwareProfile`
- `XavierCoreSystemsTest::testHybridIntelligenceEngine3StreamingPrivacyAndStrictPolicies`
- `XavierCoreSystemsTest::testCandidateModelMetadataAndVerification`
- `XavierCoreSystemsTest::testModelManagerFullLifecycleAndOfflineVerification`

**Build verification**: Full build + test suite

**Completion conditions**: Local AI works independently offline; cloud fallback respects consent; model management UI functional; all tests pass

---

## Phase 4: Persistent Memory & Learning

**Objective**: Fix memory consolidation; add semantic retrieval; enable episodic memory; implement deletion with consent; ensure Room migrations are safe.

**Required files to inspect**:
- `MemoryStore.kt` — consolidate impls; make MemoryViewModel use RoomMemoryStore
- `MemoryDao.kt` — add pagination/limit to `getAllMemories`; fix LIKE wildcard escaping
- `CognitiveMemoryDao.kt` — add `clearAll`; add pagination; fix FTS4 query safety
- `Converters.kt` — fix checklist `;` delimiter handling
- `WorldModelEngine.kt` — observation recording from vision pipeline (Phase 2 task)
- `MemoryRepository.kt` — add any needed logic beyond 1:1 pass-through
- `MemoryViewModel.kt` — already targeted in Phase 2; ensure it uses Room

**New files, if necessary**: None — existing DAOs sufficient with minor fixes

**Dependencies**: Room 2.7.0, Kotlin regex for LIKE escaping

**Implementation tasks**:
1. **Fix MemoryDao LIKE query** — escape `%` and `_` user input so they act as literal characters, not wildcards
2. **Add pagination/limit to `getAllMemories`** — return limited page; add `offset` and `limit` parameters
3. **Add `clearAll` to `CognitiveMemoryDao`** — FTS4 cognitive store needs bulk delete
4. **Fix `Converters.kt` checklist delimiter** — handle `;` in titles; strip both `|` and `;` for round-trip safety
5. **Implement memory consolidation algorithm** — in `XavierMindCognitiveLoop.extractAndLearnFacts()`, add layer promotion (WORKING→EPISODIC→SEMANTIC), basic relevance scoring using `MemoryItem.relevanceScore`, deduplication by key, and expiration check using `expirationTimestamp`
6. **Add semantic retrieval** — after consolidation, enable search by semantic similarity placeholder (keyword expansion); note: no vector embeddings, but can add query expansion
7. **Fix MemoryViewModel** — wire to RoomMemoryStore (Phase 2 task completes this)

**Acceptance criteria**:
- LIKE query is safe (no wildcard injection)
- Memories can be paginated with offset/limit
- Cognitive memory store has clearAll
- Checklist round-trip is safe with `;` in titles
- Memory consolidation has layer promotion, relevance scoring, deduplication, expiration check
- Semantic retrieval available (keyword expansion, no vectors)
- MemoryViewModel uses RoomMemoryStore

**Automated tests**:
- Existing: `ViewModelsTest::testMemoryViewModelCategorySearchAndClear` (will pass after Room wiring)
- New tests for: LIKE escaping, pagination, clearAll, consolidation algorithm, deduplication

**Build verification**: Full build + test suite

**Completion conditions**: Memory is fully persistent (Room), searchable, consolidatable, with proper consent gating; no data loss on upgrade; ViewModel shows real data

---

## Phase 5: Autonomous Planning & Execution

**Objective**: Verify ReAct multi-step decomposition; ensure tool call parsing and security gating; test compound query handling; verify autonomous fact learning.

**Required files to inspect**:
- `XavierMindCognitiveLoop.kt` — verify executeCognitiveCycleStream; parseStructuredToolCalls; ReAct decomposition; fact learning
- `CapabilityRegistry.kt` — verify 13 tools registered
- `ToolExecutionManager.kt` — verify dangerous tool gating
- `XavierActionExecutor.kt` — verify intent execution
- `FastPathReflexEngine.kt` — verify sub-5ms reflexes; emergency stop priority
- `AutonomousVerificationLoop.kt` — verify syntax checking; pinout consistency; kinematic limits; self-refinement loop
- `InContextTrainingEngine.kt` — verify exemplar retrieval; CoT augmentation; reinforcement feedback

**New files, if necessary**: None — existing implementation is functional

**Dependencies**: CapabilityRegistry, ToolExecutionManager, XavierActionExecutor, ModelManager

**Implementation tasks**:
1. **Verify ReAct multi-step decomposition** — test compound query "check robot status and then open vision" executes 2 coordinated actions; verify reasoning steps trace (2 steps, correct action names)
2. **Verify structured tool call parsing** — parse model output like `call:NAVIGATE{"route":"vision"}` + `call:ROBOT_MOVE{"linearSpeed":"0.5"}`; verify 2 parsed calls; verify `isConfirmedByUser=false` for both (safety rule)
3. **Verify dangerous tool gating** — ROBOT_MOVE without `isConfirmedByUser=true` is blocked with "ACTION CONFIRMATION REQUIRED" message; NAVIGATE executes without confirmation
4. **Verify AutonomousVerificationLoop** — evaluateCandidate detects syntax errors (unbalanced braces) and pinout conflicts; verify verifyAndRefine self-correction loop achieves score >= 0.85 in 2 iterations
5. **Verify autonomous fact learning** — "My name is Commander Amith" learns operator name; "Remember that N20 motor gear ratio is 1:50" learns semantic fact; `lastLearnedFact` populated correctly
6. **Verify FastPathReflexEngine emergency stop** — "emergency stop" matches; latency < 50ms; pipeline isEmergencyStopped; questions "What is an emergency stop?" do NOT match and do NOT trigger E-stop

**Acceptance criteria**:
- ReAct decomposition executes coordinated actions with reasoning steps trace
- Tool call parsing works; security gate: model-generated calls are never self-authorized (isConfirmedByUser=false always)
- Dangerous tools require user confirmation; safe tools execute freely
- Verification loop detects flaws and self-corrects
- Autonomous fact learning populates `lastLearnedFact`
- Emergency stop reflex is sub-5ms and priority-queued; questions do not trigger E-stop

**Automated tests**:
- `XavierCoreSystemsTest::testXavierMindCognitiveLoopExecution`
- `XavierCoreSystemsTest::testAutonomousReActMultiStepDecomposition`
- `XavierCoreSystemsTest::testAutonomousFactLearningAndExtraction`
- `XavierCoreSystemsTest::testPhase2StructuredToolCallParsingAndSecurityGate`
- `XavierCoreSystemsTest::testFastPathReflexSubMillisecondLatencyAndMatches`
- `XavierCoreSystemsTest::testPhase2EmergencyStopQuestionDoesNotTriggerSafetyHalt`
- `XavierCoreSystemsTest::testAutonomousVerificationLoopDetectionAndSelfCorrection`

**Build verification**: Full build + all 28 tests

**Completion conditions**: ReAct planning works; tool execution is secure; verification loop self-corrects; fact learning works; reflexes are sub-5ms and safety-priority; all existing tests pass

---

## Phase 6: Computer Vision & Perception

**Objective**: Connect CameraX ImageAnalysis to VisionProcessor; implement real object detection (LiteRT-LM or other); enable target selection that actually does something; implement scene understanding; fix vision pipeline HUD.

**Required files to inspect**:
- `CameraManager.kt` — add ImageAnalysis construction; bind to VisionProcessor
- `VisionProcessor.kt` — replace simulated detections with real LiteRT-LM or ML Kit detection; connect ObjectTracker with real frames; add scene understanding
- `ObjectTracker.kt` — already real algorithm; ensure it receives real detections
- `XavierVisionScreen.kt` — connect real tracker output to HUD; enable target selection with follow action
- `VisionViewModel.kt` — use DependencyProvider.getVisionProcessor() singleton instead of local instantiation
- `XavierChatScreen.kt` — verify vision track toggle behavior

**New files, if necessary**: May need LiteRT-LM vision runtime or ML Kit dependency addition (but do not change Gradle dependencies per strict rules; use existing LiteRT-LM 0.19.1 which is LLM-focused)

**Dependencies**: CameraX 1.5.0 (already present); LiteRT-LM 0.19.1 (LLM, not vision); consider adding TensorFlow Lite if needed but within constraints

**Implementation tasks**:
1. **Fix CameraManager** — construct `ImageAnalysis` with `Analyzer` that forwards `imageBytes` to `VisionProcessor.analyzeFrame()`; bind to `PreviewView`; ensure camera preview + analysis both active
2. **Fix VisionViewModel** — change `DefaultVisionProcessor()` to `DependencyProvider.getVisionProcessor()` singleton (currently creates independent instance)
3. **Replace simulated detections** — `DefaultVisionProcessor` should attempt real LiteRT-LM inference on available models; fall back to simulated if no model loaded; at minimum, parameterize the detection source
4. **Connect ObjectTracker to real frames** — ensure tracker receives actual detection boxes from processor, not hardcoded fakes
5. **Fix target selection** — when user selects a track in XavierVisionScreen, flag isSelectedTarget; enable a follow-action (e.g., send robot toward selected target, or at least log the selection)
6. **Add scene understanding** — replace keyword template-matching with model-based scene description, or document as known limitation; at minimum, make scene understanding consistent with actual detected objects
7. **Fix XavierChatScreen vision track toggle** — currently just prepends `[VISION TRACK MODE ACTIVE: ...]` text tag; make it actually engage the vision pipeline

**Acceptance criteria**:
- Camera preview + ImageAnalysis both active; frames flow to VisionProcessor
- VisionProcessor returns real detections (or gracefully falls back to simulated with clear marking)
- ObjectTracker receives real frames and tracks them with real state transitions
- Target selection in vision screen flags `isSelectedTarget` and triggers observable action
- VisionViewModel uses singleton DependencyProvider processor
- Chat vision toggle actually connects to vision pipeline

**Automated tests**:
- `ViewModelsTest::testVisionViewModelDetectionsAndFlash` (currently detects fake dets; will need real frame setup)
- New tests for: ImageAnalysis binding; real detection flow; target selection; scene understanding

**Build verification**: `./gradlew :app:assembleDebug`

**Completion conditions**: Camera frames flow to vision pipeline; object tracking works with real detections; target selection is functional; scene understanding is connected; all tests pass

---

## Phase 7: Voice & Conversational Experience

**Objective**: Verify voice controller lifecycle; TTS interruption; speech recognition flow; wake word detection; audio visualizer; ensure conversational context is maintained across sessions.

**Required files to inspect**:
- `AndroidVoiceController.kt` — verify TTS interruption on mic tap; listening/speaking state flow
- `WakeWordManager.kt` — verify wake word detection logic
- `AudioWaveformVisualizer.kt` — verify 24-band equalizer visualizer
- `ChatViewModel.kt` — verify input flow; suggestion chips; checklist; cognitive reasoning trace badge
- `XavierChatScreen.kt` — verify conversational UI; cognitive trace badge displays active thought steps

**New files, if necessary**: None — existing implementation is functional

**Dependencies**: AndroidX activity compose; lifecycle; room; coroutines

**Implementation tasks**:
1. **Verify AndroidVoiceController lifecycle** — startListening()/stopListening(); isListening.value transitions; isSpeaking.value; TTS interruption on microphone tap; lastRecognizedSpeech.value populated
2. **Verify TTS interruption** — speaking → tap mic → TTS stops immediately; new speech can start
3. **Verify wake word logic** — WakeWordManager detects wake word; triggers listening state
4. **Verify audio visualizer** — AudioWaveformVisualizer renders 24-band equalizer; responds to listening/speaking states (cyan/neon-blue)
5. **Verify chat cognitive reasoning trace** — during multi-action ReAct execution, the "Cognitive Reasoning Trace" badge displays active thought steps (thought, actionName, actionParams, observation, isCompleted)
6. **Verify conversational context persistence** — remember operator name across restarts (via MemoryStore/Room); greetings persist

**Acceptance criteria**:
- Voice controller start/stop cycling works; TTS interruption functional
- Wake word triggers listening state
- Audio visualizer renders and responds to states
- Cognitive trace badge shows thought steps during ReAct execution
- Operator name persists across app restarts

**Automated tests**:
- `ViewModelsTest::testVoiceControllerLifecycle` (already in test suite)
- `XavierCoreSystemsTest::testVoiceControllerLifecycle` (verify in runTest)
- New tests for: TTS interruption; wake word; visualizer state response; cognitive trace badge content

**Build verification**: Full build + test suite

**Completion conditions**: Voice I/O fully functional; TTS interruptible; visualizer responsive; cognitive trace visible; memory persistence works

---

## Phase 8: Robotics Integration & Safety

**Objective**: Verify full robotics safety pipeline; emergency stop from any state; mode switching sequences; collision prevention; telemetry filtering; watchdog timeout.

**Required files to inspect**:
- `Esp32RobotConnector.kt` — motor bounds, servo clamping, lift limits; telemetry parsing
- `RobotCommunicationPipeline.kt` — WebSocket + HTTP fallback; sonar median filtering; collision guard; tilt-over E-stop; heartbeat
- `CentralRobotCommandPipeline.kt` — control mode switching; 1500ms watchdog; emergency stop override; rearm; mode sequences
- `FastPathReflexEngine.kt` — sub-5ms emergency stop; hardware pinout reflexes; 8051 timer calculator; conversational reflexes
- `CentralRobotCommandPipeline` safety rules documented in XAVIER_PROGRESS.md

**New files, if necessary**: None — existing implementation is comprehensive and tested

**Dependencies**: OkHttp (for WebSocket); background coroutine scope

**Implementation tasks**:
1. **Verify 1500ms watchdog timeout** — advance time past 1500ms → auto-stop triggers; pipeline status contains "COMMAND_TIMEOUT"; re-sending command restores speed with multiplier
2. **Verify emergency stop override** — emergencyStop() sets isEmergencyStopped=true, isArmed=false; speed → 0; all subsequent move attempts rejected until rearm()
3. **Verify rearm pipeline** — rearmPipeline() sets isArmed=true, clears isEmergencyStopped; mode switching then possible
4. **Verify mode switching sequence** — halt motion → confirm safe state → toggle between REMOTE_CONTROL and AI_AUTOMATION; each direction is valid after halt
5. **Verify collision prevention guard** — telemetry with distance < 12cm forward → halt motion immediately; tested with 3 × 8.0cm packets
6. **Verify tilt-over/rollover guard** — pitch/roll > 40° → emergency halt; tested with 48.0° pitch packet
7. **Verify heartbeat watchdog** — stall detection; connector heartbeat monitoring
8. **Verify FastPathReflexEngine emergency stop** — "emergency stop" reflex evaluates; latency < 50ms; engages pipeline E-stop immediately, bypassing cognitive loop

**Acceptance criteria**:
- 1500ms watchdog auto-stops motors; re-sending restores with speed limiter
- Emergency stop is override-able: E-stop → rearm → mode switch → new moves allowed
- Collision guard halts at <12cm; tilt guard at >40°
- FastPathReflexEngine emergency stop is sub-5ms and highest priority
- All robotics safety rules verified by existing test suite

**Automated tests**:
- `XavierCoreSystemsTest::testCentralRobotCommandPipelineSafetyRules` (full suite, 39 assertions)
- `XavierCoreSystemsTest::testRobotCommunicationPipelineSimulationAndTelemetryFiltering`
- `XavierCoreSystemsTest::testFastPathReflexSubMillisecondLatencyAndMatches`
- `XavierCoreSystemsTest::testPhase2EmergencyStopQuestionDoesNotTriggerSafetyHalt`

**Build verification**: Full build + all tests

**Completion conditions**: Full robotics safety pipeline verified; all safety rules from XAVIER_PROGRESS.md documented and tested; emergency stop works from any state; all 39 pipeline safety test assertions pass

---

## Phase 9: UI & Performance Optimization

**Objective**: Optimize Compose layout; reduce memory consumption; improve battery; reduce thermal; optimize inference; smooth UI interactions; ensure 8 GB RAM / Dimensity 7350 Pro target performance.

**Required files to inspect**:
- All `ui/` composables for memory/performance anti-patterns
- `ModelManager.kt` benchmark results from Phase 3
- `VisionProcessor.kt` performance telemetry (TPS, latency)
- `MemoryStore` — ensure Room queries are efficient; add caching if needed
- `Coroutine` usage patterns across ViewModels

**New files, if necessary**: May add `rememberSaveable` where appropriate; compose optimizations; but do not change core architecture

**Dependencies**: Existing Compose/Material3; no new dependencies

**Implementation tasks**:
1. **Profile Compose composition** — measure slot counts; ensure no unnecessary recompositions in chat, memory, robot screens
2. **Optimize Memory queries** — ensure Room queries use proper indexing; add `exportSchema = true` temporarily for debugging; consider `@Query` pagination optimization
3. **Optimize Vision pipeline FPS** — current 33ms simulated loop; target real FPS on Dimensity 7350 Pro; ensure 30 FPS minimum for smooth HUD
4. **Model inference performance** — benchmark Tokens/Second on target hardware; presets: REASONING_PRECISION (temp 0.2, topK 40), BALANCED_CONVERSATION (temp 0.7), HIGH_SPEED_RESPONSE (temp 0.1, topK 5); document expected TPS on Dimensity 7350 Pro
5. **Reduce memory allocations** — check for allocations in VisionProcessor per-frame; MemoryStore queries; CognitiveLoop per-step; ensure `flow` operators are efficient
6. **Battery optimization** — ensure camera is stopped when not in use; vision loop has reasonable update cadence; TTS has finish delays; VoiceController has listening timeouts
7. **Thermal throttling consideration** — LiteRT-LM inference heats; ensure performance presets throttle appropriately; long-running sessions have cooling intervals

**Acceptance criteria**:
- Compose recomposition profiling shows no major anti-patterns
- Memory queries are efficient with proper indexing
- Vision pipeline achieves ≥30 FPS on target hardware (or documented simulated FPS with clear marking)
- Model TPS and latency documented for Dimensity 7350 Pro; presets functional
- Battery usage reasonable: camera stops when hidden; vision loop cadence ≤10 FPS when background; TTS has auto-finish
- No thermal issues in benchmarked sustained inference

**Automated tests**: Performance profiling scripts (manual; not unit tests); existing tests still pass

**Build verification**: `./gradlew :app:assembleDebug`; profile builds

**Completion conditions**: UI is optimized; performance is documented for target hardware; battery and thermal risks mitigated; all existing tests pass

---

## Phase 10: Integration Testing & Production Readiness

**Objective**: End-to-end integration tests; build releases; document known issues; prepare for production deployment; ensure all documentation is current.

**Required files to inspect**:
- All source code audited in previous phases
- `XAVIER_PROGRESS.md` — verify completed milestones match codebase
- `docs/` — all 7 files current
- Git status; any TODO comments in source

**New files, if necessary**: May add `PRODUCTION_NOTES.md` but primary deliverable is the 7-doc set

**Dependencies**: All previous phases completed

**Implementation tasks**:
1. **Run full integration verification** — every feature from XAVIER_PROGRESS.md milestones 1-12 verified against codebase
2. **Verify build outputs** — `app:assembleDebug` APK; `app:assembleRelease` if configured
3. **Document all known issues** — contradicting findings, unfinished items, technical debt
4. **Verify all 7 doc files are current and consistent** — no contradictions between MASTER_ARCHITECTURE, CODEBASE_MAP, DEVELOPMENT_ROADMAP, IMPLEMENTATION_BACKLOG, AI_AGENT_INSTRUCTIONS, PROJECT_STATE, DECISION_LOG
5. **Check git status** — no uncommitted production code changes; only doc file additions
6. **Final test run** — `./gradlew :app:testDebugUnitTest` all 28 passing; `./gradlew :app:assembleDebug` 0 errors
7. **Prepare release notes** — summarize completed phases; known issues; next recommended task

**Acceptance criteria**:
- All 12 XAVIER_PROGRESS.md milestones verified against actual code
- All 28 unit tests passing
- Build produces clean APK
- All 7 documentation files are current, consistent, and complete
- No unintended code changes in git
- Known issues documented

**Automated tests**: `./gradlew :app:testDebugUnitTest`; `./gradlew :app:assembleDebug`

**Build verification**: Full clean build; APK generated; all tests pass

**Completion conditions**: XAVIER is production-ready with documented architecture; all phases complete or documented as known limitations; future free AI agents can continue from PROJECT_STATE.md and IMPLEMENTATION_BACKLOG.md

---

## Phase Cross-Cutting: Implementation Backlog

The **IMPLEMENTATION_BACKLOG.md** file (to be created in docs/) will contain a prioritized list of independently executable tasks derived from this roadmap. Each task includes:
- Task ID
- Objective
- Exact files to inspect
- Exact files permitted to modify
- Dependencies
- Implementation requirements
- Acceptance criteria
- Tests to execute
- Expected output
- Completion status

The roadmap above maps to backlog tasks; as each phase completes, corresponding backlog items are marked done and PROJECT_STATE.md is updated.