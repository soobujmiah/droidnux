# DroidNux Product Blueprint

## Vision
DroidNux is an independent Android-native personal computing and automation platform. It combines a native control surface, app-owned execution environment, terminal, hardware-aware runtimes, local AI, scheduled automation, developer workspace, package management, and optional hosting/integrations.

## Original futuristic experience

The current transformation retains the design-first M2 slice—an original graphite/teal visual language, centralized tokens, a responsive Command Center, a real-state assistant core, shared subsystem headers and an honestly captured system snapshot—and adds the owner-selected **`x3_x7_owner`** increment. X3–X6 Xeno source work uses real `MainUiState`; source CI passed at `4e6a76b`, while emulator/physical-device visual, gesture and accessibility qualification remain pending, and X7 owner acceptance follows that evidence. Historical CI at `941ca8e` remains separate from the Xeno source evidence. Graphics state is captured rather than inferring Vulkan compute capability, and voice, tool, sensor or telemetry state is never fabricated. The interface must feel like an intelligent onboard system without copying movie interfaces or sacrificing usability, privacy, offline operation or accessibility. Voice, wake-word, STT/TTS and sound effects remain design contracts only until separately implemented and verified; later application-wide requirements remain pending, not rejected. See [DroidNux Design System](architecture/DROIDNUX_DESIGN_SYSTEM.md), [Assistant, Navigation, Voice & Sound Experience](architecture/ASSISTANT_EXPERIENCE.md) and [Extraterrestrial UI/UX](architecture/EXTRATERRESTRIAL_UI_UX.md).

## Product boundaries
- Primary deliverable: installable Android application.
- Primary repository type: android-app; secondary capability: ai-ml.
- Core operation must not require Termux, PRoot, root access, or Ternux.
- Android remains the host operating system. DroidNux is a user-space platform, not a replacement OS.
- Ternux interoperability is optional and must use a versioned adapter.
- Reference validation target: Redmi Turbo 4 Pro, Snapdragon 8s Gen 4, Adreno 825, Android 16. This is not a universal compatibility claim.

## Core principles
1. Native Android APIs first; Kotlin/Jetpack Compose for platform integration and UI.
2. Rust is a candidate for portable core services where safety or measured performance justifies FFI.
3. CPU, GPU and NPU are separate backends behind a capability-aware runtime broker.
4. Hardware presence is not proof of usable acceleration; correctness and sustained qualification are separate gates.
5. Every persistent process has an owner, lifecycle policy, resource budget, health state, logs and stop control.
6. Background work and boot restoration remain subject to Android and OEM policies.
7. Offline-first local operation is preferred.
8. Network exposure is off by default and requires explicit user authorization.
9. Security, privacy, accessibility, localization and recovery are product requirements.
10. No feature is complete without acceptance criteria and relevant test evidence.

## Capability domains
### Native application
Dashboard, navigation, responsive design, themes, accessibility, Bangla/English localization, onboarding, permission center, service status and diagnostics.

### Independent runtime and terminal
App-owned workspace, process supervisor, PTY terminal, shell/command environment, session manager, environment configuration and controlled task execution. A terminal UI is not itself a complete Linux distribution; the userspace scope requires research and an ADR.

### Hardware execution
- CPU: native execution, multi-threading, SIMD where available, memory and thermal-aware scheduling.
- GPU: supported Android compute APIs and drivers; Vulkan is an investigation target, not a guaranteed capability.
- NPU: Qualcomm QNN/QAIRT or other supported vendor interfaces, subject to OEM access and driver availability.
- Runtime broker: discovery, capability matching, workload routing, fallback, telemetry and qualification state.

### Local AI
Model catalogue, import/download, integrity checks, inference sessions, text, embeddings, reranking, vision, OCR, speech, audio and image generation where models and device resources permit. Model licensing and provenance are mandatory.

### Automation and scheduler
Cron-like UI, one-shot and periodic schedules, event triggers, constraints, dependency chains, retries, run history, notifications, cancellation, quotas and permissioned actions. Android scheduling APIs implement the abstraction; a permanently running Unix cron daemon is not assumed.

### Background services
Service registry, lifecycle supervisor, foreground-service integration, boot restoration, health checks, bounded recovery, notifications and battery/thermal awareness.

### Developer workspace
Git clone/fetch/pull, branch and diff views, credential-safe authentication, build/test task execution and project workspace management.

### Package and software management
Trusted package metadata, source registry, dependency resolution, installation/removal, updates, rollback, provenance and permissions.

### Hosting and networking
Local HTTP/API hosting, development preview, authenticated LAN access, SSH/SFTP or equivalent, TLS and explicit bind-address controls. Public hosting is optional and depends on network/carrier constraints.

### Integration and extensibility
Versioned APIs, event bus, permissioned extensions, optional MCP adapters and optional Ternux integration.

### Operations
Structured redacted diagnostics, resource monitoring, backup/restore, migration, signed updates, rollback and integrity checks.

## Non-goals and limits
- Replacing Android or becoming a bootloader/system image.
- Root-only behavior as a core requirement.
- Guaranteeing that Android never kills the process.
- Circumventing OEM battery policies or permission boundaries.
- Universal GPU/NPU compatibility.
- Public network exposure by default.
- Bundling proprietary SDKs, firmware, model weights or licensed assets without rights.

## Quality attributes
Performance: responsive UI, bounded startup, memory limits, thermal-aware scheduling and reproducible benchmarks.
Reliability: durable job state, crash-safe metadata, retry policies, upgrade/rollback and restore drills.
Security: least privilege, sandboxing, authenticated local APIs, secret isolation and supply-chain provenance.
Privacy: local-first defaults, transparent data flows, minimal telemetry, log redaction and retention controls.
Usability: polished native interactions, clear service state, accessible controls and consistent localization.
Portability: capability matrix by Android API, SoC, driver and OEM firmware.

## Definition of done
Acceptance criteria pass; relevant tests pass; device evidence is recorded for hardware/platform behavior; security and permissions are reviewed; documentation and progress are updated; limitations are stated; CI and deterministic state sync are verified.

## Release philosophy
Milestones are long-lived product gates. Experimental backends may be labeled experimental but cannot be represented as stable. A milestone closes only after exit criteria, regression tests, documentation and owner review pass.

## Extended Android and Linux capability model

DroidNux will evaluate public Android APIs, special app access and optional Shizuku integration through a centralized capability broker. Accessibility is reserved for transparent, user-directed assistive workflows and cannot be used as a process-persistence workaround. Persistent notifications are a status/control surface, not a process lock. Background execution uses Android's scheduling and foreground-service mechanisms within OS and OEM limits.

The Linux environment is an app-owned Linux-compatible userspace sharing the Android kernel. It is not a replacement OS, full privileged container or Android root environment. The execution engine remains open pending physical-device comparison. No Termux application or Termux filesystem is a core dependency.

Local AI agents may orchestrate approved computing, development, rendering, hosting and automation tools. Tool authority is separate from model output and enforced through typed capabilities, user consent, risk classes, audit and cancellation. See the architecture documents for detailed requirements.

## Multi-domain AI agents and developer environment

DroidNux includes one local AI agent platform with two first-class tool domains: Android Native and DroidNux Workstation. Agents may combine approved Android capabilities with Linux userspace, terminal, package, filesystem, Git, build, service, hosting and compute tools in a bounded workflow. Android and Workstation permissions remain independent and are enforced by a central typed tool/permission broker.

The native app supports built-in agents, user-defined agent profiles and signed/versioned agent or Tool Packs. Extensions require declared schemas, capabilities, licences, compatibility, integrity and sandbox policy. Arbitrary APK/Dex/native code is not loaded into the host process; Android package installation remains user-mediated.

The developer environment targets a broad, distribution-aware toolchain: shells and base utilities; zlib/OpenSSL/ncurses/readline/libffi/SQLite libraries; Git/OpenSSH/curl; Clang/LLVM/CMake/Ninja/Make/pkg-config; and language runtimes such as Python, Node.js, Java/Kotlin, Rust, Go and PHP where supported. Compatibility is qualified per distribution, architecture and runtime. Android Bionic and Linux glibc/musl are not assumed interchangeable.

CPU/GPU/NPU may accelerate local inference and other qualified workloads. NPU use is conditional on actual model/operator support and physical-device qualification; it does not grant extra tool authority. See [Multi-Domain AI Agents, Tool Calling and Extensions](architecture/AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md).
