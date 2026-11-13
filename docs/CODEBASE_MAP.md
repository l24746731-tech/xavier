# XAVIER Codebase Map

## 1. Directory Structure (Primary App)

```
C:\robot\ai\app\src\main\java\com\example\xavier\
├─ MainActivity.kt                          # Entry point, launches navigation
├─ XavierApplication.kt                     # App init, DependencyProvider registration
├─ domain/                                  # Business logic engines
│  ├─ engine/                               # Core domain engines (~50 Kotlin files)
│  │  ├─ AiRouter.kt                        # Local/cloud provider routing with consent
│  │  ├─ IntentClassifier.kt                # Intent classification (7 categories)
│  │  ├─ XavierMindCognitiveLoop.kt         # Multi-stage cognitive cycle + ReAct
│  │  ├─ FastPathReflexEngine.kt            # Sub-5ms deterministic reflexes
│  │  ├─ IdentityEngine.kt                  # Persona, multilingual, operator auth
│  │  ├─ CuriosityEngine.kt                 # Knowledge gap analysis, feature proposals
│  │  ├─ LiteRtLocalAiEngine.kt             # On-device LiteRT-LM inference
│  │  ├─ LocalAiEngine.kt                    # Interface for AI engines
│  │  ├─ ModelManager.kt                    # Model download/install/lifecycle
│  │  ├─ ModelDownloader.kt                 # HTTP range-resume SHA-256 verify downloader
│  │  ├─ GeminiAiEngine.kt                  # Cloud Gemini adapter (stub in source)
│  │  ├─ CapabilityRegistry.kt              # 13 tools, SAFE/SENSITIVE/DANGEROUS
│  │  ├─ ToolExecutionManager.kt            # Safety-gated tool execution
│  │  ├─ XavierActionExecutor.kt            # Executes Android tool intents
│  │  ├─ WorldModelEngine.kt                # Grounded hardware knowledge + observations
│  │  ├─ MemoryStore.kt                     # Interface + RoomMemoryStore + DefaultMemoryStore
│  │  ├─ XavierConversationManager.kt       # Chat message flow
│  │  ├─ VoiceController.kt                 # Voice I/O lifecycle
│  │  ├─ AndroidVoiceController.kt          # TTS interruption, listening state
│  │  ├─ InContextTrainingEngine.kt         # Semantic exemplar retrieval + CoT augmentation
│  │  ├─ Esp32RobotConnector.kt             # ESP32 motor/servo bounds, telemetry
│  │  ├─ RobotCommunicationPipeline.kt       # WebSocket bidirectional + sonar filter
│  │  ├─ CentralRobotCommandPipeline.kt      # Safety gate: watchdog, mode switch, E-stop
│  │  ├─ AiMovementPlanner.kt               # Motion planning for robot
│  │  ├─ ObjectTracker.kt                   # IoU + centroid association, velocity smoothing
│  │  ├─ VisionProcessor.kt                 # Detection loop + scene interpretation
│  │  ├─ DefaultVisionProcessor.kt           # Concrete: simulated detections only
│  │  ├─ WakeWordManager.kt                 # Wake word detection (placeholder)
│  │  └─ CloudConsentProvider.kt             # Privacy consent gate
│  ├─ camera/                               # CameraX management
│  │  └─ CameraManager.kt                   # Preview bind; ImageAnalysis null at all call sites
│  └─ model/                                # In-context training exemplars
│     └─ InContextTrainingEngine.kt patterns
├─ data/                                    # Data layer (repos, DB, models)
│  ├─ local/                                # Room DB + DAOs + converters
│  │  ├─ ZenoDatabase.kt                    # RoomDatabase(version=3), 5 entities, destructive migration
│  │  ├─ MemoryDao.kt                      # CRUD + LIKE search on memory_items
│  │  ├─ CognitiveMemoryDao.kt              # FTS4 full-text + per-id delete (no clearAll)
│  │  ├─ ConversationHistoryDao.kt           # CRUD for chat messages (clearAll only)
│  │  ├─ Converters.kt                       # ChecklistItem ↔ delimited string converter
│  │  ├─ MemoryRepository.kt               # 1:1 pass-through over MemoryDao
│  │  └─ ConversationRepository.kt           # 1:1 pass-over over ConversationHistoryDao
│  ├─ models/                               # Room entities + non-entity data classes
│  │  ├─ Models.kt                          # ChatMessage, MemoryItem, VisionDetection, TaskItem, RobotStatus
│  │  ├─ CognitiveModels.kt                 # MemoryLayer enum, CognitiveMemoryEntity, GoalProjectEntity
│  │  └─ WorldModel.kt                       # WorldObject, HardwarePinMapping, SpatialRelationship
│  └─ repository/                           # Repo facades over DAOs
│     ├─ MemoryRepository.kt
│     └─ ConversationRepository.kt
├─ ui/                                      # Jetpack Compose UI
│  ├─ screens/                              # Compose screens (10+)
│  │  ├─ home/                              # XavierHomeScreen, HomeViewModel
│  │  ├─ chat/                              # XavierChatScreen, ChatViewModel
│  │  ├─ memory/                            # XavierMemoryScreen, MemoryViewModel (uses DefaultMemoryStore!)
│  │  ├─ vision/                             # XavierVisionScreen, VisionViewModel
│  │  ├─ robot/                              # XavierRobotControlScreen, RobotControlViewModel
│  │  ├─ tasks/                              # XavierTasksScreen, TasksViewModel
│  │  ├─ aihub/                              # XavierLocalAiScreen, AiHubScreen
│  │  ├─ mind/                               # MindScreen
│  │  ├─ settings/                          # XavierSettingsScreen, SettingsViewModel
│  │  └─ base/                               # Base screen contracts
│  ├─ components/                            # Reusable Compose primitives
│  │  ├─ CameraPreview.kt                  # Real CameraX preview wrapper
│  │  ├─ HolographicCoreRenderer.kt        # Orange-gold sci-fi HUD renderer
│  │  ├─ MARobotFace.kt                    # Robot face visual state
│  │  ├─ CozmoVirtualJoystick.kt           # Virtual joystick for robot control
│  │  ├─ AudioWaveformVisualizer.kt        # 24-band equalizer visualizer
│  │  ├─ XavierTopBar.kt                   # Top app bar
│  │  ├─ XavierBottomBar.kt                # Bottom navigation bar
│  │  └─ XavierComponents.kt                # Component factories
│  └─ theme/                                  # Material 3 theming
│     ├─ Type.kt                            # Typography
│     ├─ Color.kt                           # Orange-gold palette
│     └─ Theme.kt                           # App theme definition
├─ navigation/                              # NavHost + screen routing
│  ├─ XavierNavHost.kt                      # Navigation graph, 9+ routes
│  ├─ XavierScreen.kt                       # Screen enum (Home, Chat, Memory, Vision, Robot, Tasks, AI Hub, Mind, Settings)
│  └─ XavierBottomBar.kt                    # Bottom bar with tab selection
└─                                        
```

## 2. Important Classes & Responsibilities

| File | Lines | Responsibility | Status |
|------|-------|----------------|--------|
| `DependencyProvider.kt` | 21 | Authoritative singleton provider for all engines; thread-safe; ViewModel factories | ✅ Implemented |
| `XavierApplication.kt` | 37 | App class; registers DependencyProvider as singleton; initialized at app start | ✅ Implemented |
| `AiRouter.kt` | 367 | Routes LOCAL/AUTO/GEMINI; privacy consent gate; never contacts cloud without consent; auto-fallback on local failure | ✅ Implemented (tested) |
| `IntentClassifier.kt` | 287 | Classifies 7 intent categories: GENERAL_KNOWLEDGE, ROBOT_ACTION, TECHNICAL_QUESTION, TELEMETRY, PC_ACTION, VISION_REQUEST, WEB_RESEARCH; action/inquiry separation | ✅ Implemented (tested) |
| `XavierMindCognitiveLoop.kt` | 534 | Multi-stage cognitive cycle; ReAct multi-step decomposition; structured tool call parsing; streaming output; in-context fact learning; consciousness diagnostic mode | ✅ Implemented (28 tests pass) |
| `LiteRtLocalAiEngine.kt` | 234 | On-device LiteRT-LM inference; model caching (LRU semantic); performance telemetry (TPS, latency); 3 performance presets (REASONING_PRECISION, BALANCED_CONVERSATION, HIGH_SPEED_RESPONSE) | ✅ Implemented (tested) |
| `ModelManager.kt` | 625 | Model download/install lifecycle; state machine (DISCOVERY→DOWNLOAD→VERIFICATION→INSTALLATION→INITIALIZATION→INFERENCE_TEST→READY); SHA-256 integrity; StatFs device space check; range resume; ETA; cancellation | ✅ Implemented (tested) |
| `CapabilityRegistry.kt` | 228 | 13 registered tools with schemas/risk levels; ToolPermissionLevel (SAFE/SENSITIVE/DANGEROUS); tool schema lookup by name | ✅ Implemented (tested) |
| `ToolExecutionManager.kt` | 118 | Safety gate: dangerous tools require `isConfirmedByUser=true`; safe tools execute without confirmation; output messages | ✅ Implemented (tested) |
| `XavierActionExecutor.kt` | 114 | Executes Android intents for tool actions; registers PC actions (launch app, screenshot); forwards to ToolExecutionManager for gating | ✅ Implemented (tested) |
| `WorldModelEngine.kt` | 183 | In-memory world model; known hardware objects + properties; `getHardwareContext()` substring matching; `recordObservation()` (dead code, zero callers) | ⚠️ Partially Implemented |
| `MemoryStore.kt` | 89 | Interface + two impls: RoomMemoryStore (delegates to MemoryRepository) + DefaultMemoryStore (6 hardcoded fake memories, "placeholder") | ⚠️ Duplication / Placeholder |
| `ObjectTracker.kt` | 230 | Real tracker: IoU + centroid association, velocity smoothing, state machine (TENTATIVE→CONFIRMED→LOST→REACQUIRED→REMOVED), trajectory history, target selection | ✅ Real algorithm (simulated input) |
| `VisionProcessor.kt` | 268 | Interface + DefaultVisionProcessor; 3 hardcoded fake detections per frame; 33ms simulated loop; scene interpretation keywords; no real ML | ⚠️ Simulated |
| `CameraManager.kt` | 136 | Real CameraX preview bind; `ImageAnalysis = null` at all call sites; no frame flows to vision | ⚠️ Preview only |
| `Esp32RobotConnector.kt` | 111 | ESP32 motor bounds (-1.0 to 1.0), servo clamping (-30° to +45°), lift limits (0-100mm); telemetry parsing | ✅ Implemented |
| `RobotCommunicationPipeline.kt` | 382 | WebSocket bidirectional + HTTP REST fallback; sonar median filtering; collision guard (<12cm); tilt-over E-stop (>40°); heartbeat watchdog | ✅ Implemented (tested) |
| `CentralRobotCommandPipeline.kt` | 136 | Control mode switching (REMOTE_CONTROL ↔ AI_AUTOMATION); 1500ms watchdog timeout; emergency stop override; rearm; mode sequences | ✅ Implemented (tested) |
| `ChatViewModel.kt` | 356 | Chat input, send, suggestions, checklist, vision track toggle (prepends text tag only) | ✅ Implemented |
| `HomeViewModel.kt` | 137 | Home dashboard state: operational state, memory counter, greetings, expressions | ✅ Implemented |
| `MemoryViewModel.kt` | 87 | Uses **DefaultMemoryStore** (hardcoded fakes), NOT RoomMemoryStore → Memory screen never shows real DB data | ⚠️ Bug |
| `RobotControlViewModel.kt` | 118 | Target IP, connect/discover, joystick, servo controls, lift height, autonomous macros | ✅ Implemented |
| `SettingsViewModel.kt` | 118 | AI model config, personality, voice effects, privacy (zero cloud data toggle), reset all data | ✅ Implemented |
| `TasksViewModel.kt` | 125 | Task creation, AI study plan generation, category selection | ✅ Implemented |
| `XavierChatScreen.kt` | 822 | Chat UI with cognitive reasoning trace badge; vision track toggle; suggestion chips; checklist | ✅ Implemented |
| `XavierVisionScreen.kt` | 317 | Camera preview overlay with simulated track HUD; trajectory boxes; velocity vectors; FPS badge; target selector; scene understanding cards | ⚠️ Simulated HUD |
| `XavierMemoryScreen.kt` | 452 | Add/delete/clear memories UI; operates on DefaultMemoryStore fake data | ⚠️ Fake data |
| `XavierLocalAiScreen.kt` | 287 | Model management UI: download, install, delete, list; speed benchmark; quantization/preset selectors | ✅ Implemented |
| `AiHubScreen.kt` | 228 | AI Hub entry point; switches between local and cloud configuration | ✅ Implemented |
| `XavierSettingsScreen.kt` | 688 | Full settings: AI model, quantization, personality, voice, privacy, zero-cloud-data, reset | ✅ Implemented |
| `XavierBottomBar.kt` | 102 | Bottom navigation with 5+ tabs | ✅ Implemented |
| `XavierNavHost.kt` | 72 | Navigation graph with all routes | ✅ Implemented |
| `XavierScreen.kt` | 45 | Screen enum: Home, Chat, Memory, Vision, Robot, Tasks, AI Hub, Mind, Settings | ✅ Implemented |

## 3. Key Relationships

### Engine Wiring (via DependencyProvider)
```
DependencyProvider -->
  → XavierCore (app bootstrap)
  → RobotCommunicationPipeline → Esp32RobotConnector
  → CentralRobotCommandPipeline (wraps above with safety gates)
  → WorldModelEngine
  → CapabilityRegistry (13 tools)
  → ToolExecutionManager (safety gate)
  → XavierActionExecutor (Android intent execution)
  → AiRouter (LOCAL/AUTO/GEMINI routing + consent)
  → MemoryStore (RoomMemoryStore or DefaultMemoryStore)
  → repositories (MemoryRepository, ConversationRepository)
```

### Data Flow
```
User Input → IntentClassifier → AiRouter → (LocalEngine or Cloud) → CognitiveLoop
  → Tool calls → ToolExecutionManager → CapabilityRegistry → Action Executor → Outcome
  → MemoryStore → RoomDB → persisted memory
  → WorldModelEngine → hardware context for reasoning

Camera → CameraPreview → (ImageAnalysis null → simulated) → VisionProcessor → ObjectTracker → Tracks → UI HUD + CognitiveLoop context

Sensors → RobotCommunicationPipeline → CentralRobotCommandPipeline → Motor commands (safety gated)

Voice → AndroidVoiceController → TTS / SpeechRecognition → CognitiveLoop as input
```

### Consent Flow
```
User → CloudConsentProvider (allow_memory_sharing pref) → AiRouter cloud fallback gate
  → CognitiveLoop: LOCAL mode never calls cloud even with consent
  → AUTO mode: uses LOCAL if available; GEMINI only with consent
  → GEMINI mode: strictly cloud (no LOCAL fallback in source)
```

## 4. Build Configuration

- **Gradle**: AGP 9.5.1, Kotlin 2.2.10
- **Compose BOM**: 2024.09.00, Material 3, Coil 2.7.0
- **Room**: 2.7.0 (ksp compiler), 2.7.0 KTX, 2.7.0 compiler
- **CameraX**: 1.5.0 (camera-core, camera2, lifecycle, view)
- **Lifecycle**: 2.8.7 runtime ktx, 2.8.7 viewmodel compose, 2.8.7 runtime compose
- **Coroutine**: 1.10.2 (android, core, test)
- **OkHttp**: 4.10.0 (logging interceptor)
- **Retrofit**: 2.12.0 (moshi converter)
- **Moshi**: 2.15.2 (kotlin codegen)
- **LiteRT-LM**: 0.19.1 (on-device LLM)
- **Play Services Location**: 21.3.0
- **Espresso**: 3.7.0 (androidTest)
- **Force stdlib**: configurations.all forces kotlin-stdlib to 2.2.10 (may conflict with newer deps)

### Test Variants
- **Unit tests** (`sourceSet "test"`): 28 tests, all passing
- **Instrumented tests** (`sourceSet "androidTest"`): 2 files (ExampleUnitTest, ExampleInstrumentedTest)
- **Test source sets**: `app\src\test\java\com\example\xavier\` and `app\src\androidTest\`

## 5. Known Duplicate / Redundant Classes

| Duplicate | Problem | Recommendation |
|-----------|---------|----------------|
| `MemoryStore.kt` has two impls (RoomMemoryStore + DefaultMemoryStore) with identical signatures, zero added behavior | Three stacked layers (Dao → Repository → RoomMemoryStore → DefaultMemoryStore) with no behavioral difference; MemoryViewModel uses DefaultMemoryStore → Room data never shown | Consolidate: make MemoryViewModel use RoomMemoryStore, or remove DefaultMemoryStore and wire UI to real data |
| `VisionProcessor.kt` DefaultVisionProcessor returns hardcoded sim detections; ObjectTracker real algorithm fed fake data | Tracker is correct but unused in end-to-end flow | Keep tracker real; connect to actual camera frames or mark as simulated |
| `AiRouter` primary vs secondary constructor confusion | Secondary conflates cloud consent + memory consent; DependencyProvider calls primary | Document: always use primary constructor from DependencyProvider |
| `Converters.kt` only converter: List<ChecklistItem> ↔ delimited string; strips `|` but not `;` | Checklist titles with `;` corrupt round-trip | Fix converter to handle both delimiters, or use Room enum auto-conversion |

## 6. Entry Points

- **MainActivity.kt** → launches Navigation via XavierNavHost
- **XavierNavHost.kt** → routes to screens based on XavierScreen enum
- **XavierBottomBar.kt** → bottom tab selection ↔ NavHost route
- **DependencyProvider.getXavierCore()** → app-wide singleton access point
- **RepositoryProvider** (in data/) → repo access (MemoryRepository, ConversationRepository)
- **Unit test entry**: `XavierCoreSystemsTest`, `ViewModelsTest`, `ExampleUnitTest`