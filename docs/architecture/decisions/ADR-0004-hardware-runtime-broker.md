# ADR-0004: Capability-Aware CPU GPU NPU Runtime Broker

- Date: 2026-12-24
- Status: accepted
- Type: ai-ml

## Context

DroidNux must use CPU, GPU and NPU for appropriate local computing workloads. Android hardware presence does not guarantee a usable compute API or accessible driver. The reference device is a Redmi Turbo 4 Pro with Snapdragon 8s Gen 4 / SM8735 and Adreno 825, but no DroidNux backend has been run or qualified on it.

## Decision

Use separate CPU, GPU and NPU provider interfaces behind a capability-aware broker. Each provider declares supported operations, data types, precision, memory, concurrency, driver/API version and evidence state. Broker selection uses qualified capabilities, not marketing names.

CPU is the required baseline/fallback. GPU graphics and GPU compute are separate capabilities. NPU remains optional until a real model/operator path is proven on a named device.

NNAPI must not be the only future inference path: Android deprecated the NNAPI NDK API in Android 15. Evaluate modern LiteRT CPU/GPU paths and Qualcomm AI Engine Direct (QNN) only after SDK compatibility, licensing and device access are confirmed. The Snapdragon 8s Gen 4 product specification advertises a Hexagon NPU, but that is not proof of third-party app access or support for a particular model.

## Alternatives considered

- Single universal accelerator backend: rejected because APIs and execution semantics differ.
- Assume GPU/NPU availability from SoC: rejected because graphics, compute and vendor access are separate.
- Hard-coded single-device path: rejected because it cannot scale to other Android devices.
- NNAPI-only inference architecture: rejected because NNAPI is deprecated from Android 15.

## Rationale

Independent adapters permit CPU fallback, per-device qualification and safe provider replacement. The broker can expose unsupported hardware honestly instead of claiming acceleration from provider discovery alone.

## Trade-offs

Backend matrix and test maintenance are substantial; some models remain CPU-only. Vendor SDKs may have licensing, distribution, binary-size and compatibility constraints.

## Consequences

Measure correctness, actual backend placement, latency, throughput, memory, thermal stability, cancellation and fallback on physical devices. Record device model/build, API level, runtime, driver, model digest, precision and test workload.

For SM8735, investigate QNN/AI Engine Direct and LiteRT only after confirming exact SDK/model/operator support. Do not mark the NPU VERIFIED from SoC specifications, library presence or delegate initialization.

## Evidence

- https://www.qualcomm.com/smartphones/products/8-series/snapdragon-8s-gen-4-mobile-platform
- https://www.qualcomm.com/developer/software/qualcomm-ai-engine-direct-sdk
- https://developer.android.com/ndk/guides/neuralnetworks/migration-guide
- https://developers.google.com/edge/litert/android/npu/qualcomm
- https://developers.googleblog.com/en/smaller-apps-and-faster-gpu-inference-with-litert-in-google-play-services/
- https://developer.android.com/ndk/guides/graphics
- https://developer.android.com/ndk/guides/vulkan



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
