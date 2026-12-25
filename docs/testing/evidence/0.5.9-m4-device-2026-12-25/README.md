# `0.5.9-m4-debug` (code 18) — owner device run E9 (`2026-12-25T19:43:42.254Z`)

The run that closed the "sampling was the only problem" theory. E8 assumed a repetition penalty plus a
compact prompt would fix the answers; E9 shows both attempts still end in `FOREIGN_SCRIPT_CONTAMINATION`
on **CPU and GPU**, and it also surfaced two Compose regressions in the new Termux-style terminal.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.5.9-m4-debug`, code `18` |
| Build | commit `847004e`, CI run `51831602431` (both jobs green) |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), RAM `3409/11233 MB`, thermal `NONE`, `errors: 0` |
| Checklist | `pass=5 pending=11` (TERM-01a–e, HW-03, GPU-02, GPU-02-DRILL, SYS-01, AI-05, AGT-05) |
| Model | `qwen2.5-0.5b-instruct-q4_0.gguf` (428,730,208 B, sha `7671c0c304e6`), `params=630M`, `ctx=8192/32768`, `threads=4` |
| Self-test | `st-fa123704 pass=12 warn=1 fail=0 skip=0` |

## Measured rows

| Path | Log line | Reading |
| --- | --- | --- |
| CPU | `Loaded … elapsed=501ms; backend=CPU` → `Answer quality retry language=ENGLISH issues=FOREIGN_SCRIPT_CONTAMINATION` → `tokens=512 promptTokens=145 elapsed=13146ms tokPerSec=38.95 qualityOk=false retried=true` | The compact prompt worked (145 prompt tokens vs 1636 in E8, 38.95 tok/s decode-only) but the answer was still unusable, and the retry did not rescue it. |
| GPU | `opt-in=ON`, plan `817M params → n_gpu_layers=99`, `precision-safe mode ON`, load `3166ms`, `gpuWarmupMs=2598` → `tokens=512 promptTokens=680 elapsed=26063ms tokPerSec=19.64 qualityOk=false retried=true` | Same quality failure, ~2× slower than the CPU path in this run. |
| Benchmarks | `vec_transform_i32_4096 gpu-vulkan-spirv=0.27 MOps/s`, `vec_dot_f32_4096 cpu-baseline=65.43 MFLOP/s`, `gemm_f32_32x32 cpu-baseline=198.00 MFLOP/s` | Unchanged from E8; not the blocker. |
| Parity / coherence | `gpu_parity=UNKNOWN`, `coherence=UNKNOWN` | Still no evidence either way; `UNKNOWN` is not "parity good". |

## What this run proved

1. **Prompt size and the missing repetition penalty were not the whole story.** The compact prompt cut
   the prefill from 1636 to 145 tokens and the sampler had `penalties(n_vocab,128,1.15)` → `top_k(40)` →
   `top_p(0.90)` → `temp` → `dist`, yet both attempts still produced foreign-script token salad. A
   quantised 630M checkpoint that has decided to answer in another script does not recover because the
   tail of the distribution is cut differently.
2. **Failing late is pure waste.** 13.1 s (CPU) and 26.1 s (GPU) were spent before the guard rejected the
   output, and the retry spent the same again. Any signal that is visible at 30-50 characters should stop
   the stream immediately.
3. **Showing the salad is not acceptable.** The transcript rendered 512 tokens of garbage with a
   `quality: FOREIGN_SCRIPT_CONTAMINATION` chip — the owner correctly read that as "still broken".
4. **The terminal accepted one character.** Typing a second character erased the first; the hidden sink's
   text was cleared after every keystroke while the diff mirror (`previousCommitted`) kept the old value,
   so each new event computed a deletion (`ASCII_DEL`) plus the new character.
5. **Streaming text fell under the composer.** Auto-scroll used `scrollToItem(lastIndex)`, which puts the
   last item at the *top* of the viewport, so the growing tail of the answer ended up beneath the input
   row (worse with the keyboard open).
6. **The sampling knobs were not editable.** Temperature had presets, and top-k/top-p/penalty were
   hard-coded in C++, so nothing the owner changed could alter decoding.

## Response in `0.6.0-m5` (code `19`)

| Item | Change |
| --- | --- |
| Terminal typing | The sink keeps its text and the mirror is kept in sync; both are cleared only on Enter, Ctrl-C/D/L/U/Z and history recall. Tests: `livePty_sequentialKeystrokesWithMirrorKeptEmitNoDeletes`, Compose `typingCharacterByCharacterKeepsEverythingAlreadyTyped`. |
| Streaming visibility | Chat and terminal transcripts `scrollBy` to the bottom, both roots use `imePadding()`. |
| Sampling controls | `AppSettings.aiTopK/aiTopP/aiRepeatPenalty` persisted in DataStore, plumbed through `NativeLlamaBridge.generateChat` into a native `SamplingConfig`, edited in a reworked sheet (Decoding / Output & context / Performance / Behaviour, sliders with live values, Precise/Balanced/Creative presets, reset). |
| Honest answers | `AnswerQualityGuard.shouldAbortEarly()` stops the stream as soon as CJK or a repeated 8-gram appears; when both attempts fail, the wall of text is replaced by an explanation naming the knobs to change (Bangla for Bangla prompts). |

## Still open

* A 0.5B quantised checkpoint may simply be unable to answer Bangla questions; the next run should show
  the honest message instead of salad, and a larger GGUF should answer. Neither is claimed as verified
  until an owner export shows it.
* `gpu_parity` continues to read `UNKNOWN`; the GPU path is ~2× slower than CPU in this run and stays
  opt-in behind the crash latch and the 3× GGUF + 1024 MB RAM gate.
