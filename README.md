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
  <a href="docs/FEATURE_CATALOG.md"><strong>Feature Catalog (195)</strong></a> ·
  <a href="docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md"><strong>Device Evidence & Reports</strong></a> ·
  <a href="SECURITY.md"><strong>Security Policy</strong></a> ·
  <a href="https://github.com/soobujmiah/droidnux/issues"><strong>Issues</strong></a>
</p>

**DroidNux** is an independent, offline-first, native Android personal-computing, local AI, and workstation platform. It runs inside the standard Android app sandbox without root, Termux, PRoot, broad storage permissions, or `AccessibilityService` agent tools. The app is fully offline by default; the `INTERNET` permission exists only behind a master opt-in switch (default OFF) for remote chat providers and model-store downloads.

> **Product boundary:** DroidNux is an Android application and user-space platform — not a replacement Android OS. Capabilities that depend on unavailable vendor SDKs, kernel features, or unbundled runtimes are explicitly reported `UNAVAILABLE` / `NOT_STARTED`, never faked.

---

## Verified on Hardware (`0.4.3-m4` merged on `main` at `bff76e2`; `0.5.0-m4` in PR #11)

Reference device: **Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`)** · Snapdragon 8s Gen 4 / Adreno 825 (Vulkan `1.3.284`) · Android 16 (API 36), `arm64-v8a` only · **38 / 207 catalog features `VERIFIED`** (`3 IN_PROGRESS` incl. `GPU-04` ggml-vulkan build, `16 IMPLEMENTED_UNVERIFIED`, `150 NOT_STARTED`).

| Area | What Actually Works Today | Evidence |
|---|---|---|
| **M1 — Native Foundation** | Kotlin/Compose Material 3 shell, app-private workspace + SAF, WorkManager integrity checks, EN/BN localization, capability broker, least-privilege manifest (`INTERNET` inert unless opted in), Schema v4 diagnostic ZIP | [Consolidated reports](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · [M1 checklist](docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md) |
| **M2 — Terminal & PTY (L0)** | Standalone C11 `libdroidnux_pty.so` (`/system/bin/sh`), multi-tab terminal, live IME + Bangla composition, `Ctrl+C`/Tab/Arrows, `exit` auto-close (`17 ms`), `RootfsStore` / `ExecutionEngine` contracts (`LNX-01` store scope) | [M2 checklist](docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md) |
| **M3 — Hardware Runtime** | C11 CPU kernels (`libdroidnux_runtime.so`), Vulkan `1.3.284` SPIR-V `vec_transform_i32` compute (bit-exact), `AUTO` broker routing, `med`/`p95`/thermal benchmarks, synthetic GPU→CPU fallback drill, safe NPU refusal (`nnapiExcluded=true`) | [M3 report](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md) |
| **M4 — Local AI (CPU LLM + Neural Embeddings + Broker)** | **Pinned `ggml-org/llama.cpp v1.2.0+qcom` (`6530e17a`, MIT) offline CPU inference** (`libdroidnux_llama.so`): `qwen2.5-0.5b-instruct-q4_0.gguf` (630M, 403 MiB) loads in `419–491 ms`, generates **`30.24 – 63.38 tok/s`**, thermal `NONE → NONE`; **128-dim lexical hash + verified `dim=896` neural embeddings (`0.4.3-m4`, `851–882 ms`)**; ADR-0005 Agent Policy Broker & prompt-injection guard | [M4 report](docs/testing/M4_AI_PLATFORM_QUALIFICATION_REPORT.md) · [`0.4.2-m4`](docs/testing/evidence/0.4.2-m4-2026-12-24/) · [`0.4.3-m4`](docs/testing/evidence/0.4.3-m4-2026-12-24/) |
| **`0.5.0-m4` (PR #11, pending CI + device)** | Redesigned 5-tab Material 3 UI (`Home`/`Terminal`/`AI`/`Files`/`Settings`), streaming chat bubbles, **One-Click 13-step Self-Test** (`.txt` + `.json` `schema_version = 1`), separate `models/` quota (`AUD-02`), bounded GGUF v2/v3 KV parser blocking diffusion models (`AI-09` / `AUD-03`), dynamic embedding telemetry (`AUD-01`) | Pending checklist in [Device Evidence & Reports](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) |

## Honest Open Gaps (Not Yet Built / Qualified)

| Capability | Status | Where Scheduled |
|---|---|---|
| **GPU LLM/SD offload (`ggml-vulkan` / OpenCL)** | Not enabled (`shaderc` dep + Adreno `CreateQGLCProgram` crash risk) | **M4.x / M8** (`GPU-03`–`05`) |
| **Stable Diffusion CPU/GPU/NPU (`AI-08`, `AI-13`)** | Design documented (`SD 1.5 Q8_0 GGUF` safely rejected); unbundled | **M4.x** CPU / **M8** QNN NPU |
| **Vision/OCR (`AI-06`), Speech/Audio (`AI-07`, `whisper.cpp`)** | Typed adapters only (`UNAVAILABLE`, unbundled) | **M4 / M4.x** |
| **NPU discovery/execution (`NPU-01`, `NPU-02`, `NPU-04`)** | Safe refusal verified; `SM8735` missing from published LiteRT SoC list | **M4.x / M8** research |
| **DSP/Audio, ISP/Camera, Sensor Hub (`DSP-*`, `ISP-*`, `SNS-*`)** | Documented (`NOT_STARTED`) | **M4.x / M5 / M6.5 / M8** |
| **L1 Linux Distros (`LNX-03`, `LNX-10`–`16`)** | `ADR-0002` `zproot` (MIT) vs `PRoot` (GPL-2.0) device spike pending | **M6** |
| **L3 Linux Desktop, Floating UI & Guest GUI Automation (`DSK-*`, `FLT-*`, `GUI-*`)** | Documented (`NOT_STARTED`; zero Termux:X11; Android `AccessibilityService` excluded) | **M6.5** (after L1) |
| **Online Mode, Model Hub, External AI Providers (`NET-*`, `AI-10`–`18`, `AGT-13`–`16`)** | Opt-in networking shipped in `0.6.5-m5` (E17) and extended in `0.6.6-m5` (E19): master switch default OFF, any-provider remote chat with key verification + live model-list picking (`AI-17`) + categorized Model Store with device-recommended and NPU-supported filters (`AI-18`), backend-compatibility pre-flight on every store card (`AI-12`, `0.6.7-m5`) and size-confirmation before large downloads (`NET-02` lite); `NET-01` flavor-split ADR and Hub search/resume (`AI-10`) remain open | **M4.x / M7** |
| **Automation (`AUTO-*`), Hosting (`HOST-*`), Hardening (`QUAL-*`)** | `NOT_STARTED` (API 29–35 hardware open under `QUAL-01`) | **M5 – M8** |

---

## Documentation Index

Start at **[`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)** for the full doc graph and Agent Update Matrix:
- **Planning & Tracking:** [Feature Catalog (195, single table)](docs/FEATURE_CATALOG.md) · [Roadmap (M0–M8 + M4.x + M6.5)](docs/ROADMAP.md) · [Progress Tracker](docs/PROGRESS.md) · [Current State](CURRENT_STATE.md) · [Product Blueprint](docs/PRODUCT_BLUEPRINT.md)
- **Evidence & CI:** [Device Evidence & Test Reports](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · [Raw Archive](docs/testing/evidence/README.md) · [CI & Diagnostics Spec](docs/BUILD_RELEASE_DIAGNOSTICS.md) · [Real-Device Validation](docs/testing/REAL_DEVICE_VALIDATION.md)
- **Audit & Architecture:** [Full Repository Audit](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md) · [Hardware Intelligence Matrix (`SM8735`)](docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md) · [Linux Desktop & Floating UI](docs/architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md) · [AI Agents, Model Hub & Diffusion](docs/architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) · [ADRs](docs/architecture/decisions/README.md)
- **Governance & Security:** [Security Policy](SECURITY.md) · [Threat Model](docs/security/THREAT_MODEL.md) · [AI Assistant Contract](AI_ASSISTANT.md) · [SKB Governance](SKB_KNOWLEDGE_SYNC.md)

## Security & Least-Privilege Invariants

- Merged debug APK permissions: `POST_NOTIFICATIONS`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` (WorkManager), `FOREGROUND_SERVICE` (WorkManager), `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- **Forbidden directly in `AndroidManifest.xml` (CI-enforced):** broad storage (`READ/WRITE/MANAGE_EXTERNAL_STORAGE`), `SCHEDULE_EXACT_ALARM`, `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`. `INTERNET` is declared exactly once but inert: every network path requires the in-app Online-features opt-in (default OFF), the key-egress posture is audited by the on-device self-test, and diagnostics export only provider id + key-presence.
- All native `.so` libraries (`pty`, `runtime`, `llama` + transitive) are verified **`0x4000` (16 KiB)** ELF `LOAD` aligned on both `arm64-v8a` and `x86_64` in CI.
- CI artifact names (`.github/workflows/android-ci.yml`): `droidnux-debug-apk` (30d), `droidnux-release-apk` (30d, unsigned R8 check), `droidnux-reports` (14d).
