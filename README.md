# DroidNux

**DroidNux** is an independent, native Android personal-computing and automation platform. It is designed to provide a persistent, extensible, on-device computing environment with its own terminal, runtime services, hardware acceleration backends, local AI capabilities, workspace, scheduler, and optional integrations with external systems such as Ternux.

DroidNux is an Android application and user-space platform. It is **not** a replacement Android operating system, does not require root, and must not depend on Termux or PRoot for its core operation.

## Product direction

DroidNux aims to make an Android device behave like a capable personal workstation:

- Native Android application and polished, responsive user experience.
- Independent local runtime and process-management foundation.
- Integrated terminal and developer workspace.
- Hardware-aware CPU, GPU, and NPU execution backends.
- Local AI/model runtime and multimodal capabilities.
- Persistent, user-controlled automation and scheduled jobs.
- Background services with transparent lifecycle and resource controls.
- Local hosting and networking capabilities, subject to Android and network constraints.
- Repository, package, and software management.
- Optional, explicitly configured interoperability with Ternux and other systems.

## Product invariants

1. **Native-first:** core operation must not require Termux, PRoot, root, or another terminal application.
2. **Independent:** DroidNux has its own lifecycle, runtime, storage boundaries, release process, and failure handling.
3. **Hardware-aware:** CPU, GPU, and NPU are separate capability backends selected only after runtime capability checks and validation.
4. **Evidence-based:** planned, implemented, tested, and device-qualified capabilities are distinct states.
5. **User-controlled persistence:** startup, background operation, scheduling, networking, and resource-intensive services require clear controls and status visibility.
6. **Android-compliant:** background execution, boot restoration, foreground services, permissions, battery policies, and OEM restrictions must follow platform rules.
7. **Offline-capable:** core workspace and local execution should work without network access where technically possible.
8. **Secure by default:** least privilege, sandboxing, explicit network exposure, secret isolation, and auditable actions.
9. **Optional interoperability:** Ternux integration is an adapter, never a core dependency.
10. **Documented delivery:** every milestone has acceptance criteria, test evidence, known limitations, and updated project records.

## Current status

DroidNux is in **product definition and architecture planning**. No runtime, hardware backend, or production feature is claimed as implemented or device-qualified.

- Product requirements and long-term roadmap: [docs/PRODUCT_BLUEPRINT.md](docs/PRODUCT_BLUEPRINT.md)
- Complete feature catalogue: [docs/FEATURE_CATALOG.md](docs/FEATURE_CATALOG.md)
- Milestone plan: [docs/ROADMAP.md](docs/ROADMAP.md)
- Live progress tracker: [docs/PROGRESS.md](docs/PROGRESS.md)
- Architecture overview: [docs/architecture/OVERVIEW.md](docs/architecture/OVERVIEW.md)
- Android lifecycle and automation: [docs/architecture/ANDROID_LIFECYCLE_AND_AUTOMATION.md](docs/architecture/ANDROID_LIFECYCLE_AND_AUTOMATION.md)
- Decisions and open questions: [docs/architecture/decisions/README.md](docs/architecture/decisions/README.md)
- Agent working contract: [AI_ASSISTANT.md](AI_ASSISTANT.md)
- Current verified state: [CURRENT_STATE.md](CURRENT_STATE.md)

## Development approach

Development is milestone-gated, not a stream of arbitrary micro-phases. Each milestone must pass its exit criteria before the next milestone is declared ready. Feature-level progress is maintained in the feature catalogue and progress tracker; implementation claims require linked evidence.

## Platform and implementation direction

The working architecture direction is Kotlin and Jetpack Compose for Android-native UI and platform integration, with Rust considered for portable systems/core components where it provides a measurable benefit. JNI or UniFFI may bridge Kotlin and Rust after an ADR confirms the boundary. Specialized native libraries may use C/C++ where required by upstream runtimes. Final choices remain subject to recorded research and accepted ADRs.

## Repository governance

DroidNux follows the owner's SKB repository standards. Human-authored product and architecture documentation is kept separate from machine-generated repository state and CI evidence. See [SKB_KNOWLEDGE_SYNC.md](SKB_KNOWLEDGE_SYNC.md).

## Scope boundary

DroidNux does not promise unrestricted background execution, guaranteed process survival, unrestricted boot-time startup, universal NPU access, or public network hosting on every Android device. These capabilities depend on Android version, target SDK, permissions, OEM firmware, hardware drivers, thermal/power policy, and network environment. The product must expose capability and limitation status honestly.

## Expanded architecture documentation

- Android capabilities, Shizuku, Accessibility and background lifecycle: [ANDROID_CAPABILITY_STACK.md](docs/architecture/ANDROID_CAPABILITY_STACK.md)
- Independent Linux userspace environment: [LINUX_ENVIRONMENT.md](docs/architecture/LINUX_ENVIRONMENT.md)
- Local AI agents and tool authority: [LOCAL_AI_AGENTS.md](docs/architecture/LOCAL_AI_AGENTS.md)
- M0 research register: [M0_RESEARCH_REGISTER.md](docs/research/M0_RESEARCH_REGISTER.md)
- Physical-device qualification plan: [REAL_DEVICE_VALIDATION.md](docs/testing/REAL_DEVICE_VALIDATION.md)
- Security and privacy policy: [SECURITY.md](SECURITY.md)
- Canonical repository manifest/classification: [PROJECT_MANIFEST.yaml](PROJECT_MANIFEST.yaml), [PROJECT_CLASSIFICATION.yaml](PROJECT_CLASSIFICATION.yaml)

## LAI runtime reuse

DroidNux reuses LAI as its canonical local-AI runtime rather than maintaining a second inference engine or model store. See [cross-project ownership](docs/architecture/CROSS_PROJECT_OWNERSHIP.md), [LAI runtime integration](docs/architecture/LAI_RUNTIME_INTEGRATION.md), and the [LAI reuse audit](docs/research/LAI_DROIDNUX_REUSE_AUDIT.md).
