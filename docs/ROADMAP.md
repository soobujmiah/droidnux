# DroidNux Production Implementation Roadmap

Step-by-step engineering blueprint for the owner’s transformation request, with the older product plan preserved below as a historical appendix.

> **Namespace note (2026-12-27):** The current transformation request uses **M0 = repository audit**, **M1 = security/reliability remediation**, and **M2 = Design System** as the current first slice. The full application-wide futuristic design request remains active; later requirements are pending, not rejected. The legacy product roadmap below also uses M0–M8 for different product stages. Do not treat the legacy statuses as current transformation status. See [`research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md`](research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md) for the milestone companion.

## Extraterrestrial Owner-Authorized Increment Overlay (`2026-12-27`)

This is a separate **X0–X7** design track, not a renaming of the historical M0–M8 product plan above or below. The owner-selected **`x3_x7_owner`** scope authorizes incremental X3–X7 work using real `MainUiState`; it does not authorize fabricated voice, tool, sensor or telemetry state.

| Track | Status | Artifact / next gate |
|---|---|---|
| X0 — Existing design audit | **COMPLETE — design audit only** | [`architecture/EXTRATERRESTRIAL_UI_UX.md`](architecture/EXTRATERRESTRIAL_UI_UX.md) |
| X1 — Visual/motion/component/rendering architecture | **COMPLETE — proposed architecture** | Token, component, real-state and rendering boundaries in the same document |
| X2 — High-fidelity Command Center prototype | **COMPLETE — design artifact** | [`design/extraterrestrial-command-center-prototype.html`](design/extraterrestrial-command-center-prototype.html); static/JSDOM checks only, not a device render |
| X3 — Assistant experience | **IN_PROGRESS — source slice present** | Real-state Compose entity/integration; source CI passed at `4e6a76b`; EN/BN semantics, reduced-motion and device evidence pending |
| X4 — Subsystem transformation | **IN_PROGRESS — incremental source integrations present** | Home, AI, Runtime/Capabilities, Terminal, Workspace, Diagnostics and Settings/About source CI passed at `4e6a76b`; screen/device verification pending |
| X5 — Interaction and motion | **IN_PROGRESS — source policy present** | Source interaction/reduced-motion tests passed at `4e6a76b`; device gesture/performance checks pending; no input blocking allowed |
| X6 — Verification | **IN_PROGRESS** | Static/hygiene and source CI passed at `4e6a76b`; visual captures and named emulator/physical-device evidence pending |
| X7 — Final acceptance | **PENDING / NOT_STARTED** | Owner review and qualification require actual named-device evidence; source CI at `4e6a76b` is not device acceptance |

PR #44 was merged 2026-12-29 (`6df6e8c`); UI motion slices 1–2 followed via PRs #49/#51 (merged, main head `2193ba5`) and slice 3 (staggered entrances + pending-state shimmer) is on PR #52 (2027-01-01). Existing routes, state ownership, terminal/SAF behavior, permissions, inference/providers and security controls are preserved; this overlay does not promote feature statuses or claim device acceptance.

## Current Transformation Roadmap (`2026-12-27`)

| Milestone | Status | Done / evidenced | Exit gate / not done |
|---|---|---|---|
| **M0 — Repository Audit** | **DONE — scoped audit record delivered** | 2026-12-24 full-repository ledger + 2026-12-27 security/reliability refresh; 13 technical findings (including `M1-SEC-06`) plus `DOC-01` recorded with evidence tiers | Audit completion is not remediation. PR #43 CI is green; device/runtime gates remain separate. |
| **M1 — Security & Reliability Remediation** | **IN_PROGRESS** | Source fixes/regression tests; encrypted credential write/recovery slice; real Gradle/lint/APK and CPU/GPU CI checks passed; **3 real Android credential instrumentation tests compiled in PR #43** | Execute those tests on emulator/physical device; `M1-SEC-06` real Android Keystore/GCM and device DataStore upgrade/corruption tests; canary export/backup; native stress. M1 is not complete. |
| **M2 — Design System (transformation)** | **IN_PROGRESS** | PR #44 graphite/teal tokens, reusable surfaces, responsive Command Center, real-state assistant core, shared subsystem headers, captured-value snapshot, EN/BN strings, tests and contracts; historical CI passed at `941ca8e`, and Xeno X3–X6 source CI passed at `4e6a76b` | Emulator/physical-device responsive, gesture, large-font, reduced-motion and TalkBack checks; X7 owner acceptance remains pending; voice/audio and invented tool/sensor/telemetry states are not included |
| **M3–M8 — Broader Transformation** | **NOT_STARTED / PENDING** | — | Full application-wide navigation, voice, telemetry, Linux, hosting and release requirements remain open; none is rejected or inferred complete by this design slice. |

### Ordered Current Work

1. **DONE — documentation-first reconciliation:** update the transformation report, progress, roadmap, full catalog, current-state snapshot, README, documentation map, and evidence digest; explicitly mark done/not done.
2. **DONE — M1-SEC-06 source slice, PR #43 CI, and real-device test coverage:** encrypted legacy/ring writes, explicit legacy recovery, blank-recovery safeguards, host ciphertext-at-rest tests, real Gradle/Robolectric tests, lint, CPU/GPU APK checks, and **3 compiled androidTest cases** are present. **NOT DONE:** emulator/physical-device execution and real Android Keystore/GCM/device DataStore qualification.
3. **IN PROGRESS — transformation M2 plus owner-selected `x3_x7_owner`:** source CI passed at `4e6a76b`; obtain emulator/physical-device visual, gesture, large-font, reduced-motion and TalkBack evidence before X7 acceptance. The assistant, operations and telemetry must reflect real state only; voice/audio, tool, sensor and invented telemetry states remain unimplemented.
4. **AFTER THE DESIGN GATE — M1 device/runtime validation:** execute `RemoteCredentialAndroidTest.kt` on an emulator/physical device, then run real Android Keystore/GCM and device DataStore legacy upgrade/corruption/recovery drills, canary export/backup, physical-device tests, and native stress. Keep CI/Robolectric evidence distinct from device evidence.
5. **PENDING — transformation M3–M8 and remaining application-wide requirements:** continue in authorized slices; they remain unfinished, not rejected or implied complete by M2.

For every slice, follow [`DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md), update [`PROGRESS.md`](PROGRESS.md), and link exact evidence in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).

## Legacy Product Roadmap

The following status overview and detailed M0–M8/M4.x/M6.5 plan are retained for historical planning and traceability. Their statuses describe the older product plan, not the current M0 audit/M1 remediation overlay above.

## Historical Legacy Status Overview

| Milestone | Status | Primary Verified Scope / Next Gate |
|---|---|---|
| **M0 — Product & Architecture Baseline** | **COMPLETE** | 13 accepted ADRs (`ADR-0001..0005`, `ADR-0007..0014`), threat model, research register, `SYNC_NOT_REQUIRED` decision |
| **M1 — Native Platform Foundation** | **COMPLETE** | `11/11 VERIFIED` (API 36 `25053RT47C`, PR #2 `d8a17d1` / CI `51451434249`); API 29–35 open under `QUAL-01` |
| **M2 — Independent Execution & Terminal (L0)** | **COMPLETE** | `7/7 VERIFIED` (L0 Bionic PTY, `TERM-01a..e` 5/5 PASS; `LNX-01` = store/contract scope only, `rootfs=0`) |
| **M3 — Hardware Runtime Platform** | **7/8 `VERIFIED`** | CPU C11, Vulkan `1.3.284` SPIR-V, broker `AUTO`, benchmarks & synthetic fallback drill PASS; `NPU-01`/`02` open |
| **M4 — Local AI, Media & Hygiene** *(Active)* | **IN_PROGRESS** | `13 VERIFIED` (`AI-01..05`, `AI-09`, `AGT-01..03`, `05..07`, `SEC-07`); `0.5.3-m4` (`versionCode = 12`) fixed the GPU dispatch grid (owner run: **0 failed** vs 4) and added automated Bangla evidence; **`0.5.4-m4` (`versionCode = 13`) exports the expanded suite per case (Schema v5)** so any row can be read from the export |
| **M4.x — Local Media Runtimes** | **NOT_STARTED** | `whisper.cpp v1.9.6` STT (`AI-07`, `DSP-01..03`), `stable-diffusion.cpp` CPU (`AI-13`/`AI-08`), `GPU-03`/`04` (`ggml-vulkan` + `GpuGuard`) |
| **M5 — Automation, Services & Sensor Rules** | **NOT_STARTED** | `CORE-03..05`, `CPU-04` (`SQLite`+`FTS5`), `AUTO-01..08`, `SVC-01..07`, `AND-08..10`, `FLT-05`, `SNS-01..03` |
| **M6 — Linux Distros, Dev Workspace & Packages** | **NOT_STARTED** | `ADR-0002` spike (`zproot` MIT vs `PRoot` GPL-2.0) → `LNX-03..06`, `LNX-08..16`, `CPU-05`, `WS-01..05`, `PKG-01..04`, `DEV-01..06`, `OPS-02`, `NET-03` |
| **M6.5 — Graphical Desktop, Floating UI & Guest GUI Automation** | **NOT_STARTED** | Optional post-L1 gate: `DSK-01..08`, `FLT-01..04`/`06`, `DSP-05`, `GUI-01..02`/`04`, `LNX-07` |
| **M7 — Online Mode, Model Hub, External Providers & Hosting** | **NOT_STARTED** | Requires `NET-01` ADR flavor split: `NET-01..04`, `AI-10..12`/`14..16`, `AGT-04`/`08..16`, `HOST-01..07`, `INT-01..06`, `SEC-02..05`/`08`, `GUI-03`, `TERM-05` |
| **M8 — Production Hardening, Extended Hardware & Release** | **NOT_STARTED** | `NPU-02`/`04`/`05`, `COMP-01..05`, `ISP-01..03`, `GPU-05..06`, `DSP-04`, `SNS-04`, `AND-04`, `SEC-09`, `QUAL-01..07`, `OPS-03` |

---

## Step-by-Step Production Implementation Plan

### M4 — Local AI, Hygiene & Self-Test *(Active — finish before M4.x / M5)*

- **Feature IDs:** `AI-01..06`, `AI-09`, `AGT-01..03`, `AGT-05..07`, `SEC-07`, `QUAL-01` (API 36 self-test UX)
- **Ordered vertical slices:**
  1. **Slice 4A (`0.5.0-m4`, PR #11 — coded, awaiting CI + device test):**
     - `AUD-01`: Dynamic `embeddings` capability mode in `AppContainer.kt` (stop hardcoding `LOCAL_HASH_128`).
     - `AUD-02` + `AUD-03` (`AI-09`): Separate `model_storage_quota_mb` (`DataStoreSettingsRepository.kt`, `CoreModels.kt`, `SettingsRepository.kt`) + bounded 1 MiB GGUF v2/v3 KV parser classifying LLM / Embedding / `VLM_MMPROJ` / `DIFFUSION_SD` (`ModelRegistry.kt`).
     - `AUD-06`: Clean `CapabilityModels.kt` stale comment.
     - UI/UX polish (`Theme.kt`, 5 top-level tabs `HOME/TERMINAL/AI/WORKSPACE/SETTINGS`, `ChatMessage` streaming bubbles, model quota picker) + 13-step non-destructive One-Click Self-Test (`SelfTestSuite.kt`) exporting Plain Text + JSON (`schema_version = 1`).
  2. **Slice 4B (Owner device test of `0.5.0-m4`):** Run One-Click Self-Test on Xiaomi `25053RT47C`, verify `AI-09` (Qwen LLM allowed + SD 1.5 GGUF blocked before `llama_model_load_from_file`), and capture mid-stream `Stop` cancel telemetry (`Cancelled tokens=...`). Promote `AI-09` to `VERIFIED` only with archived raw evidence.
  3. **Slice 4C (`AI-06` Vision/OCR disposition):** Either integrate lightweight offline OCR/VLM (`mmproj` / `llama-mtmd` check) behind explicit `USER_MODEL` import, or explicitly defer `AI-06` out of M4 core with owner sign-off.
  4. **Slice 4D (`CPU-02` NEON/DotProd/I8MM runtime check):** Profile `libdroidnux_runtime.so` and `llama.cpp` thread count (`2/4/6/8`) on `SM8735` to record optimal sustained tokens/sec without throttling.
  5. **Slice 4E (`0.5.3-m4`, coded — awaiting CI + device test): GPU compute correctness and honest benchmark rows.**
     - Dispatch defect: `runtime_vulkan.c` compared `maxComputeWorkGroupCount[0]` with the element count and dispatched one workgroup per element (`LocalSize = 1`), so any workload above 65535 elements was rejected as "limits insufficient" (then silently fell back to the CPU) and smaller workloads ran dispatch-bound.
     - Fix: the kernel declares `LocalSize = 64` (regenerated by `scripts/generate_spirv_kernel.py`), `vk_dispatch.{c,h}` compute `ceil(elements / 64)` against the device's real limits, and CI runs Khronos `spirv-val` plus a drift check so the asset cannot diverge from its generator; `vk_dispatch.{c,h}` derive the workgroup grid from the kernel's real `LocalSize` and reject only genuine limit violations with the numbers in the message; `test_vk_dispatch.c` covers both regressions in CI.
     - Honesty: GPU cases preflight the real dispatch and report a rejection or CPU fallback as `UNSUPPORTED` with the backend's own reason (never `FAILED`), a new `gpu_supported_vector_cap` row records the largest size that dispatched, and every `FAILED`/`UNSUPPORTED` case is logged with its reason.
     - `QUAL-01` evidence: new `ai_answer_language_bangla` benchmark case runs `AssistantPrompt` + `AnswerQualityGuard` (+ one strict retry) and records language/quality/issues/retried, so Bangla proof is produced by every benchmark run.
  6. **Slice 4F (`0.5.4-m4`): benchmark results become part of the diagnostic export (Schema v5).**
     - Before this slice an export carried only `verified/failed/unsupported/...` counts, so a failing or missing row could not be identified without reading the code; the `0.5.3-m4` device run left exactly that gap (which GPU size verified? which case was `notTested`?).
     - New top-level `benchmarks` section in the manifest: suite version, preset, run timestamp, duration, all six status counts, thermal before/after, stability, scoring policy, limitations, and up to 80 case rows (id, category, status, backend, provider, workload, metric, value, median/p95/samples, correct/verified, fallback, reason, limitation, metadata) plus an omitted count.
     - `summary.txt` renders one line per case, and anything not `VERIFIED`/`PASSED` carries its reason; the schema validator rejects inconsistent counts.
     - Every `FAILED`/`UNSUPPORTED`/`NOT_TESTED`/`UNAVAILABLE` case is now logged with its reason at run end, so even without an export the log names it.
  7. **Slice 4G (`0.6.12-m5`, E28):** verified GPU graphics row (real GLES frame workload), fast-first GPU loads with per-model crash isolation + live thermal guard, owner-layout 2-row terminal bar with pressed-key feedback, ticker-free notices (Home card + shade notifications), durable benchmark history, polished multi-chat. Device acceptance pending the E28 owner export (graphics VERIFIED + `gpu_parity=MATCH` + fast tok/s).
- **Module touchpoints:** `:core/ai`, `:core/diagnostics`, `:core/model`, `:core/settings`, `:app/data`, `:app/di`, `:app/ui`, `app/src/main/res/values{,-bn}/strings.xml`.
- **Exit gate:** `0.5.0-m4` CI green + archived self-test `.txt`/`.json` & Schema v4 ZIP on `25053RT47C`; `AUD-01/02/03/06` closed; mid-stream cancel verified; `AI-06..08` and `NPU-01/02` honestly assigned to M4.x / M8.

### M4.x — Local Media & GPU Compute Expansion

- **Feature IDs:** `AI-07`, `AI-08`, `AI-13`, `DSP-01..03`, `CPU-03`, `GPU-03..04`, `NPU-01`, `NPU-04`
- **Ordered vertical slices:**
  1. **Slice 4x-A (`GPU-03` persistent Vulkan pool) — SLICE A IMPLEMENTED (PR #53, 2027-01-01, `IMPLEMENTED_UNVERIFIED`):** `runtime_vulkan.c` now reuses `VkInstance`/`VkDevice`/`VkPipeline`/buffers across dispatches via a mutex-serialized persistent context + SPIR-V-hash pipeline cache (host-tested `vk_pool_core.h`) + persistently-mapped grow-only buffer pool, with a destroy-or-quarantine poisoning policy that preserves the exact exec error-code family (broker CPU fallback unchanged) and a `dn_vulkan_context_reset()` rebuild drill; emulator soak (33 dispatches, varied sizes) + rebuild drill in `VulkanPersistentContextAndroidTest`. **Remaining:** GPU timestamp queries (transfer vs compute split), the 1M-element / 4 MiB cap raise, reference-device soak + throughput comparison vs the per-dispatch baseline.
  2. **Slice 4x-B (`AI-07` + `DSP-01..03` offline Speech/Audio):** Add `AAudio`/Oboe capture/playback + traditional audio DSP (`AEC/NS/AGC/FFT/VAD`) separately from ML. Build `whisper.cpp v1.9.6` (MIT) in an **isolated CMake subproject** to avoid `ggml` target collision with `llama.cpp`. Gate `RECORD_AUDIO` just-in-time.
  3. **Slice 4x-C (`AI-13` / `AI-08` Stable Diffusion CPU baseline):** Integrate `stable-diffusion.cpp` in isolated CMake namespace targeting `SD 1.5 Q8_0` CPU baseline first with cancellation, RAM budget pre-flight (`AI-12`), and thermal abort.
  4. **Slice 4x-D (`GPU-04` experimental `ggml-vulkan` + `GpuGuard`) — build + plumbing landed in `0.5.5-m4`:** `-DDROIDNUX_GPU_OFFLOAD=ON` compiles ggml-vulkan with sha256-pinned `shaderc`/`glslang`/SPIRV-Tools and links the NDK `libvulkan.so` stub; `n_gpu_layers` is plumbed through JNI behind `GpuOffloadPolicy` + the `noBackupFilesDir` crash latch + an explicit user opt-in. CI job `gpu-offload-apk` proves the backend is inside `libdroidnux_llama.so` and uploads `droidnux-gpu-debug-apk`. **Remaining:** one device Standard run with `backend=GPU(...)` (speed/thermal vs CPU) and the latch drill — see [`architecture/GPU_LLM_VULKAN_OFFLOAD.md`](architecture/GPU_LLM_VULKAN_OFFLOAD.md).
  5. **Slice 4x-E (`NPU-01` / `NPU-04` SDK & `SM8735` probe):** Audit Qualcomm QAIRT `QnnTypes.h` license/SoC enum for `SM8735` before any vendor `.so` integration; keep NNAPI excluded by default.
- **Prereqs:** M4 Slice 4B green; `AI-09` parser live so diffusion GGUFs route cleanly to `sd.cpp`.
- **Exit gate:** Zero `ggml` symbol/target collisions, `0x4000` (16 KiB) ELF alignment on ALL `.so` libraries, thermal/cancel verified on `25053RT47C`, `GpuGuard` rollback tested, honest `NOT_SUPPORTED` where vendor SDKs are missing.

### M5 — Automation, Persistent Services & Sensor Rules

- **Feature IDs:** `CORE-03..05`, `CPU-04`, `AUTO-01..08`, `SVC-01..07`, `AND-05` (read-only status), `AND-08..11` (public APIs), `FLT-05`, `LNX-06`, `LNX-15` (service hooks), `SNS-01..03`, `SEC-05`, `QUAL-04` (Android 16 first)
- **Ordered vertical slices:**
  1. **Slice 5A (`CPU-04` embedded SQLite + FTS5):** Durable catalog/jobs/logs/history store with migration & corruption recovery tests; keep DataStore for lightweight preferences only.
  2. **Slice 5B (`CORE-03..05` service registry, IPC & resource budgets):** Typed service declarations, authenticated in-app Binder/event bus, CPU/RAM/storage/thermal/battery budgets.
  3. **Slice 5C (`AUTO-01..08` durable scheduler + UX):** Cron-like schedule editor, WorkManager/JobScheduler/AlarmManager integration (exact alarms opt-in only), DAG dependencies, retries/idempotency, event deduplication, run history & permissioned actions.
  4. **Slice 5D (`SVC-01..07`, `AND-08..10`, `FLT-05`):** Typed Android 14+ Foreground Service (`specialUse` / `dataSync` 6h timeout handling `Service.onTimeout()` on API 35+), persistent notification with honest stop/pause controls, boot-restoration eligibility policy, Doze/OEM HyperOS battery diagnostic card.
  5. **Slice 5E (`SNS-01..03` sensors & context rules):** `SensorManager` FIFO batching, Kalman/Madgwick pure-math fusion (zero ML claims), context-aware rules feeding scheduler/resource governor.
- **Module touchpoints:** new `:core/automation`, `:core/services`, `:core/sensors`, `:core/storage` (SQLite); `:app/service`, `:app/receiver`, `:app/ui/screens/{Automation,Services}Screen.kt`.
- **Exit gate:** Reboot, force-stop, Doze, FGS `onTimeout()`, and HyperOS restricted-battery behaviors honestly tested and archived on `25053RT47C`; zero false always-alive claims.

### M6 — Linux Distributions, Developer Workspace & Software Ecosystem

- **Feature IDs:** `LNX-03..05`, `LNX-08..16`, `CPU-05`, `WS-01..05`, `PKG-01..04`, `DEV-01..06`, `OPS-02`, `SEC-06`, `NET-03`, `AGT-04` (scoping foundation), `AGT-08..09`, `AGT-13..16` (offline L1 foundation), `QUAL-06`
- **Ordered vertical slices:**
  1. **Slice 6A (`ADR-0002` L1 engine device spike):** Run controlled benchmark comparing `zproot` (MIT) vs `PRoot` (GPL-2.0) on `25053RT47C` (kernel `6.6.118`, SELinux/W^X/seccomp). Record decision ADR before bundling.
  2. **Slice 6B (`LNX-03..04`, `LNX-10..11`, `LNX-16`):** Multi-distro ARM64 catalog (Alpine, Debian, Ubuntu, Arch, Fedora) with verified SHA-256 manifests, isolated per-instance rootfs & quota, process groups/signals/cleanup, engine comparison matrix.
  3. **Slice 6C (`CPU-05`, `NET-03`, `LNX-13..14`, `OPS-02`):** `zstd`/`lz4` + Keystore/Ed25519 helpers; atomic staging/quarantine; backup→wipe→restore drill and honest non-CoW tar snapshots.
  4. **Slice 6D (`LNX-05`, `LNX-12`, `PKG-01..04`, `LNX-08`):** SAF-only workspace bridge (zero broad storage scan), unified APT/Pacman/APK/DNF adapters (requires online consent for repo fetches), package signature/source policy & compatibility DB.
  5. **Slice 6E (`WS-01..05`, `DEV-01..06`, `LNX-09`):** Git clone/status/diff/branch, build/test task queue with cancellation, Clang/CMake/Ninja/Python/Node/Rust/Go/PHP per-distro catalog, workstation agent tool adapters.
- **Prereqs:** M5 SQLite + service supervisor stable; `ADR-0002` resolved on physical device; `>=10 GB` free test storage.
- **Exit gate:** At least 2 distros (e.g., Alpine + Debian) install, run compiler/Git smoke test, snapshot, back up, wipe, and restore cleanly on `25053RT47C`; zero Termux/PRoot external dependency.

### M6.5 — Graphical Desktop, Floating UI & Guest GUI Automation *(Optional post-L1 gate)*

- **Feature IDs:** `LNX-07`, `DSK-01..08`, `FLT-01..04`, `FLT-06`, `DSP-05`, `GUI-01..02`, `GUI-04`
- **Ordered vertical slices:**
  1. **Slice 6.5A (`DSK-01..02`, `DSK-04..06`, `DSK-08`):** Native X11/Wayland/RFB `SurfaceView`/`TextureView` bridge (zero Termux:X11 dep, no raw WebView X11); XFCE/LXQt/LXDE/MATE profiles; multi-session lifecycle, HiDPI resize, Bangla/English IME + hardware mouse/pointer capture; FPS/memory overlay.
  2. **Slice 6.5B (`DSK-03`, `DSK-07`, `DSP-05`):** Software renderer default + Adreno 825 Turnip/Zink opt-in after `/dev/kgsl-3d0` SELinux probe; consent-gated clipboard & SAF transfer; PulseAudio/PipeWire → `AAudio`/Oboe loopback.
  3. **Slice 6.5C (`FLT-01..04`, `FLT-06`):** Mode A Full Desktop, Mode B Embedded Mini viewport, Mode C passive PiP + opt-in `SYSTEM_ALERT_WINDOW` interactive overlay (**requires ADR amendment + API 35+ `FGS_SAW_RESTRICTIONS` review**), Messenger-style draggable bubble + quick panel with prominent disclosure & one-tap disable.
  4. **Slice 6.5D (`GUI-01..02`, `GUI-04`):** Guest X11 (`xdotool`/`XTest`/`scrot`) & Wayland/`AT-SPI2` automation **strictly inside the app-owned guest display** wired through `AgentPolicyBroker` (`R0`–`R4`). Android `AccessibilityService` stays **strictly excluded** from autonomous agents.
- **Exit gate:** Full, Mini, and PiP desktop views run, resize, pause, and recover cleanly on `25053RT47C`; overlay denial degrades gracefully; guest agent prompt-injection + kill-switch tests pass.

### M7 — Online Mode, Model Hub, External Providers, Hosting & Integrations

- **Feature IDs:** `NET-01..04`, `AI-10..12`, `AI-14..16`, `AGT-04`/`08..16` (online completion), `HOST-01..07`, `INT-01..06`, `AND-02..03`, `GUI-03`, `TERM-05`, `SEC-02..04`, `SEC-08`, `QUAL-05`
- **Ordered vertical slices:**
  1. **Slice 7A (`NET-01` ADR flavor split + `SEC-02` Keystore vault):** Decide `offline` vs `connected` Gradle flavor split (preserving zero-`INTERNET` offline builds!) + Android Keystore secret vault with strict `LogRedactor` leak tests.
  2. **Slice 7B (`NET-02..04`, `AI-10..12`):** Offline/Online toggle, Wi-Fi-only/size/quota consent dialog, domain-only network audit log, Hugging Face / GitHub / ModelScope / Ollama Hub adapters with HTTP Range resume + SHA-256 quarantine + backend RAM/storage pre-flight estimator.
  3. **Slice 7C (`AI-14..16`, `AGT-10..16`):** Modular OpenAI-compatible client (incl. local `llama-server`/`Ollama`), native Anthropic & Gemini adapters, signed Tool Pack manager + isolated extension runtime, external agent catalog (`OpenCode`, `Aider`, `Goose`, `Cline`) with `UPSTREAM` vs `COMMUNITY_FORK` badges.
  4. **Slice 7D (`HOST-01..07`, `TERM-05`, `INT-01..06`, `AND-02..03`, `GUI-03`):** Loopback-default local HTTP/API/SSH/SFTP hosting with TLS & explicit exposure toggle, SSH client with host-key pinning, optional Shizuku/Ternux/MCP/ADB developer adapters behind strict opt-in capability gates.
- **Exit gate:** Offline flavor manifest still has zero `INTERNET`; zero API keys appear in logs/ZIP exports; zero network calls while Offline Mode is active; all listeners default off/loopback with auth.

### M8 — Production Hardening, Extended Hardware & Release

- **Feature IDs:** `NPU-02`, `NPU-05`, `COMP-01..05`, `GPU-05..06`, `ISP-01..03`, `DSP-04`, `SNS-04`, `AND-04`, `AND-06`, `SEC-09`, `OPS-03`, `QUAL-01..03`, `QUAL-05`, `QUAL-07`
- **Ordered vertical slices:**
  1. **Slice 8A (`GPU-05..06`, `ISP-01..03`, `DSP-04`, `SNS-04`):** Optional OpenCL stub ICD (`<uses-native-library libOpenCL.so required=false>`), `AGSL`/GLES/Vulkan shader pipeline + Camera2/X `HardwareBuffer` zero-copy path, OEM extensions labeled honestly, RNNoise audio & optional `SYSTEM_MODEL` activity recognition.
  2. **Slice 8B (`NPU-02`, `NPU-05`, `COMP-01..05`, `QUAL-02`):** Vendor-qualified NPU backend (only after license/SoC sign-off), hybrid CPU/GPU/NPU thermal governor, sustained 30-min thermal/RAM soak across CPU/GPU/NPU/AI workloads.
  3. **Slice 8C (`QUAL-01`, `QUAL-03`, `QUAL-05`, `QUAL-07`):** Physical-device API 29–36 matrix (incl. Adreno + Mali), adversarial agent prompt-injection & tool-abuse regression suite, dependency/SBOM/license audit.
  4. **Slice 8D (`OPS-03` signed release & rollback):** Protected CI release signing secrets, Play/direct-APK policy check, upgrade migration & rollback rehearsal, owner RC sign-off.
- **Exit gate:** All release-blocking security, compatibility, thermal, and rollback gates pass with archived evidence and signed release provenance.

---

## Key Risks & Cross-Cutting Rules

| Risk | Mitigation |
|---|---|
| `ggml` CMake collision (`llama.cpp` + `whisper.cpp` + `sd.cpp`) | Isolate each runtime inside separate shared library / CMake ExternalProject or renamed namespace; verify `16 KiB` ELF alignment on every `.so`. |
| Adreno `CreateQGLCProgram` Vulkan crash (`leehack#2`) | Keep `ggml-vulkan` / `sd.cpp` Vulkan strictly opt-in behind `GpuGuard` crash latch in `noBackupFilesDir` with automatic CPU fallback. |
| HyperOS background kills & Android 15–16 6h FGS timeout | Never claim always-alive execution; handle `Service.onTimeout()`, show OEM diagnostics, persist durable task state in SQLite/WorkManager. |
| Breaking zero-`INTERNET` offline security guarantee | Keep `offline` flavor / base manifest strictly zero-`INTERNET`; isolate connected features behind `NET-01` ADR flavor split in M7. |
| Release signing secrets missing | CI continues publishing installable `debug` APK + R8-checked `unsigned release` APK until owner provisions protected release signing secrets in M8. |
| Stale documentation or fake `VERIFIED` status | Follow [`DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md) on every PR; CI pass ≠ device acceptance; promote to `VERIFIED` only with archived raw evidence. |
