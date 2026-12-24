# DroidNux

**DroidNux** is an independent, native Android personal-computing and automation platform. It is designed to provide an extensible on-device workstation with its own terminal, runtime services, hardware acceleration backends, local AI capabilities, workspace, scheduler and optional external adapters.

DroidNux is an Android application and user-space platform. It is not a replacement Android operating system, does not require root, and must not depend on Termux or PRoot for its core operation.

## Product direction

DroidNux aims to make an Android device behave like a capable personal workstation:

- Native Android application and responsive user experience.
- Independent local runtime and process-management foundation.
- Integrated terminal and developer workspace.
- Hardware-aware CPU, GPU and NPU execution backends.
- Local AI/model runtime and multimodal capabilities.
- User-controlled automation and scheduled jobs.
- Background services with transparent lifecycle and resource controls.
- Local hosting and networking subject to Android and network constraints.
- Repository, package and software management.
- Optional, explicitly configured interoperability with external systems.

## Product invariants

1. Native-first: core operation must not require Termux, PRoot, root or another terminal application.
2. Independent: DroidNux has its own lifecycle, runtime, storage boundaries, release process and failure handling.
3. Hardware-aware: CPU, GPU and NPU are separate capability backends selected only after runtime capability checks and validation.
4. Evidence-based: planned, implemented, tested and device-qualified capabilities are distinct states.
5. User-controlled persistence: startup, background operation, scheduling, networking and resource-intensive services require clear controls.
6. Android-compliant: background execution, boot restoration, foreground services, permissions and OEM restrictions follow platform rules.
7. Offline-capable: core workspace and local execution should work without network access where technically possible.
8. Secure by default: least privilege, sandboxing, explicit network exposure, secret isolation and auditable actions.
9. Optional interoperability: external integrations are adapters, never core dependencies.
10. Documented delivery: every milestone has acceptance criteria, test evidence and known limitations.

## Current status

- **M0 — Product and architecture baseline:** COMPLETE (13 accepted ADRs, research register, threat model, owner decisions).
- **M1 — Native platform foundation:** **COMPLETE (owner-accepted 2026-12-24 on Xiaomi `25053RT47C` / Android 16 API 36, `arm64-v8a`).**
  - Kotlin/Compose shell, `:core` pure JVM library, app-owned workspace + SAF, WorkManager integrity task, separated `ANDROID_NATIVE` vs `WORKSTATION` capability broker, Schema v1 diagnostic export, EN/BN resources, and GitHub Actions CI APK pipeline.
  - Evidence: PR #2 CI run [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) + owner-returned `manifest.json` & `capabilities.json` (SHA-256 verified 64/64 against `checksums.sha256` screenshot) + `logs.jsonl` screenshot (8 clean entries, 0 errors, `18 ms`/`12 ms` integrity checks) + owner sign-off.
  - Scope limitation: API 29–35 hardware coverage remains open (`QUAL-01` `IN_PROGRESS`), release signing secrets are not yet configured, and all M2–M8 capabilities remain `NOT_STARTED`.
- **M2 — Independent execution and terminal:** **COMPLETE (owner-accepted 2026-12-24 on Xiaomi `25053RT47C` / Android 16 API 36, `arm64-v8a`; noted `TERM-01` live-typing UX follow-up).**
- **M2.x — Stabilization & Polish (`0.2.1-m2x`, `versionCode = 3`):** **MERGED (`PR #4`, `046a50d`, CI run `51538923515`). `TERM-01` remains `IN_PROGRESS` pending owner live-typing acceptance.**
- **M3 — Hardware Runtime Platform (`0.3.0-m3`, `versionCode = 4`):** **`IMPLEMENTED_UNVERIFIED` (PR open on `arena/bb73afc7-droidnux`, awaiting CI & Xiaomi `25053RT47C` qualification).**
  - Modular CPU/GPU/NPU capability registry with 5-tier evidence ladder (`ADR-0013`) and graphics vs compute separation.
  - Mandatory deterministic CPU baseline (`libdroidnux_runtime.so` C11 kernels + Kotlin JVM fallback).
  - `dlopen("libvulkan.so")` Vulkan 1.0 discovery & minimal **848 B precompiled SPIR-V 1.0** compute pipeline (zero `shaderc`, 5s fence timeout, bit-exact readback verification, full cleanup).
  - Unbundled `NpuRuntimeAdapter` reporting **`UNAVAILABLE`** (presence ≠ app access; NNAPI excluded as default; `NPU-02` deferred to M4).
  - Capability- & qualification-driven `RuntimeBroker`, **Diagnostic Schema v3**, deterministic `RuntimeBenchmarkSuite`, and Compose `RuntimeScreen` (EN/BN).
  - Docs: [M3_IMPLEMENTATION.md](docs/architecture/M3_IMPLEMENTATION.md), [M3_TESTING_STRATEGY.md](docs/testing/M3_TESTING_STRATEGY.md), [M3_HARDWARE_QUALIFICATION_REPORT.md](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md).
  - Fixes `TERM-01` live typing via `TerminalInputController` (pure Kotlin IME-safe line draft overlay right at viewport cursor + `Live PTY` raw UTF-8 streaming mode with Bangla composition deferral, `0x7F` DEL, `SubmitDedupeGuard`, safe `Paste` routing) + `Modifier.imePadding()` / `consumeWindowInsets`.
  - Cleans all 4 stale `"in M1"` strings in `AndroidCapabilityProbes.kt` (tested) and stale prose in `FEATURE_CATALOG.md`.
  - Adds multi-API Robolectric checks (`API 29/31/33/35` — `DroidNuxApiCompatTest`) and `docs/testing/M2X_COMPATIBILITY_AND_SIGNING_REPORT.md` (API audit, `zproot`/`PRoot` live re-check, signing readiness).
  - Prepares M3 execution proposal in [docs/architecture/M3_EXECUTION_PLAN.md](docs/architecture/M3_EXECUTION_PLAN.md) (zero M3 code mixed into M2.x PR).
  - Standalone `L0` Android-native Bionic PTY (`app/src/main/cpp/libdroidnux_pty.so`, C11, NDK `29.0.14206865`, CMake `3.31.6`, `-Wl,-z,max-page-size=16384`, `TIOCGPGRP` foreground signal routing), `ProcessSupervisor`, `CommandPolicy`, `LocalRootfsStore`, `AnsiTerminalBuffer`, 5-tab Compose Terminal UI, Diagnostic Schema v2 (`execution` + `summary.txt` + `.txt` SAF export + copy summary), `"1 file"` pluralization fix, zero new permissions or Gradle deps.
  - Evidence: `Android M2 CI` run [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) (`7deef2c`, `25` `:core` + `9` `:app` tests, host `gcc` PTY test PASS, `0x4000` ELF alignment PASS) + Xiaomi `25053RT47C` Schema v2 export (`summary.txt`, `manifest-2.json`, `capabilities-2.json`; `page_size_bytes: 4096`, 3 real PTY sessions spawned, 0 errors, 0 seccomp failures).
  - Open follow-ups: **`TERM-01` (`IN_PROGRESS`)** live-typing visibility (typed text appeared in viewport only after Enter), 4 stale `"in M1"` capability strings, API 29–35 hardware (`QUAL-01`), and `zproot` vs `PRoot` device spike (`ADR-0002`).
  - M2 docs: [M2 implementation](docs/architecture/M2_IMPLEMENTATION.md), [M2 `zproot` vs `PRoot` spike report](docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md), [M2 testing strategy](docs/testing/M2_TESTING_STRATEGY.md), [M2 owner checklist](docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md).

- Product requirements: [docs/PRODUCT_BLUEPRINT.md](docs/PRODUCT_BLUEPRINT.md)
- Feature catalogue: [docs/FEATURE_CATALOG.md](docs/FEATURE_CATALOG.md)
- Milestone plan: [docs/ROADMAP.md](docs/ROADMAP.md)
- Progress tracker: [docs/PROGRESS.md](docs/PROGRESS.md)
- Build, release and diagnostics: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md)
- M1 API compatibility matrix & toolchain pins: [docs/architecture/M1_API_COMPATIBILITY_MATRIX.md](docs/architecture/M1_API_COMPATIBILITY_MATRIX.md)
- M1 implementation architecture: [docs/architecture/M1_IMPLEMENTATION.md](docs/architecture/M1_IMPLEMENTATION.md)
- M1 testing strategy: [docs/testing/M1_TESTING_STRATEGY.md](docs/testing/M1_TESTING_STRATEGY.md)
- M1 owner physical-device checklist: [docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md](docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md)
- M2 execution & terminal kickoff plan: [docs/architecture/M2_EXECUTION_PLAN.md](docs/architecture/M2_EXECUTION_PLAN.md)
- Architecture overview: [docs/architecture/OVERVIEW.md](docs/architecture/OVERVIEW.md)
- Android capability and lifecycle: [docs/architecture/ANDROID_CAPABILITY_STACK.md](docs/architecture/ANDROID_CAPABILITY_STACK.md)
- Linux userspace: [docs/architecture/LINUX_ENVIRONMENT.md](docs/architecture/LINUX_ENVIRONMENT.md)
- Local AI agents: [docs/architecture/LOCAL_AI_AGENTS.md](docs/architecture/LOCAL_AI_AGENTS.md)
- Multi-domain agents and Tool Packs: [docs/architecture/AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md](docs/architecture/AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md)
- M0 research register: [docs/research/M0_RESEARCH_REGISTER.md](docs/research/M0_RESEARCH_REGISTER.md)
- M0 feasibility and risk report: [docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md](docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md)
- M0 owner decision sheet: [docs/research/M0_OWNER_DECISION_SHEET.md](docs/research/M0_OWNER_DECISION_SHEET.md)
- M0 remaining gates and execution plan: [docs/research/M0_REMAINING_GATES.md](docs/research/M0_REMAINING_GATES.md)
- Security threat model: [docs/security/THREAT_MODEL.md](docs/security/THREAT_MODEL.md)
- Physical-device validation: [docs/testing/REAL_DEVICE_VALIDATION.md](docs/testing/REAL_DEVICE_VALIDATION.md)
- M0 device spike runbook: [docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md](docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md)
- Security policy: [SECURITY.md](SECURITY.md)
- Current state: [CURRENT_STATE.md](CURRENT_STATE.md)
- SKB governance boundary: [SKB_KNOWLEDGE_SYNC.md](SKB_KNOWLEDGE_SYNC.md)

## Development approach

Development is milestone-gated and delivered through GitHub Actions/CI. Each milestone produces an APK with source/build provenance and an in-app, user-initiated diagnostic export. The owner tests the exact APK and returns a report; findings drive the next iteration. Local builds are not required in the current phase. A milestone is complete only after its acceptance criteria and owner report pass review. Feature-level progress is maintained in the feature catalogue and progress tracker; implementation claims require linked evidence.

## Platform and implementation direction

Kotlin and Jetpack Compose are the working direction for Android-native UI and platform integration. Rust is a candidate for portable core services where it provides measurable benefit. JNI or UniFFI may bridge Kotlin and Rust after an ADR confirms the boundary. Specialized native libraries may use C/C++ where required. Final choices remain subject to recorded research and accepted ADRs.

## Repository governance

DroidNux follows the owner's SKB repository standards. Human-authored product and architecture documentation is kept separate from machine-generated repository state and CI evidence. See SKB_KNOWLEDGE_SYNC.md.

## Scope boundary

DroidNux does not promise unrestricted background execution, guaranteed process survival, unrestricted boot-time startup, universal NPU access or public network hosting on every Android device. These capabilities depend on Android version, target SDK, permissions, OEM firmware, hardware drivers, thermal/power policy and network environment. The product must expose capability and limitation status honestly.
