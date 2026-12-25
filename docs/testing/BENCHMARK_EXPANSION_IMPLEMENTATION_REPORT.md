# Benchmark Expansion — Implementation Report (`0.5.2-m4`)

Branch `arena/1ffeff70-droidnux` (PR #13), based on `main` `833b09f` (`0.5.1-m4`). Covers the
"Advanced Hardware & Compute Benchmark Expansion" spec plus the owner-reported Bangla/English answer
defect. It states what is implemented, what is actually measured, what is deliberately unsupported, and
what remains.

## 0. Corrections in `0.5.3-m4` (read this first)

Reading the owner's second diagnostic export invalidated the GPU rows in this report. The kernel
arithmetic (`x * 3 + 7`) was correct; the defect was the launch geometry:

1. `runtime_vulkan.c` compared `maxComputeWorkGroupCount[0]` (65535) with the element count and
   dispatched one workgroup per element (`LocalSize = 1`), so every workload above 65535 elements was
   rejected as "limits insufficient" and fell back to the CPU, and smaller sizes were dispatch-bound.
   Fixed by `vk_dispatch.{c,h}`: `LocalSize = 64` in the kernel, grid = `ceil(elements / 64)`, and a
   rejection now reports elements, LocalSize and both device limits.
2. `scripts/generate_spirv_kernel.py` is now the single source of the asset: CI validates the module
   with the Khronos `spirv-val` (Vulkan 1.0) and fails if the checked-in `.spv` drifts from the
   generator.

Behaviour change for the suite: a GPU rejection or CPU fallback is reported as `UNSUPPORTED` with the
backend's reason (never `FAILED`), a new `gpu_supported_vector_cap` row records the largest configured
size that actually dispatched, and `ai_answer_language_bangla` produces Bangla answer evidence on
every run. See [`evidence/0.5.3-m4-2026-12-23`](evidence/0.5.3-m4-2026-12-23/README.md).

## 1. Changed components

| File | Change |
|---|---|
| `core/hardware/BenchmarkStatistics.kt` *(new)* | `LatencyStatistics`, nearest-rank percentile (M3-compatible), mean/stddev/CV, throughput from median, timing-loop overhead, unit-aware formatting |
| `core/hardware/BenchmarkModels.kt` *(new)* | `BenchmarkStatus` (VERIFIED/PASSED/FAILED/UNSUPPORTED/UNAVAILABLE/NOT_TESTED), `BenchmarkCategory` (8 separate), metric families, case result, environment metadata, category summary, comparison, `ExtendedBenchmarkReport` (`schema_version = 1`), `BenchmarkScoring` with the documented no-composite-score policy |
| `core/hardware/ExtendedBenchmarkSuite.kt` *(new)* | ~30-case suite across CPU / memory / storage / GPU compute / GPU graphics / AI / thermal / reliability; cancellation polling in every loop; RAM pre-flight; thermal gate; bounded allocations; temp-file cleanup; `LlmTimingProbe` for real tok/s + TTFT |
| `core/ai/AssistantPrompt.kt` *(new)* | Purpose prompt (EN/BN), script detection, strict-retry directive, Bangla sampling clamp, `AnswerQualityGuard` |
| `core/ai/GpuOffloadGuard.kt` *(new)* | `GpuGuard` crash latch (`IN_FLIGHT` marker, healthy clear, failure latch, explicit reset) + `GpuLatchCodec` |
| `app/di/AppContainer.kt` | `gpuOffloadGuard` + `FileGpuLatchStore` in `noBackupFilesDir` |
| `app/ui/DroidNuxViewModel.kt` | Language-aware prompt + single quality-driven retry; extended benchmark presets/progress/cancel; environment builder; `refreshGpuOffloadState()` |
| `app/ui/screens/RuntimeScreen.kt` | Expanded benchmark section: preset chips, progress, per-category summaries, per-case cards, scoring policy |
| `app/ui/screens/AiPlatformScreen.kt` | GPU row driven by the real latch state; prompt field explains append semantics; answer-language note |
| `app/src/main/res/values{,-bn}/strings.xml` | +7 strings each (parity 316:316) |
| `app/build.gradle.kts` | `0.5.2-m4` / `versionCode 11` |
| Tests | `BenchmarkStatisticsTest` (11), `ExtendedBenchmarkSuiteTest` (14), `AssistantPromptTest` (14), `GpuOffloadGuardTest` (7) |

**Untouched:** `RuntimeBenchmarkSuite`, `RuntimeBroker`, `CpuComputeBackend`, `VulkanGpuComputeBackend`,
`NpuRuntimeAdapter`, all C11/JNI native sources, diagnostic Schema v5 (v4 at the time of writing), existing UI test tags.

## 2. Coverage per spec section

| § | Requirement | Implemented | Status |
|---|---|---|---|
| 1 | GPU FP16/FP32/INT8, vector, GEMM 32–1024, bandwidth, transfer, dispatch | Integer vector at 4 K/64 K/256 K/1 M, 32-dispatch overhead, 1 MiB round-trip; GEMM/FP16/INT8 → `UNSUPPORTED` with reason | **Partial — honest** |
| 2 | Vulkan qualification (SPIR-V, sync, timestamps, device loss, reference) | Probe + bit-exact validation retained; timestamps and pipeline split `NOT_TESTED` | **Partial — documented** |
| 3 | 1/5/10 min sustained, burst vs sustained, throttling, memory pressure | Sustained loop with 1 s windows, first/last quartile ratio, throttle flag, SEVERE+ abort; power sensor reported unavailable | **Implemented (no power sensor)** |
| 4 | CPU single/multi int, FP32/FP64, SIMD, GEMM, thread overhead, scaling | Single-thread int, FP32 dot, FP64 dot (JVM), GEMM 32/64/128 (+256/512/1024 opt-in), 2–4 thread scaling, measurement overhead; SIMD `UNSUPPORTED` | **Implemented** |
| 5 | RAM alloc/throughput, seq/random, copy, latency, pressure; internal storage | 5 memory + 4 app-private storage cases with cleanup | **Implemented** |
| 6 | INT8/FP16/FP32 inference, tensor ops, conv, attention, transformer, tok/s, TTFT | INT8 dot, software FP16 GEMM, 3×3 conv, 8-head attention, FFN block, real LLM tok/s + TTFT via probe | **Implemented (synthetic + real LLM)** |
| 7 | NPU detected vs accessible vs verified, fallback | NNAPI/QNN/LiteRT `UNAVAILABLE` with reasons; zero NPU throughput claimed | **Implemented (no NPU claim)** |
| 8 | Warm-up, N iterations, median/mean/min/max/P95/stddev/CV, overhead, correctness, metadata | All implemented; environment block records device/API/ABI/cores/SIMD/GPU/Vulkan/LLM/thermal/RAM; report is `@Serializable` | **Implemented (timing split partial)** |
| 9 | Separate categories, no misleading aggregate, documented weighting | 8 category summaries + same-workload comparisons; `SCORING_POLICY` states why there is no composite score | **Implemented** |
| 10 | Cards, progress, statuses, charts, history, comparison, export | Cards, progress, badges, per-category headlines, comparisons, report kept in UI state; charts/history persistence pending | **Partial — planned** |
| 11 | Cancellation, configurable sizes, RAM caps, thermal safety, resource restore | Polling cancellation, presets, RAM-derived budget, thermal gate, temp cleanup, no settings changes/reboots | **Implemented** |
| 12 | Audit first, avoid duplication, map backends, document limits, tests | Audit: `docs/research/BENCHMARK_ARCHITECTURE_AUDIT_2026-12-26.md`; 46 new unit tests | **Implemented** |

## 3. AI answer-path fix

- **Root cause:** no purpose statement, no output-language directive, free-running sampling for a
  low-resource script, and no verification of the produced script.
- **Fix:** `ScriptDetection` decides the answer language from the user's latest turn (≥3 Bengali
  characters ⇒ Bangla). `AssistantPrompt.compose()` injects the DroidNux purpose, honesty block,
  formatting rules, the required script, and optional operator instructions. Bangla is clamped to
  `temperature ≤ 0.25`. `AnswerQualityGuard` then checks language match, CJK contamination, repetition
  and emptiness; a failure triggers **one** retry at `temperature = 0`, and the stats show
  `retried once` / `quality: <issues>` instead of hiding the problem.
- **Honest expectation:** Qwen2.5-0.5B is weak in Bangla. Answers become short, script-correct and
  on-topic, but materially better Bangla should be expected from the 1.5B model. Stated in the UI too.

## 4. GPU LLM offload — what exists now

- `GpuOffloadGuard` is complete and unit-tested: latch file in `noBackupFilesDir`, `IN_FLIGHT` marker
  before an attempt, cleared only after a healthy session, explicit reset, and a decision API that the UI
  reads (`ALLOWED` / `DISABLED_BY_USER` / `TRIPPED_PREVIOUS_CRASH` / `TRIPPED_PREVIOUS_FAILURE` /
  `BACKEND_NOT_BUNDLED`).
- `NativeLlamaBridge.supportsGpuOffload` is used as the truth source; shipped builds report
  `BACKEND_NOT_BUNDLED`.
- **Not in this PR:** bundling `ggml-vulkan`. It needs `shaderc`/`glslc` (~25–35 MB/ABI), a cached
  native build, and a physical-device smoke test against the documented Adreno `CreateQGLCProgram` crash.

## 5. Known limitations

1. GPU numbers include host round-trip (no timestamp queries).
2. Only one SPIR-V kernel exists → GPU GEMM/FP16/INT8 are `UNSUPPORTED`.
3. No battery/power sensor; only thermal status and JVM heap.
4. SIMD path cannot be isolated; FP16 is software emulation.
5. No graphics frame workload → no FPS is reported at all.
6. Category "scores" are per-category headlines, not normalized composites (by design).
7. Heavy GEMM 256/512/1024 are opt-in (endurance preset) to protect thermals and run time.

## 6. Remaining work

1. Bundle `shaderc`/`glslc` + FP32/FP16/INT8 SPIR-V kernels and GPU timestamps (`GPU-03`/`GPU-04`).
2. Split the Vulkan native API so pipeline creation and transfer latency are measurable.
3. Persist benchmark history (SQLite, M5) and draw charts/history comparison (`BENCH-10`).
4. Optional battery telemetry via `BatteryManager`.
5. Physical-device acceptance of every new case on `25053RT47C`, plus Bangla answer verification with
   both Qwen2.5 checkpoints.
6. Enable `ggml-vulkan` only behind `GpuGuard` after a device smoke test.

## 6b. First device observation (`0.5.2-m4`, `st-9af48da8`)

The first on-device Self-Test after merge (13/13 PASS, 2026-12-25T06:40:55Z) exposed exactly the class of
misreading this expansion targets — inside the **pre-existing M3 suite**:

| Workload | Backend | Throughput | Median |
|---|---|---|---|
| `vec_transform_i32_4096` | `gpu-vulkan-spirv` | `0.75 MOps/s` | `10.97 ms` |
| `vec_dot_f32_4096` | `cpu-baseline` | `177.92 MFLOP/s` | `0.05 ms` |
| `gemm_f32_32x32` | `cpu-baseline` | `465.34 MFLOP/s` | `0.14 ms` |

The GPU earned `CORRECT_EXECUTION` in the same run (`elapsedUs=15611`), so `AUTO` routing selected it for
4096 elements; per-dispatch transfer/submission cost then dominates the result. The expanded suite already
measures this separately (`gpu_dispatch_overhead_ms`, `gpu_host_roundtrip_1mib_ms`) and never compares
across different workloads. Follow-ups recorded: backend attribution on the M3 card, an explicit
same-workload CPU-vs-GPU row, and dispatch amortisation (`BENCH-01`/`GPU-03`).

Also noted: model inventory changed to `qwen2.5-0.5b` + `llama-3.2-3b-instruct-q4_k_m`, and Bangla answer
quality was **not** re-verified by this run (step 10 produced a single token).

## 7. Test evidence

| Suite | Contents | Status |
|---|---|---|
| `BenchmarkStatisticsTest` | percentile/median/mean/stddev/CV, formatting, summaries, comparisons, report counts | added |
| `ExtendedBenchmarkSuiteTest` | verified CPU cases, honest GPU/NPU gaps, cancellation, thermal gate, RAM pre-flight, storage cleanup, LLM probe, heavy gating, progress bounds, reliability probes | added |
| `AssistantPromptTest` | BN/EN prompt content, custom-prompt ordering, strict retry, clamp, detection, guard cases | added |
| `GpuOffloadGuardTest` | not-bundled, opt-out, allowed, crash latch, healthy clear, failure latch + reset, codec | added |
| CI | `:core:test`, `:app:testDebugUnitTest`, `lintDebug`, host C11 tests, 16 KB alignment, EN/BN parity | see PR #13 checks |
