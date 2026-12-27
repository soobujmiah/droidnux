# E20 — Owner diagnostic on `0.6.6-m5` (code 25, commit `d489336`, run `52028607071`)

Exported 2026-12-27T05:57:29Z, Xiaomi `25053RT47C` / Android 16 / Adreno 825. This export
exercised a **fresh install** (models=1: only `qwen2.5-0.5b-instruct-q4_0.gguf`, SHA-256 verified
at import) and a **fresh-process GPU-first** load — the exact sequence E17–E19 could not isolate.

## What happened

| Time (UTC) | Event |
|---|---|
| 05:50:22 | 0.5B Q4_0 imported via SAF (`bytes=428730208 sha=7671c0c304e6`) |
| 05:53:14 | Extended benchmark (no model loaded yet): verified=28 failed=0, llm/coherence/bangla cases NOT_TESTED |
| 05:54:30 | First model load — **GPU offload requested, 817M params → n_gpu_layers=99, precision-safe mode ON** |
| 05:54:50 | `gpuProbe=FAILED … output mixes CJK+HEBREW+LATIN+CYRILLIC` → Vulkan unloaded, CPU reload |
| 05:54:51 | CPU load complete (630M, 403 MiB, threads=4, backend=CPU) |
| 05:55:00 | CPU chat healthy: first tokens `Hello`@0.8102, 9 tokens, 8.56 tok/s, `qualityOk=true` |
| 05:56:09 | Online-features opt-in toggled ON (remote stayed disabled: `remote_chat_enabled=false`, no key) |
| 05:57:26 | Self-test: pass=19 warn=0 fail=0 skip=1 |

Terminal: lock/unlock and rename exercised (`TERM-06` PASS again); the E19 Keys dialog was not
exercised (no key-bar evidence in logs — `TERM-05` remains a manual checklist item). No store
download and no remote chat were exercised in this export.

## Conclusions

1. **The E19-strengthened probe works as designed.** For the first time the 48-token probe
   *rejected* the GPU session before any chat garbage could reach the owner, tripped the latch,
   and the CPU fallback answered correctly. `AI-06` auto-PASSes on this evidence.
2. **The E16 “CPU-first contamination” theory is dead.** This was a fresh process whose first
   model load was the GPU attempt, with all 16 precision-safe envs applied by the JNI
   constructor (verified against pinned `ggml-vulkan.cpp` in E21). GPU was still incoherent.
3. **Root cause identified upstream: llama.cpp #30654** (Adreno 830/840, same driver family):
   quantized `MUL_MAT` is wrong for n≥2 tokens and correct at n=1 for every quant type; the
   reporter tried `GGML_VK_DISABLE_INTEGER_DOT_PRODUCT`, `GGML_VK_FORCE_MMVQ`,
   `GGML_VK_DISABLE_GRAPH_OPTIMIZE`, `GGML_VK_DISABLE_F16`, `GGML_VK_DISABLE_ASYNC` and `-b 1`
   with no help, and the issue was closed by the stale bot (unfixed). Prefill at ubatch>1 writes
   wrong hidden states into the KV cache; correct n=1 decode can never recover. This matches
   every E7→E20 observation, including “confident garbage at 34 tok/s”.
4. The 1.5B GPU path (new 2.25x+768 RAM gate) was **not** exercised — only the 0.5B was present.

## E21 response (`0.6.7-m5`)

GPU prefill forced to `n_ubatch=1` (decode-shaped matmuls), probe now logs the native env state
and the sampled probe text on every load, plus AI-12 compatibility pre-flight and NET-02-lite
download consent shipped in parallel. See `docs/testing/evidence/0.6.7-m5-e21-2026-12-27/README.md`.
