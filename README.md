# DroidNux

<p align="left">
  <a href="https://github.com/soobujmiah/droidnux/actions/workflows/android-ci.yml"><img src="https://github.com/soobujmiah/droidnux/actions/workflows/android-ci.yml/badge.svg" alt="DroidNux CI"></a>
  <img src="https://img.shields.io/badge/Android-API%2029%E2%80%9336-3DDC84?logo=android&logoColor=white" alt="Android API 29-36">
  <img src="https://img.shields.io/badge/Kotlin-2.5.0%20%7C%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin and Compose">
  <img src="https://img.shields.io/badge/Network-Offline%20by%20default%20(opt-in%20INTERNET)-0A7EA4" alt="Offline by default, INTERNET behind explicit opt-in">
  <img src="https://img.shields.io/badge/ELF%20Align-16%20KiB%20(0x4000)-555555" alt="16 KiB ELF aligned">
  <img src="https://img.shields.io/badge/llama.cpp-v1.2.0%20(MIT)-orange" alt="llama.cpp v1.2.0">
</p>

<p align="left">
  <a href="https://github.com/soobujmiah/droidnux/actions/workflows/android-ci.yml"><strong>Download CI APKs</strong></a> ·
  <a href="docs/DOCUMENTATION_MAP.md"><strong>Docs Map</strong></a> ·
  <a href="docs/ROADMAP.md"><strong>Roadmap</strong></a> ·
  <a href="docs/FEATURE_CATALOG.md"><strong>Feature Catalog (211)</strong></a> ·
  <a href="docs/PROGRESS.md"><strong>Progress</strong></a> ·
  <a href="docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md"><strong>Device Evidence & Reports</strong></a> ·
  <a href="SECURITY.md"><strong>Security Policy</strong></a> ·
  <a href="https://github.com/soobujmiah/droidnux/issues"><strong>Issues</strong></a>
</p>

**DroidNux** is an independent, offline-first, native Android personal-computing, local AI, and workstation platform. It runs inside the standard Android app sandbox without root, Termux, PRoot, broad storage permissions, or `AccessibilityService` agent tools. The baseline manifest declares `INTERNET` once, but network paths require the in-app opt-in (default OFF) for remote chat providers and model-store downloads.

> **Product boundary:** DroidNux is an Android application and user-space platform — not a replacement Android OS. Capabilities that depend on unavailable vendor SDKs, kernel features, or unbundled runtimes are explicitly reported `UNAVAILABLE` / `NOT_STARTED`, never faked.

## Current Development Snapshot (`2026-12-29`)

- **Branch:** `arena/2f0ca539-droidnux`; **session base:** `c935c5f` (`main`, PR #43 merged); **original audit baseline:** `9ecfe29b73e880872200bb7994328fb8418e6485`; **baseline version:** `0.6.12-m5` (`versionCode = 31`). A full master engineering audit was delivered 2026-12-29 ([#audit report](docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md)). **PR #44 (Xeno design system) merged 2026-12-29 (`6df6e8c`)** — source CI green at `f07232d`; emulator/physical-device evidence and X7 owner acceptance still pending (merged source is not device qualification).
- **Current selected scope:** master-audit roadmap — **P0 = M1 runtime/device validation first**: diagnostic-export redaction hardening (capabilities/checklist free text + canary regression test), a CI merged-permission denylist gate, and an emulator job that **executes** `:app:connectedDebugAndroidTest` (executed PASS on API 36 emulator, run 52632684384 — E2 evidence only). Then GPU-07-A device acceptance. The owner-selected `x3_x7_owner` Xeno track's X3–X6 source is merged; X7 device acceptance remains pending. No M2–M8 transformation milestone is selected yet.
- **Working tree:** this branch (`arena/2f0ca539-droidnux`, PR #45) integrates merged PR #44 and adds the 2026-12-29 audit slice above; no version bump, no feature promotion.
- **Catalog:** **211 unique feature IDs**; **39 VERIFIED / 4 IN_PROGRESS / 18 IMPLEMENTED_UNVERIFIED / 150 NOT_STARTED** (unchanged by either PR). `AI-16` is active M1-SEC-06 source work, not verified; the 39 verified rows are historical, explicitly scoped evidence, not qualification of this patch.
- **Design:** the original graphite/teal design system and the incremental Xeno Workstation layer—spatial assistant entity, operation/telemetry components, subsystem headers and reduced-motion policy—are specified in [Design System](docs/architecture/DROIDNUX_DESIGN_SYSTEM.md) and [Assistant Experience](docs/architecture/ASSISTANT_EXPERIENCE.md). Graphics/Vulkan is not presented as proven GPU compute; voice/audio and invented tool/sensor/telemetry states remain unimplemented.
- **Extraterrestrial X0–X7 track:** X0–X2 are complete design artifacts; the owner-selected `x3_x7_owner` scope authorized incremental X3–X6 implementation using real `MainUiState`. Their source is merged via PR #44 (CI green); X7 final owner acceptance remains **PENDING** device evidence. [Architecture/roadmap](docs/architecture/EXTRATERRESTRIAL_UI_UX.md) and the [self-contained prototype](docs/design/extraterrestrial-command-center-prototype.html) remain separate from live Android state. Static/JSDOM checks are not a real browser render, Android CI, emulator or physical-device acceptance.
- **PR #42 CI at merged source commit `445c4f6`:** real Gradle/JUnit core **270/270**, app/Robolectric **49/49**, lint **0 errors**, CPU debug/release APK checks, and push-run GPU APK/`spirv-val` checks passed ([PR run `52256698892`](https://github.com/soobujmiah/droidnux/actions/runs/52256698892), [push run `52256692849`](https://github.com/soobujmiah/droidnux/actions/runs/52256692849)).
- **Xeno source CI at `4e6a76b`:** push run [`52352706117`](https://github.com/soobujmiah/droidnux/actions/runs/52352706117) passed main job `161924198355` (10m56s) and GPU job `161924198014` (7m21s); PR run [`52352712058`](https://github.com/soobujmiah/droidnux/actions/runs/52352712058) passed main job `161924217839` (11m2s), with its GPU job skipped for the pull-request event. Unit/Robolectric/Compose tests, lint, instrumentation compilation, debug/release APK, 16 KiB alignment, provenance and artifact uploads passed. Exact numeric test/lint counts and APK hashes were not readable because log/artifact downloads returned `EOF`; no emulator or physical-device execution is claimed.
- **PR #44 final head `f07232d` CI (merged):** main job passed ([run `52355248159`](https://github.com/soobujmiah/droidnux/actions/runs/52355248159), 11m15s) and GPU job passed ([run `52355240579`](https://github.com/soobujmiah/droidnux/actions/runs/52355240579), 5m34s); merged 2026-12-29 as `6df6e8c`. No emulator or physical-device execution is claimed for the Xeno slices.
- **Historical PR #44 CI at source commit `941ca8e`:** core **270/270**, app/Robolectric/Compose **62/62**, lint **0 errors / 91 warnings**, instrumentation compilation, debug/release APK, 16 KiB alignment, provenance and GPU APK checks passed ([PR run `52325503804`](https://github.com/soobujmiah/droidnux/actions/runs/52325503804), [push run `52325492217`](https://github.com/soobujmiah/droidnux/actions/runs/52325492217)). That commit had **523 keys per locale**; the current Xeno resources have **537**. This historical result is separate from the Xeno source CI above.
- **Historical PR #43 CI at source commit `5ea5abc` (merged):** unit-test tasks, lint, instrumentation compilation, debug/release APK tasks, and GPU checks passed ([PR run `52262245205`](https://github.com/soobujmiah/droidnux/actions/runs/52262245205), [push run `52262236214`](https://github.com/soobujmiah/droidnux/actions/runs/52262236214)). `RemoteCredentialAndroidTest.kt` adds **3 real Android Keystore/DataStore tests**, compiled but not executed on an emulator/device there; PR #45 now wires emulator execution (E2 only — never device qualification).
- **Supplemental host/stub evidence:** credential storage **4/4**, HTTP **11/11**, Bionic **1/1**, focused ViewModel/cipher/probe compiles RC=0, and a temporary encrypted DataStore harness passed. These do not replace real Android Keystore or physical-device validation.

> **Security status — M1 is not complete:** `M1-SEC-06` confirmed plaintext legacy/per-provider remote API keys and rings in the baseline. The current source slice adds encrypted Keystore/GCM writes and explicit legacy recovery. Its instrumentation tests now execute on emulator CI (run 52632684384 PASS, E2 evidence only — never device qualification); physical Keystore/GCM execution, device DataStore upgrade/corruption drills, canary export/backup proofs, and physical-device validation remain pending. Backup exclusion alone does not encrypt values.

## Verified on Historical Hardware (Not Current-Patch Qualification)

Reference device: **Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`)** · Snapdragon 8s Gen 4 / Adreno 825 (Vulkan `1.3.284`) · Android 16 (API 36), `arm64-v8a` only. Historical catalog scope: **39 / 211 features `VERIFIED`**, with **4 IN_PROGRESS**, **18 IMPLEMENTED_UNVERIFIED**, and **150 NOT_STARTED**; `AI-16` is current source work, not historical device proof.

| Area | What Actually Works in the Recorded Evidence | Evidence |
|---|---|---|
| **Native shell & L0 terminal** | Kotlin/Compose shell, app-private workspace + SAF, multi-tab Bionic PTY terminal, EN/BN localization, capability broker, and redacted diagnostics | [Consolidated reports](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · [M1 checklist](docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md) · [M2 checklist](docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md) |
| **Hardware runtime** | C11 CPU kernels, Vulkan SPIR-V compute with bit-exact checks, broker routing, benchmarks, synthetic fallback drill, and safe NPU refusal | [M3 report](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md) |
| **Local AI (CPU)** | Pinned `ggml-org/llama.cpp v1.2.0+qcom` (`6530e17a`, MIT) offline CPU inference, user-supplied GGUF import, lexical hash + neural embeddings, and Agent Policy Broker | [M4 report](docs/testing/M4_AI_PLATFORM_QUALIFICATION_REPORT.md) · [`0.4.2-m4`](docs/testing/evidence/0.4.2-m4-2026-12-24/) · [`0.4.3-m4`](docs/testing/evidence/0.4.3-m4-2026-12-24/) |
| **GPU LLM offload (historical scope)** | `ggml-vulkan` build/runtime and selected owner device runs are recorded; `GPU-07` numerics/parity/fast-path speed and current device acceptance remain open | [E5 archive](docs/testing/evidence/0.5.5-m4-device-2026-12-25/README.md) · [E6 archive](docs/testing/evidence/0.5.6-m4-device-2026-12-25/README.md) · [E28 pending checklist](docs/testing/evidence/0.6.12-m5-e28-2026-12-27/README.md) |
| **Remote chat & model store** | Opt-in remote provider chat, key rotation, model fetching, and categorized direct-file store exist in source; PR #43 CI passed, while provider/device acceptance remains incomplete | [`AI-17` / `AI-18` / `NET-05`](docs/FEATURE_CATALOG.md) · [E27 evidence](docs/testing/evidence/0.6.11-m5-e27-2026-12-27/README.md) |

## Honest Open Gaps (Not Yet Built / Qualified)

| Capability | Status | Where Scheduled |
|---|---|---|
| **Encrypted remote-credential storage (`M1-SEC-06`, `SEC-02`, `AI-16`)** | **IN_PROGRESS / RUNTIME PENDING:** encrypted-write and explicit-recovery source slice, Robolectric credential tests, PR #43 CI, and three compiled real-device instrumentation tests are present; legacy plaintext requires re-entry, and real Android Keystore/GCM/device DataStore execution, canary, emulator, and physical-device validation remain open | **Current M1** |
| **Original futuristic design system and Xeno X3–X6 source slices (`M2` / `x3_x7_owner`)** | `IN_PROGRESS`; PR #44 contains shared tokens/components, real-state assistant presence, incremental subsystem integrations and a captured-value snapshot. Source CI passed at `4e6a76b`; device qualification remains pending. Voice/audio and fabricated tool/sensor/telemetry states remain `NOT_STARTED` | Current design gate; emulator/physical-device visual, gesture, large-font, reduced-motion and TalkBack checks before X7 acceptance |
| **GPU LLM numerics/parity/speed (`GPU-07`)** | `IN_PROGRESS`; historical GPU evidence does not close current parity, speed, or device gates | Existing GPU work / M1 runtime validation |
| **Vision/OCR (`AI-06`), Speech/Audio (`AI-07`), Image/Multimodal (`AI-08`)** | `NOT_STARTED`; only unavailable typed descriptors exist, no working pipelines | Pending application-wide capability work; voice/audio architecture is documented but not implemented |
| **Stable Diffusion (`AI-13`) and other media runtimes** | `NOT_STARTED`; unbundled | Pending later implementation planning; not rejected or completed by the design slice |
| **NPU discovery/execution (`NPU-01`, `NPU-02`, `NPU-04`)** | Discovery adapter is `IMPLEMENTED_UNVERIFIED`; execution/probe is not started; safe refusal is recorded | Later hardware planning |
| **DSP/Audio, ISP/Camera, Sensor Hub (`DSP-*`, `ISP-*`, `SNS-*`)** | `NOT_STARTED` | Later product planning |
| **L1 Linux Distros (`LNX-03`, `LNX-10`–`16`)** | `ADR-0002` `zproot` (MIT) vs `PRoot` (GPL-2.0) device spike remains a legacy planning item | Pending application-wide execution-environment work; not rejected by the design slice |
| **Linux Desktop, Floating UI & Guest GUI Automation (`DSK-*`, `FLT-*`, `GUI-*`)** | `NOT_STARTED`; zero Termux:X11; Android `AccessibilityService` excluded from autonomous agents | Pending later implementation planning; Android sandbox boundary remains mandatory |
| **Online Mode, Model Hub, External Providers, Hosting (`NET-*`, `AI-10`–`18`, `HOST-*`)** | Remote chat/store/network gate are implemented but unverified; Hub search/resume, full hosting, and flavor ADR remain open; M1-SEC-06 credential runtime validation is an M1 blocker | Current M1 for credentials; later product planning for the rest |
| **Automation, Hosting, Hardening, Signed Release (`AUTO-*`, `HOST-*`, `QUAL-*`)** | `NOT_STARTED`; API 29–35 hardware coverage and release signing remain open | Legacy M5–M8 / M8 release gate |

## Documentation Index

Start at **[`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)** for the full doc graph and Agent Update Matrix:

- **Planning & Tracking:** [Feature Catalog (211, single table)](docs/FEATURE_CATALOG.md) · [Roadmap (current M0/M1/M2-design overlay + labelled legacy plan)](docs/ROADMAP.md) · [Progress Tracker](docs/PROGRESS.md) · [Current State](CURRENT_STATE.md) · [Product Blueprint](docs/PRODUCT_BLUEPRINT.md) · [Transformation Report](docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md)
- **Design & Experience:** [Design System & Tokens](docs/architecture/DROIDNUX_DESIGN_SYSTEM.md) · [Assistant, Navigation, Voice & Sound](docs/architecture/ASSISTANT_EXPERIENCE.md) · [Extraterrestrial X0–X7 Architecture](docs/architecture/EXTRATERRESTRIAL_UI_UX.md) · [X2 Command Center Prototype](docs/design/extraterrestrial-command-center-prototype.html)
- **Evidence & CI:** [Device Evidence & Test Reports](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · [Raw Archive Index](docs/testing/evidence/README.md) · [CI & Diagnostics Spec](docs/BUILD_RELEASE_DIAGNOSTICS.md) · [Real-Device Validation](docs/testing/REAL_DEVICE_VALIDATION.md)
- **Audit & Architecture:** [Full Repository Audit](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md) · [Security/Reliability Refresh](docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md) · [Hardware Intelligence Matrix (`SM8735`)](docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md) · [Linux Desktop & Floating UI](docs/architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md) · [AI Agents, Model Hub & Diffusion](docs/architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) · [ADRs](docs/architecture/decisions/README.md)
- **Governance & Security:** [Security Policy](SECURITY.md) · [Threat Model](docs/security/THREAT_MODEL.md) · [AI Assistant Contract](AI_ASSISTANT.md) · [SKB Governance](SKB_KNOWLEDGE_SYNC.md)

## Security & Least-Privilege Invariants

- Target invariants: offline-first operation, opt-in/disclosed networking, no hidden telemetry, no secrets in logs/exports/backups/unencrypted storage, no automatic permission escalation/root/SD-card access/reboot/reset/restart/destructive action, SAF for authorized external documents, and preserved Android sandbox boundaries.
- **Current exception:** `M1-SEC-06` source remediation is `IN_PROGRESS`. New remote credential writes use a Keystore/GCM envelope in source; PR #43 real-device instrumentation tests are compiled but not executed. Legacy plaintext values remain until explicit re-entry and real Android Keystore/DataStore/canary/device validation is pending. M1 remains open; the invariant is not claimed as satisfied.
- The baseline manifest declares `INTERNET` exactly once behind the runtime opt-in. Source policy forbids broad storage, `SCHEDULE_EXACT_ALARM`, `SYSTEM_ALERT_WINDOW`, and `BIND_ACCESSIBILITY_SERVICE`; PR #43 CI built the APKs and recorded their merged permissions, while device manifest review remains pending.
- PR #43 CI verified all packaged native `.so` libraries remain `0x4000` (16 KiB) ELF `LOAD` aligned; physical-device native stress remains pending.
- CI artifact names in `.github/workflows/android-ci.yml`: `droidnux-debug-apk`, `droidnux-release-apk` (unsigned unless protected signing secrets are configured), and `droidnux-reports`.
