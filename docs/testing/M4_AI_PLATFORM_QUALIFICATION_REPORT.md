# M4 AI Platform Qualification Report (`0.4.1–0.4.3-m4`; LLM & Neural Embeddings Verified; M4 Still Open)

> **Consolidated digest:** See [`DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](DEVICE_EVIDENCE_AND_TEST_REPORTS.md) for the single chronological matrix across `0.1.0-m1` → `0.5.0-m4`. PR #10 (`0.4.3-m4`, code `8`) is **merged on `main` at `bff76e2`**; `0.5.0-m4` (`versionCode = 9`, PR #11) adds `AI-09` (`AUD-02` + `AUD-03`), `AUD-01`, `AUD-06`, UI polish, and the 13-step One-Click Self-Test.

- **Document status:** Active honest qualification record (M4 is **NOT** yet closed — GPU LLM offload, Stable Diffusion, `whisper.cpp`, OCR/VLM, NPU, and `Stop` cancel telemetry remain open)
- **Latest device-tested build on `main`:** `0.4.3-m4-debug` (`versionCode = 8`, PR #10 merged at `bff76e2`, tested build `a7ca117bbb1ceda9a786500bc7f7ed0957036ae9`, [`DroidNux CI` `51662160979`](https://github.com/soobujmiah/droidnux/actions/runs/51662160979), archived in [`evidence/0.4.3-m4-2026-12-24/`](evidence/0.4.3-m4-2026-12-24/))
- **Next candidate awaiting CI & device test:** `0.5.0-m4-debug` (`versionCode = 9`, PR #11, `arena/af9c6d40-droidnux`)
- **Prior tested builds:** `0.4.2-m4-debug` (`versionCode = 7`, `852398a` / `51648584630`, [`evidence/0.4.2-m4-2026-12-24/`](evidence/0.4.2-m4-2026-12-24/)) · `0.4.1-m4-debug` (`versionCode = 6`, `7444b28` / `51640774732`)
- **Reference device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro), Android 16 (API 36), `arm64-v8a`, Adreno 825 (Vulkan `1.3.284`, GLES `3.2`), RAM `3996 / 11233 MB` free/total, storage `57598 MB` free
- **Diagnostic bundle:** Schema v4 export (`2026-12-24T18:30:20.857Z`)

## 1. Provenance & CI Verification (`0.4.1-m4`)

- Host C11 PTY / CPU / SPIR-V tests + Khronos `spirv-val`: `PASS`
- `:core:test`: `56/56 PASS`; `:app:testDebugUnitTest`: `24/24 PASS`; Lint: `0 errors / 25 warnings`
- 16 KB ELF alignment: `8/8 .so = 0x4000`
- Merged permissions: `POST_NOTIFICATIONS`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` (WorkManager), `FOREGROUND_SERVICE` (WorkManager), `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` — **zero `INTERNET`**, zero broad storage, zero `AccessibilityService`.
- Debug APK SHA-256: `9adc8394ee4608137e1ef054e9709263d4cbf9e90149baaf3dfdbb2a6d66c463` (`43,347,666 B`)
- Owner export SHA-256 checksums:
  - `manifest.json`: `ef224a2a6dfe6be995bf1f8808ca788cae4a1a9d377e31e6dbcadef28a377eb8`
  - `capabilities.json`: `b5fe7ef47c2fce3d1607c4c3d5a9b8413e124ce6c26683ad5a4bda9f82f9b604`
  - `logs.jsonl`: `81368c3c255886b7485e08e6c35e5bb460949f43e77406612114365824fc9288`
  - `summary.txt`: `3d5481d525916dcb74cdf577114d216e35c2cbcb2d4ed2173aba562fc2aa391b`

## 2. On-Device Results (`15/15` Checklist Checks PASS)

- **`TERM-01a..e` (5/5 PASS):** Line (IME), Bangla composition, Enter/Paste, Live PTY `Ctrl+C`/Tab/Arrows, soft keyboard layout; `exit` auto-closed shell tabs cleanly (`19 ms` / `16 ms`).
- **`GPU-01`, `HW-02`, `HW-03`, `GPU-02`, `GPU-02-DRILL`, `NPU-03`:** `17×` `gpu-vulkan-spirv` `vec_transform_i32` `ok=true`; `3×` synthetic GPU→CPU fallback drill `ok=true`; benchmarks `stability=true cancel=true` (`vec_transform_i32_4096=0.53 MOps/s`, `vec_dot_f32_4096=144.83 MFLOP/s`, `gemm_f32_32x32=380.49 MFLOP/s`); `npu=UNAVAILABLE (nnapiExcluded=true)`.
- **`SYS-01`:** Stop All confirmation and tab close logging verified.
- **`AI-01` / `AI-02` / `SEC-07`:** Imported `qwen2.5-0.5b-instruct-q4_0.gguf` (`428,730,208 B`, GGUF v3 `291 tensors / 26 kv`, SHA-256 `7671c0c304e6ce5a…`) under `8 GiB` quota (`quotaBytes=8589934592`).
- **`AI-05` (lexical baseline):** `22×` 128-dim deterministic FNV-1a feature-hash cosine similarity rerank runs (`2–19 ms`). **Honesty note:** lexical math only — NOT neural transformer embeddings.
- **`AGT-05` (`AGT-01..03`, `05..07`):** `5/5` policy drills evaluated; `4` expected policy denials logged; zero crashes.
- **`workstation.local_ai_runtime`:** `AVAILABLE (E2)`.

## 3. Honest Working vs Remaining Gaps (Why M4 Is NOT Closed Yet)

| Subsystem | Actual Status after `0.4.1-m4` | Next Work / Evidence Required |
|---|---|---|
| CPU C11 kernels (`libdroidnux_runtime.so`) | **Working (`VERIFIED`)** | — |
| Model import / GGUF v3 / SHA-256 | **Working (`VERIFIED`)** | — |
| Lexical embeddings (`LOCAL_HASH_128`) | **Working (`VERIFIED`, non-neural)** | Optional neural embeddings via `llama.cpp` |
| Agent policy broker (`ADR-0005`) | **Working (`VERIFIED`)** | `AGT-04` multi-agent supervisor (`NOT_STARTED`) |
| GPU compute (`gpu-vulkan-spirv`) | **Partial** (`vec_transform_i32` test kernel + synthetic fallback) | `ggml-vulkan` LLM offload NOT enabled yet |
| **`AI-04` Text generation (local LLM)** | **`VERIFIED` (CPU scope, `0.4.2-m4`)** | Pinned `ggml-org/llama.cpp` `v1.2.0` (`7b923e60`, MIT) verified on Xiaomi `25053RT47C` (`852398a` / `51648584630`, [evidence](evidence/0.4.2-m4-2026-12-24/)): `qwen2.5-0.5b-instruct-q4_0.gguf` loads in **`419–451 ms`**, **15 real generations at `30.24–63.38 tok/s`**, thermal `NONE → NONE`, zero crashes. **GPU `ggml-vulkan` offload remains deferred** (`ggml_vk_add_shaderc()` requires bundling `shaderc` + `glslang` + `SPIRV-Tools`, ~25–35 MB/ABI + heavy CI compile). |
| `AI-05` Embeddings / reranking | **`VERIFIED` (lexical 128-dim + neural `dim=896` CPU)** | `0.4.3-m4-debug` (`a7ca117` / `51662160979`, [`evidence/0.4.3-m4-2026-12-24/`](evidence/0.4.3-m4-2026-12-24/)) verified real `llama.cpp` `LLAMA_POOLING_TYPE_LAST` `dim=896` embeddings on `qwen2.5-0.5b-instruct-q4_0.gguf` (`851 ms` / `882 ms`, `topScore=0.452`) alongside `dim=128` lexical hash (`2 ms` / `21 ms`). **Stale string bug:** `AppContainer.kt:345` still reports `embeddings=LOCAL_HASH_128`. |
| `AI-06` Vision / OCR | **Unbundled (`UNAVAILABLE`)** | No VLM (`mmproj`) or OCR engine bundled |
| `AI-07` Speech / Audio | **Unbundled (`UNAVAILABLE`)** | Candidate `whisper.cpp v1.9.6` (MIT, isolated CMake build) documented |
| `AI-08` Image / Multimodal (Stable Diffusion) | **Unbundled (`UNAVAILABLE`)** | `0.4.3-m4` imported `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`1.76 GB`, `v3 tensors=1131 kv=0`); safely rejected by `llama.cpp`. CPU/Vulkan/OpenCL/QNN design recorded in [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](../architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) (`AI-09`, `AI-13`). |
| `NPU-01` / `NPU-02` NPU backend | **Unbundled (`UNAVAILABLE` / `NOT_STARTED`)** | `SM8735` missing from published LiteRT Qualcomm SoC list; QNN SDK license/enum check required |
| `ADR-0002` L1 Linux rootfs | **`PENDING_DEVICE_SPIKE`** | `zproot` vs `PRoot` isolated spike |

## 4. `0.4.3-m4-debug` Device Findings Summary (`2026-12-24T20:50:55.852Z`)

- **Real neural embeddings (`dim=896`):** 2× runs (`851 ms`, `882 ms`, `docs=4`, `topScore=0.452`, `backend=CPU`).
- **Text generation (`AI-04` CPU):** 1× load (`491 ms`), `71 tok / 1362 ms = 52.13 tok/s`, `thermal=NONE->NONE`. Mid-stream `Stop` cancellation log (`Cancelled tokens=...`) **not yet captured**.
- **Quota UX finding (`AUD-02`):** `MODEL_QUOTA_EXCEEDED (536870912 bytes free)` triggered under default `512 MiB` quota before owner raised quota to `8 GiB`.
- **Diffusion GGUF finding (`AUD-03`):** `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` imported cleanly (`sha=d0555243938c`, `v3 tensors=1131 kv=0`) and safely failed `llama_model_load_from_file`. Requires `AI-09` GGUF KV architecture validator + `AI-13` Stable Diffusion runtime.
- **Hardware & Agent checks:** `12×` `gpu-vulkan-spirv` `ok=true`, `3×` `cpu-baseline` `CORRECT_EXECUTION`, `1×` `SUSTAINED_STABILITY`, `2×` benchmarks (`stability=true cancel=true`), `5/5` `agent-broker` drills, `2×` WorkManager healthy, `2×` PTY sessions (`exit=0`).
- **Manual checklist:** `0/16` toggled before export. SHA-256 exact 64/64 match confirmed for `manifest.json`, `capabilities.json`, and `logs.jsonl` ([`checksums.sha256`](evidence/0.4.3-m4-2026-12-24/checksums.sha256)).
