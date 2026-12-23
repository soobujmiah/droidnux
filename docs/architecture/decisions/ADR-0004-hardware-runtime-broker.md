# ADR-0004: Capability-Aware CPU GPU NPU Runtime Broker

- **Date:** 2026-12-24
- **Status:** proposed
- **Type:** ai-ml

## Context

DroidNux must use CPU, GPU and NPU for appropriate local computing workloads. Android hardware presence does not guarantee a usable compute API or accessible driver.

## Decision

Propose separate CPU, GPU and NPU provider interfaces behind a capability-aware broker. Each provider declares supported operations, data types, precision, memory, concurrency, driver/API version and evidence state. Broker selection uses qualified capabilities, not marketing names.

## Alternatives considered

- Single universal accelerator backend: rejected because APIs and execution semantics differ.
- Assume GPU/NPU availability from SoC: rejected because graphics, compute and vendor access are separate.
- Hard-coded single-device path: rejected because it cannot scale to other Android devices.

## Rationale

Independent adapters permit CPU fallback, per-device qualification and safe provider replacement.

## Trade-offs

Backend matrix and test maintenance are substantial; some models remain CPU-only.

## Consequences

Measure correctness, placement, latency, throughput, memory, thermal stability, cancellation and fallback on physical devices.

## Evidence

- https://developer.android.com/ndk/guides/neuralnetworks
- https://developer.android.com/ndk/guides/graphics
- https://developer.android.com/ndk/guides/vulkan

Owner acceptance is required.
