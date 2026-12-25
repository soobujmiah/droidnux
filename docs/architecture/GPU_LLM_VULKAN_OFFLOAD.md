# GPU LLM offload (`ggml-vulkan`) — build, runtime and verification contract

**Feature ID:** `GPU-04` · **Slice:** 4x-D · **Status:** code + CI build landed in `0.5.5-m4`; device speed/thermal acceptance **pending owner run**

This document is the contract for running llama.cpp generation on the Adreno GPU.
It states exactly what is built, what is *not* built, and how a run is proven — so no
"GPU accelerated" claim can be made from a log line alone.

## 1. What was missing before `0.5.5-m4`

`libdroidnux_llama.so` was compiled CPU-only:

```
target_link_libraries(droidnux_llama llama android log)   # no ggml-vulkan, no libvulkan
mparams.n_gpu_layers = 0;                                 # hard-coded CPU
```

The Models tab therefore reported `GPU Vulkan (ggml-vulkan) NOT BUNDLED`, and the
`ai_llm_tokens_per_second` row measured the CPU path only. That was correct, not a bug —
but it is also why a "GPU LLM" claim was impossible.

## 2. What `0.5.5-m4` adds

### 2.1 Build (`app/src/main/cpp/CMakeLists.txt`, `cmake/FindVulkan.cmake`)

| Piece | Detail |
| --- | --- |
| Flag | `-DDROIDNUX_GPU_OFFLOAD=ON` (Gradle: `-PdroidnuxGpuOffload=true`) — **default OFF** |
| Backend | `GGML_VULKAN=ON`; `ggml-vulkan` is linked through `ggml` (static, `ggml_add_backend_library`) |
| Shader compiler | `shaderc` + `glslang` + `SPIRV-Tools`, sha256-pinned by ggml (`ggml/src/ggml-vulkan/cmake/shaderc/sources.json`), cross-compiled per ABI and statically linked |
| Shaders | GLSL embedded as text (`embed-shader-sources.cmake`), compiled to SPIR-V at first use — no host `glslc`, no extra `.so` to package |
| Loader | `libvulkan.so` from the **NDK sysroot stub**; the device loader is used at runtime, the stub is never packaged in the APK |
| `FindVulkan` | Android-only shim resolving `<ndk>/toolchains/llvm/prebuilt/*/sysroot` headers + `libvulkan.so`; fails loudly instead of silently producing a CPU shim |

The default release/debug artifacts produced by the main CI job are unchanged CPU-only builds.

### 2.2 Native (`llama_jni.cpp`)

* `nativeLoadModel(modelPath, nCtx, nThreads, nGpuLayers)` — `n_gpu_layers` is clamped to `0..1024`
  and forced to `0` in any build where `llama_supports_gpu_offload()` is false.
* `nativeGetLoadedGpuLayers(handle)` / `nativeIsGpuOffloadActive(handle)` — the applied layer count
  and the confirmed offload state, never inferred on the Kotlin side.
* `nativeGpuOffloadBundled()` — compile-time truth (`DROIDNUX_GPU_OFFLOAD_BUNDLED`).
* `nativeSystemInfo()` now lists registered ggml devices (`devices=CPU,Vulkan0`).
* Model summary carries `backend=GPU(vulkan,gpuLayers=N)` or `backend=CPU`.

### 2.3 Runtime policy (`core/…/ai/GpuOffloadPolicy.kt`, `GpuOffloadGuard.kt`)

`n_gpu_layers > 0` requires **all** of:

1. `supportsGpuOffload` — the backend is compiled in *and* ggml registered a Vulkan device;
2. `AppSettings.aiGpuOffloadEnabled` — explicit user opt-in (AI tab switch, default **off**);
3. unlatched `GpuOffloadGuard` — no previous GPU crash/hard failure marker in `noBackupFilesDir`;
4. model estimate ≤ `4096M` params (GGUF size / 0.5 byte-per-param);
5. **free RAM ≥ `2 × GGUF + 1024 MB`** — ggml-vulkan keeps a device-local copy *and* a host staging
   copy. Measured on `25053RT47C`: a 1918 MiB `llama-3.2-3b-q4_k_m` (needs 4860 MB) killed the app
   ~20 s after load with 4191 MB free, while a 403 MiB `qwen2.5-0.5b-q4_0` (needs 1830 MB) ran fine.

Any refusal returns CPU with that arithmetic spelled out in the log, e.g.
`CPU only: GPU offload needs about 4860 MB free RAM for a 1918 MB model …; device has 4191 MB free.`

### 2.4 Load-time GPU smoke (`gpuWarmupMs`)

shaderc compiles ggml's shaders on first use; the first GPU embedding call cost **14,353 ms** on
device (E5) versus 1,524 ms on CPU. `nativeLoadModel` therefore runs a **1-token Vulkan decode**
when offload is active, before the handle is returned:

* the shader/pipeline cost is paid at load, not on the user's first question;
* `handle->gpu_warmup_ms` is reported as `gpuWarmupMs=` in the model summary and the export;
* `rc != 0` unloads the model and returns an actionable error (turn offload off / smaller model)
  instead of dying mid-chat.

Every non-offloading path logs a reason such as `CPU only: this build has no ggml-vulkan backend`.

Latch lifecycle: `onAttemptStarted()` before the first GPU touch → `onSessionHealthy()` after a
complete GPU token stream → `onAttemptFailed(reason)` on load failure. A latched build keeps
running on CPU until the user presses **Reset GPU crash latch**. Adreno's `libllvm-qgl.so`
`CreateQGLCProgram` segfault (leehack#2) is a native crash that Kotlin cannot catch; the latch is
the mitigation, not a guarantee.

## 3. Producing a GPU-capable APK

```bash
./gradlew :app:assembleDebug -PdroidnuxGpuOffload=true
# or: DROIDNUX_GPU_OFFLOAD=true ./gradlew :app:assembleDebug
```

CI job `gpu-offload-apk` (push to `main` / `arena/**`, arm64-only artifact) builds it and uploads
`droidnux-gpu-debug-apk` with `vulkan-backend.txt`.

**Proven on CI (`0.5.5-m4`, run `51791009610`):**

| Fact | Value |
| --- | --- |
| GPU debug APK | `23,271,918 B` (artifact `17851027647`) |
| `lib/arm64-v8a/libdroidnux_llama.so` | `24,604,488 B`, `align=0x4000`, `vulkan=linked`, markers `ggml_vk_`, `ggml_vulkan`, `glslang` |
| NDK Vulkan toolchain | `sysroot/usr/include/vulkan/vulkan.h` + `sysroot/usr/lib/aarch64-linux-android/33/libvulkan.so`; **no** `vulkan.hpp` in the NDK → CMake fetches sha256-pinned Vulkan-Headers `1.3.296` |
| CPU-only artifacts | unchanged path: debug `21,377,574 B` (`17851461126`), unsigned release `8,118,063 B` (`17850812456`) |

### 3.1 First device result (E5, `0.5.5-m4`, 2026-12-25)

`backend=GPU(vulkan,gpuLayers=99)` was observed for two models (`630M` in 685 ms, `3212M` in 2908 ms)
— the offload path is real. Two defects came out of that run and are fixed in `0.5.6-m4`:

| Symptom | Root cause | Fix |
| --- | --- | --- |
| Process died ~20 s after offloading the 1.9 GB model | no RAM gate; Vulkan peak ≈ 2 × GGUF | `2 × GGUF + 1024 MB` free-RAM requirement |
| First GPU embedding 14.3 s; no tok/s yet | shaderc shader compile on first use | load-time 1-token smoke + `gpuWarmupMs` |
| Export said `text=READY_CPU_LOADED` while logs said GPU | status string hard-coded CPU | `READY_GPU_LOADED` + `ai_platform.llm_backend` / `gpu_latch_state` |
| Checklist `pass=0 pending=16` with proof in logs | hints were display-only | machine-evidence auto-pass with `Auto:` notes | The job fails unless all of:

* `readelf -dW libdroidnux_llama.so` shows a `libvulkan.so` `DT_NEEDED` entry;
* the `.so` string table contains at least two of `ggml_vk_`, `ggml_vulkan`, `glslang`;
* LOAD segments keep 16 KiB alignment;
* **no** `libvulkan.so` is packaged inside the APK (the system loader must be used).

### 3.2 Second device run (E6, `0.5.6-m4`): GPU tok/s works, answer quality did not

`0.5.6-m4` produced the first complete Standard suite on the device:

| Row | Value |
| --- | --- |
| `ai_llm_tokens_per_second` | **17.79 tok/s**, `backend=llama.cpp-vulkan` (CPU baseline 2.45 tok/s → **7.3×**) |
| `ai_llm_ttft_ms` | 724 ms |
| Model load | 11,989 ms, of which `gpuWarmupMs=11,344` (shaderc compiles ggml's shaders once per process) |
| GPU embedding rerank | 3,426 ms (E5: 14,353 ms — the warmup moved the cost to load time) |
| `ai_answer_language_bangla` | **FAILED** — 96 tokens of near-uniform noise, *after* a greedy strict retry |

The last row matters: greedy sampling cannot produce
`Kardashianbarabarachurchpreciengopreci沽 '\'قيقओebra脖琐أجر …`, so either the checkpoint is unusable
or ggml-vulkan returns wrong logits on this driver. `0.5.7-m4` answers that in one run:

1. The suite runs one greedy completion on the loaded backend.
2. `LlmCoherence` classifies it: a token counts only when **every** letter is Latin or Bengali, and at
   least 60 % of tokens must be such words. Corrupt logits give a soup of scripts with no word
   boundaries, which the guard rejects.
3. If the text is not word-like *and* the session is GPU-offloaded, the app reloads the same model
   with `gpuLayers=0`, replays the identical prompt, and exports both excerpts.
4. `ai_llm_backend_coherence` PASSES when the device backend is coherent; it reports
   `GPU numerics suspected` when only the CPU reference is, and `checkpoint is at fault` when
   neither is. In the GPU case the session switches to CPU and the offload latch is tripped, so the
   user keeps a working assistant while `ai_platform.llm_coherence` records the truth.

## 4. Verification on device (owner, one run)

1. Install `droidnux-gpu-debug.apk` (arm64), open **AI → Models**, confirm the GPU row says
   `READY` (backend bundled + device registered) instead of `NOT BUNDLED`.
2. Import the LLM GGUF, enable **Offload layers to GPU**, load the model.
   Expected log: `GPU offload plan: GPU offload requested: …M params → n_gpu_layers=99` and
   `backend=GPU(vulkan,gpuLayers=99)`.
3. Use a **≤ 1 GB** GGUF (a larger model is refused on CPU with the RAM arithmetic), generate one
   answer, then run the Standard benchmark once. The suite now also produces
   `ai_llm_backend_coherence`, the GPU-vs-CPU A/B described in §3.2.
   Evidence required in the export: `ai_llm_tokens_per_second` with `tokens_per_second` **greater
   than the CPU baseline** (CPU baseline on `0.5.4-m4`: 2.45 tok/s at ctx 8192) and the same
   `backend=GPU(...)` string in the `ai_platform` section.
4. If the app dies during load/generate, relaunch: the row must show `LATCHED`, the app must stay
   on CPU, and the export must contain the `IN_FLIGHT` marker timestamp. That is a *successful*
   latch test, not a mystery failure.

## 5. Honest limitations

* Hugging Face / QNN **NPU** is still not bundled; this slice is GPU only.
* shaderc increases the GPU APK size substantially; it is not part of the main release artifact.
* The GPU path is **opt-in and experimental**. A CPU-only build is still the default and remains the
  reference for all benchmark rows unless `backend=GPU(...)` is printed for that run.
* If the Adreno driver crashes reproducibly, the correct outcome is a documented deferral with the
  latch evidence in `docs/testing/`, not a "GPU is faster" claim.
* Speed is not quality: E6 measured 17.79 tok/s on the GPU while the same session produced
  non-word text, which is why `0.5.7-m4` gates the backend on a coherence check before any
  "GPU is the better backend" claim is repeated.
* The first model load in a process pays the shaderc shader compile (`gpuWarmupMs`, ~11 s on the
  reference device). That cost is now visible in the export instead of appearing on the user's first
  question.
