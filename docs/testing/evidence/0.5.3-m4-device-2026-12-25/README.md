# `0.5.3-m4` device acceptance — GPU rows no longer fail (`2026-12-25T10:00:04.916Z`)

Owner export, build `da7b73f2868a286fdd4de8977a1acd377f4efcf4` (workflow `DroidNux CI`, run
`51762893985`), `0.5.3-m4-debug` (`versionCode 12`), Xiaomi `25053RT47C` / Android 16 (API 36),
thermal `NONE`, Adreno 825 / Vulkan `1.3.284`.

## Result versus the previous build

| Metric | `0.5.2-m4` (`4d4e962`) | `0.5.3-m4` (`da7b73f`) |
|---|---|---|
| Extended suite cases | 37 | **39** (+`gpu_supported_vector_cap`, +`ai_answer_language_bangla`) |
| `verified` | 24 | **29** |
| `failed` | **4** | **0** |
| `unsupported` | 1 | 1 (`gpu_gemm_fp32_unsupported`, with the reason now logged) |
| `unavailable` | 1 | 1 (NPU, as designed) |
| `notTested` | 1 | 1 (identity not yet exported — fixed in `0.5.4-m4`) |
| Preset / duration | Standard `66,428 ms` | Standard `69,195 ms` |
| Self-Test | `st-9af48da8` 13/13 | `st-d130a7fa` 13/13 (`1707 ms`) |

The four failures of `0.5.2-m4` were the GPU sizes above `maxComputeWorkGroupCount` being rejected
and silently CPU-falling-back (`LocalSize = 1` dispatch). After the `0.5.3-m4` grid fix they no longer
occur, and the per-case `WARN` log proves the reporting path works:

```
2026-12-25T09:56:19.319Z [WARN/runtime] Benchmark case gpu_gemm_fp32_unsupported UNSUPPORTED:
  No shaderc/glslc toolchain is bundled, so only the precompiled integer SPIR-V kernel exists.
```

## What this export could **not** prove (why `0.5.4-m4` follows immediately)

The export still carries only aggregate counts, so it cannot answer:

- which GPU sizes verified, and what `gpu_supported_vector_cap` resolved to;
- whether `ai_answer_language_bangla` ran, and with what language/quality outcome;
- which single case is `notTested`, and why.

That is an export-format gap, not a device gap, and `0.5.4-m4` closes it: the expanded suite is now a
first-class `benchmarks` section in the Schema v5 manifest, rendered as one line per case in
`summary.txt` (status, backend, metric, median/p95/samples, and the reason for anything not verified),
and every `NOT_TESTED`/`UNAVAILABLE` case is logged with its reason.

## `0.5.4-m4` build that answers the open questions

- PR [#17](https://github.com/soobujmiah/droidnux/pull/17) → `main` `20f5eb6`; branch CI
  [`51767333873`](https://github.com/soobujmiah/droidnux/actions/runs/51767333873) and post-merge
  `main` CI [`51769263098`](https://github.com/soobujmiah/droidnux/actions/runs/51769263098) green.
- Unit tests `core 123 / app 24` (0 failures), Khronos `spirv-val` PASS, Lint errors 0,
  `versionCode 13` / `0.5.4-m4-debug`; debug APK artifact `17843000847`, reports `17842721607`.
- Next export from this build contains the `benchmarks` section, so the three open questions above
  become part of the pasted report itself.

## GPU throughput is still setup-bound (next slice)

The M3 short-suite row is unchanged in character:

```
vec_transform_i32_4096 : gpu-vulkan-spirv = 0.66 MOps/s (med 12.45 ms, p95 15.34 ms)
vec_dot_f32_4096       : cpu-baseline     = 168.76 MFLOP/s
gemm_f32_32x32         : cpu-baseline     = 428.43 MFLOP/s
```

`runtime_vulkan.c` still creates and tears down `VkInstance`, `VkDevice`, buffers, pipeline, command
pool and fence **on every dispatch**, so the 4096-element case measures host round-trip, not Adreno
ALU. This is `GPU-03` (persistent pipeline/buffer pool + GPU timestamps) and is the next GPU slice —
the grid fix shipped here is its prerequisite.

## Other observations from the export

- Models: 1 (`qwen2.5-0.5b-instruct-q4_0.gguf`, `428,730,208 B`), `GGUF v3 arch=qwen2`,
  `READY_CPU_LOADED`; two generations logged at `3.24–3.64 tok/s`, `language=ENGLISH`,
  `qualityOk=true`, `retried=false`.
- Embeddings: hash `dim=128` `11 ms` `topScore=0.461`; neural rerank `dim=896` `1108 ms`
  `topScore=0.452` (CPU).
- Errors `0`, logs `46`, redactions none; capability audit shows 20 `VERIFY_COMPUTE` events with
  `backend=gpu-vulkan-spirv / CORRECT_EXECUTION / fallback=none` and zero CPU fallbacks.
- Checklist still `pass=0 pending=16`: the checklist is owner-confirmed by design, so the hints are
  recorded but nothing is auto-promoted.
