# Real-Device Evidence Archive — `0.5.0-m4-debug` (`versionCode = 9`)

- **Date captured:** `2026-12-24T22:46:53Z` – `2026-12-24T22:47:22Z` (archived `2026-12-25`)
- **Build:** `io.droidnux.app.debug` `0.5.0-m4-debug` (`versionCode = 9`), `main` merge commit `9f9e6c0821be418cf6884d160a0aef01f883636f` (PR #11)
- **CI run:** `DroidNux CI` `51676058302` (`SUCCESS`, `12m5s`) — APK SHA-256 `ecb723aa34bf9a8eb881004112d46b9fb1e0b387a86a496baa1919512bd6cea1`
- **Device:** Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a` (8-core NEON+DotProd+I8MM), `Adreno (TM) 825`, RAM `3478/11233 MB`, free storage `56845 MB`, thermal `NONE`, OS page size `4096 B`

## Verified Highlights
- **One-Click Self-Test v1 (`st-d4809349`, `5629 ms`):** **`12 PASS / 1 WARN / 0 FAIL / 0 SKIP`** (total `13`).
  - Only `WARN`: Step 3 (`L0 Bionic PTY Shell Smoke`, `3980 ms`) — caused by `echo $token && exit` triggering auto-close (`buffersMap.remove(sid)`) before the poll loop read the buffer. Fixed in `0.5.1-m4`.
- **`AUD-01` verified:** `capabilities.json` reports `embeddings=LOCAL_HASH_128+LLAMA_CPP_NEURAL_READY`.
- **`AUD-02` verified:** `workspaceQuota=8192MiB modelQuota=8192MiB` separated cleanly.
- **`AUD-03` / `AI-09` verified (LLM path + Step 9 self-check):** `qwen2.5-1.5b-instruct-q4-0.gguf` (`1,066,227,232 B`, SHA-256 prefix `dcd819ff094852c3`) parsed as `GGUF v3 arch=qwen2 category=LLM tensors=339 kv=26 loadable=true`. *(Optional real `SD 1.5 Q8_0` GGUF import re-test not included in this export.)*
- **`AUD-04` verified (`Stop` cancel):** Self-Test Step 10 cancelled live mid-stream decode (`cancel=true`, `0 tok`, `228 ms`).
- **`AI-04` / `AI-05` scaled to 1.5B model:** `qwen2.5-1.5b-instruct-q4-0.gguf` loaded CPU in `778 ms` (`params=1777M; size=1011MiB; ctx=2048/32768; threads=4`), generated `7.96–22.54 tok/s` (up to `184 tok / 8162 ms`, thermal `NONE → NONE`), and neural embeddings produced `dim=1536` (`106 ms` self-test; `3079 ms` 4-doc rerank, `topScore=0.674`).
- **Security & permissions (`Step 12 & 13`):** 5/5 policy broker checks PASS; `declared=6` permissions with zero `INTERNET`, `SYSTEM_ALERT_WINDOW`, or `BIND_ACCESSIBILITY_SERVICE`.

## Schema v4 Diagnostic Checksums (`2026-12-24T22:46:53.092Z`)
- `manifest.json`: `d49669d3fe5342b25ec628b5460029198fb05fab001e6ad4d7b7241501640cce`
- `capabilities.json`: `b24b8dbfa8f6a0a180a6222ec377f654516c8ccdf594128cbba1b808dbe5309f`
- `logs.jsonl`: `6689078b222e5296669620a62406a00d28a9a8b11cab1640370b18093362cfad`
- `summary.txt`: `84a1a56efa8f734be541acd762077e7983d6a1725241ff58cac1cf28b20822d5`

## Hardware Runtime Benchmarks
- Vulkan `1.3.284` (driver `2150760496`, gfx+compute, `CORRECT_EXECUTION`), GLES `3.2 V@0800.48`, `npu=UNAVAILABLE (hint=true, nnapiExcluded=true)`.
- `vec_transform_i32_4096:gpu-vulkan-spirv = 0.55 MOps/s (med=14.90ms, p95=15.92ms)`
- `vec_dot_f32_4096:cpu-baseline = 160.66 MFLOP/s (med=0.05ms)`
- `gemm_f32_32x32:cpu-baseline = 423.95 MFLOP/s (med=0.15ms)`
- `stability=true`, `cancel=true`, `Errors=0`, `Logs=70`, `Redactions=none`.

## Owner Real-Device UX Feedback Captured (Addressed in `0.5.1-m4` PR #12)
- Bottom Snackbar overlapped AI chat composer (`Loaded qwen2.5-1.5b-instruct-q4-0...`) → moved to auto-dismissing top floating pill.
- Single-turn chat cleared KV memory → upgraded to multi-turn `nativeGenerateChat` with sliding-window turn trimming.
- Context (`4096`) and output token (`512/1024`) ceilings too small → raised to `1M` max with presets (`2K..1M`) + custom inputs, clamped to model `n_ctx_train` & RAM envelope.
- Missing copy/selection & fenced code block cards → added `SelectionContainer`, Markdown fenced code block cards with 1-tap Copy Code, and full-answer Copy button.
- Misleading `OFFLINE` header badge → replaced with `READY • CPU` / `RUNNING • CPU` / `NO MODEL`.
- Cluttered `Max tokens` chip row above composer → moved into clean Chat Settings `ModalBottomSheet` + slim composer.
- Bottom Navigation `Home` tap from nested sub-screens failed → fixed back-stack popping in `DroidNuxApp.kt`.
- Missing GPU/NPU runtime visibility → added honest Inference Runtimes & Acceleration matrix (`CPU active`, `ggml-vulkan GPU-04 not bundled`, `NPU unavailable`).
- Self-Test Step 3 PTY `echo $token && exit` race → fixed by keeping shell alive until marker is observed.
