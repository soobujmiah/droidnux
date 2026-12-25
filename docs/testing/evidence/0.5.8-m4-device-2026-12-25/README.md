# `0.5.8-m4-debug` (code 17) — owner device run E8 (`2026-12-25T17:56:18Z`, Standard suite)

The run that showed the **whole answer pipeline** was broken, not just the GPU: with Vulkan
precision-safe mode on, the GPU answer was still garbage **and** the CPU answer in the same process was
garbage too.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.5.8-m4-debug`, code `17` |
| Build | commit `1e81d99`, CI run `51822616202` (both jobs green) |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), RAM `4091/11233 MB`, thermal `NONE` |
| Suite | `cases=40 verified=29 passed=7 failed=1 unsupported=1 unavailable=1 notTested=1 durationMs=127261`, `stability_ok=true` |
| Model | `qwen2.5-0.5b-instruct-q4_0.gguf` (428,730,208 B), `params=630M` |
| Checklist | `pass=6 (auto=6) pending=10 total=16` |

## What this run proved

| Item | Evidence |
| --- | --- |
| Precision-safe Vulkan did **not** fix the numerics | load `backend=GPU(vulkan,gpuLayers=99,safe)` `gpuWarmupMs=10998`; the chat answer was `qualityOk=false`, `24.24 tok/s` |
| The CPU path degraded too | after unload/reload on CPU (`backend=CPU`, 536 ms) the next answer was `qualityOk=false` again, `1636` prompt tokens, `1024` generated, `17.72 tok/s` |
| Both answers were the *same* token salad | `… toHaveBeenCalledTimes欠 … toHaveBeenCalledTimes民办 …`, i.e. the model looping on its own garbage |
| The short probe stays coherent | `ai_llm_backend_coherence` **VERIFIED** `coherent (22 words)`, `27` tokens — prompt-length dependent, not backend dependent |
| Bangla guard still fails on CPU | `ai_answer_language_bangla` **FAILED** `FOREIGN_SCRIPT_CONTAMINATION, LANGUAGE_MISMATCH`, 96 tokens |
| The throughput row was mis-measured | `ai_llm_tokens_per_second` `0.68 tok/s` with `ai_llm_ttft_ms` `34696 ms` while the same process logged `17.72 tok/s` in chat: the probe divided tokens by *total* elapsed including prefill |
| `gpu_parity` never ran | `ai_platform.gpu_parity=UNKNOWN` — the coherence A/B only reloads the CPU reference when the **device** text is not word-like, and this run's text was word-like but wrong |
| Latch history works | `gpu_latch_history` = `ATTEMPT_STARTED model-load:qwen2.5-0.5b…` then `SESSION_HEALTHY latch cleared` |

## Root causes (fixed in `0.5.9-m4`)

1. **No repetition penalty.** `ggml` sampling ran top-k/top-p/temp straight into `dist` with nothing
   penalising repeated tokens, so a 0.5B checkpoint rambled the full 1024-token budget and collapsed
   into loops. Upstream examples always pair top-k with `llama_sampler_init_penalties`.
2. **Prompt far too large for a 0.5B model.** The full assistant rule book is ~500 tokens; with history
   the prompt reached 1636 tokens, which a 630M model cannot follow. Small checkpoints (<1.5B) now get
   the compact prompt (~120 tokens), the last few turns only, and a 512-token output budget.
3. **Throughput measured including prefill.** Decode-only tok/s is now reported, with prefill kept in the
   TTFT row.
4. Metrics that could not see this failure: the coherence guard answers "are these words?" and the
   GPU garbage was word-like noise, so `gpu_parity` stayed `UNKNOWN`. `0.5.9-m4` keeps the A/B but a
   clean answer on both backends is what the next run has to show.

## Still open

* Whether the GPU path is now coherent with the new sampler + compact prompt (single variable:
  sampler/prompt changed, precision-safe mode unchanged).
* `gpu_parity` stays `UNKNOWN` until a GPU run produces non-word output that triggers the CPU A/B, or a
  parity probe is added; treat `UNKNOWN` as "no evidence", never as "parity good".
