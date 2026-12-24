# Device Qualification Evidence — `0.4.2-m4-debug` (`2026-12-24`)

- **Build:** `io.droidnux.app.debug` `0.4.2-m4-debug` (`versionCode = 7`, `compileSdk = 37.2`, `minSdk = 29`, `targetSdk = 36`)
- **Commit / CI:** `852398aff631fe3210d180af5ed4f0fb4b9d54ff` (PR #9 merge ref; merged into `main` at `dde7d8f4feb79d08818268c399b15410d772ff66`) / [`DroidNux CI` `51648584630`](https://github.com/soobujmiah/droidnux/actions/runs/51648584630)
- **Device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro), Android 16 (API 36), `arm64-v8a`, Adreno 825 (Vulkan `1.3.284`), RAM `3261/11233 MB` free/total, storage `57512 MB` free, thermal `NONE`
- **Export timestamp:** `2026-12-24T20:11:21.501Z` (Schema v4)
- **Privacy check:** Redacted logs only (`redactions_applied=[]`). Zero raw prompts, secrets, tokens, or PII.

## Integrity Verification (`checksums.sha256`)

| File | Original Export SHA-256 | Archived File Match |
|---|---|---|
| `manifest.json` | `888fe5288a850d2e5a488afd5ca7208b8869c42cc553064c216d8e47c4c027b9` | **Exact 64/64 match** |
| `capabilities.json` | `5dfe475aa59135d75c2b7369294a39fdf17b35648b2fef708cda85aa12bd21a2` | **Exact 64/64 match** |
| `logs.jsonl` | `bdc00474bb8ac56004fbffaf6152ac5c998e94ffa447fc6663c6d8867e9a50ea` | **Exact 64/64 match** |
| `summary.txt` | `552b30cf89c6ab1f07a038bb81bc433cce8bedb8c94992f6a0b92ce6a00391c2` | Pasted summary + checklist block archived (`be63b6f6a2b04a48368f098a3b5e4bb779c9e352967e926a01ba10ee04d1138c`; differs from standalone ZIP `summary.txt`) |

## Key Verified Results

- **`AI-04` (CPU `llama.cpp v1.2.0`):** Loaded `qwen2.5-0.5b-instruct-q4_0.gguf` (`428,730,208 B`, GGUF v3 `291 tensors / 26 kv`, `630M params`, `403 MiB`) in **`419–451 ms`**. Completed **15 real generations** at **`30.24 – 63.38 tok/s`** (peak `86 tok / 1357 ms = 63.38 tok/s`), thermal **`NONE → NONE`** on all 15 runs, clean unload/reload/restart, zero crashes.
- **`gpu-vulkan-spirv` / `cpu-baseline`:** `14×` GPU `ok=true`, `2×` synthetic GPU→CPU fallback drill `ok=true`, `2×` benchmarks `stability=true cancel=true`.
- **`agent-broker` / `ai-models` / `ai-inference`:** `5/5` policy checks (`4` expected denials), SHA-256 verification ×3, 128-dim lexical embedding rerank (`17 ms`).
- **Terminal / Workspace / SAF:** `exit` auto-close (`17 ms`), SAF import + revoke, `WorkManager` integrity checks (`6 dirs, 5 files` healthy).
- **Honest open items:** `Stop` cancellation was not triggered during this export (all runs finished in `0.5–1.5 s`); the 16 UI checklist rows were left `[PENDING]` manually while runtime logs recorded the observations. GPU `ggml-vulkan` LLM offload, OCR/VLM (`AI-06`), Speech/ASR (`AI-07`), Image/Multimodal (`AI-08`), and NPU (`NPU-01`/`02`) remain open.
