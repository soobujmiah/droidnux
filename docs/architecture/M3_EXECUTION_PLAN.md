# M3 Execution Plan — Hardware Runtime Platform (Proposal)

```yaml
status: IMPLEMENTED_UNVERIFIED_OWNER_APPROVED_DECISIONS
date: 2026-12-24
adrs: [ADR-0004, ADR-0013]
target_device: Xiaomi 25053RT47C (Redmi Turbo 4 Pro, Snapdragon 8s Gen 4 / SM8735, Adreno 825, Android 16 / API 36, arm64-v8a)
m3_feature_ids: [HW-01, CPU-01, GPU-01, GPU-02, NPU-01, NPU-02, NPU-03, HW-02, HW-03]
```

> **Gate rule:** Zero M3 source code is included in the M2.x PR. M3 implementation begins on a **separate branch and PR** only after PR #4 (M2.x) is merged and the owner reviews/accepts `TERM-01` live typing.

## 1. Evidence Ladder (`ADR-0013`)

Every hardware backend (`CPU`, `GPU`, `NPU/DSP`) reports a distinct evidence tier — **never collapsing detection into qualification**:
1. `DISCOVERED` — hardware/API/driver metadata observed (NOT usable compute).
2. `INITIALIZED` — runtime backend initializes cleanly and cleans up without leaking memory/handles.
3. `CORRECT_EXECUTION` — reference workload output verified within defined numerical tolerance (e.g., deterministic matmul / vector reduction / conv sanity check).
4. `SUSTAINED_STABILITY` — repeated iterations + cancellation + thermal/memory monitoring pass without crash/leak.
5. `RELEASE_QUALIFIED` — owner-verified on named device/build/API/driver combination.

## 2. Workstream Breakdown

| Sub-phase | Feature IDs | Scope & Key Contracts (`:core` + `:app` + optional native C/C++) |
|---|---|---|
| **M3.1** Hardware Capability Detection | `HW-01`, `NPU-01` | Pure-JVM `HardwareCapabilitySnapshot` (`CpuTopology`, `GraphicsApiInfo`, `GpuComputeInfo`, `NpuDiscoveryInfo`, `MemoryBudget`) + Android probes: `/proc/cpuinfo` & `Build.SUPPORTED_ABIS`, `Runtime.availableProcessors()`, `ActivityManager.MemoryInfo`, EGL/GLES version & extensions, **Vulkan 1.x** instance/physical-device/compute-queue discovery via NDK (`libvulkan.so` `dlopen`, **zero mandatory dependency**), **read-only** NPU/DSP discovery (Hexagon/QNN/LiteRT presence — never claiming access from SoC marketing name). |
| **M3.2** CPU Runtime Backend | `CPU-01` | Reliable mandatory baseline & fallback (`ComputeBackend` interface): deterministic float32 tensor/matrix/vector kernel suite (pure Kotlin + optional C11 NEON/FP16-safe native kernel behind JNI/NDK with `-Wl,-z,max-page-size=16384`), configurable thread cap respecting thermal status, cancellation, memory budget, and exact error codes. |
| **M3.3** GPU Runtime Backend | `GPU-01`, `GPU-02` | **Strictly separates graphics rendering capability from GPU compute capability.** Optional Vulkan compute probe + minimal buffer/shader execution backend (only when `VK_QUEUE_COMPUTE_BIT` + buffer allocation + test dispatch succeed), explicit fence/memory lifecycle & teardown, automatic observable CPU fallback on failure, zero Adreno-825-only hardcoding. |
| **M3.4** NPU / DSP Backend Boundary | `NPU-01`, `NPU-02`, `NPU-03` | `NpuRuntimeAdapter` contract enforcing `ADR-0004` (**NNAPI is NOT default** — deprecated Android 15). Checks LiteRT/QNN SDK availability, licensing, and device access cleanly; reports honestly `UNAVAILABLE` / `NOT_CONFIGURED` / `NOT_QUALIFIED` when proprietary QNN SDK or signed Hexagon libs are not bundled. Full observable fallback & recovery tests. |
| **M3.5** Unified Runtime Broker | `HW-02` | Capability- and qualification-driven `RuntimeBroker`: scores eligible backends strictly from `evidenceTier`, precision/op support, memory headroom, thermal state, and user preference — **never hardcoded by SoC marketing name**. Deterministic fallback chain (`NPU -> GPU -> CPU`) with auditable `SelectionReason` + `FallbackReason`. |
| **M3.6** Diagnostics & Observability | `HW-01`, `HW-02` | Diagnostic **Schema v3** optional `hardware_runtime` section + plain-text `summary.txt` lines: detected hardware, backend availability vs qualification tier, init/exec status, selection/fallback reasons, errors, thermal/RAM snapshots. Zero PII/serials logged. |
| **M3.7** Reproducible Benchmark Suite | `HW-03` (`QUAL-02` prep) | Fixed deterministic workloads (vector dot/axpy, small/medium GEMM, repeated-exec stability, cancellation latency, fallback overhead) recording warmup, median/p95 ms, GFLOP/s, RSS delta, thermal status before/after, build commit, and API/driver metadata. |
| **M3.8** Compose UI Integration | `HW-01`–`03` | Add `Hardware` / `Runtime` view (inside `Capabilities` or dedicated route preserving clean navigation): clear visual badges separating **Detected** vs **Qualified**, CPU/GPU/NPU backend cards, Graphics vs Compute split, one-tap reproducible benchmark runner, fallback trace, and EN/BN strings. |

## 3. Open Dependencies & Decisions Needed Before M3 Code Starts

1. **Vulkan compute shader compilation:** Confirm whether to precompile a tiny SPIR-V kernel offline or bundle a verified zero-dep C/SPIR-V asset (avoids pulling `shaderc` / huge APK bloat!).
2. **Qualcomm QNN / LiteRT licensing & binary size:** Decide whether M3 keeps `NpuRuntimeAdapter` unbundled/honestly unavailable (with full discovery/fallback harness) until M4 model selection identifies exact LiteRT/QNN operator requirements (`ADR-0004` + `ADR-0005`).
3. **Device validation:** Physical-device execution on Xiaomi `25053RT47C` (Adreno 825, Hexagon NPU, Android 16) is required before promoting any GPU/NPU backend beyond `DISCOVERED`/`INITIALIZED` to `VERIFIED`.

## 4. Non-Goals for M3

- No M4 local LLM/vision/audio model downloads or inference weights.
- No M5 background services, boot restore, or cron scheduler.
- No M6 Git/package manager, M7 hosting, or M8 production signing overhaul.
- No NNAPI-default backend and no Termux/PRoot/root dependency.
