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
- **M1 — Native platform foundation:** **IMPLEMENTED — AWAITING OWNER PHYSICAL-DEVICE ACCEPTANCE** (Kotlin/Compose app shell, `:core` domain library, app-owned workspace + SAF, WorkManager lifecycle task, separated Android Native vs. Workstation capability broker, privacy-preserving schema v1 diagnostic export, EN/BN localization, and GitHub Actions CI APK pipeline).
  - Verified M1 CI build: workflow `Android M1 CI`, run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) on commit `a1c0b7e` (`:core:test` 18/18, `:app:testDebugUnitTest` 8/8, `:app:lintDebug` 0 errors / 17 warnings, `:app:compileDebugAndroidTestKotlin` passed, debug APK `droidnux-m1-debug.apk` SHA-256 `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`, R8 unsigned release APK `app-release-unsigned.apk` SHA-256 `89c46612d8726121e6039874cb441a022aa1b6783bbff722782f85bb61d3bd3e`).
  - No physical-device acceptance is claimed yet. All M2–M8 capabilities (Linux userspace, terminal, CPU/GPU/NPU compute, local AI, cron automation, developer ecosystem, hosting) remain `NOT_STARTED`.

- Product requirements: [docs/PRODUCT_BLUEPRINT.md](docs/PRODUCT_BLUEPRINT.md)
- Feature catalogue: [docs/FEATURE_CATALOG.md](docs/FEATURE_CATALOG.md)
- Milestone plan: [docs/ROADMAP.md](docs/ROADMAP.md)
- Progress tracker: [docs/PROGRESS.md](docs/PROGRESS.md)
- Build, release and diagnostics: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md)
- M1 API compatibility matrix & toolchain pins: [docs/architecture/M1_API_COMPATIBILITY_MATRIX.md](docs/architecture/M1_API_COMPATIBILITY_MATRIX.md)
- M1 implementation architecture: [docs/architecture/M1_IMPLEMENTATION.md](docs/architecture/M1_IMPLEMENTATION.md)
- M1 testing strategy: [docs/testing/M1_TESTING_STRATEGY.md](docs/testing/M1_TESTING_STRATEGY.md)
- M1 owner physical-device checklist: [docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md](docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md)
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
