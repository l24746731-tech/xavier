# XAVIER AI Agent Instructions

## 1. What XAVIER Is

XAVIER is an advanced autonomous AI companion application for Android, designed to operate as:
- An intelligent conversational assistant
- An autonomous task-execution agent
- A personal memory and learning system
- A computer vision and perception system
- A robotics control and communication system

**Core philosophy**: Local-first by default. Cloud AI is optional and requires explicit user consent. The system must work independently when internet connectivity is unavailable. No OMEN dependencies are introduced. All intelligence runs on the Nothing Phone (2a) Plus (MediaTek Dimensity 7350 Pro, 8 GB RAM, 256 GB Storage).

## 2. Architecture to Preserve

**Do not rewrite the application**. Preserve the existing project architecture wherever technically sound. Do not replace functioning systems simply because a different implementation is available.

**Nine interconnected layers** (bottom to top):
1. User Interface — Jetpack Compose, Material 3
2. Input & Perception — Text/Speech/Camera input, context extraction
3. Intelligence Router — Intent classification, action/inquiry separation, provider selection
4. Cognitive Engine — Identity, reasoning, planning, memory retrieval, curiosity, reflection, learning
5. Autonomous Execution — Capability registry, tool execution, structured tool calls, permission enforcement
6. Memory & World Model — Short/long-term/episodic/semantic memory, user profile, hardware knowledge, consolidation
7. AI Providers — On-device local inference (LiteRT-LM), cloud adapter selection, streaming, fallback
8. Robotics — ESP32 communication, motor commands, sensor telemetry, safety pipeline, emergency stop
9. Security & Privacy — Permission boundaries, confirmation system, API key protection, local data protection, cloud consent, audit logs

**Key invariant**: AiRouter never contacts cloud without explicit user consent (verified by 7-test consent suite). Local AI works independently offline. Dangerous tools always require user confirmation.

## 3. How to Inspect the Codebase

### Directory Structure
Primary source: `C:\robot\ai\app\src\main\java\com\example\xavier\`

### Key Entry Points
- `MainActivity.kt` — launches navigation
- `XavierApplication.kt` — app init, DependencyProvider registration
- `DependencyProvider.kt` — authoritative singleton for all engines
- `XavierNavHost.kt` — navigation graph with 9+ routes
- `XavierScreen.kt` — screen enum (Home, Chat, Memory, Vision, Robot, Tasks, AI Hub, Mind, Settings)

### How to Find Files
- Intelligence engines: `domain/engine/` — AiRouter, IntentClassifier, XavierMindCognitiveLoop, FastPathReflexEngine, IdentityEngine, CuriosityEngine, LiteRtLocalAiEngine, LocalAiEngine, ModelManager, ModelDownloader, GeminiAiEngine, CapabilityRegistry, ToolExecutionManager, XavierActionExecutor, WorldModelEngine, MemoryStore, XavierConversationManager, VoiceController, AndroidVoiceController, InContextTrainingEngine, Esp32RobotConnector, RobotCommunicationPipeline, CentralRobotCommandPipeline, AiMovementPlanner, ObjectTracker, VisionProcessor, DefaultVisionProcessor, WakeWordManager, CloudConsentProvider
- Data layer: `data/local/` — ZenoDatabase, MemoryDao, CognitiveMemoryDao, ConversationHistoryDao, Converters; `data/repository/` — MemoryRepository, ConversationRepository; `data/models/` — Models, CognitiveModels, WorldModel
- UI: `ui/screens/` (10+ screens), `ui/components/` (CameraPreview, HolographicCoreRenderer, MARobotFace, CozmoVirtualJoystick, AudioWaveformVisualizer, XavierComponents, XavierTopBar, XavierBottomBar), `ui/theme/` (Type, Color, Theme)
- Navigation: `navigation/XavierNavHost.kt`, `navigation/XavierScreen.kt`, `navigation/XavierBottomBar.kt`

### Reading Code
1. Open the file in the IDE
2. Read top-of-file comments for class description
3. Look for public API functions (those called across components)
4. Check test files for expected behavior (28 unit tests validate core functionality)
5. Look at DependencyProvider.getXxx() calls for wiring

### Search Strategies
- Use `grep` to find: `TODO`, `TODO:`, `//`, `// TODO`, `// fixme`
- Search for class names to find all references
- Check `@Query` annotations in Room DAOs
- Look at `@TypeConverters` for converter logic

### Verifying Functionality
1. Run unit tests: `./gradlew :app:testDebugUnitTest` — must produce 28 tests, 100% passing
2. Build debug APK: `./gradlew :app:assembleDebug` — must produce 0 errors
3. Check that existing tests still pass after any changes
4. Never claim a feature works without running relevant tests

## 4. How to Select Backlog Tasks

### From IMPLEMENTATION_BACKLOG.md
1. Open `C:\robot\ai\docs\IMPLEMENTATION_BACKLOG.md`
2. Find tasks with `[ ]` (incomplete) status
3. Read each task's:
   - Objective
   - Exact files to inspect
   - Exact files permitted to modify
   - Dependencies
   - Acceptance criteria
   - Tests to execute
   - Expected output
4. Select the next uncompleted task considering:
   - **Dependencies**: Some tasks depend on earlier phases being complete
   - **Domain**: Choose tasks in the same subsystem to minimize context switching
   - **Risk**: Lower-numbered tasks (Phase 1-2) are stabilization; medium (Phase 3-5) add features; higher (Phase 6-10) optimize
   - **Blockers**: If a task's dependencies aren't complete, select a different independent task

### Phase Ordering (from DEVELOPMENT_ROADMAP.md)
- Phase 1: Architecture stabilization (T001-T003)
- Phase 2: Intelligence engine reliability (T004-T008)
- Phase 3: AI provider integration (T009-T012)
- Phase 4: Persistent memory & learning (T013-T018)
- Phase 5: Autonomous planning & execution (T019-T022)
- Phase 6: Computer vision & perception (T023-T025)
- Phase 7: Voice & conversational experience (T026-T028)
- Phase 8: Robotics integration & safety (T029-T031)
- Phase 9: UI & performance optimization (T032-T034)
- Phase 10: Integration testing & production readiness (T033-T035)

**Select the next task that has all dependencies satisfied** — if a task's dependencies are `[ ]`, complete those first.

## 5. How to Implement Tasks Incrementally

### 1. Read the task fully before making any changes
### 2. Inspect the "Exact files to inspect" listed in the task
### 3. Run existing tests before making changes: `./gradlew :app:testDebugUnitTest`
### 4. Make minimal changes only to the "Exact files permitted to modify"
### 5. Run tests after changes: `./gradlew :app:testDebugUnitTest`
### 6. Verify acceptance criteria are met
### 7. Update the task's Completion status to `[x]` in IMPLEMENTATION_BACKLOG.md
### 8. Update PROJECT_STATE.md with the completion
### 9. Move to the next task

### Implementation Rules (from Strict Execution Rules, #12)
1. **Do not rewrite the application** — fix specific defects, wire missing connections, incrementally expand
2. **Do not delete existing code** — only modify; if deleting, ensure no references remain
3. **Do not change package names** — preserve `com.example.xavier`
4. **Do not migrate databases** — if schema changes needed, document as separate task; do not silently modify
5. **Do not change Gradle dependencies** — add no new library versions; use existing
6. **Do not replace existing AI engines** — LiteRT-LM local engine stays; cloud adapter stays; enhance not replace
7. **Do not introduce OMEN dependencies** — checked at every step
8. **Do not expose API keys, passwords or secrets** — never add hardcoded keys
9. **Do not execute dangerous operations** — no motor commands without safety gating; no memory wipes without consent
10. **Do not claim features work without verification** — always run relevant tests after changes

### Minimal Change Pattern
```
Before: run test → fail → make change → run test → pass → verify acceptance → update status
```

### Context Conservation
- Focus only on the task's files and their immediate dependencies
- Do not re-analyze the entire project for each task
- If you encounter unrelated issues, note them in DECISION_LOG.md but continue with the task
- Token conservation: read only what's needed for the current task

## 6. How to Run Tests

### Unit Tests (host machine)
```
./gradlew :app:testDebugUnitTest
```
- Runs all 28 tests across test source set
- Output: "28 tests completed, 0 failed" or list of failures
- Fail fast: if any test fails, investigate before continuing

### Instrumented Tests (emulator/device)
```
./gradlew :app:connectedAndroidTest
```
- Runs androidTest source set (2 files: ExampleUnitTest, ExampleInstrumentedTest)
- Requires connected device or running emulator

### Running Individual Test Suites
```
./gradlew :app:testDebugUnitTest --tests "com.example.xavier.XavierCoreSystemsTest"
./gradlew :app:testDebugUnitTest --tests "com.example.xavier.ViewModelsTest"
```

### Test Categories
- **XavierCoreSystemsTest**: Core systems — intent classification, reflex engines, robotics safety, cognitive loops, AiRouter privacy, tool execution security (20+ tests)
- **ViewModelsTest**: View model behavior — home, chat, memory, robot, tasks, settings, vision (7 tests)
- **ExampleUnitTest**: Basic addition test (1 test)

### Verifying Tests Pass After Changes
1. Always run full test suite: `./gradlew :app:testDebugUnitTest`
2. If new tests were added, they should pass alongside existing ones
3. If existing tests fail, investigate regression before marking task complete
4. Never commit code that breaks existing tests

### Debugging Test Failures
1. Read the full error output (not just the summary)
2. Check if the test was already flaky before your changes (run 2-3 times)
3. Review the "Exact files to inspect" for the task — ensure your change aligns with intent
4. Consult DEFINITION_LOG.md for architectural decisions that may affect behavior
5. If stuck, select a different independent task; return to this one later

## 7. How to Report Results

### After Completing a Task
1. Update IMPLEMENTATION_BACKLOG.md — change Completion status from `[ ]` to `[x]`
2. Update PROJECT_STATE.md — add completed task to "Completed tasks" section
3. Record the outcome in DECISION_LOG.md — what was implemented; any deviations; test results
4. Run `./gradlew :app:testDebugUnitTest` one final time to confirm no regressions

### If a Task Fails Acceptance Criteria
1. Do not mark complete
2. Update DECISION_LOG.md with the problem
3. Investigate: read the acceptance criteria again; inspect the listed files; check if dependencies from earlier phases are complete
4. If the task is blocked on an earlier phase, mark it "blocked" and work on the dependency task first
5. If the task requires a change outside the "permitted to modify" files, document in DECISION_LOG.md and note for phase review

### If a Task Regresses Existing Tests
1. Revert the change
2. Run tests to confirm they pass without the change
3. In DECISION_LOG.md, document the regression and reason for revert
4. Consider if the change needs a different approach that doesn't break existing functionality
5. Do not commit a change that breaks any of the 28 existing tests

### Monthly / Periodic Reports
- Review incomplete tasks; re-prioritize based on new dependencies or changed requirements
- Check for contradictions between documentation files
- Verify all 7 documentation files are consistent
- Update PROJECT_STATE.md with current build status and test results

## 8. How to Avoid Unnecessary Rewrites

### Preservation Heuristics
1. **If it works, don't replace it** — the 28 passing tests validate core functionality; keep working code
2. **Fix the specific defect** — if Vision has simulated detections, add real inference path but keep simulated fallback; don't rewrite the entire vision pipeline
3. **Wire what's broken** — if Memory screen uses fake data, connect to Room; don't replace the entire memory system
4. **Preserve interfaces** — AiRouter, LocalAiEngine, CapabilityRegistry interfaces must remain compatible; implementing classes can change but not the public API that other components depend on
5. **Respect the dependency graph** — DependencyProvider wiring should not be disrupted; ViewModel factories must maintain backward compatibility

### Red Flags (stop and reconsider)
1. "Let me rewrite this entire module because X is different" — stop; file a task instead
2. "I'll change the package name to improve organization" — don't; preserve packages
3. "I'll add a new database instead of using Room" — don't; preserve Room 2.7.0
4. "I'll replace LiteRT-LM with a different LLM runtime" — don't; preserve existing engine per rule 6
5. "The Gradle file needs a new dependency" — check if existing dependency can accomplish; rule 5 prohibits changing Gradle dependencies without architectural reason documented in DECISION_LOG.md

### When in Doubt
1. Read DECISION_LOG.md for recent architectural decisions
2. Check PROJECT_STATE.md for current status and pending tasks
3. Run the existing test suite to see what's working
4. If still uncertain, select a different independent task from the backlog
5. Document uncertainty in DECISION_LOG.md

## 9. How to Avoid Unnecessary Token Consumption

### Read Only What's Necessary
1. For each task, read ONLY the "Exact files to inspect" and "Exact files permitted to modify"
2. Do not re-analyze the entire project for each task
3. If you need context about a class, search for its name rather than reading all its methods
4. Use `grep` to find specific patterns rather than reading files linearly

### Efficient Test Verification
1. Run targeted tests: `./gradlew :app:testDebugUnitTest --tests "com.example.xavier.XavierCoreSystemsTest::testFastPathReflexSubMillisecondLatencyAndMatches"`
2. Do not re-run the full suite unnecessarily unless changes affect multiple subsystems
3. If a test fails, read the error; make minimal fix; re-run that single test; do not re-run entire suite unless needed

### Documentation Updates
1. Only create/update documentation files when a task is complete or a decision is made
2. Do not regenerate architecture documents unnecessarily — the 7 files in docs/ are living documents, not to be recreated each session
3. Update PROJECT_STATE.md and IMPLEMENTATION_BACKLOG.md after each task; that's the workflow
4. AI_AGENT_INSTRUCTIONS.md and MASTER_ARCHITECTURE.md are reference documents; edit only when architectural changes affect the whole system

### Token-Saving Workflow
```
1. Open task from IMPLEMENTATION_BACKLOG.md
2. Read exactly: objective, files to inspect, files permitted to modify, acceptance criteria, tests to execute
3. Inspect those files
4. Make minimal changes to permitted files
5. Run the specified tests
6. If acceptance criteria met: update task status, PROJECT_STATE.md, DECISION_LOG.md
7. If not: document in DECISION_LOG.md; move to different task
8. Never re-analyze entire project between tasks
```

## 10. Workflow Summary (the 10-step cycle)

1. Open C:\robot\ai\
2. Read AI_AGENT_INSTRUCTIONS.md (this file)
3. Read PROJECT_STATE.md (current verified status)
4. Select the next uncompleted task from IMPLEMENTATION_BACKLOG.md
5. Inspect ONLY the relevant source files (as listed in the task)
6. Implement the task without changing unrelated architecture
7. Run the relevant tests
8. Record the outcome in DECISION_LOG.md
9. Update PROJECT_STATE.md and IMPLEMENTATION_BACKLOG.md
10. Stop and report completion

**Stop conditions**:
- All tasks complete (all `[x]` in IMPLEMENTATION_BACKLOG.md)
- Build fails (revert changes, investigate)
- Contradictions detected between documentation files (resolve before continuing)
- User requests pause or handoff

**This agent must not**:
- Repeatedly re-analyze the entire project
- Regenerate architecture documents unnecessarily
- Modify unrelated files
- Claim features work without running tests