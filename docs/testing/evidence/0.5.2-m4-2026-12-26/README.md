# DroidNux `0.5.2-m4` — One-Click Self-Test evidence (2026-12-26)

Owner-submitted **One-Click Self-Test Report (schema v1)** from the physical device. Pasted verbatim in
summary form; no ZIP digests were supplied for this export, so this archive records the report text and
its observations only (no SHA-256 claims).

## Provenance

| Field | Value |
|---|---|
| Run ID | `st-9af48da8` |
| Generated | `2026-12-25T06:40:55.106Z` |
| App | `0.5.2-m4-debug` (code `11`), commit `55def5551c21` |
| Device | Xiaomi `25053RT47C`, `arm64-v8a`, Android 16 (API 36) |
| Duration | `2200 ms` |
| Overall | **`PASS` — pass=13 warn=0 fail=0 skip=0 total=13** |

## Step results

| # | Step | Domain | Result | Detail |
|---|---|---|---|---|
| 1 | Workspace Storage & Quotas | storage | **PASS** | Atomic R/W & SHA-256 OK · `workspaceQuota=512MiB modelQuota=4096MiB` |
| 2 | Background Task Scheduler | lifecycle | **PASS** | WorkManager `SUCCEEDED` · 6 dirs, 1 file (healthy) |
| 3 | L0 Bionic PTY Shell Smoke | terminal | **PASS** | PTY executed shell command & echoed marker · `pageSize=4096B` |
| 4 | CPU Compute Kernels (i32/dot/GEMM) | compute | **PASS** | All 3 kernels verified · `nativeKernel=true simd=ARM64 NEON + DotProd + I8MM` |
| 5 | Vulkan SPIR-V GPU Compute | compute | **PASS** | Bit-exact `Adreno (TM) 825` · `api=1.3.284 tier=CORRECT_EXECUTION elapsedUs=15611` |
| 6 | AUTO Broker & Synthetic Fallback Drill | compute | **PASS** | `gpu-vulkan-spirv -> cpu-baseline` deterministic recovery |
| 7 | Compute Benchmarks & Cancel Latency | compute | **PASS** | `stability=true cancel=true thermal=NONE->NONE` (numbers below) |
| 8 | NPU Policy & Safe Refusal (`NPU-03`) | compute | **PASS** | `UNAVAILABLE` (NNAPI excluded), `hardwareHint=true` |
| 9 | GGUF KV Architecture Parser (`AI-09`) | ai | **PASS** | 2 imported · `qwen2.5-0.5b-instruct-q4_0.gguf=LLM`, `llama-3.2-3b-instruct-q4_k_m.gguf=LLM` |
| 10 | Local LLM Inference & Stop Cancel | ai | **PASS** | `Gen 1 tok @ 3.05 tok/s`, cancel `0 tok, 222 ms`, `backend=CPU` |
| 11 | Embeddings & Rerank (Hash + Neural) | ai | **PASS** | `hash128=PASS`, `neural=PASS dim=896 (36 ms)` |
| 12 | Agent Policy Broker (5 cases) | security | **PASS** | `r0=ALLOWED r2=REQUIRES_CONFIRMATION r4=REQUIRES_CONFIRMATION net=BLOCKED_OFFLINE_POLICY inj=BLOCKED_PROMPT_INJECTION` |
| 13 | Offline & Least-Privilege Manifest Audit | security | **PASS** | 6 declared permissions, `internet=false overlay=false accessibility=false` |

## Step 7 benchmark numbers (M3 suite)

| Workload | Backend | Throughput | Median | P95 | Iter/Warm-up | Fallback |
|---|---|---|---|---|---|---|
| `vec_transform_i32_4096` | **`gpu-vulkan-spirv`** | `0.75 MOps/s` | `10.97 ms` | `12.72 ms` | 5 / 2 | none |
| `vec_dot_f32_4096` | `cpu-baseline` | `177.92 MFLOP/s` | `0.05 ms` | `0.08 ms` | 5 / 2 | none |
| `gemm_f32_32x32` | `cpu-baseline` | `465.34 MFLOP/s` | `0.14 ms` | `0.14 ms` | 5 / 2 | none |

### Observation: GPU attribution changed, and it is honest

On `0.5.1-m4` the integer-vector workload reported `93.51 MOps/s`; here the **same workload** reports
`0.75 MOps/s` **because the backend is now `gpu-vulkan-spirv` instead of `cpu-baseline`**. The GPU earned
`CORRECT_EXECUTION` in step 5 of the same run, so `AUTO` routing legitimately selected it — and at 4096
elements the per-dispatch host↔device round-trip dominates:

- `10.97 ms` median for 4096 elements ≈ 2.7 µs/element, i.e. transfer + submission cost, not ALU cost.
- The 32-dispatch and 1 MiB round-trip cases added in `0.5.2-m4` (`BENCH-01`) exist precisely to make this
  visible instead of letting a small-workload GPU number masquerade as GPU capability.

Action items recorded from this finding (not regressions):
1. Report the backend per workload in the M3 summary card (currently only the expanded suite shows it).
2. Add a "same workload, CPU vs GPU" comparison row for `vec_transform_i32_4096` so the dispatch cost is
   explicit in the UI.
3. Amortise GPU dispatches (persistent command buffer / batched submission) before quoting GPU throughput
   for small tensors — tracked under `BENCH-01` / `GPU-03`.

## Notes and honest gaps

- The report does **not** exercise the expanded suite (`BENCH-01..12`), so those IDs stay
  `IMPLEMENTED_UNVERIFIED` until a Quick/Standard preset run is exported.
- Model inventory changed since `0.5.1-m4`: `qwen2.5-1.5b` is gone, `llama-3.2-3b-instruct-q4_k_m.gguf`
  is now imported and classified `LLM`. Bangla answer quality has **not** been re-verified in this report
  (step 10 generated a single token).
- Step 10 `3.05 tok/s` is a 1-token sample and must not be read as model throughput.

## Correction (`0.5.3-m4`, `2026-12-23`)

The GPU numbers in this archive (`vec_transform_i32_4096` `0.75 MOps/s` / `10.97 ms`, `15 611 µs` in
the self-test) are **invalid as GPU performance measurements**: the dispatcher launched one workgroup per element
(`LocalSize = 1`), so any workload above `maxComputeWorkGroupCount` (65535) was rejected with
"limits insufficient" and fell back to the CPU, while the sizes that did run were dispatch-bound
rather than ALU-bound. The grid is fixed in `0.5.3-m4` (`LocalSize = 64`, `ceil(n / 64)` workgroups) —
[see the newer archive](../0.5.3-m4-2026-12-23/README.md). Treat these rows as historical only.

