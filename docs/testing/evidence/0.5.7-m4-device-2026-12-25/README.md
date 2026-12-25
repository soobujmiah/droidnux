# `0.5.7-m4-debug` (code 16) — owner device run E7 (`2026-12-25`, Standard suite)

The run that **disproved the "weak checkpoint" theory**. `0.5.7-m4` added a GPU-vs-CPU coherence A/B
so one suite could separate a bad GGUF from a bad backend. The verdict came back
**`GPU_NUMERICS_SUSPECTED`**: the same file that decodes coherently on the CPU emitted non-word text
on `ggml-vulkan`, at greedy sampling, on the Adreno 825.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.5.7-m4-debug`, code `16`, debug |
| Build | commit `f8ee439` (PR #22), workflow runs `51808784230`, `51808788999`, `51810294027` |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `3938/11233 MB`, thermal `NONE` |
| Suite | preset `Standard`, `cases=40 verified=28 passed=7 failed=2 unsupported=1 unavailable=1 notTested=1 durationMs=90122`, `stability_ok=true` |
| Model | `qwen2.5-0.5b-instruct-q4_0.gguf` (428,730,208 B), load `elapsed=11870 ms ctx=8192/32768 gpuWarmupMs=11210` |
| Checklist | `pass=7 (auto=7) pending=9 total=16` |
| Redactions / errors | none / 0 |

## What this run proved

| Item | Evidence |
| --- | --- |
| GPU speed is real | `ai_llm_tokens_per_second` **17.27 tok/s** on `GPU(vulkan,gpuLayers=99)`, TTFT **768 ms** |
| GPU **correctness** is not | `ai_llm_backend_coherence` **FAILED**: GPU `word_like_ratio=0.11 (1 of 9)`, 48 tokens, 3513 ms |
| The checkpoint is fine | Same prompt, same file, `gpuLayers=0` → CPU reference **coherent** (guard v2: `MIN_WORDS=4`, `MIN_WORD_RATIO=0.6`, `temperature=0.0f`) |
| Export now names the fault | `ai_platform`: `llm_backend=CPU`, `gpu_latch_state=TRIPPED_PREVIOUS_FAILURE`, `llm_coherence=GPU_NUMERICS_SUSPECTED` |
| Language guard also failed | `ai_answer_language_bangla` FAILED `FOREIGN_SCRIPT_CONTAMINATION,LANGUAGE_MISMATCH` |

## Screenshot evidence (22:41, same session)

* Header showed `qwen2.5-0.5b-instruct-q4_0` `READY • CPU` with a `Ctx 8K • Out 1K` pill, a
  `~1684/8K` token counter, a trash button and an **Unload** button — four controls in one row, two of
  them duplicating the settings sheet.
* The **garbled** answer (CJK/Cyrillic fragments, `MouseAdapter` tokens) was rendered as a normal
  reply with **no label** saying the guard had rejected it.
* The garbled answer kept generating past the point where the CPU reference stopped.

## Second defect set (same screenshot / logs)

1. **RAM gate too optimistic.** `16:14:57` planned `qwen2.5-1.5b-q4_k_m` (2131M params, 1100 MB) onto
   the GPU: gate demanded **3155 MB** (`2 × GGUF + 1024`) and the device had **3938 MB** free, so it
   passed — the process died 9 s later (`16:15:05`). `0.5.8-m4` raises the gate to
   `3 × GGUF + 1024 = 4324 MB` and refuses any model `>= 1 GiB` until numerics are verified.
2. **16× throughput cliff.** `16:28:29` logged `tokens=1024 promptTokens=1684 elapsed=617331 ms
   tokPerSec=1.66 backend=GPU(vulkan) qualityOk=false` in the same session that measured 26.40 tok/s.
   Coherence failure and the throughput collapse are the same event: the GPU was producing garbage,
   so the guard/latch tore the session down and the remaining rows ran differently. `0.5.8-m4`
   removes the ambiguity by serialising the decision (`gpu_parity`, `gpu_latch_history`).
3. **No per-answer failure label.** `0.5.8-m4` labels every chat answer with its backend and, when the
   guard rejects it, with the guard reason in an error-coloured chip.

## Still open (what `0.5.8-m4` cannot close alone)

* Whether precision-safe Vulkan (no fp16 math, no coopmat/coopmat2, no MMVQ, no integer dot product,
  no graph fusion) restores coherence. One Standard run decides: read `ai_platform.gpu_parity`
  (`MATCH`/`DIVERGE`) and `ai_llm_backend_coherence`.
* The load-time shader compile still costs `gpuWarmupMs≈11.2 s`.
* `TERM-01a..e` stay manual device checks.
