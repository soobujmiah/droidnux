# Physical-Device Diagnostic Evidence — `0.4.3-m4-debug` (2026-12-24)

Redacted Schema v4 diagnostic export submitted by the repository owner from a physical Android device testing the PR #10 merge-ref build.

## Build & Device Metadata

| Field | Value |
|---|---|
| App | `io.droidnux.app.debug` `0.4.3-m4-debug` (`versionCode = 8`, `minSdk = 29`, `targetSdk = 36`, `compileSdk = 37.2`) |
| Build provenance | commit `a7ca117bbb1ceda9a786500bc7f7ed0957036ae9` (PR #10 synthetic merge ref), [`DroidNux CI` run `51662160979`](https://github.com/soobujmiah/droidnux/actions/runs/51662160979) |
| Exported at | `2026-12-24T20:50:55.852Z` (Schema v4) |
| Device | Xiaomi `25053RT47C` (Redmi Turbo 4 Pro), Android 16 (API 36), `arm64-v8a` only |
| Memory / Storage / Thermal | `4252 / 11233 MB` RAM free/total, `55832 MB` free storage, thermal `NONE` |
| GPU / Vulkan | Adreno (TM) 825, OpenGL ES `3.2 V@0800.48`, Vulkan loader `true`, API `1.3.284`, `vkGfx=true`, `vkCompute=true`, driver `2150760496` |
| NPU | `npu_hint_detected=true`, `status=UNAVAILABLE`, `nnapi_default_excluded=true` |
| Linux execution | `l0-bionic-sh` (`L0_BIONIC`, `APP_SANDBOX_ONLY`, `osPageSize=4096B`, `rootfs=0`, `spike=PENDING_DEVICE_SPIKE`) |
| Checklist state | `pass=0 fail=0 skipped=0 pending=16 total=16` (manual toggles not flipped before export) |

## Integrity Verification (`checksums.sha256`)

| File | Original ZIP SHA-256 | Archived SHA-256 | Status |
|---|---|---|---|
| `manifest.json` | `6e89130cdeadf86a44ac60cc022dce14d8a532fb1148ef746e129896727713b9` | `6e89130cdeadf86a44ac60cc022dce14d8a532fb1148ef746e129896727713b9` | **Exact 64/64 match** |
| `capabilities.json` | `54427a707c7ecbc697cccc91f0c3c0e4916059d0718eed918de131b78e5df354` | `54427a707c7ecbc697cccc91f0c3c0e4916059d0718eed918de131b78e5df354` | **Exact 64/64 match** |
| `logs.jsonl` | `53a8507272a42ab87b31bf5c6573f4957757e60d3a2bdcf121996fff467c534d` | `53a8507272a42ab87b31bf5c6573f4957757e60d3a2bdcf121996fff467c534d` | **Exact 64/64 match** (48 entries) |
| `summary.txt` | `05c3c8f3341b971cbe559a5c1430d3b0f251db38403fad63209bcd49a8b2a826` | `ba35e26092c11dd8c9e23fab7299b2ea6427c977c79365b14cfbbc97905e346d` | **Note:** holds the pasted summary + checklist block rather than the standalone ZIP `summary.txt` bytes |

## Key Observed Evidence (`48` log entries, `31` audit events)

- **Real neural embeddings (`AI-05` CPU `llama.cpp v1.2.0`):** Two runs on `qwen2.5-0.5b-instruct-q4_0.gguf` produced **`dim=896`** L2-normalized vectors (`docs=4`, `elapsed=851 ms` / `882 ms`, `topScore=0.452`, `backend=CPU`), cleanly separated from lexical hash rerank (`dim=128`, `21 ms` / `2 ms`, `topScore=0.461`).
- **Local LLM text generation (`AI-04` CPU):** Loaded in `491 ms` (`630M`, `403 MiB`, `ctx=2048/32768`, `threads=4`), generated `71 tokens` in `1362 ms` (**`52.13 tok/s`**, `thermal=NONE->NONE`). **Not yet observed:** mid-stream `Stop` cancel telemetry (`Cancelled tokens=...`).
- **Hardware runtime (`HW-01`, `CPU-01`, `GPU-01`, `HW-02`, `HW-03`, `NPU-03`):** `3×` `cpu-baseline` `CORRECT_EXECUTION`, `1×` `cpu-baseline` `SUSTAINED_STABILITY`, `12×` `gpu-vulkan-spirv` `CORRECT_EXECUTION` (`ok=true`, `fallback=none`), `2×` benchmarks (`stability=true; cancel=true; thermal=NONE->NONE`; `vec_transform_i32_4096:cpu-baseline=66.39 MOps/s`, `vec_dot_f32_4096:cpu-baseline=112.67 MFLOP/s`, `gemm_f32_32x32:cpu-baseline=402.39 MFLOP/s`).
- **Important finding #1 — storage quota rejection:** `2026-12-24T20:48:19.480Z [WARN/ai-models] Model exceeds remaining storage quota (536870912 bytes free). (code=MODEL_QUOTA_EXCEEDED)` — occurred under default `512 MiB` quota before the owner raised quota to `8 GiB` (`quotaBytes=8589934592`).
- **Important finding #2 — diffusion GGUF rejected by LLM engine:** Owner imported `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`1,763,578,176 B`, `sha=d0555243938c...`, GGUF `v3 tensors=1131 kv=0`). `llama.cpp` failed safely (`ERROR/ai-llm: llama_model_load_from_file failed`), confirming that **image diffusion models require a separate Stable Diffusion runtime (`stable-diffusion.cpp` / QNN HTP / LiteRT), not `llama.cpp`**, and GGUF import should parse architecture KV keys before attempting load.
- **Important finding #3 — stale telemetry string:** `capabilities.json` still reports `embeddings=LOCAL_HASH_128` inside `workstation.local_ai_runtime.detail` (hardcoded in `AppContainer.kt:345`).
- **Agent policy broker (`AGT-01..03`, `05..07`):** 5/5 policy evaluations (`ALLOWED`, `2× REQUIRES_CONFIRMATION`, `BLOCKED_OFFLINE_POLICY`, `BLOCKED_PROMPT_INJECTION`).
- **Terminal PTY / WorkManager:** `2×` PTY spawn (`pid=5044`, `pid=5450`), `exit=0` close logged, `2×` WorkManager integrity checks healthy.
