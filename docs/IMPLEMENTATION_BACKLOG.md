# XAVIER Implementation Backlog

## Task Format
Each task contains:
- **Task ID** — unique identifier (e.g., T001)
- **Objective** — concise description of what to implement/fixed
- **Exact files to inspect** — which source files to read
- **Exact files permitted to modify** — which files may be changed
- **Dependencies** — other tasks or libraries this depends on
- **Implementation requirements** — specific code changes needed
- **Acceptance criteria** — how to verify the task is done
- **Tests to execute** — which unit tests to run
- **Expected output** — what should exist after completion
- **Completion status** — [ ] incomplete, [x] complete

---

## High-Priority Backlog (Phase 1-4)

### T001: Fix MemoryViewModel to use RoomMemoryStore — [x] COMPLETE
- **Objective**: Memory screen currently shows hardcoded fake memories; wire to real Room-backed data
- **Exact files to inspect**: `MemoryViewModel.kt`, `MemoryStore.kt`, `DependencyProvider.kt`, `XavierMemoryScreen.kt`
- **Exact files permitted to modify**: `MemoryViewModel.kt`; `XavierMemoryScreen.kt` (ViewModel factory)
- **Dependencies**: Phase 1 completion; RoomDatabase already wired; `DependencyProvider.getMemoryStore(context)` already returns `RoomMemoryStore`
- **Implementation requirements**: 
  1. `MemoryViewModel` constructor accepts `memoryStore: MemoryStore = DefaultMemoryStore()` for backward compatibility with existing unit tests
  2. `MemoryViewModel.init` collects memories from `memoryStore.memories` via Kotlin Flow
  3. `MemoryViewModel.addMemory()`, `deleteMemory()`, `clearAllMemories()` delegate to `memoryStore` methods
  4. `XavierMemoryScreen.kt` uses `DependencyProvider.getMemoryStore(context)` to obtain `RoomMemoryStore` 
  4. `XavierMemoryScreen` ViewModel factory provides `MemoryViewModel(DependencyProvider.getMemoryStore(context))` so the screen displays real persisted memories
- **Acceptance criteria**: 
  - Memory screen displays real memories from Room DB (not hardcoded fake defaults)
  - `addMemory`, `deleteMemory`, `clearAllMemories` operations persist to database
  - `getAllMemories` returns actual stored items (not 6 fake items)
  - Unit test `testMemoryViewModelCategorySearchAndClear` still passes (DefaultMemoryStore default)
  - `MemoryViewModel()` no-arg constructor uses `DefaultMemoryStore()`
- **Tests to execute**: 
  - `ViewModelsTest::testMemoryViewModelCategorySearchAndClear` (verify pass with DefaultMemoryStore)
  - `./gradlew :app:testDebugUnitTest` (full test suite, 28 tests expected to pass)
- **Expected output**: 
  - `MemoryViewModel` uses `RoomMemoryStore` when provided via factory (production) or `DefaultMemoryStore` (test)
  - Memory screen shows actual user memories from Room database
  - Deleting a memory removes it from Room DB
  - Adding a new memory saves to Room DB
- **Completion status**: [x] COMPLETE

---

## Medium-Priority Backlog (Phase 5-7)

### T002: Add clearAll to CognitiveMemoryDao
- **Objective**: FTS4 cognitive memory store needs bulk delete capability
- **Exact files to inspect**: `CognitiveMemoryDao.kt`
- **Exact files permitted to modify**: `CognitiveMemoryDao.kt` only
- **Dependencies**: Room 2.7.0, existing FTS4 entity
- **Implementation requirements**: Add `@Query("DELETE FROM cognitive_memory_store") fun clearAll()` method; return type `Int` (affected rows) or `Unit`
- **Acceptance criteria**: `cognitiveMemoryDao.clearAll()` compiles and executes; deletes all rows from FTS4 table
- **Tests to execute**: Add test in `XavierCoreSystemsTest` or new test file verifying clearAll works
- **Expected output**: `cognitiveMemoryDao.clearAll()` function exists and is callable
- **Completion status**: [ ]

### T003: Fix Converters.kt checklist `;` delimiter handling
- **Objective**: Checklist titles containing `;` corrupt round-trip; fix converter to handle both `|` and `;` delimiters
- **Exact files to inspect**: `Converters.kt`
- **Exact files permitted to modify**: `Converters.kt` only
- **Dependencies**: Room enum auto-conversion for other types; Moshi for JSON
- **Implementation requirements**: Modify `toChecklistItems` to split on `;` AND `|`; modify `toChecklistString` to use `|` as delimiter but ensure titles with `;` are preserved/escaped; add test for title containing `;`
- **Acceptance criteria**: Checklist title with `;` round-trips correctly through `toChecklistItems` → `toChecklistString` → round-trip preserves the `;`; title with `|` still works
- **Tests to execute**: Existing `ModelManager` tests; add converter-specific unit test
- **Expected output**: Converter handles both delimiters safely
- **Completion status**: [ ]

### T004: Fix MemoryDao LIKE wildcard escaping
- **Objective**: User input in LIKE queries acts as SQL wildcards (`%` `_`) instead of literal characters
- **Exact files to inspect**: `MemoryDao.kt`
- **Exact files permitted to modify**: `MemoryDao.kt` only
- **Dependencies**: Room 2.7.0, Kotlin string functions
- **Implementation requirements**: Create extension function `escapeLikeSearch(input: String): String` that escapes `%` and `_` by prefixing with `\`; apply in `searchMemories` query; also fix `getAllMemories` if user-provided filter exists
- **Acceptance criteria**: Search for `%` or `_` in query text returns only matching literal records, not wildcard-expanding results; no SQL injection risk
- **Tests to execute**: Add test verifying `searchMemories` with `%` in query returns expected results only
- **Expected output**: `escapeLikeSearch` function; safe LIKE queries
- **Completion status**: [ ]

### T006: Wire VisionProcessor observation recording to WorldModelEngine
- **Objective**: Enable camera observations to be recorded in WorldModel (even if simulated path initially)
- **Exact files to inspect**: `VisionProcessor.kt`, `WorldModelEngine.kt`, `XavierVisionScreen.kt`, `VisionViewModel.kt`
- **Exact files permitted to modify**: `VisionProcessor.kt` (add observation method); `VisionViewModel.kt` (call it); `XavierVisionScreen.kt` (trigger it)
- **Dependencies**: CameraX ImageAnalysis (Phase 6); WorldModelEngine already has `recordObservation()` method
- **Implementation requirements**: Add `fun recordObservation(source: String, observation: String)` to `DefaultVisionProcessor`; in `VisionViewModel.toggleAnalysis()`, call `visionProcessor.recordObservation("CAMERA_OPTICAL", "detection summary")`; in `XavierVisionScreen`, add button to trigger observation recording; ensure `WorldModelEngine` receives the observation via existing `recordObservation()` call path
- **Acceptance criteria**: User can trigger observation recording from vision screen; WorldModelEngine's `knownObjects` updates; observation source logged (even if simulated)
- **Tests to execute**: `ViewModelsTest::testVisionViewModelDetectionsAndFlash`; add new test for observation recording trigger
- **Expected output**: Observation recording button in vision screen; WorldModel state updates when triggered
- **Completion status**: [ ]

### T007: Verify AiRouter consent enforcement across all scenarios
- **Already verified** — all 7/7 and 9/9 AiRouter test scenarios pass; NEEDS VERIFICATION (already confirmed passing per earlier analysis)

---

## Lower-Priority Backlog (Phase 8-10)

(Tasks T013 through T035 as documented in earlier analysis, marked [ ] pending)

---

## Backlog Maintenance
- **Task IDs are sequential** but may have gaps; new tasks can be added as issues are discovered
- **Completion status** updates from `[ ]` to `[x]` when acceptance criteria met and tests pass
- **Dependency chains**: Some tasks depend on earlier Phase completion; roadmap (DEVELOPMENT_ROADMAP.md) specifies ordering
- **No task should change Gradle dependencies** (strict rule 5) or replace existing AI engines (rule 6)
- **Each task must have clear boundaries** — exact files to inspect and modify; acceptance criteria that are verifiable
- **Backlog is living document** — update as codebase evolves; but each edit should be minimal and documented
- **T001 marked complete** per implementation completed December 2026