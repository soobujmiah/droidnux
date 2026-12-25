# DroidNux `0.5.1-m4` device evidence — Xiaomi `25053RT47C` (2026-12-26)

Owner-supplied **Full Diagnostic & Qualification Report (Schema v4)** for `0.5.1-m4` (PR #12, `main`
`833b09f38f59f28b72874adabd244e994d3b5cd6`), archived in summary form; the exported ZIP remains the
owner's canonical artifact.

## Provenance

| Field | Value |
|---|---|
| App | `io.droidnux.app.debug` `0.5.1-m4-debug` (code `10`, debug) |
| Build | commit `516acd627819942ad12d5ec8e486b738cf7c8474`, workflow `DroidNux CI`, run `51683132965` |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `11233 MB`, free storage `56120 MB` |
| GPU | Adreno 825, GLES `3.2 V@0800.48`, Vulkan `1.3.284`, graphics + compute queues present |
| NPU | `npu=UNAVAILABLE` (`hint=true`, `nnapiExcluded=true`) |
| Errors | `0` · Logs `70` · Redactions: none |

## Original export digests (owner ZIP)

```
eebe66331e65836ee4b4d1c43ee2dd2e4b5e9e6f549e1793dfb1eb96e919aed0  manifest.json
36da53282fb27027583048a64e253358865d900d5530fc45767c63e57ad8ef56  capabilities.json
a674c7cea7660ea84c7ed3541e36191a19ca8d7ffdd24cc794f11031dff75771  logs.jsonl
386ce295f415f3df9f60d779a1594a65713d02a5e00be07c739ae57f41339d5d  summary.txt
```

## Benchmark results (M3 suite, `cpu-baseline` backend)

| Workload | Throughput | Median | P95 | Iter/Warm-up |
|---|---|---|---|---|
| `vec_transform_i32_4096` | `93.51 MOps/s` | `0.09 ms` | `0.10 ms` | 5 / 2 |
| `vec_dot_f32_4096` | `167.15 MFLOP/s` | `0.05 ms` | `0.06 ms` | 5 / 2 |
| `gemm_f32_32x32` | `401.50 MFLOP/s` | `0.16 ms` | `0.19 ms` | 5 / 2 |

`stability=true` · `cancel=true` · `thermal=NONE → NONE` · `fallback=none`.

> These are **synthetic verification kernels**, not LLM or app throughput. `NONE → NONE` is the coarse
> Android thermal status and does not prove the device stayed cool (see the `0.5.2-m4` sustained work).

## AI platform evidence

- Models: `2` GGUF (`1494957440 B`) — `qwen2.5-0.5b-instruct-q4_0.gguf` (`428730208 B`, `7671c0c304e6`,
  load `453/473 ms`) and `qwen2.5-1.5b-instruct-q4-0.gguf` (`1066227232 B`, `dcd819ff0948`, load `818 ms`,
  `ctx=8192/32768`, `threads=4`, CPU).
- Generation (CPU, `llama.cpp v1.2.0`): `52.05 tok/s` best (108 tok), `21.74–33.41 tok/s` typical,
  `0.87–4.54 tok/s` on long prompts with the 1.5B model.
- Neural rerank `dim=896`, `docs=4`, `904 ms`, top score `0.452`; hash embeddings `dim=128`, `2 ms`.
- `emb=CORRECT_EXECUTION` · `text=READY_CPU_LOADED` · `vision/speech/multi=UNBUNDLED` · `offlineOnly=true`.
- **Owner-reported defect:** Bangla questions received wrong/unrelated answers and English answers were
  generic. Fixed in `0.5.2-m4` (`AssistantPrompt` + `AnswerQualityGuard` + strict retry).

## Self-test

| Run | Result | Duration |
|---|---|---|
| `st-844392ea` | `12 pass / 0 warn / 0 fail / 1 skip` | `788 ms` |
| `st-c1ca782f` | **`13/13 PASS`** | `1350 ms` |

The `13/13` run confirms the `0.5.1-m4` Self-Test Step 3 PTY race fix.

## Honest gaps visible in this export

1. **GPU LLM offload not bundled** — `gpuOffload=false`; requires the `shaderc`/`glslc` build (`GPU-04`).
2. **NPU unavailable** — hardware hint detected on `SM8735`/Adreno, but zero runtime access and zero
   verified execution; NNAPI stays excluded.
3. **No power/thermal telemetry beyond the coarse OS status** — addressed (with explicit limitations) by
   the `0.5.2-m4` sustained/thermal cases.
4. **Benchmark coverage was 3 synthetic kernels** — expanded in `0.5.2-m4`
   (`docs/testing/BENCHMARK_EXPANSION_IMPLEMENTATION_REPORT.md`).
