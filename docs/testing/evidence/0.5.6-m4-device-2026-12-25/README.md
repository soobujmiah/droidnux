# `0.5.6-m4-debug` (code 15) — owner device run E6 (`2026-12-25T15:29:15.775Z`)

First export that contains a **complete Standard benchmark suite** — and the first GPU generation
number. This is the increment's verification run; everything below comes from that one run.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.5.6-m4-debug`, code `15`, debug |
| Build | commit `6b17958…`, workflow run `51800579806` |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `2982/11233 MB`, thermal `NONE` |
| Suite | preset `Standard (60 s sustained)`, `ranAt=15:28:57.989Z`, `durationMs=86591`, `cases=39` |
| Model | `qwen2.5-0.5b-instruct-q4_0.gguf` (428,730,208 B), `gpuWarmupMs=11344`, load `11989 ms` |
| Checklist | `pass=7 (auto=7) fail=0 pending=9 total=16` |
| Redactions / errors | none / 0 |

## What this run proved (acceptance items closed)

| Item | Evidence |
| --- | --- |
| GPU LLM offload runs on the device | `backend=GPU(vulkan,gpuLayers=99)` at load, `text=READY_GPU_LOADED`, `llm_backend=GPU(vulkan,gpuLayers=99,warmupMs=11344)`, `latch=ALLOWED` |
| GPU tok/s measured in one run | `ai_llm_tokens_per_second` **17.79 tok/s** `backend=llama.cpp-vulkan`, `ai_llm_ttft_ms` **724 ms** vs the E4 CPU baseline **2.45 tok/s** → **7.3×** |
| `benchmarks` section present | `cases=39 verified=28 passed=7 failed=1 unsupported=1 unavailable=1 notTested=1` |
| Backend row honest | `gpu-vulkan-spirv available=true evidence_tier=CORRECT_EXECUTION`, 8 `VERIFY_COMPUTE ok=true` lines |
| Checklist auto-pass | 7 checks passed from log evidence with `Auto:` notes; terminal/IME checks stay `PENDING` |
| Shader warmup paid at load | load `11989 ms` of which `gpuWarmupMs=11344`; the later GPU embedding rerank took **3426 ms** (E5: `14353 ms`) |

## Defects this export exposed (fixed in `0.5.7-m4`)

1. **`stability_ok=false` for a stable run.** The suite line said `stability=false` while the
   sustained 60 s probe held `0.87×` of burst and all three reliability probes passed. The flag was
   derived from "any case FAILED", so the Bangla *answer-quality* failure was being reported as
   device instability. `stability_ok` now speaks only about the stability probes; individual
   failures remain in `failed_count`.
2. **Garbled answer, even at greedy sampling.** `ai_answer_language_bangla` FAILED with
   `FOREIGN_SCRIPT_CONTAMINATION, LANGUAGE_MISMATCH`: 96 tokens of near-uniform noise
   (`Kardashianbarabarachurchpreciengopreci沽 '\'قيقओebra脖琐أجر …`) after a strict retry that ran at
   `temperature=0`. Sampling cannot produce that; the next-token distribution was wrong. The English
   chat generation in the same session failed the same guard. `0.5.7-m4` adds a **coherence A/B**:
   one greedy completion on the loaded backend, and if it is not word-like, the identical prompt with
   `gpuLayers=0`. That separates a weak checkpoint from a backend returning corrupt logits, and the
   session is switched to CPU when the CPU reference is the coherent one.
3. **Prompt denied a shipped capability.** The system prompt said llama.cpp runs "on CPU" and listed
   "GPU LLM offload" under *does NOT provide*, so a GPU session was instructed that its own backend
   did not exist. The capability block is now built from the native handle.
4. **Stale capability prose** — `workstation.local_ai_runtime.limitations` still claimed
   "CPU llama.cpp v1.2.0 only (ggml-vulkan GPU offload … not yet bundled)" next to
   `gpuOffloadRuntime=true`. Now build-aware.
5. **Misleading formatting** — `memory_random_access_latency` printed `0.000 ms` for a real
   `0.34 ms` median, and `gpu_dispatch_overhead_ms` printed a per-dispatch value without the total.
   Sub-millisecond values now use µs and multi-op latency rows state the total.
6. **Incomplete benchmark summary** — `hardware_runtime.benchmark_summary` only described the broker
   micro-benchmark, so the export showed `stability=true` (broker) next to `stability=false` (suite)
   with no LLM row. Both runs are now named and printed together.

## Still open

* If the coherence A/B reports `GPU numerics suspected`, the next step is a ggml-vulkan kernel
  investigation (quant type / coopmat on Adreno 825), not a user-facing retry.
* `HW-03` (repeatability) and the synthetic fallback drill remain owner-only checks; `TERM-01a..e`
  stay manual.
