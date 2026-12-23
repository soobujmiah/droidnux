# DroidNux Architecture Overview

## Logical layers
1. Native UX: dashboard, terminal, models, jobs and workspace.
2. Android application services: settings, permissions, notifications and lifecycle integration.
3. Platform control: scheduler, service supervisor and resource policy.
4. DroidNux core: IPC, event bus, storage, policy and local management API.
5. Execution: process/PTY, job runner, package and workspace services.
6. Runtime broker: capability discovery, routing, fallback and telemetry.
7. Independent CPU, GPU and NPU backends.
8. Optional engines: local AI, media, hosting and extensions.

This is a logical view, not a finalized module graph. Module boundaries and IPC choices require ADRs.

## Technology direction
- Kotlin and Jetpack Compose: native UI, Android lifecycle, permissions, notifications and platform APIs.
- Rust: candidate for portable core services and performance-sensitive shared logic where FFI is justified.
- JNI or UniFFI: bridge candidates; select after prototype and ADR.
- C/C++: specialized upstream/native engines where required.
- SQLite: structured metadata and durable job state; filesystem for workspace/model artefacts with quotas and integrity metadata.
- Gradle and Cargo: reproducible build pipeline with pinned toolchains and dependency provenance.

## Hardware runtime broker
Each backend reports provider/version, API level, driver, supported operations/data types, memory limits, concurrency, precision modes, restrictions and qualification state.

Broker sequence: discover provider; verify permission and compatibility; match workload; select a qualified backend; execute with resource bounds and cancellation; validate results where possible; apply explicit fallback and record telemetry.

Hardware presence is not proof of usable acceleration. GPU graphics is not proof of GPU compute. NPU discovery is not proof of NPU execution. A successful inference is not proof of sustained correctness.

## Independence
Core app modules must not require Termux or PRoot. Ternux integration is an optional adapter. It may be absent, disconnected, incompatible or removed without impairing native terminal, runtimes, scheduler or workspace.

## Security boundaries
Android app sandbox is the default boundary. Native code does not bypass Android permissions. Local APIs authenticate callers and bind to loopback by default. Extensions receive declared capabilities. Secrets are excluded from logs and ordinary exports. Model/package/plugin inputs are untrusted until integrity and provenance checks pass.

## Open decisions
See decisions/README.md. No unresolved choice is accepted merely because it appears in this overview.

## Android capability and privilege architecture

The Android capability broker combines public SDK adapters, user-granted special access, optional Shizuku integration and optional OEM providers. Every operation is typed, permission-checked at execution time, risk-classified, cancellable and auditable. Shizuku shell identity is not root; a privileged provider being available does not imply every operation is permitted. See ANDROID_CAPABILITY_STACK.md.

Accessibility is an optional, disclosed, user-directed assistive/UI automation adapter. It is not a general privilege escalation or process-persistence mechanism. Persistent notifications expose truthful service state and controls; they do not lock a process in memory.

## Linux userspace

DroidNux owns its rootfs, process, PTY, package and session lifecycle. Core execution must not depend on the Termux app or Termux filesystem. The engine is pluggable and remains an M0 decision: native Bionic tools, embedded PRoot-compatible engine, alternative syscall translation and VM approaches must be compared. A Linux rootfs is not a second Android OS, a real root identity or automatically a secure container. See LINUX_ENVIRONMENT.md.

## Local AI agent authority

Local models and agents use a separate tool registry and permission broker. Model output never grants authority. Tools are typed and allow-listed; destructive, sensitive, external and public-network operations require policy-defined confirmation. Shizuku and Accessibility are separate adapters and never expose unrestricted authority to agents. See LOCAL_AI_AGENTS.md.

## Physical-device evidence

Platform lifecycle, Linux execution, graphics, compute, AI performance and thermal claims require named physical-device evidence. See ../testing/REAL_DEVICE_VALIDATION.md. Reference-device qualification is not universal device support.

## LAI relationship and runtime reuse

LAI is the canonical local-AI runtime source: model catalogue/lifecycle, llama.cpp/JNI inference, backend descriptors, inference scheduler, AI-specific provider routing and accelerator evidence. DroidNux consumes a versioned LAI runtime artifact and owns the workstation host: Linux userspace, terminal, project workspace, process/job orchestration, package management and hosting.

DroidNux must not duplicate LAI's model registry, GGUF downloader/verifier, inference engine, inference scheduler or backend qualification. It must not require the LAI application to be installed. The preferred distribution is an embedded, versioned Android library; optional companion IPC is secondary. See CROSS_PROJECT_OWNERSHIP.md and LAI_RUNTIME_INTEGRATION.md.
