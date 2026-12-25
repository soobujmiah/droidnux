# DroidNux Benchmark & AI Architecture Audit (2026-12-26)

Scope: audit of the Runtime Benchmark & Reliability system and the local-AI answer path, performed
**before** implementing the "Advanced Hardware & Compute Benchmark Expansion" spec.
Baseline commit: `main` `833b09f` (`0.5.1-m4`, `versionCode = 10`).

## 1. What already existed

| Layer | Component | Responsibility |
|---|---|---|
| Model | `core/hardware/ComputeModels.kt` | 3 operations (`VEC_TRANSFORM_I32`, `VEC_DOT_F32`, `GEMM_F32`), request/result records, `ComputeReferenceKernels` |
| Backend | `core/hardware/CpuComputeBackend.kt` | Mandatory CPU baseline, native C11 kernels with JVM fallback, thermal thread cap, memory budget, cancellation |
| Backend | `app/platform/hardware/VulkanGpuComputeBackend.kt` | Single precompiled SPIR-V kernel (`vec_transform_i32`), bit-exact validation |
| Backend | `core/hardware/NpuRuntimeAdapter.kt` | Unbundled NPU adapter, always `UNAVAILABLE` |
| Routing | `core/hardware/RuntimeBroker.kt` | Capability/qualification routing, CPU fallback records, synthetic fault drill |
| Suite | `core/hardware/RuntimeBenchmarkSuite.kt` | 3 workloads + cancel probe + 10× stability probe, median/P95 |
| Reporting | `core/diagnostics/*`, `AndroidDiagnosticExporter` | Schema v5 bundle |
| UI | `RuntimeScreen.kt`, `CapabilitiesScreen.kt`, `DiagnosticsScreen.kt` | Capability cards, one benchmark summary card |

## 2. Gaps found against the expansion spec

| § | Gap |
|---|---|
| 1 GPU compute | Only integer vector at one size; no FP16/FP32/INT8, no transfer/dispatch split |
| 2 Vulkan qualification | No timestamp queries, no pipeline-creation split, no device-loss drill |
| 3 Sustained/thermal | No sustained run, no burst-vs-sustained ratio, no memory-pressure sampling |
| 4 CPU | No FP64, no multi-core scaling, single GEMM size, no thread-dispatch overhead |
| 5 Memory/storage | Absent |
| 6 AI/ML | Absent at benchmark level (LLM tok/s only in logs) |
| 7 NPU | Detection only; detected vs accessible vs verified not expressed in report output |
| 8 Accuracy | median/P95 only — no mean/min/max/stddev/CV, no environment metadata block |
| 9 Scoring | No per-category summaries, no documented scoring policy |
| 10 UI | One summary card; no per-case cards, progress, category matrix or history |
| 11 Safety | Cancellation flag existed but no sustained-loop polling, no RAM pre-flight, no thermal gate |

## 3. Duplication avoided

- M3 `RuntimeBenchmarkSuite` is **unchanged**; the expansion is a separate `ExtendedBenchmarkSuite`
  that reuses `RuntimeBroker`, `ComputeWorkload` and `ComputeReferenceKernels` instead of re-implementing
  kernels.
- The M3 private `percentile()` is superseded by one public `BenchmarkStatistics.percentile()` with the
  identical nearest-rank formula, so old `p95` numbers stay comparable — not a second divergent
  implementation.
- **Zero new native code**: `runtime_cpu.c`, `runtime_vulkan.c`, `spirv_validator.c` and
  `llama_jni.cpp` are untouched, preserving the 16 KB ELF alignment and host C-test guarantees. GPU LLM
  offload is therefore *not* enabled by this PR (no `ggml-vulkan` binary is shipped).
- Prompt logic moved from one hardcoded string into `core/ai/AssistantPrompt.kt`; the old constant stays
  as a fallback so no caller breaks.

## 4. Backend reality map (what can actually be measured today)

| Backend | Detection | Init | Verified execution | Measurable now |
|---|---|---|---|---|
| CPU (`cpu-baseline`) | yes | yes | yes | integer, FP32, FP64 (JVM), GEMM, threading, memory, storage, AI micro-benchmarks |
| GPU (`gpu-vulkan-spirv`) | yes (`1.3.284`) | yes | yes (bit-exact) | integer vector at any size, dispatch overhead, host round-trip |
| GPU FP16/FP32/INT8 GEMM | capable | **no kernel** | no | `UNSUPPORTED` (needs shaderc/glslc) |
| GPU timestamps | unknown | n/a | n/a | `NOT_TESTED` |
| GPU graphics FPS | GLES context | n/a | n/a | `NOT_TESTED` (no frame workload) |
| NPU (QNN/LiteRT/NNAPI) | hint only | no | no | `UNAVAILABLE` |
| LLM (llama.cpp) | yes | yes (CPU) | yes (CPU) | tok/s + TTFT when a model is loaded |
| LLM GPU offload | n/a | **not bundled** | no | `BACKEND_NOT_BUNDLED`, latch-ready |

## 5. Hard limitations that shape the design

1. **No shaderc/glslc** in the build ⇒ only the one precompiled SPIR-V kernel exists. GPU GEMM/FP16/INT8
   cases must be reported `UNSUPPORTED`, never estimated.
2. **No GPU timestamp queries** ⇒ GPU numbers include host transfer/readback; the split is documented.
3. **Android thermal API is coarse** ⇒ `NONE → NONE` can never be read as "no heat". Sustained runs
   therefore compare throughput quartiles instead of claiming a temperature.
4. **NNAPI excluded, no vendor SDK** ⇒ zero NPU throughput claims.
5. **No FP64 native kernel** ⇒ FP64 case measures the JVM double path and says so.
6. **SIMD cannot be isolated** from Kotlin ⇒ no SIMD case is claimed.
7. **External/SD storage** is never scanned; only app-private storage is benchmarked.

## 6. Local-AI answer path audit (Bangla defect)

| Finding | Detail |
|---|---|
| Prompt | Single generic string: no purpose, no language rule, no anti-fabrication rule |
| Language | Nothing told the model which script to use; nothing verified the output script |
| Sampling | `temp=0.6`, `top_p=0.90` for every language — too loose for a low-resource script |
| Detection | Failures were invisible: no quality measurement, no retry |

Fix (this PR): `ScriptDetection` + `AssistantPrompt` (purpose/honesty/language directives, Bangla clamp)
+ `AnswerQualityGuard` (mismatch/CJK/repetition/empty) + a single strict retry with an honest marker in
the answer stats.

## 7. Sequencing decision

(a) fix the user-visible answer defect, (b) extend the benchmark core on the existing broker with no new
native surface, (c) report capability gaps as first-class `UNSUPPORTED`/`UNAVAILABLE`, (d) add the GPU
offload crash latch without shipping an unverified binary, (e) document honestly. All of (a)–(e) are in
this PR with unit-test coverage.
