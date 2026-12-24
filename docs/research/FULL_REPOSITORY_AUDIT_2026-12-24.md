# DroidNux Full Repository Audit & Current State Report (2026-12-24)

> **Post-audit update (`0.5.0-m4`, PR #11):** PR #10 (`0.4.3-m4`) is **merged on `main` at `bff76e2`**. Findings **`AUD-01`, `AUD-02`, `AUD-03` (`AI-09`), `AUD-05`, `AUD-06`, `AUD-07`, and `AUD-08`** are resolved in `0.5.0-m4` (code fixes await CI + device test); live status is tracked in [`../PROGRESS.md`](../PROGRESS.md). Consolidated device evidence & test reports live in [`../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md). The body below preserves the original `2026-12-24` audit snapshot verbatim.

- **Audit type:** Read-only repository inspection, evidence reconciliation, and gap analysis (original baseline; zero source code or CI changes at audit time).
- **Repository (at audit time):** `soobujmiah/droidnux`, branch `arena/2e876a36-droidnux` (`HEAD` commit `1f77bdf`, later merged into `main` at `bff76e2`).
- **Latest physical-device evidence:**
  - `0.4.2-m4-debug` (`versionCode = 7`, commit `852398a`, CI `51648584630`) — archived in [`docs/testing/evidence/0.4.2-m4-2026-12-24/`](../testing/evidence/0.4.2-m4-2026-12-24/).
  - `0.4.3-m4-debug` (`versionCode = 8`, PR #10 synthetic merge ref `a7ca117bbb1ceda9a786500bc7f7ed0957036ae9`, CI `51662160979`) — archived in [`docs/testing/evidence/0.4.3-m4-2026-12-24/`](../testing/evidence/0.4.3-m4-2026-12-24/).
- **Reference hardware:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, codename `onyx`), Android 16 (API 36), `arm64-v8a` only.

---

## 1. Phase 0 — Active Milestone, Completed Work & Approved Workflows

- **Completed milestones (owner-accepted / scoped to Xiaomi `25053RT47C`, Android 16 API 36):**
  - **M0** — Product, threat model, research, 13 accepted ADRs (`ADR-0001`–`0005`, `ADR-0007`–`0014`; `ADR-0006` intentionally unassigned).
  - **M1** — Native Kotlin/Compose shell, workspace, DataStore, WorkManager, Capability Broker, Schema v1–v4 diagnostics (`PR #2` `d8a17d1`).
  - **M2 + M2.x** — Native C11 PTY (`libdroidnux_pty.so`), `l0-bionic-sh`, `ProcessSupervisor`, `RootfsStore`/`ExecutionEngine` interfaces, `TERM-01a..e` 5/5 PASS (`PR #3` `e19cf6a`, `PR #4` `046a50d`, re-verified on `0.4.1-m4` `7444b28`).
  - **M3** — Hardware discovery, C11 CPU kernels, SPIR-V validator, `dlopen()` Vulkan 1.0 compute dispatch, broker routing, benchmarks, synthetic GPU→CPU fallback drill (`PR #5` `15fdfd2`, `PR #6` `7b39afd`, `GPU-02-DRILL` verified on `0.4.1-m4`). **7/8 M3 IDs verified** (`NPU-01` remains `IMPLEMENTED_UNVERIFIED`, `NPU-02` `NOT_STARTED`).
- **Active milestone:** **M4 — Local AI & Model Platform (`IN_PROGRESS`, NOT closed).**
  - `0.4.2-m4` merged via PR #9 (`dde7d8f`): pinned `ggml-org/llama.cpp` `v1.2.0` (`7b923e60`, MIT) CPU inference (`AI-04` CPU `VERIFIED`, `30.24–63.38 tok/s`).
  - `0.4.3-m4` open in PR #10 (`1f77bdf`, merge-ref `a7ca117`): adds `g_exec_mutex` serialization, `nativeWasLastCancelled()`, `nativeEmbedText` (`LLAMA_POOLING_TYPE_LAST`, `n_ctx=512`), `NeuralCosineReranker`, `Max Tokens 512`, `Neural Rerank` UI button. Device report confirmed **real `dim=896` neural embeddings (`851 ms` / `882 ms`)**, `71 tok / 1362 ms = 52.13 tok/s`, `MODEL_QUOTA_EXCEEDED` at default `512 MiB`, and safe rejection of `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`kv=0`). **Mid-stream `Stop` cancel log (`Cancelled tokens=...`) has not yet been captured on device.**
- **Approved workflow invariants preserved:**
  - Cloud builds strictly via GitHub Actions (`.github/workflows/android-ci.yml`).
  - Owner downloads/tests `droidnux-debug.apk` on physical hardware and returns Schema v4 diagnostic bundles.
  - Zero local APK builds, zero mandatory Termux/PRoot/Shizuku/root dependencies, zero `INTERNET` permission in current manifest.
  - All 13 active ADRs remain accepted; changing any invariant (e.g., adding `INTERNET`, `SYSTEM_ALERT_WINDOW`, or an L1 engine) requires a formal ADR amendment or new ADR.

---

## 2. Phase 1 — Complete Structural & Technical Inventory

- **Repository size (source/config/docs excluding `.git`/build):** `27,186` total lines before this docs-only expansion.
- **Gradle modules (`settings.gradle.kts`):** `:core` (pure Kotlin/JVM 17) and `:app` (Android application, Jetpack Compose, NDK r29, CMake `3.31.6`). No `:feature:*`, Rust/Cargo, or Node modules exist yet.
- **Native code (`app/src/main/cpp/`, `2,683` lines total):**
  - `libdroidnux_pty.so` — `pty_core.c` (285 L), `pty_core.h` (63 L), `pty_jni.c` (203 L), host test `test_pty_core.c` (107 L). `O_CLOEXEC`, `pipe2(O_CLOEXEC)`, `TIOCGPGRP`, `-Wall -Wextra -Werror -fvisibility=hidden -Wl,-z,max-page-size=16384`.
  - `libdroidnux_runtime.so` — `runtime_cpu.c` (59 L), `runtime_cpu.h` (23 L), `spirv_validator.c` (106 L), `spirv_validator.h` (23 L), `runtime_vulkan.c` (765 L), `runtime_vulkan.h` (67 L), `runtime_jni.c` (178 L), host tests `test_runtime_cpu.c` (38 L) & `test_spirv_validator.c` (44 L). Precompiled asset `app/src/main/assets/kernels/vec_transform_i32.spv` (848 B, Khronos `spirv-val` validated in CI).
  - `libdroidnux_llama.so` — `llama_jni.cpp` (614 L) linked statically against CI-fetched `third_party/llama.cpp` (`v1.2.0`, `7b923e60`, MIT; ignored by `.gitignore`). Flags: `GGML_VULKAN=OFF`, `LLAMA_OPENSSL=OFF`, `LLAMA_SUBPROCESS=OFF`, `LLAMA_CONNECT=OFF`, `LLAMA_BUILD_MTMD=OFF`, `GGML_OPENMP=OFF`, `GGML_CPU_KLEIDIAI=OFF`, `-O3 -DNDEBUG`, `-Wl,-z,max-page-size=16384`.
- **Android configuration (`app/build.gradle.kts`, `gradle/libs.versions.toml`):**
  - `compileSdk = 37.2`, `targetSdk = 36` (Android 16), `minSdk = 29`, `ndkVersion = 29.0.14206865`, `cmake = 3.31.6`, `abiFilters = ["arm64-v8a", "x86_64"]`, `useLegacyPackaging = false`.
  - Gradle `9.6.0` (CI notice flags newer Gradle available), AGP `9.5.3`, Kotlin `2.5.0`, Compose BOM `2026.11.01`, WorkManager `2.12.0`, DataStore `1.3.0`, Coroutines `1.11.0`, Serialization `1.13.0`, Navigation Compose `2.10.2`.
  - Manual constructor DI (`app/src/main/kotlin/io/droidnux/app/di/AppContainer.kt`) — zero Hilt/KSP/reflection.
- **Permissions & security boundaries (`app/src/main/AndroidManifest.xml`):**
  - Direct declaration: `android.permission.POST_NOTIFICATIONS` only.
  - Transitive (WorkManager merged, verified by CI `aapt2 dump permissions`): `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
  - **Absent:** `INTERNET`, broad storage (`READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`), `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`, `SCHEDULE_EXACT_ALARM`, `RECORD_AUDIO`, `CAMERA`, `FOREGROUND_SERVICE_*`, `<uses-native-library android:name="libOpenCL.so" />`.
  - `FileProvider` (`exported="false"`, `grantUriPermissions="true"`) scoped strictly to diagnostic ZIP exports; `allowBackup="true"` with allowlist-only XML rules.
- **Background services & lifecycle:**
  - Single `WorkManager` worker (`WorkspaceIntegrityWorker` in `WorkManagerTaskScheduler.kt`). No custom `Service`, `ForegroundService`, `BroadcastReceiver`, `BootReceiver`, cron scheduler, or floating window exists.
- **Hardware abstraction & Qualcomm dependencies:**
  - **Zero proprietary Qualcomm SDKs bundled.** `AndroidHardwareDiscovery.kt:175–186` performs only read-only `File.exists()` checks for `/vendor/lib64/{libcdsprpc,libQnnHtp,libQnnSystem}.so` and `/system/lib64/libneuralnetworks.so` without calling `dlopen()`.
  - `runtime_cpu.c` is plain scalar C11 (no hand-written NEON/DotProd/I8MM intrinsics or multi-threading — relies on compiler auto-vectorization and reports ISA flags parsed from `/proc/cpuinfo`).
  - `runtime_vulkan.c` uses `VK_NO_PROTOTYPES` + `dlopen("libvulkan.so")` to execute one single-shader `VEC_TRANSFORM_I32` kernel (5 s fence timeout, 4 MiB buffer cap, tears down instance/pipeline per dispatch).
  - `NpuRuntimeAdapter.kt` is strictly `UnbundledNpuRuntimeAdapter` (`EvidenceTier.NONE`, `nnapiDefaultExcluded = true`).
  - No OpenCL, OpenGL ES compute, DSP/audio, ISP/camera, or SensorManager backend exists.
- **Testing & CI (`.github/workflows/android-ci.yml`):**
  - `scripts/verify_repo_hygiene.sh`: secrets scan, `gradlew` `+x`, trailing whitespace, least-privilege manifest check.
  - Host C11 tests (`gcc -std=c11 -Wall -Wextra -Werror -O2`): PTY, CPU kernels, SPIR-V validator + Khronos `spirv-val`.
  - Unit tests: `:core` **60/60** (17 test files), `:app` **24/24** (6 test files incl. Robolectric/Compose UI); `androidTest` compiles (1 smoke test).
  - Lint: `0 errors / 26 warnings`.
  - 16 KB ELF LOAD alignment check: **10/10 `.so = 0x4000`** (`arm64-v8a` + `x86_64`, incl. `libdroidnux_llama.so`).
  - Release APK: R8 shrunk/resource-shrunk (`19,179,996 B`), **unsigned** (`unsigned-release-not-installable`) because signing secrets are absent by design.
  - Non-blocking CI warnings: Node.js 20 deprecation on `actions/cache@0057852...`, Gradle `9.6.0` update notice.
  - **Gap:** Zero code-coverage reporter (JaCoCo/Kover), zero instrumentation test execution on emulator/device, zero static analysis (Detekt/ktlint/clang-tidy/ASan/UBSan).

---

## 3. Audit Findings — Bugs, Stale Strings, Gaps, Contradictions & Tech Debt

Every finding below is backed by an exact file path, line number, or diagnostic log entry. **No code was modified in this audit**; remediation is queued in the roadmap.

| ID | Severity | Location | Finding | Recommended Remediation (Future Code PR) |
|---|---|---|---|---|
| **AUD-01** | **Medium (Bug/Stale Telemetry)** | `app/src/main/kotlin/io/droidnux/app/di/AppContainer.kt:345` | Hardcodes `embeddings=LOCAL_HASH_128` in `workstation.local_ai_runtime.detail` even after `0.4.3-m4` executed real `dim=896` neural embeddings. Confirmed verbatim in `0.4.3-m4` `capabilities.json`. | Emit dynamic mode (`LOCAL_HASH_128+LLAMA_CPP_NEURAL` or last-used mode/dim). |
| **AUD-02** | **Medium (UX / Storage)** | `core/src/main/kotlin/io/droidnux/core/model/CoreModels.kt:217` + `DroidNuxViewModel.kt:1464` | Default `DEFAULT_WORKSPACE_QUOTA_MB = 512L` is shared with `ModelRegistryStore.importFromStream` even though models live under `files/models/` (not `files/workspace/`). Confirmed in `0.4.3-m4` logs: `MODEL_QUOTA_EXCEEDED (536870912 bytes free)` before user raised quota to `8 GiB`. | Separate model storage quota from workspace quota, check free space/size *before* streaming, and show a clear quota-bump CTA. |
| **AUD-03** | **Medium (Validation Gap)** | `core/src/main/kotlin/io/droidnux/core/ai/ModelRegistry.kt:99–149` + `0.4.3-m4` log `20:50:22.787Z` | `GgufHeaderParser` reads only the 24-byte header (`version`, `tensor_count`, `metadata_kv_count`) without inspecting `general.architecture`. Result: `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`1.76 GB`, `v3 tensors=1131 kv=0`) was labelled `"Loadable in offline llama.cpp CPU runtime when bundled"` and then failed inside `llama_model_load_from_file`. **Also investigate why `metadata_kv_count == 0` on SD 1.5 GGUF** (either SD converter emits zero KV pairs or header offsets should be double-checked against a fixture). | Parse GGUF metadata KV pairs (`general.architecture`, `general.name`, tensor name prefixes like `model.diffusion_model.*`) and route diffusion GGUFs away from `llama.cpp` to future `stable-diffusion.cpp`. |
| **AUD-04** | **Medium (Scope Over-claim)** | `docs/FEATURE_CATALOG.md` (`LNX-01`, `AI-02`, `COMP-01..05`) | (a) `LNX-01` ("Install, verify, update, snapshot and remove isolated rootfs instances") is `VERIFIED`, though `installed_rootfs_count = 0` and snapshot/update UI is not wired end-to-end (`RootfsModels.kt` implements `installZip`/`verify`/`remove` unit-tested only). (b) `AI-02` says "Resumable transfer, checksum and storage controls" — SAF local import is implemented, HTTP resumable download is **not**. (c) `COMP-01..05` (`NOT_STARTED`) duplicate concepts already tracked under `HW-01..03`, `CPU-01`, `GPU-01..02`, `NPU-01..03`. | Keep historical IDs stable (never delete), clarify exact verified scope strings (`LNX-01` = contract/store, `AI-02` = offline SAF import only), and cross-map `COMP-01..05` as umbrella/sustained-runtime gates rather than duplicate features. |
| **AUD-05** | **Medium (Policy Tension)** | `AndroidManifest.xml` vs Future Online Mode, Floating Bubble, Camera/Audio, GUI Automation | Current repo enforces strict **zero-`INTERNET`**, zero `SYSTEM_ALERT_WINDOW`, zero `RECORD_AUDIO`, zero `CAMERA`, zero `BIND_ACCESSIBILITY_SERVICE`. Future product vision requests Online Mode (Hugging Face/APT/API providers), Floating Desktop/Bubble, DSP/ISP, and GUI Automation. | Resolve explicitly via ADR amendments / build flavors / opt-in modules before code implementation. Keep `AccessibilityService` excluded from autonomous AI agents per Google Play policy. |
| **AUD-06** | **Low (Stale Docs)** | `docs/PROGRESS.md:118,128`, `docs/testing/M4_AI_PLATFORM_QUALIFICATION_REPORT.md:4,38`, `CapabilityModels.kt:247` | `PROGRESS.md` footer still had `"21 VERIFIED ... 104 NOT_STARTED"` and `"NOT_YET_AVAILABLE"`; M4 report header still said `0.4.1-m4-debug` and `LOCAL_HASH_128`; `CapabilityModels.kt:247` comment calls M3 broker a `"placeholder"`. | Docs fixed in this pass (`PROGRESS.md`, `M4_AI_PLATFORM_QUALIFICATION_REPORT.md`). Leave `CapabilityModels.kt:247` comment for next code PR. |
| **AUD-07** | **Low (Kernel / Performance Tech Debt)** | `app/src/main/cpp/runtime_cpu.c`, `runtime_vulkan.c`, `llama_jni.cpp` | `runtime_cpu.c` is single-threaded scalar C11 (no NEON intrinsics/threading); `runtime_vulkan.c` creates/destroys `VkInstance`/`VkPipeline` per dispatch (causing `0.53 MOps/s` micro-benchmark overhead despite Adreno 825 FP32 capacity) and hard-caps buffers at 4 MiB; `llama_jni.cpp` recreates an ephemeral `n_ctx=512` embedding context on every `embedText` call (`851–882 ms` for 4 docs) and uses `GGML_OPENMP=OFF`. | Queue pipeline reuse + persistent embedding context + OpenMP/thread tuning under `CPU-01`/`CPU-02`/`GPU-03` in future milestones. |
| **AUD-08** | **Low (Verification / Lint Tech Debt)** | CI & `0.4.3-m4` export | 26 Lint warnings (6× Compose `Modifier` ordering, 2× API 33 attributes vs `minSdk=29`, `targetSdk` advisory, empty `super.onCleared()`). `actions/cache@v4` Node 20 deprecation warning; Gradle `9.6.0` update notice. `Stop` mid-stream cancellation (`Cancelled tokens=...`) not yet exercised on device. `osPageSize=4096B` is runtime OS page size (while CI verifies `16 KiB` `0x4000` ELF compatibility — distinct concepts, properly labelled). `summary.txt` in archived evidence holds pasted summary+checklist rather than raw ZIP `summary.txt`. | Track in M4 closeout / M8 hardening. |
| **AUD-09** | **Info (Architecture Gap)** | Entire repo | Missing implementations for: real L1 Linux distro engine (`LNX-03`), graphical desktop / embedded / floating UI (`DSK-*`, `FLT-*`), GUI automation (`GUI-*`), external agent catalog (`AGT-13..16`), online model hub & external AI providers (`AI-09..16`), Stable Diffusion runtime (`AI-08`), `whisper.cpp` STT (`AI-07`), OCR/VLM (`AI-06`), DSP/ISP/Sensor backends (`DSP-*`, `ISP-*`, `SNS-*`), QNN/LiteRT NPU (`NPU-01/02`), `SQLite` metadata DB, Rust/Cargo core, secret vault (`SEC-02`), local hosting (`HOST-*`), CI coverage, and API 29–35 device tests (`QUAL-01`). | Fully catalogued in `docs/FEATURE_CATALOG.md` and sequenced into `M4–M8` in `docs/ROADMAP.md`. |
| **AUD-10** | **Info (Duplicate / Naming Check)** | `docs/FEATURE_CATALOG.md`, `docs/architecture/decisions/` | Automated Python check verified **0 broken Markdown links** and **0 duplicate IDs** across all 132 pre-expansion entries. `ADR-0006` is intentionally unassigned. Note `docs/architecture/M1..M3_*.md` are clean historical milestone logs. | Preserve all existing IDs; add new non-overlapping domain prefixes (`CPU-02..`, `GPU-03..`, `NPU-04..`, `DSP-*`, `ISP-*`, `SNS-*`, `DSK-*`, `FLT-*`, `GUI-*`, `NET-*`). |

---

## 4. Duplicate Functionality & Assumption Check

- **No duplicate Kotlin/C runtime classes** exist in `:core` or `:app`.
- **Two distinct embedding engines coexist intentionally:** `LocalHashEmbeddingEngine` (128-dim deterministic FNV-1a lexical math, `2–21 ms`, zero model required) and `NeuralCosineReranker` + `NativeLlamaBridge.embedText` (`llama.cpp v1.2.0` hidden-state pooling, `dim=896` on Qwen2.5-0.5B, `851–882 ms`). Both are useful; **the only defect is `AppContainer.kt:345` reporting `LOCAL_HASH_128` unconditionally.**
- **Unsupported assumptions explicitly rejected by this audit:**
  1. SoC spec sheet (`SM8735` Hexagon NPU / Spectra 18-bit AI ISP / Sensing Hub) does **not** grant third-party Android app access.
  2. Vulkan graphics (`1.3.284`) or OpenGL ES (`3.2`) does **not** guarantee `ggml-vulkan` / `stable-diffusion.cpp` compute stability on Adreno drivers.
  3. Any `.gguf` file is **not** automatically loadable by `llama.cpp` (confirmed by `SD 1.5 Q8_0 GGUF` failure).
  4. PRoot/`zproot` does **not** provide a real Linux kernel, root UID 0, cgroups, namespaces, or VM security boundary.
  5. Android `WebView` does **not** natively render X11/Wayland desktops (requires RFB/VNC/noVNC proxy or native compositor surface).
  6. A floating bubble / `SYSTEM_ALERT_WINDOW` / persistent notification does **not** prevent Android or HyperOS from killing the process.
  7. Google Play policy **prohibits** autonomous AI agents from driving `AccessibilityService` UI actions.
  8. Reference-device qualification on Xiaomi `25053RT47C` (API 36) does **not** prove API 29–35, Mali, or Samsung/Pixel compatibility.
