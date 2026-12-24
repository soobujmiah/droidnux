# DroidNux Long-Term Roadmap

The roadmap uses broad milestone gates. Tasks may be decomposed inside each milestone, but milestones are not replaced by arbitrary micro-phases. The next milestone begins only after the current exit gate is accepted.

> **Unified roadmap (`2026-12-24` audit expansion):** Hardware Intelligence (`CPU/GPU/NPU/DSP/ISP/Sensors`), **Stable Diffusion (`CPU/GPU/NPU`)**, Linux Distributions, Graphical Desktop, Embedded/Floating UI, Messenger-style Floating Bubble, GUI Automation, AI Agent Ecosystem, Model Hub, External AI Providers, and Offline/Online Network Modes are integrated directly into `M4–M8` (+ `M6.5`) below — **there is NO disconnected second roadmap**. Existing completed milestones (`M0–M3`) remain preserved. Detailed specs live in [`HARDWARE_INTELLIGENCE_MATRIX.md`](hardware/HARDWARE_INTELLIGENCE_MATRIX.md), [`LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md), and [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md).

| Milestone | Scope | Exit gate |
|---|---|---|
| M0 — Product and architecture baseline | Product definition, feature inventory, Android/runtime research, threat model, architecture alternatives, ADRs, governance and measurable requirements | Owner-approved scope; critical ADRs accepted; risks, acceptance criteria and governance decisions recorded. (**COMPLETE**) |
| M1 — Native platform foundation | Kotlin/Compose shell, lifecycle, persistence, app-owned workspace, permissions, diagnostics, design system and CI | Clean install/upgrade tests pass; stable native foundation; no Termux/PRoot dependency (**COMPLETE** — owner-accepted 2026-12-24 on Xiaomi `25053RT47C` / Android 16 API 36, PR #2 run `51451434249`) |
| M2 — Independent execution and terminal | Process supervisor, PTY, terminal UI, L0 Bionic shell, rootfs/engine interfaces (`LNX-01`–`02` contract/store scope), sessions, task execution and cancellation | Interactive terminal and process lifecycle verified on reference device (**COMPLETE — L0 scope**, `TERM-01a..e` 5/5 PASS & `exit` auto-close verified on `0.4.1-m4` `7444b28`; **L1 Linux distro engine spike `ADR-0002` `zproot` vs `PRoot` still `PENDING_DEVICE_SPIKE`**) |
| M3 — Hardware runtime platform | Capability discovery, CPU/GPU/NPU backends, broker, resource policy, benchmarks and fallback | **7/8 M3 features device-verified** on Xiaomi `25053RT47C` / Android 16 API 36 (`7444b28` / `51640774732`, incl. `GPU-02` synthetic fallback drill); **`NPU-01` (unbundled discovery) / `NPU-02` (QNN/LiteRT execution) remain open** ([M3_HARDWARE_QUALIFICATION_REPORT.md](testing/M3_HARDWARE_QUALIFICATION_REPORT.md)) |
| **M4 — Local AI, Media & Hardware Compute Expansion** *(Active)* | Model registry/import, `llama.cpp v1.2.0` CPU LLM & `dim=896` neural embeddings (**VERIFIED**), **audit fixes (`AppContainer` stale `LOCAL_HASH_128`, separate `models/` quota `AI-09`, GGUF KV arch parser)**, **Stable Diffusion CPU baseline (`AI-13` / `AI-08`, `stable-diffusion.cpp`)**, **`whisper.cpp v1.9.6` STT (`AI-07`, `DSP-01`–`03`)**, persistent Vulkan (`GPU-03`), experimental `ggml-vulkan` / OpenCL w/ `GpuGuard` (`GPU-04`, `GPU-05`), `AI-06` (OCR/VLM), `NPU-01`/`02`/`04` (`SM8735` QNN/LiteRT research), `CPU-02`–`03` | **`0.4.3-m4` (`versionCode = 8`) device-tested** (`AI-04` CPU `30.24–63.38 tok/s` & `AI-05` `dim=896` neural embeddings verified; `Stop` cancel log still pending). Close gate: `AI-09` pre-flight + quota fix, honest verified/deferred disposition of `SD`, `whisper`, `OCR`, `ggml-vulkan`, `NPU-01/02`, `AGT-04` (**IN_PROGRESS — NOT closed**) |
| **M5 — Automation, Persistent Services & Sensor Rules** | Scheduler, cron-like UX, `WorkManager`/JobScheduler/AlarmManager, **typed Android 14+ Foreground Services (`FLT-05`, 6h API 35+ timeout)**, Linux service adapter (`LNX-06`, `LNX-15`), `SQLite`+`FTS5` store (`CPU-04`), **SensorManager FIFO & Kalman fusion + context rules (`SNS-01`–`03`)**, boot restoration, OEM HyperOS battery diagnostics (`AND-10`) | Persistent jobs, FGS timeout handling, sensor listener lifecycle and reboot behavior tested within Android 16 policy; zero hidden persistence (**NOT_STARTED**) |
| **M6 — Linux Distributions, Developer Workspace & Software Ecosystem** | **L1 ARM64 Linux distro spike (`ADR-0002` `zproot` MIT vs `PRoot` GPL-2.0) → `LNX-03`, `LNX-10`–`16`** (Alpine, Debian, Ubuntu, Arch, Fedora; multi-instance, APT/Pacman/APK/DNF, backup/restore, tar snapshots, engine matrix), SAF bridge (`LNX-05`), `DEV-01`–`06`, `CPU-05` (`zstd`/crypto), Git (`WS-01`–`02`), package registry (`PKG-01`–`04`), **CLI Agent Catalog & Manager foundation (`AGT-13`–`16` for L1 tools)**, `NET-03` quarantine | Engine decision device-verified; ARM64 distro rootfs, package lifecycle, snapshots and recovery tested on `25053RT47C` (**NOT_STARTED**) |
| **M6.5 — Graphical Desktop, Embedded/Floating UI & Guest GUI Automation** *(optional post-L1 gate)* | **`LNX-07` `GraphicsBridge` (`DSK-01`–`08`)**: X11/Wayland/RFB native `SurfaceView`/`TextureView` transport, XFCE/LXQt/LXDE/MATE profiles, software/VirGL/Zink/Turnip (Adreno 825 KGSL check), `DSP-05` audio bridge, **Mode A Full (`FLT-01`), Mode B Embedded Mini Desktop (`FLT-02`), Mode C Floating Desktop (`FLT-03`, PiP + opt-in overlay), Messenger-style Floating Bubble & Panel (`FLT-04`, `FLT-06`)**, **Guest X11/Wayland/`AT-SPI2` automation (`GUI-01`, `GUI-02`, `GUI-04`)** | Named L3 GUI apps & Mini/Floating views render reliably with honest FPS/input/audio/overlay limits; Android `AccessibilityService` remains **excluded** from autonomous AI agents (**NOT_STARTED** — requires M6 L1 + ADR amendment for `SYSTEM_ALERT_WINDOW`) |
| **M7 — Online Mode, Model Hub, AI Providers, Hosting & Integrations** | **ADR-approved Offline/Online Mode (`NET-01`–`04`, build-flavor `INTERNET` split recommended)**, **Hugging Face / GitHub / ModelScope / Ollama model hub (`AI-10`–`12`)**, **External AI Providers (`AI-14`–`16`: OpenAI-compat, Anthropic, Gemini, Keystore vault `SEC-02`)**, full Agent Ecosystem (`AGT-13`–`16`), local HTTP/API/SSH/SFTP hosting (`HOST-01`–`07`), optional Ternux/MCP/ADB adapters (`INT-02`–`06`, `GUI-03`) | Zero network calls while Offline Mode is active; keys never appear in logs/exports; services off/loopback by default, authenticated & removable (**NOT_STARTED**) |
| **M8 — Production Hardening, Extended Hardware & Release** | **Sustained multi-backend scheduling & thermal governor (`NPU-05`, `COMP-05`, `QUAL-02`)**, **optional QNN HTP SD 1.5 / NPU packs (`AI-13c`, `NPU-02`)**, **Camera2/X & OEM Extensions + zero-copy `HardwareBuffer` (`ISP-01`–`03`, `GPU-06`)**, `DSP-04` AI audio enhancement, `SNS-04` ML HAR adapter, API 29–35 compatibility matrix (`QUAL-01`), security/agent adversarial tests (`QUAL-04`–`07`), lint/CI modernization, signing & staged release | Security review, multi-device qualification, thermal soak, rollback rehearsal and owner acceptance pass (**NOT_STARTED**) |

## Detailed Acceptance, Risks & Hardware Requirements (`M4–M8` Expansion Summary)

| Milestone | Key Risks & Blockers | Hardware Requirements | Parallelizable Sub-Tracks |
|---|---|---|---|
| **M4** | `SD 1.5` RAM/thermal on CPU; Adreno `CreateQGLCProgram` Vulkan crash (`leehack#2`); `ggml` CMake collision across `llama.cpp`/`whisper.cpp`/`sd.cpp`; `SM8735` missing from LiteRT supported list; `512 MiB` shared quota (`AUD-02`); `kv=0` GGUF check (`AUD-03`) | `arm64-v8a` `>=8 GB` RAM (`12 GB` ref `25053RT47C`), Vulkan `1.2+` for `GPU-03/04` | `AI-09` (Kotlin) ∥ `whisper.cpp` CMake spike ∥ `sd.cpp` CPU CMake spike ∥ `NPU-01/04` doc/SDK license check |
| **M5** | HyperOS aggressive background kill; Android 15–16 6h `dataSync`/`mediaProcessing` FGS timeout; sensor battery drain | Physical API 29–36 devices (incl. Xiaomi `25053RT47C`) | `CPU-04` (`SQLite`) ∥ `SNS-01..03` ∥ `WorkManager`/FGS scheduler |
| **M6** | `zproot` guest stability vs `PRoot` GPL-2.0 copyleft; SELinux/W^X/seccomp failures on kernel `6.6.118`; package script supply-chain risk | `arm64-v8a`, `>=10 GB` free storage | `ADR-0002` spike ∥ `CPU-05` compression/crypto ∥ `LNX-10` catalog schema |
| **M6.5** | `SYSTEM_ALERT_WINDOW` Play review & `FGS_SAW_RESTRICTIONS`; `/dev/kgsl-3d0` Turnip permission on HyperOS; RFB/X11 input latency | `25053RT47C` (Adreno 825), external kbd/mouse recommended | `DSK-01` transport ∥ `FLT-02` Compose viewport ∥ `GUI-01` X11 tool schemas |
| **M7** | Breaking zero-`INTERNET` manifest invariant without ADR split; API-key leakage; Hugging Face license/size limits | Any Android dev; LAN host optional for self-hosted LLM/OpenHands | `SEC-02` Keystore vault ∥ `NET-01` ADR flavor split ∥ `AI-14..15` mock-tested clients |
| **M8** | Proprietary QNN `.so` licensing & APK bloat; API 29–35 hardware availability; unsigned release secrets | Multi-device pool (API 29–36, Adreno + Mali) | `ISP-01..02` ∥ `QUAL-02` thermal soak ∥ `QUAL-07` adversarial agent suite |

## Milestone exit criteria (applies to every gate)
- Objective, scope, linked `FEATURE_CATALOG.md` IDs, dependencies, implementation PR, tests, and limitations are updated together.
- Required physical-device Schema v4 diagnostic export is archived verbatim under `docs/testing/evidence/`.
- **Strict honesty:** CI success proves buildability only; newly documented roadmap items stay `NOT_STARTED` until implemented and verified.

## Milestone rules
1. Code merged does not by itself complete a milestone.
2. Each implementation milestone is built in GitHub Actions/CI and delivered as an identifiable APK; local builds are not required in the current phase. The owner tests the exact APK and returns a diagnostic export and acceptance report.
3. CI success proves buildability, not device/runtime acceptance.
4. Exit gates require tests and evidence appropriate to the capability.
5. Device evidence records model, Android build/API, OEM firmware, method and date.
6. Unsupported behavior is documented, never hidden.
7. Scope changes update the feature catalogue, roadmap, progress and relevant ADRs.
8. M0 must close before architecture-baselined implementation is treated as approved; M0 is now closed.

## Cross-cutting workstreams

The following requirements span multiple milestones and must not be hidden inside a single feature:
- Android capability broker, Shizuku fork adapter and Accessibility policy: M0 research, M1 integration foundation, M5 lifecycle use, M8 qualification.
- Linux userspace engine and rootfs lifecycle: M0 feasibility research/ADR, M2 implementation and owner APK acceptance, M6 package/workspace integration, M8 compatibility qualification.
- Multi-domain local AI agents: M0 tool-domain threat model, M1 native capability broker, M2 workstation tool adapters, M4 local inference, M5 Android/workstation automation, M6 AI-assisted developer workflows, M7 optional adapters and hosting.
- CPU/GPU/NPU compute and media rendering: M0 provider research, M3 backends, M4 AI and generation workloads, M8 sustained qualification.
- Hosting and service exposure: M1 security foundation, M5 lifecycle supervision, M7 LAN/remote adapters, M8 security qualification.

These workstreams do not change the milestone order. M0 exit criteria include owner-reviewed ADRs, security/privacy boundaries, source-based engine feasibility evidence and measurable acceptance criteria; runtime qualification is performed in the implementing milestones.

## Standalone implementation policy

DroidNux owns its complete local AI and workstation stack. Implementation milestones M1–M8 must deliver independently buildable, testable and operable capabilities. Do not introduce mandatory dependencies on another app, repository or runtime. Optional adapters may be evaluated only when they provide measurable time or maintenance savings, remain replaceable, and do not block the standalone implementation. The default plan is to implement and qualify DroidNux-owned components.

