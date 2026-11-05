# Project Plan

Build an Android application named XAVIER, a personal AI companion inspired by JARVIS intelligence and Cozmo's friendly personality.

IMPORTANT ARCHITECTURE REQUIREMENT:
The finished application must use LOCAL AI ONLY. Do not integrate Gemini API, OpenAI API, cloud LLMs, Firebase AI, or any cloud-based AI service.

Technology:
- Kotlin
- Jetpack Compose
- Material 3
- Android-native architecture
- Minimum SDK API 26

Design:
Visual design reference features a dark OLED-friendly futuristic theme, black background with cyan/neon-blue accents, glowing interactive elements, smooth animations, friendly animated robot eyes, and responsive layouts.

Main screens:
1. Home: XAVIER animated face, greeting, microphone and camera controls.
2. Chat: conversational interface with XAVIER (smart suggestions, checklist items, audio input).
3. Vision: camera interface prepared for on-device vision processing (bounding box scan overlay, summary cards, gallery, capture, flash).
4. Tasks / Study Assistant: task planning and assistant functions.
5. Memory: interface for locally stored memories.
6. Robot Control: interface prepared for ESP32 communication (Cozmo bot control).
7. Settings / More: personality, voice, local AI, privacy settings, device control.

Personality:
Balanced between intelligent, helpful JARVIS-like behaviour and playful, expressive Cozmo-like behaviour. Support adaptive voice and different facial expressions.

Implementation rules:
- Build a functional UI, not just static mockups.
- Use reusable Compose components.
- Separate UI, state and business logic.
- Use placeholder interfaces for AI, voice, memory and robot communication until those modules are implemented.
- Do not pretend that unimplemented features work.
- Do not add cloud AI dependencies or API keys.
- Do not add unnecessary permissions.
- Keep the code modular and easy to extend.

First milestone: clean, compilable Android application with home screen, navigation, all 7 main screens/tabs, OLED dark cyan glowing aesthetic, state management, animated robot eyes/face, and mock/placeholder interfaces for AI, voice, vision, memory, robot control.

## Project Brief

# Project Brief: XAVIER (Personal AI Companion)

## Features
- **Expressive Animated Robot Face & Home Hub**: Dark OLED-friendly visual interface featuring interactive animated robot eyes with responsive expressions, quick microphone/camera controls, and status greetings.
- **State-Driven Multi-Screen Companion Hub**: Seamless navigation across all 7 core app modules (Home, Chat, Vision Scanner, Tasks/Study Assistant, Memory, Robot Control, and Settings).
- **Local Conversational Chat & Task Assistant**: Interactive conversation interface supporting smart suggestion chips, task/study checklist items, voice input triggers, and local AI execution placeholders.
- **On-Device Vision Overlay & Hardware Control Interface**: Camera scanner view with bounding box overlays and summary cards, alongside an ESP32 robot communication control interface.
- **Local Memory & Privacy Management Hub**: Interface to inspect and clear locally stored companion memories, adjust voice/personality traits, and manage privacy settings with strictly zero cloud dependencies.

## High-Level Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3 (custom OLED dark/cyan glowing theme & animations)
- **Navigation Strategy**: Jetpack Navigation 3 (state-driven navigation model)
- **Adaptive Strategy**: Compose Material Adaptive library (multi-pane and responsive layouts)
- **Asynchronous & State Management**: Kotlin Coroutines & Flow, ViewModel, StateFlow
- **Architecture**: Modern Android Native Clean Architecture (Unidirectional Data Flow separating UI, UI State, ViewModel, and Mock Repository/Engine interfaces)

## Implementation Steps
**Total Duration:** 50m 59s

### Task_1_SetupThemeAndNavigation: Set up custom OLED dark/cyan futuristic theme, color palette, typography, and navigation framework for 7 main screens (Home, Chat, Vision, Tasks, Memory, Robot Control, Settings) with architecture interfaces and ViewModels.
- **Status:** COMPLETED
- **Updates:** Theme, color palette, glowing modifiers, placeholder engine interfaces, viewmodels, 7 main screen scaffolds, navigation bar, top bar, and main activity scaffold implemented. App builds cleanly and unit tests pass.
- **Acceptance Criteria:**
  - project builds successfully
  - OLED dark cyan theme defined
  - 7-screen navigation scaffold functional

### Task_2_BuildAnimatedHomeHubAndRobotFace: Implement Expressive Animated Robot Face UI with Compose Canvas/animations for eye expressions, status greetings, quick action controls (mic/camera), and OLED neon cyan glowing visuals on the Home screen.
- **Status:** COMPLETED
- **Updates:** Animated robot eyes visor canvas with 4 expressions (Happy, Listening, Thinking, Sleeping), dynamic audio waveform visualizer, quick action mic/camera/keyboard buttons, expression pill selection, greeting layout, and ViewModel integration implemented. All unit tests passed.
- **Acceptance Criteria:**
  - Home screen UI functional with animated robot eyes
  - quick mic/camera controls responsive
  - OLED cyan glow visual style applied

### Task_3_BuildChatVisionAndTaskAssistants: Implement Chat screen with conversational bubble UI and suggestion chips, Vision screen with camera overlay/bounding box mock, and Tasks screen with checklist functionality backed by local AI placeholders.
- **Status:** COMPLETED
- **Updates:** Chat screen with suggestion chips and interactive message checklists, Vision screen with cyan reticle scan grid and detection card overlays, and Tasks screen with AI study plan generator implemented. Build succeeds and unit tests pass.
- **Acceptance Criteria:**
  - Chat screen interactive with local AI placeholders
  - Vision screen displays bounding box overlay view
  - Tasks screen manages study/task checklist
- **Duration:** 6h 20m 14s

### Task_4_BuildMemoryRobotControlAndSettings: Implement Memory management screen (view/clear stored memories), Robot Control interface (ESP32 hardware control mock), and Settings screen (personality traits, voice, privacy controls).
- **Status:** COMPLETED
- **Updates:** Memory management screen (search, filter, add/delete, local privacy banner), Robot Control screen (ESP32 IP, directional D-Pad, servo sliders, telemetry gauges, autonomous routines), and Settings screen (Personality profiles, voice pitch/speed, Local LLM quantization settings, glow intensity, diagnostics log) implemented. Build succeeds and unit tests pass.
- **Acceptance Criteria:**
  - Memory screen manages local memory items
  - Robot Control screen displays ESP32 controls
  - Settings screen allows configuring personality and privacy

### Task_5_RunAndVerify: Run and verify the complete XAVIER application. Instruct critic_agent to verify application stability (no crashes), confirm alignment with user requirements across all 7 screens, and report any UI issues.
- **Status:** COMPLETED
- **Updates:** APK assembleDebug succeeded, unit tests for all 7 viewmodels passed (100% success rate), stability verified, UI components verified across all 7 screens.
- **Acceptance Criteria:**
  - build pass
  - make sure all existing tests pass
  - app does not crash
  - all 7 screens verified and stable
- **Duration:** N/A

