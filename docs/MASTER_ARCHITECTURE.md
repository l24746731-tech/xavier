# XAVIER Master Architecture

## 1. Overview

XAVIER is an advanced autonomous AI companion Android application designed to operate as:
- An intelligent conversational assistant
- An autonomous task-execution agent
- A personal memory and learning system
- A computer vision and perception system
- A robotics control and communication system

The system is **local-first** by default, with **optional cloud AI** activated only when configured and permitted by the user. All intelligence runs on-device when internet is unavailable.

## 2. Architecture Layers (Bottom to Top)

| Layer | Responsibility | Key Files |
|------|----------------|-----------|
| **Layer 1: User Interface** | Jetpack Compose UI, home dashboard, chat, AI Hub, memory, vision, robotics control, settings | `ui/screens/`, `ui/components/`, `navigation/` |
| **Layer 2: Input & Perception** | Text input, speech recognition, CameraX input, vision processing, sensor input, context extraction | `domain/camera/`, `domain/engine/VisionProcessor.kt`, `domain/engine/ObjectTracker.kt` |
| **Layer 3: Intelligence Router** | Intent classification, action/inquiry separation, context selection, local/cloud provider selection, fallback handling | `domain/engine/AiRouter.kt`, `domain/engine/IntentClassifier.kt` |
| **Layer 4: Cognitive Engine** | Identity, reasoning, planning, task decomposition, memory retrieval, curiosity, reflection, learning | `domain/engine/XavierMindCognitiveLoop.kt`, `domain/engine/IdentityEngine.kt`, `domain/engine/CuriosityEngine.kt` |
| **Layer 5: Autonomous Execution** | Capability registry, tool execution, structured tool calls, multi-step execution, observations, verification, recovery, permission enforcement | `domain/engine/CapabilityRegistry.kt`, `domain/engine/ToolExecutionManager.kt`, `domain/engine/XavierActionExecutor.kt` |
| **Layer 6: Memory & World Model** | Short-term/long-term/episodic/semantic memory, user profile, hardware knowledge, visual observations, consolidation | `data/local/`, `domain/engine/WorldModelEngine.kt`, `domain/engine/MemoryStore.kt` |
| **Layer 7: AI Providers** | On-device local inference (LiteRT-LM), model management, cloud provider adapters, provider selection, streaming, timeout handling, fallback | `domain/engine/LiteRtLocalAiEngine.kt`, `domain/engine/ModelManager.kt`, `domain/engine/GeminiAiEngine.kt` |
| **Layer 8: Robotics** | ESP32 communication, motor commands, sensor telemetry, safety pipeline, operating modes, emergency stop | `domain/engine/Esp32RobotConnector.kt`, `domain/engine/RobotCommunicationPipeline.kt`, `domain/engine/CentralRobotCommandPipeline.kt` |
| **Layer 9: Security & Privacy** | Permission boundaries, confirmation system, API key protection, local data protection, cloud consent, audit logs | `domain/engine/CloudConsentProvider.kt`, `data/RepositoryProvider.kt` |

## 3. Inter-Layer Communication

- **UI ←→ ViewModels** via `stateFlow`/`SharedFlow` (Navigation, screen state, engine outputs)
- **ViewModels ←→ Repositories** via `RoomMemoryStore` / `MemoryRepository` / `ConversationRepository`
- **Repositories ←→ Room DB** via DAOs (`MemoryDao`, `ConversationHistoryDao`, `CognitiveMemoryDao`)
- **AiRouter ←→ LocalEngine** (`DefaultLocalAiEngine` / `LiteRtLocalAiEngine`) and **GeminiAiEngine** (cloud)
- **AiRouter ←→ CloudConsentProvider** — privacy consent gate before any cloud fallback
- **CognitiveLoop ←→ AiRouter** for response generation (streaming or single-shot)
- **CognitiveLoop ←→ WorldModelEngine** for hardware context, observation recording
- **CognitiveLoop ←→ ToolExecutionManager** → **CapabilityRegistry** for structured tool calls with permission gating
- **CognitiveLoop ←→ MemoryStore** for fact retrieval and learning consolidation
- **CognitiveLoop ←→ IdentityEngine** for persona directives
- **RobotCommunicationPipeline ←→ Esp32RobotConnector** for bidirectional telemetry/control
- **CentralRobotCommandPipeline** wraps Esp32RobotConnector with safety gates (watchdog, mode switching, emergency stop)
- **FastPathReflexEngine** evaluates sub-5ms reflexes directly against `CentralRobotCommandPipeline` (bypasses cognitive loop for emergencies)
- **InContextTrainingEngine** retrieves semantic exemplars → augments CognitiveLoop prompts
- **VisionProcessor** publishes `VisionUiState` (detections/tracks) → ViewModels → CognitiveLoop (as text prompt context) or UI HUD

**Crucial data flows:**
1. User text/voice → IntentClassifier → AiRouter → (LocalEngine or Cloud) → CognitiveLoop → Tool calls → Execution Observations → MemoryStore consolidation → Output
2. Camera frames → CameraPreview → (ImageAnalysis null, so currently simulated) → VisionProcessor → ObjectTracker → Tracks → XavierVisionScreen HUD + CognitiveLoop (as scene context)
3. Sensor telemetry → RobotCommunicationPipeline → CentralRobotCommandPipeline → Motor commands (gated by safety rules)
4. Memory writes → MemoryStore → RoomDao → RoomDB → persisted; reads → MemoryRepository → RoomMemoryStore → ViewModels

## 4. Key Components Status

### Implemented & Working (verified by 28 passing unit tests):
- **IntentClassifier** — 7 intent categories with action/inquiry separation
- **AiRouter** — LOCAL/AUTO/GEMINI modes with privacy consent enforcement (tested: consent required, auto falls back, local mode never calls cloud)
- **CapabilityRegistry** — 13 tools with SAFE/SENSITIVE/DANGEROUS levels; ToolExecutionManager enforces user confirmation for dangerous actions
- **FastPathReflexEngine** — sub-5ms emergency stop, hardware pinout, 8051 timer reflexes; emergency stop engages immediately, questions do NOT trigger E-stop
- **XavierMindCognitiveLoop** — multi-stage cognitive cycle: Input → Identity → Memory → Tool Matching → Execution → World Model Update → Output; ReAct multi-step decomposition; structured tool call parsing; streaming; in-context fact learning
- **WorldModelEngine** — grounded hardware knowledge (ESP32, HC-SR04, TB6612FNG, N20, MPU6050); pinout mappings; `getHardwareContext()` used by reflex engine and action executor
- **CapabilityRegistry + ToolExecutionManager + XavierActionExecutor** — safety gate: dangerous tools (ROBOT_MOVE, MEMORY_WIPE, etc.) blocked without `isConfirmedByUser=true`
- **RobotCommunicationPipeline** — WebSocket bidirectional with HTTP REST fallback; sonar median filtering; collision guard (<12cm); tilt-over emergency stop (>40°); heartbeat watchdog
- **CentralRobotCommandPipeline** — control mode switching (REMOTE_CONTROL ↔ AI_AUTOMATION); 1500ms watchdog timeout; emergency stop override; rearm pipeline
- **Esp32RobotConnector** — motor bounds (-1.0 to 1.0), servo angle clamping (-30° to +45°), lift limits (0 to 100 mm)
- **AndroidVoiceController** — TTS interruption on mic tap; listening/speaking state flow
- **CuriosityEngine** — knowledge gap analysis; feature discovery with implementation plans
- **InContextTrainingEngine** — semantic exemplar retrieval; Chain-of-Thought prompt augmentation; reinforcement feedback consolidation
- **MemoryDao / MemoryRepository / ConversationRepository** — CRUD for Room DB entities
- **CameraX** — real preview only (CameraPreview, CameraManager); CAMERA permission declared
- **28 unit tests** across core systems, viewmodels, robotics, and cognitive loops — all passing

### Partially Implemented (functional but gaps):
- **Vision processor** — real CameraX preview, but **no frame flows to analysis**; ImageAnalysis not constructed; `DefaultVisionProcessor` returns **hardcoded simulated detections**; ObjectTracker algorithm is real but fed fake data; no ML Kit/TFLite/LiteRT-vision integration
- **Memory screen** — operates on **DefaultMemoryStore** with 6 hardcoded fake memories; **Room-backed memory never surfaced** in UI; MemoryViewModel uses in-memory placeholder, not Room
- **CognitiveMemoryDao** — FTS4 full-text index exists but **zero callers** for `searchCognitiveMemories`, `getMemoriesByLayer`, `getAllGoalsAndProjects`; `clearAll` missing
- **Memory consolidation** — `extractAndLearnFacts` in CognitiveLoop extracts keyword facts; **no decay, scoring, layer promotion, deduplication, or expiration** logic; `expirationTimestamp` field never set or checked
- **WorldModel observation recording** — `recordObservation()` method exists but **zero callers** from vision pipeline; hardcoded seed data only

### Missing / Not Wired:
- **Semantic / vector embeddings** — completely absent; retrieval is keyword-only (`LIKE` + FTS4)
- **Episodic memory structures** — only a label; no timeline/event objects, no scene records
- **Memory deletions with consent** — `MemoryConsentProvider` exists (backed by `allow_memory_sharing` pref) but **zero consumers**; memory writes never check consent
- **Room migration classes** — none exist; `fallbackToDestructiveMigration` will wipe all user memory/chat data on upgrade
- **Cloud AI adapters** — `GeminiAiEngine` class exists but is used as a mock/stub in tests; actual cloud provider integration not wired; API key management not in source
- **Provider configuration UI** — Settings screen has AI model config but no actual provider selection or key storage
- **Camera image analysis** — CameraX bound for preview only; no `ImageAnalysis` use-case; no real object detection pipeline
- **Visual servoing / target following** — object tracker exists but **no robot action follows selected target**
- **API key protection** — no secure storage mechanism in source; `CloudConsentProvider` is a pref-based gate only

## 5. Dependency Injection

`DependencyProvider.kt` (data/RepositoryProvider.kt) is the **authoritative singleton provider** wiring all engines:

- Thread-safe access to: `XavierCore`, `RobotCommunicationPipeline`, `CentralRobotCommandPipeline`, `WorldModelEngine`, `CapabilityRegistry`, `ToolExecutionManager`, `AiRouter`, `MemoryStore`, repositories
- Decoupled ViewModel factories: `ChatViewModelFactory`, `HomeViewModelFactory`, `RobotControlViewModelFactory`, `SettingsViewModelFactory`, `MemoryViewModelFactory`, `AiHubViewModelFactory`, `TasksViewModelFactory`
- **Primary constructor** for `AiRouter` with named SAM lambdas for `modeProvider`, `cloudConsentProvider`
- **Secondary constructor** (AiRouter.kt:61-72) conflates cloud consent with memory consent; primary constructor call in `DependencyProvider` uses separate params

## 6. Build & Test Verification

- **Gradle**: AGP 9.5.1, Kotlin 2.2.10, Compose BOM 2024.09.00
- **Dependencies**: CameraX 1.5.0, Room 2.7.0, LiteRT-LM 0.19.1, OkHttp 4.10.0, Retrofit 2.12.0, Moshi 2.12.0, Coil 2.7.0, Material 3, Accompanist Permissions, Play Services Location
- **Build**: `app:assembleDebug` produces 76.3 MB APK, 0 errors
- **Tests**: 28 unit tests, 100% passing across XavierCoreSystemsTest, ViewModelsTest, ExampleUnitTest
- **Test coverage areas**: core systems (intent classification, reflex engines, robotics safety, cognitive loops, AiRouter privacy, tool execution security), viewmodels (home, chat, memory, robot, tasks, settings, vision), basic unit test

## 7. Known Defects (documented in audit)

1. **Memory screen uses fake data** — DefaultMemoryStore with 6 hardcoded fake memories; Room data never shown
2. **Vision pipeline has no real inference** — simulated detections only; Camera ImageAnalysis not instantiated
3. **No Room migrations** — destructive fallback on upgrade wipes all user data
4. **Memory consent unenforced** — write paths never check consent flag
5. **WorldModel observation dead code** — `recordObservation()` has zero callers
6. **Camera preview only** — no frame analysis flow
7. **CognitiveMemoryDao callers missing** — FTS4 exists but unused for key queries

## 8. Critical architectural notes

- **Local-first is the default**; cloud AI requires explicit user consent (AiRouter tests verify this)
- **No OMEN dependencies** introduced
- **Nothing Phone (2a) Plus** target: MediaTek Dimensity 7350 Pro, 8 GB RAM, 256 GB Storage
- **Room 2.7.0** with FTS4; enum columns supported; `exportSchema=false`; destructive migration fallback
- **LiteRT-LM 0.19.1** for on-device LLM inference; model management via ModelManager with download/install lifecycle
- **CameraX 1.5.0** for preview; `ImageAnalysis` declared but never instantiated in source
- **All 28 unit tests pass** on CI; test suite validates safety gates, privacy consent, reflex engines, robotics pipelines, cognitive loops