# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Agent Model Routing

All work MUST be delegated through the Task tool with strict model assignment:

### Tier 1 — Haiku (model: haiku)
**When:** Any task that doesn't require "thinking" — file/directory creation, bash/docker commands, reading files/logs, git operations, running builds/tests, checking output.
- Use `model: "haiku"`
- Agent response style: single word or raw output only. "done", "error", "yes", "no", or the literal command output. No explanations, no reasoning, no suggestions.

### Tier 2 — Sonnet (model: sonnet)
**When:** Writing code — new files, classes, methods, algorithms, refactoring, bug fixes. Anything that produces source code.
- Use `model: "sonnet"`
- No comments in code. No explanations before/after code. Just code.
- Prefer 256k context window usage (don't stuff unnecessary context).

### Tier 3 — Opus (model: opus)
**When:** Architecture decisions, system design, complex debugging, multi-file refactoring strategy, research, planning (EnterPlanMode), ultrathink.
- Use `model: "opus"`
- This is the default for the orchestrator itself.

## Build Commands

Build runs inside Docker (linux/amd64 for AAPT2 compatibility on Apple Silicon):

```bash
# Debug build
docker compose run --rm builder assembleDebug

# Release build
docker compose run --rm builder assembleRelease

# Any Gradle task
docker compose run --rm builder <task>

# APK locations
# app/build/outputs/apk/debug/app-debug.apk
# app/build/outputs/apk/release/app-release-unsigned.apk
```

## Architecture

Single-module Android app (`com.alter.cbtjournal`), package-based separation:

- **`data/`** — Room DB, repository implementations, STT/LLM engine wrappers, export
- **`domain/`** — Pure Kotlin models, repository interfaces, use cases
- **`presentation/`** — Compose screens, ViewModels (MVI: StateFlow + State data classes), navigation
- **`di/`** — Hilt modules (DatabaseModule, AppModule, SttModule, LlmModule)

Pattern: Screen collects `viewModel.state` via `collectAsStateWithLifecycle()`, calls ViewModel functions for actions. ViewModels use `MutableStateFlow` + `update {}`.

## Key Dependencies

| Dependency | Coordinates | Purpose |
|---|---|---|
| sherpa-onnx | `com.bihe0832.android:lib-sherpa-onnx:8.4.2` | On-device Russian STT (NeMo CTC GigaAM, 191 MB) |
| llama.cpp | `de.kherud:llama:4.1.0` | On-device LLM (Qwen3-4B Q4_K_M GGUF, 2.3 GB) |
| Room | `androidx.room:room-*:2.7.1` | Local database |
| Hilt | `com.google.dagger:hilt-*:2.56.2` | DI |
| Navigation Compose | `androidx.navigation:navigation-compose:2.8.9` | Type-safe routing via `@Serializable` sealed interface |

Version catalog: `gradle/libs.versions.toml`. AGP 8.8.2, Kotlin 2.1.20, KSP 2.1.20-1.0.32.

## Database Schema

5 Room entities with foreign keys (cascade delete):
- `JournalEntryEntity` — main record, stores evidenceFor/Against and alternativeThoughts as JSON string arrays
- `EmotionEntity` — FK→JournalEntry, intensityBefore/After 0-100
- `AutomaticThoughtEntity` — FK→JournalEntry, isHotThought flag, beliefRatings
- `TherapySessionEntity` — FK→JournalEntry (unique), cognitiveDistortions as JSON enum names
- `ActionItemEntity` — FK→TherapySession

JSON serialization in entities uses `Converters.kt` (kotlinx.serialization). Domain↔Entity mapping is in `JournalRepositoryImpl.kt`.

## Navigation

Type-safe routes in `NavKeys.kt` — sealed interface `NavKey` with `@Serializable` data objects/classes. 8 destinations: Entries, EntryDetail(id), EditEntry(id?), Dictation, TherapySession(id), Export, Settings, ModelSetup.

## STT/LLM Integration Status

Both engines have **TODO stubs** for actual native API calls:
- `SherpaOnnxEngine.kt` — `acceptWaveform()` and `init()` need sherpa-onnx native API
- `LlamaEngine.kt` — `generate()` and `init()` need llama.cpp JNI. Currently returns `"{}"`.
- `CbtPromptBuilder.kt` — Complete Russian system prompt for 7-column CBT structuring

Models are downloaded at runtime via `ModelSetupScreen` to `filesDir/stt-model/` and `filesDir/llm-model/`.

## CBT Domain

7-column thought record with 4 phases: `DRAFT` → `PHASE_1_COMPLETE` → `PHASE_2_IN_PROGRESS` → `PHASE_2_COMPLETE`. 15 cognitive distortions defined in `CognitiveDistortion.kt` enum. All UI text is in Russian.
