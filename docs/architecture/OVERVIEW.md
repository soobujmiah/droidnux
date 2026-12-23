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
