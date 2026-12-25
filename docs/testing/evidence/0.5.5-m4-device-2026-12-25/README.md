# `0.5.5-m4-debug` (code 14) — owner device run E5 (`2026-12-25T14:16:59.011Z`)

GPU-04 build (`droidnux-gpu-debug-apk`, artifact `17851027647`, run `51793901756`) installed and run
on the reference device. This is the **first** export in which llama.cpp ran on the GPU.

| Field | Value (as reported by the owner's pasted export) |
| --- | --- |
| App | `io.droidnux.app.debug` `0.5.5-m4-debug`, code `14`, debug |
| Build | commit `47a45f8777268a7b45901a30b1b274e555fe0204`, workflow `DroidNux CI`, run `51793901756` |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `4191/11233 MB`, thermal `NONE` |
| Section SHA-256 | `manifest.json` `b8e670f09eeeacad…` · `capabilities.json` `fa4e328caaf846c1…` · `logs.jsonl` `3222cda27176e633…` · `summary.txt` `84955e2b110e64c5…` |
| Logs / errors | 34 entries, `errors: []`, no redactions |
| `benchmarks` | **`null`** — the extended suite was not run in this session |

## What the logs prove (GPU path is real)

```
14:14:36 [ai-llm] GPU LLM offload opt-in=ON (bundled=true, runtime=true)
14:14:40 [ai-llm] GPU offload plan: GPU offload requested: 3851M params → n_gpu_layers=99 (ggml-vulkan).
14:14:43 [ai-llm] Loaded model=llama-3.2-3b-instruct-q4_k_m.gguf elapsed=2908ms params=3212M; size=1918MiB; ctx=8192/131072; threads=4; backend=GPU(vulkan,gpuLayers=99)
14:15:06 [bootstrap] DroidNux started v0.5.5-m4-debug (14)          <- process restarted
14:15:20 [ai-llm] GPU offload crash latch cleared by user request   <- the latch tripped, as designed
14:15:28 [ai-llm] GPU offload plan: GPU offload requested: 817M params → n_gpu_layers=99 (ggml-vulkan).
14:15:29 [ai-llm] Loaded model=qwen2.5-0.5b-instruct-q4_0.gguf elapsed=685ms params=630M; size=403MiB; backend=GPU(vulkan,gpuLayers=99)
14:16:23 [ai-inference] Neural embedding rerank dim=896 docs=4 elapsed=14353ms topScore=0.166 backend=GPU(vulkan)
```

## Defects this export exposed (all fixed in `0.5.6-m4`)

1. **Process died ~20 s after offloading the 1.9 GB `llama-3.2-3b` model** with 4191 MB free RAM.
   `GpuOffloadPolicy` had only a 4096M-parameter cap and ignored free RAM. Vulkan keeps a device
   copy **and** a host staging copy, so the new gate requires `2 × GGUF + 1024 MB` free RAM
   (4860 MB here → CPU with a reason; the 403 MiB `qwen2.5-0.5b` needs 1830 MB and still offloads).
   The crash latch worked exactly as intended: it blocked a repeat offload until the owner reset it.
2. **No GPU generation was logged** (`ai_llm_tokens_per_second` still unmeasured) and the first GPU
   embedding call cost **14.3 s** — shaderc compiles ggml's shaders on first use. `0.5.6-m4` runs a
   1-token Vulkan smoke decode inside `nativeLoadModel` and reports `gpuWarmupMs`, so the shader cost
   is paid at load time and a broken driver fails fast instead of mid-chat.
3. **Contradictory export text**: `text=READY_CPU_LOADED` / `capabilities.detail … gpuOffloadRuntime=true`
   in the same export whose logs say `backend=GPU(vulkan,gpuLayers=99)`. Now `READY_GPU_LOADED` +
   `ai_platform.llm_backend`, `gpu_offload_bundled`, `gpu_latch_state`, `gpu_latch_reason`, plus a
   `LlmBackend:` summary line.
4. **Checklist `pass=0 pending=16`** while the same export proved GPU compute ×3, NPU refusal, model
   import and embeddings. Machine-provable checks now auto-pass with an `Auto:` evidence line
   (`Checklist: pass=N (auto=M) …`); owner-recorded statuses still win and manual-only checks
   (`TERM-01a..e`, keyboard/IME judgement) stay `PENDING`.

## Still open

* One Standard benchmark run on `0.5.6-m4` with a **≤ 1 GB GGUF** offloaded, to record
  `ai_llm_tokens_per_second` with `backend=llama.cpp-vulkan` versus the 2.45 tok/s CPU baseline.
* `HW-03` repeatability and the synthetic fallback drill remain owner-only checks.
