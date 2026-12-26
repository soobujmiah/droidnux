# `0.6.1-m5-debug` (code 20) — GPU build, owner run E12 (`2026-12-26T07:55:40Z`)

This is the **GPU (ggml-vulkan) APK** of the same commit that produced survey E11 with the CPU APK. It answers
the question the owner asked — does the GPU build work? — with a clear no, and it exposes a second, new
problem: after a Vulkan session, the *CPU* path in the same process also babbled.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.6.1-m5-debug`, code `20` (GPU build: `gpuOffloadBundled=true`, `gpuLatch=ALLOWED`) |
| Build | commit `6ba1bbd30525`, CI run `51907442782` — the same binaries E11 used, different APK |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `2130/11233 MB`, thermal `NONE` |
| Models | `qwen2.5-0.5b-instruct-q4_0.gguf` (`7671c0c304e6`) and `llama-3.2-3b-instruct-q4_k_m.gguf` (`c55a83bfb6396799`) |
| Checklist | `pass=6 (auto=6) fail=0 pending=10 total=16` |
| Errors | `errors: 0`, `log_entry_count: 54` |

## What this run proved

| Item | Evidence |
| --- | --- |
| GPU offload still produces non-word output | 0.5B on `GPU(vulkan,gpuLayers=99,safe)`: `Early abort … at 24 chars`, retry `at 27 chars`, `topLogits=[78427:""@0.5247, 147179:"ǚ"@0.4377, 135333:" يونيو"@0.0139, …]` |
| Wrong-language tokens survive the sampler | second GPU attempt: `topLogits=[109088:"怪物"@0.8969, …]` — a CJK token at 90 % probability for an English prompt |
| **New: the CPU fallback in the GPU build also babbled** | after the Vulkan model was unloaded, `llama-3.2-3b-instruct-q4_k_m` on CPU aborted at 184 then 42 chars; `Pipeline tmpl=model nVocab=128256 addBos=yes promptTokens=312 … topLogits=[72684:"iquer"@0.0052, 7754:" instruction"@0.0037, 60051:"leaning"@0.0026, …]` |
| The prompt and tokenisation were healthy in that same generation | `firstTokens=[128000:"<\|begin_of_text\|>",128006:"<\|start_header_id\|>",9125:"system",…]` — BOS once, readable pieces |
| Therefore the failure was numeric, not textual | a top-1 probability of **0.0052** with five near-equal candidates means the forward pass emitted noise; the CPU-only build of the same commit returned `topLogits=[9906:"Hello"@0.9757, …]` on the same device (E11) |
| Benchmarks reflect it | `ai_answer_language_bangla FAILED` (`FOREIGN_SCRIPT_CONTAMINATION, MIXED_SCRIPT_SALAD, LANGUAGE_MISMATCH`), `ai_llm_backend_coherence FAILED` (`non-word on device backend`), `coherence=MODEL_NONWORD`, suite `verified=28 failed=2 cases=40`, `llm=9.38 tok/s`, `ttft=3065 ms`, `gpu_parity=UNKNOWN` |
| Terminal fixes from `0.6.1-m5` held | `Stopped 3 active session(s) … trigger=user_stop_all` → `Closed 3 session tab(s) trigger=user_stop_all`; `SYS-01 PASS` |

Host-side GPU compute was fine throughout (`gpu-vulkan-spirv … ok=true`, `gpu_int_vector_1048576_ops 74.31 MOps/s`),
so the fault is specific to the LLM offload path (GPU-07) and, per the new finding, to the process state that a
Vulkan session leaves behind.

## Owner requests in the same message

> এটা হল আমাদের জিপিও বিল্ডের টেস্ট রিপোর্ট এখনো এটা উল্টাপাল্টা উত্তর দিচ্ছে, এছাড়া টার্মিনালে যে শর্টকাট
> বাটনগুলো দিয়েছো ঐখানে কিছু ডুপ্লিকেট আছে এর ও চিহ্নগুলো এবং customization হারিয়ে গেছে, এছাড়া আমাদের
> টার্মিনালে যে ট্যাবগুলো তৈরি হয়, ট্যাবগুলো রি অর্গানাইজ করা যায় না রিনেম করা যায় না এসব ঠিক করে দাও এবং এখন
> থেকে সিপিও যে বেস্ট বিল্ড আছে ওটা তো ভার্সন নিয়ে সিপিও লিখে দিও এবং জিপিও ভার্সন নিয়ে gpu লিখে দিয়েন

1. GPU build still answers with nonsense → GPU-07, not fixed by this round; the honest statement is unchanged.
2. Shortcut bar: duplicates, `&`-type symbols and customisation missing → fixed.
3. Terminal tabs cannot be reorganised or renamed → fixed.
4. From now on the version string must say `cpu` or `gpu` → fixed.

## Response in `0.6.3-m5` (code `22`)

1. **Version strings carry the build**: `0.6.3-m5-cpu` / `0.6.3-m5-gpu` (debug variants append `-debug`). The
   suffix is derived from the same `droidnuxGpuOffload` flag that compiles ggml-vulkan, so it cannot disagree
   with the binary.
2. **Shortcut bar rebuilt**: the bar is now *your keys first*, then Copy/Paste/Clear/History. The fixed
   `Esc`/`Tab` chips are gone (they duplicated the extra-key bar), `& ; | ( ) { } < > = $ * ? #` are in the
   default row, the Keys dialog moved into the header so it is always reachable, and the default list has a
   single source of truth.
3. **Row-count bug fixed**: the settings repository clamped the key rows to `1..2` while the dialog offered
   three, so choosing 3 rows silently reset to 2 — which looked like lost customisation.
4. **Tabs**: every tab has a `⋮` menu with Rename / Move left / Move right / Close. Renames are trimmed,
   newline-collapsed and capped at 40 chars, and new tabs take the next free `Shell N` instead of
   `sessions.size + 1` (which produced duplicate names after a rename or a middle close).
5. **GPU backend hygiene**: in the GPU build the llama backend registry is now freed after the last model is
   unloaded and re-initialised on the next load, so a Vulkan session cannot leave state behind for a CPU model.
   The CPU-only build is untouched by this path.
6. **Near-uniform logits are reported, not inferred**: the `Pipeline …` line now appends
   `nearUniform=yes(top1=…)` and logs a warning when the first-token distribution is flat, which is exactly the
   E12 signature.

## Still open

* Whether freeing the backend registry actually fixes the CPU-after-GPU babble. Unproven until an export shows a
  healthy `topLogits` for a CPU model loaded after a Vulkan session — or, cheaper, a fresh app start on the CPU
  build, which already worked in E11.
* GPU LLM numerics on Adreno 825 (GPU-07) are unchanged: `gpu_parity` stays `UNKNOWN`, and the GPU build is
  still an experimental build, not the one to use for answers.
