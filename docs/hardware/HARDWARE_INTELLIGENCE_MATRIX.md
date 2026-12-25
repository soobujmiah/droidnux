# DroidNux Hardware Intelligence & Unified Acceleration Architecture

- **Document status:** Research, classification, and target architecture specification ONLY — **implementation NOT started** beyond verified M3/M4 CPU & minimal Vulkan baselines.
- **Reference target device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, codename `onyx`, board `sun`) — Qualcomm **Snapdragon 8s Gen 4 (`SM8735`, 4 nm TSMC N4P)**, **Adreno 825 GPU**, **Hexagon NPU**, **Spectra 18-bit Triple AI ISP**, **Qualcomm Sensing Hub**, **Android 16 (API 36)**, `arm64-v8a` only, kernel `6.6.118`, `12 GB` RAM (`11,233 MB` visible in Android), `UFS 4.x`, `LPDDR5X`.
- **Sources:** Qualcomm [Snapdragon 8s Gen 4 Product Brief](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/Product-Brief-Snapdragon-8s-Gen-4.pdf) & [product page](https://www.qualcomm.com/smartphones/products/8-series/snapdragon-8s-gen-4-mobile-platform), Xiaomi `25053RT47C` [device telemetry (`0.4.2-m4` / `0.4.3-m4`)](../testing/evidence/0.4.3-m4-2026-12-24/), [Google LiteRT Qualcomm NPU docs](https://developers.google.com/edge/litert/next/qualcomm), [Android CameraX/Camera2 Extensions](https://developer.android.com/media/camera/camera2/extensions-api), [AOSP Audio Preprocessing](https://source.android.com/docs/core/audio/implement-pre-processing), [Android SensorManager](https://developer.android.com/reference/android/hardware/SensorManager), [qualcomm/sensinghub](https://github.com/qualcomm/sensinghub), [Qualcomm OpenCL Guide](https://docs.qualcomm.com/bundle/publicresource/80-NB295-11_REV_C_Qualcomm_Snapdragon_Mobile_Platform_Opencl_General_Programming_and_Optimization.pdf), [lfdevs/mesa-for-android-container](https://github.com/lfdevs/mesa-for-android-container), and [leehack/stable-diffusion-native#2](https://github.com/leehack/stable-diffusion-native/issues/2).

> **Hard distinction rule:** *Silicon presence ≠ Android app accessibility ≠ verified DroidNux execution.* Hardware claims below strictly use the 5 status values: **`VERIFIED`**, **`AVAILABLE`**, **`CONDITIONAL`**, **`RESEARCH REQUIRED`**, **`UNSUPPORTED`**.

---

## 1. Reference Silicon vs Observed Device Reality (`SM8735` / `25053RT47C`)

| Subsystem | Confirmed Silicon Spec (`SM8735` Official Brief) | Observed on `25053RT47C` (`0.4.3-m4` Export) | Android App Boundary |
|---|---|---|---|
| CPU | 8-core ARMv9: `1× Cortex-X4 @ 3.21 GHz`, `3× A720 @ 3.01 GHz`, `2× A720 @ 2.80 GHz`, `2× A720 @ 2.02 GHz`, 8 MB L3 + 6 MB SLC | `arm64-v8a` only, 8 cores, `ARM64 NEON + DotProd + I8MM`, `libdroidnux_runtime.so` + `libdroidnux_llama.so` loaded | Full user-space access (`pthreads`, SIMD, NDK); no core-pinning/freq locking without root |
| GPU | Adreno 825 (sliced architecture, RT/GI, 1024 shading units reported externally), 10-bit HDR | OpenGL ES `3.2 V@0800.48`, Vulkan loader `true`, API **`1.3.284`**, `vkGfx=true`, `vkCompute=true`, driver `2150760496` | Vulkan `1.3` & GLES `3.2` public; **OpenCL requires `<uses-native-library android:name="libOpenCL.so" android:required="false"/>` on Android 12–16**; Mesa/Turnip only inside Linux guest userspace (KGSL) |
| NPU | Hexagon NPU (scalar/vector/tensor, Hexagon Direct Link, INT4/INT8, 2× shared memory) | Read-only hint `npu_hint_detected=true` (`/vendor/lib64/*`), `status=UNAVAILABLE`, `nnapi_default_excluded=true` | **No public NPU API** (NNAPI deprecated API 35). Vendor QNN/QAIRT SDK or LiteRT needed; **`SM8735` is NOT listed on Google's official LiteRT Qualcomm supported SoC page (`SM8850/SM8750/SM8650/SM8550/SM8475/SM8450`)** — verify exact `QnnTypes.h` SoC ID before committing |
| DSP / Audio | Hexagon DSP + Qualcomm Aqstic codec/amp | Not yet probed by DroidNux | Public `AAudio`/Oboe, `AudioEffect` (`AEC`, `NS`, `AGC`); proprietary Hexagon Audio DSP programming unavailable to ordinary apps |
| ISP / Camera | Spectra 18-bit Triple AI ISP (semantic segmentation, Night Vision 2.0, HDR, 3A, MCTF, Bokeh) | Not yet probed by DroidNux | Camera2/CameraX + OEM Extensions (`NIGHT`, `HDR`, `BOKEH`, `FACE_RETOUCH`, `AUTO`); raw 18-bit ISP graphs / firmware segmentation pipelines are OEM-private |
| Sensing Hub | Qualcomm Sensing Hub (dual micro-NPUs, always-sensing camera, INT4 audio/sensor) | Not yet probed by DroidNux | Public `SensorManager` (wake-up & non-wake-up sensors, batching). Direct QSH (`qualcomm/sensinghub` QMI/GLINK) & Always-Sensing Camera require OEM/system privileges |
| OS / Kernel | Shipped Android 15 (HyperOS 2); observed **Android 16 (API 36)**, kernel `6.6.118` | `osPageSize=4096B` (CI still enforces `0x4000` 16 KB ELF LOAD alignment), `thermal=NONE`, `power_save=false` | SELinux + seccomp + HyperOS background killer; zero root assumed |

*Discrepancy flag:* GitHub issue `google-ai-edge/LiteRT#7516` describes an `SM8845` (`soc_id=685`, Hexagon `v81`) device as "Snapdragon 8s Gen 4", while Qualcomm's official Product Brief and `25053RT47C` telemetry confirm Redmi Turbo 4 Pro uses **`SM8735`**. Treat `SM8845` and `SM8735` as **distinct silicon IDs** until verified directly via `Build.SOC_MODEL` and QAIRT SDK headers on the owner's device.

---

## 2. Category Catalogs (A–F)

### A. CPU Capabilities (20 Service Categories)

| # | Service Category | Practical Android Mechanism | Keep CPU-First Even With GPU/NPU? | Status |
|---|---|---|---|---|
| 1 | General-purpose computation | Kotlin/JVM + C11/C++17 NDK | **Yes** (control flow, branching, orchestration) | `VERIFIED` |
| 2 | ARM64 SIMD / NEON / DotProd / I8MM | Clang NDK `-march=armv8.2-a+dotprod+i8mm` / `ggml-cpu` | **Yes** for small tensors/vectors (`<64 KB`) | `VERIFIED` (`llama.cpp`); `AVAILABLE` (`runtime_cpu.c` lacks intrinsics) |
| 3 | Cryptographic operations | Android Keystore / `BoringSSL` / `OpenSSL` / ARMv8 Crypto (`aes/sha2`) | **Yes** (side-channel safety, HW crypto instructions) | `AVAILABLE` (SHA-256 `VERIFIED`; AES/Ed25519 vault `NOT_STARTED`) |
| 4 | Compression / decompression | `zlib` / `zstd` / `lz4` / `brotli` C/C++ | **Yes** (serial bitstreams, low latency) | `AVAILABLE` (`java.util.zip` used) |
| 5 | Data encoding / decoding | JSON/Protobuf/CBOR/Base64/UTF-8 | **Yes** | `VERIFIED` (`kotlinx.serialization`) |
| 6 | Audio processing (scalar/SIMD) | Resampling, gain, biquad EQ, PCM framing | **Yes** for low-latency small buffers | `AVAILABLE` |
| 7 | Image processing (CPU) | PNG/JPEG/WebP decode, crop, resize, color space (`libjpeg-turbo`/`libyuv`) | Small images yes; large filters → GPU | `AVAILABLE` |
| 8 | Video processing (CPU fallback) | Frame muxing/demuxing, subtitles, software decode fallback | Demux/mux yes; H.264/HEVC/AV1 → `MediaCodec` | `AVAILABLE` |
| 9 | Mathematical computation | Scalar/BLAS/LAPACK, stats, linear algebra | Small matrices yes (`gemm_f32_32x32` `402 MFLOP/s`) | `VERIFIED` |
| 10 | Signal processing (DSP-on-CPU) | FFT (`KissFFT`/`FFTW`/`NEON`), FIR/IIR, VAD (`WebRTC VAD`) | **Yes** when buffer `<10 ms` | `AVAILABLE` |
| 11 | Sensor processing | Quaternion math, Kalman/Madgwick/Mahony filters | **Yes** (sub-millisecond, zero wakeup cost) | `AVAILABLE` |
| 12 | Database & indexing | `SQLite` + `FTS5`, HNSW/flat cosine search, inverted index | **Yes** | `AVAILABLE` (flat cosine `VERIFIED`) |
| 13 | Background task execution | `WorkManager` / coroutines / bounded pools | **Yes** | `VERIFIED` |
| 14 | Scheduling & workload mgmt | DAG scheduler, broker policy, priority queues | **Yes** | `VERIFIED` (broker) / `AVAILABLE` (DAG) |
| 15 | Memory optimization | `mmap`, arena allocators, `KV`-cache paging, LMK trimming | **Yes** | `AVAILABLE` (`mmap` via `llama.cpp`) |
| 16 | Parallel processing | `std::thread`, OpenMP, Kotlin `Dispatchers.Default` | **Yes** (bounded by big/little cores & thermals) | `AVAILABLE` (`GGML_OPENMP=OFF` currently) |
| 17 | File processing | SAF streaming, SHA-256 hashing, atomic rename, tar/zip | **Yes** (I/O bound) | `VERIFIED` |
| 18 | Networking & protocol parsing | HTTP/2, TLS, SSH, RFB/VNC framing, JSON-RPC | **Yes** (protocol state machines) | `AVAILABLE` (offline-only today) |
| 19 | Traditional computer vision | Edge/Sobel, contour, FAST/ORB, homography, QR/barcode | Small frames yes; heavy CV → GPU/NPU | `AVAILABLE` |
| 20 | Rule-based intelligence & automation | Policy broker, regex prompt-injection guard, state machines | **Yes** (deterministic, zero hallucination) | `VERIFIED` (`AGT-05`) |

### B. GPU Capabilities (20 Service Categories) & API Evaluation

- **Interface evaluation on Android 16 (`SM8735` / Adreno 825):**
  - **Vulkan Compute (`1.3.284`):** Primary cross-vendor Android GPU compute API. Verified bit-exact for `vec_transform_i32` on `25053RT47C`. **Caveats:** `ggml-vulkan` requires bundling `shaderc` + `glslang` + `SPIRV-Tools` (~25–35 MB/ABI + heavy compile); upstream **`leehack/stable-diffusion-native#2` (Sep 2026)** and `llama.cpp#12421` report Adreno `libllvm-qgl.so` (`CreateQGLCProgram`) crashes on certain `ggml` pipelines — requires an explicit physical-device smoke test and fail-safe kill-switch before defaulting ON!
  - **OpenCL (`Adreno` vendor `libOpenCL.so`):** Adreno 7xx/8xx support OpenCL 3.0 full profile (`Qualcomm 80-NB295-11`), **but** on Android 12–16 apps **must** declare `<uses-native-library android:name="libOpenCL.so" android:required="false" />` AND **must never bundle `libOpenCL.so` inside the APK** (link stub ICD only). Non-Snapdragon devices (e.g., Pixel, many Mali phones) often omit OpenCL. **Caveat:** `stable-diffusion.cpp` OpenCL was slower than CPU (`8.2 s` vs `6.1 s`) on Adreno 750 in third-party benchmarks (`leehack#2`).
  - **OpenGL ES `3.2`:** Reliable for 2D/3D UI/shader preview and legacy compute shaders (`GLES 3.1+`). Not preferred for LLM/diffusion compute due to driver/buffer-sharing limits (e.g., LiteRT `CreateSharedMemoryManager` issue `#2292`).
  - **Mesa / Turnip / Freedreno / Zink / `clvk`:** **Linux guest userspace ONLY** (PRoot/Chroot/LXC accessing `/dev/kgsl-3d0` — **NOT** standard Android APK native code). `lfdevs/mesa-for-android-container` (`Mesa 26.0+` / `26.3+`) lists **Adreno 825 explicitly supported** for OpenGL, GLES, and Vulkan; `clvk` translates OpenCL → SPIR-V → Turnip for glibc guests. Requires device spike and SELinux/KGSL access check on Xiaomi HyperOS (`25053RT47C`) before claiming support!
  - **No desktop GPU assumptions:** No CUDA, no ROCm, no desktop Vulkan extensions (`VK_KHR_cooperative_matrix` / FP16/BF16 assumptions must be queried dynamically), no discrete VRAM (unified LPDDR5X shared with OS).

| # | GPU Service Category | Recommended Interface | Status |
|---|---|---|---|
| 1 | General-purpose GPU compute | Vulkan `1.3` compute shaders (`dlopen`) | `VERIFIED` (single kernel `vec_transform_i32`) |
| 2 | Vulkan Compute pipelines | Vulkan `1.3` persistent pipeline cache | `AVAILABLE` (current code recreates pipeline/run) |
| 3 | OpenCL compute | Vendor `libOpenCL.so` (`<uses-native-library>`) | `CONDITIONAL` (Snapdragon/OEM driver + manifest rule) |
| 4 | Matrix operations (GEMM/GEMV) | Vulkan `1.3` / OpenCL / `ggml-vulkan` | `CONDITIONAL` (pending shader cache & Adreno stability test) |
| 5 | Tensor operations | Vulkan / LiteRT GPU (ML Drift) / OpenCL | `CONDITIONAL` |
| 6 | Parallel numerical computation | Vulkan compute (precompiled SPIR-V) | `AVAILABLE` |
| 7 | Image processing (filters, resize, blend) | Vulkan / GLES `3.2` / `AGSL` (`RuntimeShader` API 33+) | `AVAILABLE` |
| 8 | Image transformations (warp/perspective) | Vulkan / GLES `3.2` | `AVAILABLE` |
| 9 | Image filtering (blur/sharpen/bilateral) | `AGSL` / Vulkan compute | `AVAILABLE` |
| 10 | Real-time visual effects | `AGSL` / GLES `3.2` / Vulkan | `AVAILABLE` |
| 11 | Video processing (frame shaders) | `MediaCodec` + `SurfaceTexture` + GLES/Vulkan | `AVAILABLE` |
| 12 | Video enhancement (upscale/denoise) | Vulkan / OpenCL (non-AI) or NPU/GPU ML | `RESEARCH REQUIRED` (thermal cost) |
| 13 | Computer vision primitives | Vulkan compute / OpenCL / `OpenCV` OpenCL | `AVAILABLE` |
| 14 | Graphics rendering (Compose/Linux GUI) | Skia/Vulkan (Android); Turnip/Freedreno/VirGL (L3 guest) | `AVAILABLE` (Android); `CONDITIONAL` (L3 guest) |
| 15 | 2D / 3D rendering | GLES `3.2` / Vulkan `1.3` (guest: Freedreno/Turnip) | `AVAILABLE` |
| 16 | Scientific computation (stencils/FFT) | Vulkan `1.3` FP32/FP16 | `AVAILABLE` (check FP64 absence!) |
| 17 | Simulation (particle/physics) | Vulkan compute | `AVAILABLE` |
| 18 | Parallel data processing (map/reduce/scan) | Vulkan subgroups (`VK_KHR_shader_subgroup_*`) | `AVAILABLE` |
| 19 | GPU-based model inference (LLM/SD/VLM) | `ggml-vulkan` / `ggml-opencl` / LiteRT GPU | `CONDITIONAL` (Adreno `CreateQGLCProgram` risk + `shaderc`) |
| 20 | GPU workload scheduling | Queue arbitration + `ThermalStatus` + `GpuGuard` crash latch | `RESEARCH REQUIRED` (no OS GPU preemption guarantee) |

### C. NPU Capabilities (17 Service Categories) & Model Requirement Taxonomy

> **Critical rule:** TTS, speech recognition (ASR), object detection, face recognition, segmentation, and generative AI are **NEVER model-free**, even when weights are preinstalled by Android/OEM/Play Services.

| Taxonomy Class | Definition | Examples | DroidNux Treatment |
|---|---|---|---|
| **1. Model-Independent Computation** | Pure math/tensor/kernel execution with zero learned weights | MatMul, Conv, Elementwise, Softmax, LayerNorm, FFT, Quant/Dequant, Transpose | Allowed as raw compute ops (if vendor API permits arbitrary graphs) |
| **2. System / OEM-Provided AI Models** | Pre-trained weights hidden in OS/GMS/OEM firmware | CameraX `NIGHT`/`HDR`, ML Kit downloaded models, Android System Intelligence, OEM Always-Sensing gestures | Label explicitly `SYSTEM_MODEL` / `OEM_MODEL` (never "model-free"); respect privacy & offline limits |
| **3. User-Supplied AI Models** | Weights imported/selected by the user via SAF or explicit download | `qwen2.5-0.5b-instruct-q4_0.gguf`, `stable-diffusion-v1-5-*.gguf`, `whisper-*.bin` | Label `USER_MODEL`; verify SHA-256, license, arch, backend compatibility |
| **4. Model-Dependent NN Inference** | Compiled/quantized graphs tied to a specific SoC/runtime | Qualcomm AI Hub SD 1.5 QNN context binary, QNN HTP `.bin`, `.litert`/`.tflite` INT8/W4A16 | Label `MODEL_DEPENDENT_COMPILED`; warn user of per-SoC lock-in |

**17 NPU Service Categories (all currently `CONDITIONAL` or `RESEARCH REQUIRED` on `SM8735` because `NPU` runtime is unbundled):**
1. Tensor computation (`CONDITIONAL`, model-independent graph via QNN/LiteRT).
2. Matrix multiplication (`CONDITIONAL`, INT8/FP16).
3. Vector operations (`CONDITIONAL`).
4. Quantization / dequantization (`CONDITIONAL` — INT4/INT8/INT16).
5. INT8 / INT16 / FP16 computation (`CONDITIONAL` — SM8735 brief confirms INT4/INT8; confirm FP16/INT16 op support in QAIRT).
6. Tensor transformations (reshape/transpose/gather) (`CONDITIONAL`).
7. Neural-network inference (general DAGs) (`CONDITIONAL`, model-dependent).
8. Hardware-accelerated numerical workloads (`RESEARCH REQUIRED` — QNN graph overhead vs NEON/Vulkan).
9. AI audio enhancement (denoise/dereverb) (`CONDITIONAL`, model-dependent).
10. AI image processing (super-res/denoise/upscale) (`CONDITIONAL`, model-dependent).
11. AI video processing (frame interp/enhance) (`RESEARCH REQUIRED`, bandwidth/thermal heavy).
12. AI-based vision (classification/detection/OCR/VLM) (`CONDITIONAL`, model-dependent).
13. Sensor intelligence (ML HAR/audio wake) (`CONDITIONAL`, mostly Sensing Hub OEM-locked).
14. Low-power AI processing (sustained inference) (`CONDITIONAL` — primary NPU value vs GPU/CPU).
15. Neural-network workload scheduling (`RESEARCH REQUIRED` — HTB/VTCM contention & priority).
16. Memory-efficient inference (W4A16 / VTCM tiling / context binaries) (`CONDITIONAL`).
17. Hybrid CPU/GPU/NPU execution (prefill on NPU, decode/sampling on CPU/GPU) (`RESEARCH REQUIRED`).

*Model-free NPU reality:* Only items #1–#6 (pure tensor math) are model-independent, and **Android does not expose a generic OpenCL-like NPU compute API** — even pure tensor math requires wrapping in a QNN/LiteRT graph whose compilation overhead often outweighs benefit for tiny arrays compared to ARM64 NEON or Vulkan.

### D. DSP / Audio Hardware (10 Categories)

- **Traditional DSP (model-independent)** vs **AI Audio (model-dependent)**:
  1. Audio filtering (EQ/high-pass/low-pass) — `AAudio`/Oboe + C++ NEON (`AVAILABLE`, traditional).
  2. Echo cancellation (`AcousticEchoCanceler`) — `AVAILABLE` on `VOICE_COMMUNICATION` (`audiofx`), **OEM HAL-dependent** (`CONDITIONAL` HW offload); software WebRTC AEC3 fallback.
  3. Noise suppression (`NoiseSuppressor` traditional vs RNNoise/DeepFilterNet AI) — `CONDITIONAL` (HW) / `AVAILABLE` (SW traditional); AI is `MODEL_DEPENDENT`.
  4. Audio enhancement (AGC, loudness enhancer, limiter) — `AVAILABLE` (`AutomaticGainControl`, `LoudnessEnhancer`, traditional).
  5. FFT & spectral analysis (`KissFFT`/PFFFT on CPU) — `AVAILABLE` (traditional).
  6. Audio resampling (`libswresample`/`Oboe`/SpeexDSP) — `AVAILABLE` (traditional).
  7. Voice activity detection (energy/WebRTC VAD traditional vs Silero VAD AI) — `AVAILABLE` (traditional) / `CONDITIONAL` (AI model).
  8. Audio mixing (low-latency multi-track PCM) — `AVAILABLE` (`AAudio`/Oboe).
  9. Low-power audio processing (Hexagon Audio DSP offload) — `CONDITIONAL`/`UNSUPPORTED` directly for 3rd-party apps (only indirect via Android audio HAL/`Offload` playback).
  10. Voice processing pipelines (STT `whisper.cpp` / TTS Piper/Kokoro) — **100% MODEL-DEPENDENT** (`AI-07`), requires optional `RECORD_AUDIO` + `FOREGROUND_SERVICE_MICROPHONE` (Android 14+!).

### E. ISP / Camera Hardware (9 Categories)

- Access strictly via **`Camera2` / `CameraX` (+ Extensions API)** — requires user-granted `CAMERA` permission. **No direct Spectra 18-bit raw ISP graph API exists for third-party apps.**
  1. Raw Image Signal Processing (demosaic/black-level/lens-shading) — ISP firmware-controlled (`CONDITIONAL` via `RAW_SENSOR` DNG bypass).
  2. HDR (`EXTENSION_HDR`, Ultra HDR JPEG/R, 10-bit HLG) — `CONDITIONAL` (OEM extension matrix).
  3. Image denoising (`NOISE_REDUCTION_MODE`, MFNR) — `AVAILABLE` (controls mode) / OEM-private firmware algorithm.
  4. Image enhancement (Night `EXTENSION_NIGHT`, sharpening) — `CONDITIONAL` (`OEM_MODEL` / firmware).
  5. Color correction (AWB, Rec.2020, tone map) — `AVAILABLE` (metadata/controls via Camera2).
  6. Image stabilization (EIS/OIS) — `AVAILABLE` (`CONTROL_VIDEO_STABILIZATION_MODE`, `LENS_OPTICAL_STABILIZATION_MODE`).
  7. Camera stream processing (`ImageAnalysis` YUV + Vulkan/CPU/NPU) — `AVAILABLE` (app runs compute post-ISP).
  8. Computational photography (`EXTENSION_BOKEH`, `EXTENSION_FACE_RETOUCH`) — `CONDITIONAL` (`OEM_MODEL`).
  9. Camera acceleration pipelines (Zero-copy `AHardwareBuffer` → Vulkan/GLES) — `AVAILABLE` (`API 29+`, `HardwareBuffer`).

### F. Sensor Hub / Sensor Intelligence (10 Categories)

- Access via **`SensorManager`** (no dangerous permission for accel/gyro/mag/light/pressure; `ACTIVITY_RECOGNITION` required for step/activity on API 29+; `BODY_SENSORS` for health). Direct `qualcomm/sensinghub` QMI/GLINK access is **not available to ordinary sandboxed Android apps**.
  1. Accelerometer processing (`TYPE_ACCELEROMETER`, batching/FIFO) — `AVAILABLE` (mathematical).
  2. Gyroscope processing (`TYPE_GYROSCOPE`) — `AVAILABLE` (mathematical).
  3. Sensor fusion (`TYPE_ROTATION_VECTOR`, Madgwick/Mahony/Kalman) — `AVAILABLE` (platform virtual sensor or CPU math).
  4. Orientation estimation — `AVAILABLE` (mathematical).
  5. Motion tracking (step detector, significant motion, dead-reckoning) — `AVAILABLE` (`TYPE_SIGNIFICANT_MOTION` wake-up) / `CONDITIONAL` (accuracy).
  6. Activity recognition (walking/driving/still) — `CONDITIONAL` (**`SYSTEM_MODEL` / GMS** + `ACTIVITY_RECOGNITION`).
  7. Gesture detection (shake/tilt mathematical vs AI air gestures) — mathematical `AVAILABLE`; Qualcomm Always-Sensing Camera gestures `UNSUPPORTED` for 3rd-party apps (OEM-locked).
  8. Low-power sensing (hardware FIFO batching via `maxReportLatencyUs`) — `AVAILABLE`.
  9. Context-aware processing (rules on screen/battery/thermal/sensor) — `AVAILABLE`.
  10. Always-on sensing (AP-suspended continuous hub inference) — `CONDITIONAL` (wake-up sensors drain battery; OEM kills background listeners; HyperOS limits).

---

## 3. Master Unified Hardware Capability Matrix

Status vocabulary: **`VERIFIED`** · **`AVAILABLE`** · **`CONDITIONAL`** · **`RESEARCH REQUIRED`** · **`UNSUPPORTED`**.

| Capability | Description | Backend | Required API | Dependencies | Model Req. | Android Perm. | HW Avail. (`SM8735`) | Runtime Access | Perf. Benefit | Power | Thermal | Complexity | Security | Device Compat. | Repo Status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CPU Scalar/SIMD C11 | Bounded vec/dot/GEMM | CPU | NDK C11 | `libdroidnux_runtime.so` | Model-independent | None | Confirmed | Full | Baseline | Low–Med | Low | Low | Low | Universal ARM64/x86_64 | **`VERIFIED`** |
| CPU NEON/DotProd/I8MM LLM | `llama.cpp v1.2.0` Q4_0 gen & `dim=896` emb | CPU | NDK C++17 | Pinned `llama.cpp v1.2.0` | `USER_MODEL` (GGUF) | None | Confirmed | Full | `30–63 tok/s` (0.5B) | Med–High | `NONE→NONE` (short) | Med | High (untrusted weights) | ARM64 | **`VERIFIED`** |
| CPU Hand-Tuned NEON / OpenMP | Multi-thread BLAS/DSP | CPU | NDK / OpenMP | `libomp` / intrinsics | Model-independent | None | Confirmed | Full | 2–6× vs scalar | Med–High | Med | Med | Low | ARM64 | **`AVAILABLE`** (`NOT_STARTED`) |
| GPU Vulkan SPIR-V Compute | `vec_transform_i32` | GPU | Vulkan `1.3` (`dlopen`) | `libdroidnux_runtime.so` | Model-independent | None | Confirmed (`2150760496`) | Full | Verified bit-exact | Low–Med | Low | Med | Med (driver bugs) | Vulkan compute devs | **`VERIFIED`** |
| GPU Persistent Vulkan / `ggml-vulkan` | LLM/SD shader compute | GPU | Vulkan `1.3` | `shaderc` + `glslang` + `SPIRV-Tools` | `USER_MODEL` / none | None | Confirmed | Partial (driver risk) | High if stable | Med–High | Med–High | High | Med (driver SIGSEGV) | Fragmented | **`CONDITIONAL`** |
| GPU OpenCL Compute | Adreno OpenCL 3.0 kernels | GPU | `libOpenCL.so` | Khronos ICD headers (stub) | Model-independent / model | `<uses-native-library>` | Likely (Snapdragon) | Manifest-gated | Variable (SD slower in #2) | Med–High | Med–High | High | Med (native `abort`) | Snapdragon/some Mali | **`CONDITIONAL`** |
| GPU OpenGL ES `3.2` / `AGSL` | UI/2D/3D/image filters | GPU | EGL/GLES `3.2` / AGSL | Platform SDK | Model-independent | None | Confirmed | Full | Good for image/UI | Low–Med | Low | Low–Med | Low | Universal | **`AVAILABLE`** |
| Guest Mesa/Turnip/Freedreno/`clvk` | Linux GUI/Vulkan in PRoot | GPU (guest) | KGSL + Mesa `26.3+` | Guest rootfs Mesa | Model-independent | None (app sandbox) | Adreno 825 listed | Needs HyperOS test | High for L3 GUI | Med | Med | High | Med (shared driver) | Adreno 6xx–8xx | **`RESEARCH REQUIRED`** |
| NPU Hexagon (`QNN` / `QAIRT`) | HTP INT4/INT8/FP16 | NPU | Qualcomm QNN SDK | Proprietary QNN `.so` | `MODEL_DEPENDENT_COMPILED` | None | Confirmed silicon | **Unverified on `SM8735`** | Up to 10–100× vs CPU (Google) | Very Low | Low | Very High | Med (vendor blob) | Snapdragon only | **`CONDITIONAL`** |
| NPU LiteRT CompiledModel | Unified NPU delegate | NPU | LiteRT + QNN | Google AI Edge + QNN | `MODEL_DEPENDENT_COMPILED` | None | `SM8735` **not in official list** | **Unverified** | High on listed SoCs | Low | Low | High | Med | Listed Snapdragon SoCs | **`RESEARCH REQUIRED`** |
| Legacy NNAPI | Android NNAPI NDK | NPU | `NeuralNetworks.h` | Deprecated API 35 | Model-dependent | None | Present `.so` | Deprecated | Poor/inconsistent | Unpredictable | Unpredictable | Med | Low | Excluded by `ADR-0004` | **`UNSUPPORTED`** (policy-excluded) |
| Audio Traditional DSP | `AAudio`/Oboe, AEC/NS/AGC, FFT | DSP/CPU | `AAudio`, `audiofx` | Oboe (Apache-2.0) | Model-independent | `RECORD_AUDIO` (capture) | Confirmed HAL | Full (capture w/ perm) | Low latency | Low | Low | Low–Med | Med (mic privacy) | Wide | **`AVAILABLE`** |
| Audio AI (`whisper.cpp` STT) | Offline speech-to-text | CPU/GPU | NDK C++17 | `whisper.cpp v1.9.6` (MIT) | `USER_MODEL` | `RECORD_AUDIO` (opt) | Confirmed CPU | Full | Real-time tiny/base | Med | Low–Med | Med | Med | ARM64 | **`AVAILABLE`** (`AI-07`) |
| Direct Hexagon Audio DSP | Custom DSP firmware | DSP | Qualcomm Audio SDK | OEM-restricted | Either | System/OEM | Silicon present | Blocked | N/A | N/A | N/A | Extreme | High | OEM only | **`UNSUPPORTED`** |
| Camera2/X + Extensions | HDR, Night, Bokeh, `ImageAnalysis` | ISP/GPU | Camera2/X API | `androidx.camera` | `OEM_MODEL` (ext) | `CAMERA` | Confirmed HW | Full w/ perm | High (HW ISP) | Med | Med | Med | High (camera privacy) | OEM-dependent | **`CONDITIONAL`** |
| Direct Spectra 18-bit Raw ISP | Custom ISP graphs | ISP | OEM firmware | Vendor-private | `OEM_MODEL` | System/OEM | Silicon present | Blocked | N/A | N/A | N/A | Extreme | High | OEM only | **`UNSUPPORTED`** |
| SensorManager + Math Fusion | Accel/gyro/FIFO/Kalman | Hub/CPU | `SensorManager` | Platform SDK | Model-independent | None (`ACTIVITY_RECOGNITION` for HAR) | Confirmed | Full | Very low power | Very Low | Negligible | Low | Low–Med (motion) | Universal | **`AVAILABLE`** |
| Always-Sensing Camera / QSH | QMI/GLINK hub micro-NPUs | Sensing Hub | `qualcomm/sensinghub` | OEM/system | `OEM_MODEL` | System/OEM | Silicon present | Blocked | N/A | N/A | N/A | Extreme | High | OEM only | **`UNSUPPORTED`** |
| Stable Diffusion CPU/GPU/NPU | Offline image generation | CPU/GPU/NPU | `sd.cpp` / QNN HTP | `stable-diffusion.cpp` / QNN | `USER_MODEL` / `COMPILED` | None | CPU confirmed; GPU/NPU risk | See AI doc | CPU slow; NPU ~76 ms/step (S24 ref) | High | High | High | Med (RAM/OOM) | CPU wide; NPU QTI | **`RESEARCH REQUIRED`** |

---

## 4. Proposed Unified Hardware Acceleration Architecture

```
┌──────────────────────────────────────────────────────────────────────┐
│  Android App / Compose UI / Agent Policy Broker / Linux Bridges      │
└─────────────────────────────┬────────────────────────────────────────┘
                              │ typed WorkloadSpec + Consent/Thermal Budget
┌─────────────────────────────▼────────────────────────────────────────┐
│  Unified Runtime Broker & Workload Scheduler (core/hardware)         │
│   • Hardware Compatibility Registry (per-SoC, API, driver, evidence) │
│   • Power & Thermal Governor (PowerManager thermal + battery state)  │
│   • Memory Manager (availMem, LMK trim, per-model/buffer quotas)     │
│   • Crash-Guard Latch (noBackupFilesDir flag before risky GPU/NPU)   │
└────┬────────┬────────┬────────┬────────┬────────┬────────────────────┘
     │        │        │        │        │        │
  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐
  │ CPU │  │ GPU │  │ NPU │  │ DSP │  │ ISP │  │ SNS │
  │ C11 │  │ Vk  │  │ QNN │  │Audio│  │Cam2 │  │Mgr  │
  │NEON │  │ OCL │  │Lite │  │ Oboe│  │CamX │  │Math │
  │llama│  │GLES │  │ RT  │  │WHSP │  │ Ext │  │Fuse │
  │ sd  │  │AGSL │  │(opt)│  │(opt)│  │(opt)│  │     │
  └─────┘  └─────┘  └─────┘  └─────┘  └─────┘  └─────┘
```

Design principles:
1. **Modular & optional:** Backends register capabilities dynamically (`BackendDescriptor` + `EvidenceTier`). Not every backend implements every workload (e.g., ISP does not execute LLM GEMM; CPU remains universal fallback).
2. **Offline-first & permission-aware:** `CAMERA`, `RECORD_AUDIO`, `ACTIVITY_RECOGNITION`, and `<uses-native-library libOpenCL.so>` are requested **only** when their owning milestone/feature ships and the user opts in.
3. **Crash-safe GPU/NPU probing (`GpuGuard` pattern):** Write a durable latch file inside `noBackupFilesDir` before driver probe/load/first dispatch; if a vendor driver triggers native `SIGSEGV`/`abort()` (uncatchable in Kotlin), auto-disable that backend on next launch and log the reason cleanly.
4. **Backward-compatible & zero bloat:** Heavy proprietary SDKs (QNN/QAIRT) remain **optional dynamic modules or build flavors**, never bloating core offline APK installs by default.
5. **Runtime Diagnostics:** Schema v5 exports provider version, driver ID, actual placement backend, fallback reason, `med`/`p95` latency, peak memory, thermal delta, and crash-guard trips.
