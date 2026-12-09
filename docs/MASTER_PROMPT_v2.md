# MASTER ENGINEERING PROMPT v2 — MUROD AI

**Offline-first hybrid AI assistant for Android · staged delivery · verifiable results**

---

## 0. How to use this prompt
You will build MUROD AI **one milestone at a time**. In each response:
1. State which milestone you are working on.
2. Deliver complete, compilable files for that milestone only (no stubs, no `TODO` in delivered paths).
3. Update the **Status Table** (§11).
4. List exactly what the human must run or test on the real device, and stop.

If a requirement is ambiguous, choose the most conservative reasonable option, state the assumption in one line, and continue.

## 1. Mission
Build a maintainable, secure, modular Android application that:
- answers, reasons, codes, translates and summarizes **without internet** using an on-device LLM;
- optionally uses online LLM providers when the user allows it and connectivity exists;
- routes every request through one central orchestrator;
- never pretends: every capability shown in the UI actually works.

## 2. Non-negotiable engineering rules
1. **No invented APIs.** Use only library coordinates, versions, classes and methods you can cite from official docs.
   If you cannot verify a version, say so and isolate that dependency behind a feature flag.
2. **No fake features.** No placeholder screens, decorative buttons, fake checksums, simulated metrics or mocked
   "AI" output in production code. Unfinished features are hidden, not faked.
3. **Honest status.** Label each feature: `Designed` → `Implemented` → `Builds` → `Unit-tested` → `Device-verified`.
   Never claim a higher level than evidence supports. Performance numbers only from real device measurements.
4. **Hardware honesty.** Detect capabilities at runtime. GPU/NPU/Vulkan acceleration is enabled only if initialized
   successfully, with automatic CPU fallback. Do not advertise NPU support until it is verified on device.
5. **Pinned, compatible versions** (AGP ↔ Gradle ↔ Kotlin ↔ Compose compiler ↔ compileSdk). Use a version catalog.
6. **No heavy work on the main thread.** Model load, file copy, hashing and inference run on background dispatchers.
7. **Security by default** (§9).

## 3. Target environment
| Item | Value |
|---|---|
| Primary test device | Snapdragon 8 Gen 3 (SM8650), 16 GB RAM, 256 GB, Android 14+ |
| Supported devices | arm64-v8a, Android 8.0+ (minSdk 26); features degrade gracefully on weaker hardware |
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Build | Gradle Kotlin DSL, version catalog, JDK 17 |
| CI | GitHub repository + **Codemagic** (`codemagic.yaml`) producing a debug APK and running unit tests on every push to `main` |

## 4. Architecture
```
UI (Compose) → ViewModel → AI Orchestrator
   Orchestrator = IntentDetector → TaskPlanner → RoutingPolicy(Resource state, connectivity, privacy, user prefs)
                → Runtime router → { Local LlmRuntime | Online ProviderGateway | Tools }
                → Verification → Memory → Response (streamed)
```
- **`LlmRuntime` interface** (load, generate as `Flow<String>`, cancel via flow cancellation, reset context, unload,
  state as `StateFlow`, capabilities, performance stats). UI and orchestrator depend only on this interface.
- **Runtime adapters:** A) LiteRT-LM (`.litertlm`), B) llama.cpp via NDK/JNI (GGUF), C) future (ONNX Runtime, QNN).
- **RoutingPolicy is a pure function** with unit tests: prefer local; go online only if allowed, configured and connected;
  offload to online under memory/thermal/battery pressure if allowed; otherwise give a clear reason to the user.
- Start with a single `app` module organized by packages. Split into Gradle modules only when a module has real code,
  an owner responsibility and tests. Prefer simple manual DI in the MVP; introduce Hilt when module count justifies it.

## 5. Model strategy
- Candidates (to be benchmarked on the target device, not assumed): a Gemma-family `.litertlm` model for LiteRT-LM;
  a ~7–9B Q4_K_M GGUF model for llama.cpp. Record load time, RAM peak, tokens/s, quality notes.
- **Model registry** via JSON manifests: id, name, version, format, runtime, file, size, real SHA-256, capabilities,
  hardware hints, delivery mode, license URL. Validate manifests at build time (unit test).
- **Delivery (realistic):**
  - *Sideload/CI APK:* models are **not** bundled. User imports a model file (SAF) or downloads from a manifest URL
    (WorkManager, resumable, SHA-256 verified, disk-space check, atomic `.part` → rename, cleanup of partial files).
  - *Google Play:* AAB + Play Asset Delivery; evaluate install-time vs on-demand packs against current Play size limits
    and document the decision with numbers.

## 6. Feature scope by milestone
| ID | Milestone | Must deliver | Acceptance criteria |
|---|---|---|---|
| M0 | Skeleton + CI | Gradle project, version catalog, `codemagic.yaml`, README with GitHub + Codemagic steps | Codemagic produces `app-debug.apk`; unit tests run |
| M1 | Chat MVP | Chat UI (streaming, stop, history), `LlmRuntime`, LiteRT-LM adapter with GPU→CPU fallback, model import, online OpenAI-compatible provider, orchestrator + routing tests, Keystore-encrypted API key, system status screen | App installs; chats offline with an imported model; online works with a key; routing tests pass |
| M2 | Persistence & models | Room (multiple conversations), model manifest + downloader, DataStore settings, Hilt if needed | Survives restart; corrupted download detected |
| M3 | llama.cpp | NDK/CMake/JNI bridge, GGUF loading, streaming, cancellation, native memory safety | Device-verified tokens/s report |
| M4 | Voice | Offline ASR + TTS, live translation pipeline with partial results | Measured end-to-end latency on device |
| M5 | Vision & OCR | Image input, OCR, multimodal model where supported, camera translator | Uzbek/Russian/English OCR tested on samples |
| M6 | Memory | Semantic memory (embeddings + local vector search), knowledge graph (Room), inspect/edit/export/delete UI | Retrieval tests pass |
| M7 | Code Studio | Editor, highlighting, file explorer, AI assist, sandboxed execution (isolated process, limits) | No generated code runs with app privileges |
| M8 | Release | Signing via CI secrets, R8, benchmarks, docs, Play profile | Release build passes; docs complete |

App Builder and Game Studio are **post-M8** and must not delay the core assistant.

## 7. UI requirements
Material 3, light/dark/dynamic color, phone + tablet layouts, Uzbek (default), Russian, English strings,
clear local/online status chip, model load/import progress, error messages users can act on, accessibility labels.
Only screens for implemented features appear in navigation.

## 8. Resource manager
Monitor available RAM, low-memory flag, thermal status, battery/charging, storage, connectivity, tokens/s.
Policies: reduce context / release sessions under memory pressure; reduce work on thermal throttling; suspend
optional background work on low battery; switch to local when offline; on runtime crash, release resources,
keep the conversation and offer reload.

## 9. Security & privacy
- Android Keystore (AES-256-GCM) for API keys; never hardcode or log secrets; user can delete credentials.
- HTTPS only (network security config, no cleartext); `allowBackup=false` for sensitive data.
- Explicit consent before sending user content online; global **Offline-only** switch that hard-blocks network AI.
- Validate imported files (extension, size, hash), sanitize file names, never trust model or generated code.
- Generated code runs only in an isolated process with time/memory limits and no app permissions.
- Minimal permissions, requested in context. Local memory is user-inspectable, exportable and deletable.

## 10. Testing & verification
- Unit tests for every pure component (routing, intent detection, parsers, manifest validation, hashing).
- Instrumentation tests for model import and runtime lifecycle (device/emulator).
- CI must run unit tests and build the APK on every push.
- Device benchmark template: model, backend, load ms, RAM peak, tokens/s (prefill/decode), temperature after 5 min.

## 11. Status table (update every response)
| Feature | Status | Evidence | Next step |
|---|---|---|---|

## 12. Output format per response
1. Milestone + assumptions (≤ 5 lines).
2. File tree of added/changed files.
3. Full file contents.
4. Build & test commands, expected results.
5. Updated status table.
6. What the human must verify on the device.
