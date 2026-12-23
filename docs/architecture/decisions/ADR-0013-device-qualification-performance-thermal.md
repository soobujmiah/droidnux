# ADR-0013: Device Qualification, Performance and Thermal Acceptance

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / ai-ml

## Context

Android device capabilities vary by SoC, GPU, NPU, drivers, firmware, Android API level, target SDK, memory and thermal policy. Hardware discovery or successful initialization does not prove correct or sustained execution.

## Decision

Use an evidence ladder for every device/backend combination: discovered, initialized, correct execution, sustained stability and release-qualified. Maintain a qualification matrix keyed by device model, build fingerprint, Android/API level, provider/driver version, runtime version, model/workload and test date.

Measure correctness, latency, throughput, memory, energy where measurable, thermal behavior, cancellation, recovery and fallback. Publish only the support tier demonstrated by evidence. Reference-device results must not be generalized to all Android devices.

## Alternatives considered

- Qualify by SoC marketing specification: rejected because drivers and access paths differ.
- Treat initialization as successful compute: rejected because it does not prove output correctness or sustained behavior.
- Publish one universal performance number: rejected because workloads and thermal conditions vary.

## Rationale

Evidence-based qualification makes hardware claims reproducible and exposes unsupported paths honestly.

## Trade-offs

Qualification requires physical devices, repeatable workloads and ongoing maintenance. Some hardware features remain experimental or unsupported.

## Consequences

Create benchmark harnesses, fixed correctness datasets, thermal/soak tests, device metadata capture, regression thresholds and per-backend fallback policy.

## Acceptance criteria

- Every support claim identifies device/build/API/provider/runtime scope.
- Correctness is tested against a reference result.
- Sustained thermal and resource behavior is measured.
- Cancellation and fallback are tested.
- Graphics support, GPU compute and NPU inference are qualified independently.

## Evidence

- https://developer.android.com/topic/performance/power
- https://developer.android.com/ndk/guides/neuralnetworks
- https://developer.android.com/ndk/guides/vulkan



## Owner acceptance

- Accepted by repository owner on 2026-12-24.
- The documented architecture baseline and constraints are approved for implementation planning.
- Physical-device qualification, security testing, licensing review and release acceptance criteria remain mandatory.
