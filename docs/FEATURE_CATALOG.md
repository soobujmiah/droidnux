# DroidNux Canonical Feature Catalog (Single Master Table)

> **Single Source of Truth:** This document contains **one unified master table** with all **195 unique feature IDs** — zero duplicate or split tables. Every status change MUST be linked to CI + device evidence in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) and mirrored in [`PROGRESS.md`](PROGRESS.md). See [`DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md) for the full Agent Update Matrix.

## Status Summary (`0.5.5-m4` GPU-04 build/runtime increment, `versionCode = 14`; `0.5.4-m4` PR #17 → `main` `20f5eb6`, `versionCode = 13`; `0.5.3-m4` PR #15 `088cc2e` owner-tested, `0.5.2-m4` PR #14 `4d4e962`, `0.5.1-m4` `833b09f` archived)

| Status | Count | Breakdown |
|---|---:|---|
| **`VERIFIED`** | **38** | **11 M1** (`APP-01..06`, `CORE-01`, `OPS-01`, `SEC-01`, `AND-01`, `AND-07`) · **7 M2** (`CORE-02`, `TERM-01..04`, `LNX-01..02`) · **7 M3** (`HW-01`, `CPU-01`, `GPU-01`, `GPU-02`, `HW-02`, `HW-03`, `NPU-03`) · **13 M4** (`AI-01..03`, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05`, `AI-09`, `AGT-01..03`, `AGT-05..07`, `SEC-07`) — CI + Xiaomi `25053RT47C` / Android 16 API 36 |
| **`IN_PROGRESS`** | **3** | `AND-06`, `QUAL-01` (API 36 verified; API 29–35 matrix open), `GPU-04` (ggml-vulkan build + latch + opt-in landed in `0.5.5-m4`; on-device speed/thermal acceptance pending) |
| **`IMPLEMENTED_UNVERIFIED`** | **16** | `NPU-01`, `AI-06`, `AI-07`, `AI-08`, **`BENCH-01..12`** (code + unit tests + host C11 dispatch test, device acceptance pending) |
| **`NOT_STARTED`** | **150** | Planned across `M4.x` – `M8` (incl. `M6.5`) |
| **`TOTAL`** | **207** | **207 unique IDs · 0 duplicates** (132 baseline + 63 `2026-12-24` expansion IDs + 12 `BENCH` IDs) |

## Status Vocabulary

- `NOT_STARTED` — documented intent only; no implementation claim.
- `IN_PROGRESS` — active work on a branch/PR or partial device matrix.
- `IMPLEMENTED_UNVERIFIED` — code exists, but CI and/or physical-device acceptance is incomplete.
- `VERIFIED` — acceptance passed for a stated evidence level (`E1–E5`) and device/API scope.
- `BLOCKED` / `DEFERRED` / `OUT_OF_SCOPE` — explicit stop, deferral, or owner-approved exclusion.

## Umbrella & Overlapping Scope Map (No Double-Counting)

Certain IDs intentionally represent **different architectural layers or umbrella release gates** — never duplicate code claims:

| Overlapping Group | Exact Distinction |
|---|---|
| `COMP-01..05` vs `CPU/GPU/NPU/AI/CORE` | `COMP-*` are **umbrella sustained-runtime & release-qualification gates**; granular `CPU-*`, `GPU-*`, `NPU-*`, `AI-*`, `CORE-*` track individual backends and features. |
| `AUTO-02` / `SVC-02` / `AND-08` | `AUTO-02` = durable job-scheduler persistence; `SVC-02` = individual service restart hook; `AND-08` = Android OS boot policy & API/OEM restrictions governing both. |
| `SVC-03` / `AND-09` | `SVC-03` = typed Android 14+ Foreground Service lifecycle (`onTimeout` API 35+); `AND-09` = persistent notification UI & honest stop controls. |
| `SVC-04` / `AND-10` | `SVC-04` = Doze/App Standby/battery restriction detector; `AND-10` = OEM autostart explanation UX (e.g., Xiaomi HyperOS). |
| `LNX-01` / `LNX-11` | `LNX-01` (`VERIFIED`) = `LocalRootfsStore` contract & Zip-Slip/bomb/SHA-256 unit safety (`rootfs=0`); `LNX-11` (`NOT_STARTED`) = multi-instance rootfs UI, quotas & concurrent lifecycle. |
| `AI-02` / `AI-10` | `AI-02` (`VERIFIED`) = offline SAF streaming import + SHA-256 + quota; `AI-10` (`NOT_STARTED`) = online Hugging Face Hub search & HTTP Range resume (requires `NET-01` ADR flavor split). |
| `AI-08` / `AI-13` | `AI-08` = umbrella image/multimodal adapter (`SD 1.5 Q8_0` rejected by `llama.cpp`); `AI-13` = concrete multi-backend Stable Diffusion (`sd.cpp` CPU / Vulkan / QNN HTP). |

## Master Feature Table (195 Unique IDs)

| ID | Domain | Feature | Acceptance Summary | Target | Dependencies | Status | Scope / Overlap |
|---|---|---|---|---|---|---|---|
| `APP-01` | App | Native application shell | Installs and launches independently | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `APP-02` | App | Dashboard and navigation | Runtime, service and job state visible | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `APP-03` | App | Responsive accessible UI | Adaptive layouts, semantics and keyboard checks pass | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `APP-04` | App | Bangla/English localization | Locale consistency and review pass | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `APP-05` | App | Onboarding and permission center | Permissions explained and requested just-in-time | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `APP-06` | App | Theme system | Light/dark themes and preferences persist | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `CORE-01` | Core | App-owned workspace | Private storage layout, quotas and recovery defined | M1 | APP-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `CORE-02` | Core | Process/runtime supervisor | Start, stop, status and recovery are testable | M2 | APP-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `CORE-03` | Core | Service registry | Dependencies, health and lifecycle declared | M5 | APP-01 | `NOT_STARTED` | Canonical scope |
| `CORE-04` | Core | IPC and event system | Versioned and authenticated interfaces | M5 | APP-01 | `NOT_STARTED` | Canonical scope |
| `CORE-05` | Core | Resource manager | CPU, memory, storage, thermal and battery budgets | M5 / M8 | APP-01 | `NOT_STARTED` | Canonical scope |
| `TERM-01` | Terminal | Native terminal UI | Interactive input, scrollback and accessibility | M2 | CORE-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `TERM-02` | Terminal | PTY/process I/O | Interactive process and resize behavior correct | M2 | CORE-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `TERM-03` | Terminal | Sessions and tabs | Multiple sessions and explicit restore semantics | M2 | CORE-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `TERM-04` | Terminal | Independent command environment | No Termux/PRoot dependency | M2 | CORE-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `TERM-05` | Terminal | SSH client | Host verification and key isolation | M7 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `HW-01` | Hardware | Capability discovery | API, provider, driver and evidence level reported | M3 | CORE-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `HW-02` | Hardware | Unified runtime broker | Routing uses capability and qualification metadata | M3 | CORE-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `HW-03` | Hardware | Benchmark suite | Correctness, latency, throughput and thermals measured | M3 | CORE-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `CPU-01` | CPU | CPU execution backend | Correctness, threading and sustained tests pass | M3 | HW-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `CPU-02` | CPU | ARM64 NEON / DotProd / I8MM optimized kernels | Hand-tuned SIMD + optional OpenMP kernels beat scalar baseline with bit/tolerance check | M4 / M8 | `CPU-01` | `NOT_STARTED` | `arm64-v8a` ISA feature check; verify: Unit + host + `25053RT47C` benchmark |
| `CPU-03` | CPU | Signal / audio / image CPU primitives | FFT, resampling, `libyuv`/resize, classical CV (Sobel/ORB) run offline | M4 / M6 | `CPU-01` | `NOT_STARTED` | Memory/latency bounded; verify: Unit + golden vector tests |
| `CPU-04` | CPU | Embedded SQLite + FTS5 metadata & index store | Durable catalog, logs, job history & lexical search replace flat JSON where needed | M5 / M6 | `CORE-01` | `NOT_STARTED` | App-private storage; verify: Migration + corruption recovery test |
| `CPU-05` | CPU | Compression / crypto native helpers | `zstd`/`lz4` archive & Keystore/Ed25519 signing/verification primitives | M6 | `CORE-01`, `SEC-02` | `NOT_STARTED` | CPU-first (side-channel safe); verify: KAT + fuzz/round-trip tests |
| `GPU-01` | GPU | GPU compute backend | Supported API produces correct output on qualified devices | M3 | HW-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `GPU-02` | GPU | GPU memory/synchronization | Resource lifecycle and fallback tested | M3 | HW-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `GPU-03` | GPU | Persistent Vulkan pipeline & buffer pool | Reuse `VkInstance`/`VkPipeline` across dispatches; raise 4 MiB cap safely | M4 / M8 | `GPU-01`, `GPU-02` | `NOT_STARTED` | `0.5.3-m4` fixed the prerequisite (workgroup grid from the kernel `LocalSize`, `vk_dispatch.c`); remaining: pool persistence + GPU timestamps; verify: Repeated soak + fallback drill |
| `GPU-04` | GPU | `ggml-vulkan` / GPU LLM offload + `GpuGuard` | `-DDROIDNUX_GPU_OFFLOAD=ON` build (ggml-vulkan + sha256-pinned `shaderc`/`glslang`/SPIRV-Tools, NDK `libvulkan.so` stub), `n_gpu_layers` plumbed through JNI, `GpuOffloadPolicy` + crash latch in `noBackupFilesDir`, opt-in switch; contract in [`architecture/GPU_LLM_VULKAN_OFFLOAD.md`](architecture/GPU_LLM_VULKAN_OFFLOAD.md) | M4 | `GPU-03`, `AI-04` | `VERIFIED` (device) | `0.5.6-m4` export E6: `ai_llm_tokens_per_second` **17.79 tok/s** on `llama.cpp-vulkan` vs the 2.45 tok/s CPU baseline (7.3×), TTFT 724 ms, `gpuWarmupMs=11344`; `gpu-vulkan-spirv` row `available=true tier=CORRECT_EXECUTION`. Remaining work moved to GPU-07: answer-quality coherence (garbled output even at greedy on the same checkpoint the CPU decodes correctly), the load-time shader-compile cost, and FP32 GEMM kernels. Verify: a `0.5.8-m4` Standard run turns `ai_platform.gpu_parity` into `MATCH` |
| `GPU-05` | GPU | Optional OpenCL compute backend (Adreno/Mali) | `<uses-native-library libOpenCL.so required=false>`, stub ICD only, never bundle `.so` | M4 / M8 | `HW-02` | `NOT_STARTED` | Android 12–16 linker namespace; OEM-dep; verify: Device probe + CPU parity test |
| `GPU-06` | GPU | Image/video shader pipeline (`AGSL`/GLES/Vulkan) | Filter/warp/resize + zero-copy `HardwareBuffer` preview | M6.5 / M8 | `GPU-01` | `NOT_STARTED` | `AGSL` requires API 33+; verify: Golden pixel + FPS/thermal test |
| `GPU-07` | GPU | `ggml-vulkan` numerics parity on Adreno | Vulkan precision-safe tuning (`GGML_VK_DISABLE_F16`/`COOPMAT`/`COOPMAT2`/`MMVQ`/`INTEGER_DOT_PRODUCT`/`GRAPH_OPTIMIZE`) applied to every offload, greedy GPU-vs-CPU prefix parity (`gpu_parity`), append-only latch history (`gpu_latch_history`), `3 x GGUF + 1024 MB` RAM gate and a `<1 GiB` offload limit until parity passes | M4 | `GPU-04` | `IN_PROGRESS` | `0.5.7-m4` export E7: same prompt+checkpoint coherent on CPU (`17.27 tok/s` GPU) but `ai_llm_backend_coherence` FAILED with `word_like_ratio=0.11 (1 of 9)` on `GPU(vulkan,gpuLayers=99)`; `0.5.8-m4` disables the precision-reducing fast paths and exports the parity verdict. Verify: `gpu_parity=MATCH` **and** `ai_llm_backend_coherence` PASSED in one Standard run |
| `NPU-01` | NPU | NPU provider discovery | Provider and access verified per device | M3 / M4 | HW-01 | `IMPLEMENTED_UNVERIFIED` | Unbundled adapter reports `UNAVAILABLE (hint=true, nnapiExcluded=true)`; vendor SDK needed |
| `NPU-02` | NPU | NPU execution backend | Correctness, placement, cancellation and soak tests pass | M8 | HW-01 | `NOT_STARTED` | Canonical scope |
| `NPU-03` | NPU | NPU fallback/recovery | Unsupported paths fail safely and observably | M3 | HW-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `NPU-04` | NPU | Model-independent tensor op graph probe | Verify whether QNN/LiteRT supports standalone MatMul/Conv/Quant ops on `SM8735` | M4 / M8 | `NPU-01` | `NOT_STARTED` | Vendor SDK license & `SM8735` enum; verify: Device placement proof |
| `NPU-05` | NPU | Hybrid CPU/GPU/NPU scheduler & `GpuGuard` | Route prefill/decode/ops with thermal + RAM caps and automatic fallback | M8 | `NPU-02`, `GPU-04`, `COMP-05` | `NOT_STARTED` | Unified LPDDR5X contention; verify: Soak + thermal throttle test |
| `DSP-01` | DSP | Low-latency audio I/O (`AAudio` / Oboe) | Playback/capture streams with device-change callback & clean teardown | M4 / M6.5 | `AND-06` | `NOT_STARTED` | `RECORD_AUDIO` + FGS mic (API 34+); verify: Loopback + underrun telemetry |
| `DSP-02` | DSP | Traditional audio DSP (AEC/NS/AGC/FFT/VAD) | Hardware `audiofx` when present with software fallback; zero ML claim | M4 / M6.5 | `DSP-01` | `NOT_STARTED` | OEM HAL preprocessing variance; verify: SNR + latency unit/device tests |
| `DSP-03` | DSP | Offline AI voice pipeline (`whisper.cpp` STT / TTS) | Isolated CMake build (`v1.9.6` MIT), explicit `USER_MODEL` label, offline mic capture | M4 | `AI-07`, `DSP-01` | `NOT_STARTED` | `ggml` target collision vs `llama.cpp`; verify: Audio WER + RTF + cancel test |
| `DSP-04` | DSP | Audio enhancement AI models (RNNoise / denoise) | Optional `USER_MODEL` noise suppression distinct from traditional `DSP-02` | M8 | `DSP-02` | `NOT_STARTED` | CPU/NPU budget; verify: PESQ/latency + fallback test |
| `DSP-05` | DSP | Linux guest audio bridge → `AAudio`/Oboe | PulseAudio/PipeWire loopback socket into Android audio stream | M6.5 | `DSK-01`, `DSP-01` | `NOT_STARTED` | App-sandbox socket only; verify: Latency + suspend/resume test |
| `ISP-01` | ISP | Camera2/CameraX pipeline + `ImageAnalysis` | Opt-in `CAMERA` stream feeds CPU/Vulkan/AI without raw ISP assumptions | M6 / M8 | `AND-06` | `NOT_STARTED` | `CAMERA` permission + while-in-use FGS; verify: Lifecycle + frame-drop test |
| `ISP-02` | ISP | CameraX/Camera2 OEM Extensions (`HDR`/`Night`/`Bokeh`) | Query device-supported extensions honestly; label `OEM_MODEL`/firmware | M8 | `ISP-01` | `NOT_STARTED` | OEM-dependent; spectra raw ISP locked; verify: Extension availability matrix |
| `ISP-03` | ISP | Zero-copy `HardwareBuffer` camera → compute | Direct YUV/RGBA handoff into Vulkan/GLES shaders | M8 | `ISP-01`, `GPU-06` | `NOT_STARTED` | API 29+, format/stride alignment; verify: Device soak + memory leak check |
| `SNS-01` | Sensors | `SensorManager` discovery + FIFO batching | Accel/gyro/mag/prox/wake-up inventory & batched listener lifecycle | M5 / M8 | `AND-01` | `NOT_STARTED` | Non-wake-up pauses in suspend; verify: Listener leak + power test |
| `SNS-02` | Sensors | Mathematical sensor fusion (Kalman/Madgwick) | Orientation/motion estimation with zero ML weights | M5 / M8 | `SNS-01` | `NOT_STARTED` | CPU-only sub-ms; verify: Synthetic waveform unit tests |
| `SNS-03` | Sensors | Context-aware rules (thermal/battery/motion) | Rule engine adjusts jobs/compute safely within Android policy | M5 | `SNS-01`, `AUTO-03` | `NOT_STARTED` | No hidden wake-locks; verify: Policy unit + device test |
| `SNS-04` | Sensors | Optional ML activity/gesture adapter | Strictly labelled `SYSTEM_MODEL` (`ACTIVITY_RECOGNITION` API 29+) | M8 | `SNS-01`, `AND-06` | `NOT_STARTED` | Always-Sensing Camera OEM-locked; verify: Permission denial + fallback test |
| `AI-01` | AI | Model catalogue | Source, licence, format, size and compatibility recorded | M4 | CORE-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AI-02` | AI | Model import/download | Resumable transfer, checksum and storage controls | M4 | AI-01, CORE-01 | `VERIFIED` | VERIFIED for offline SAF streaming import + SHA-256 + quota; HTTP resume is `AI-10`/`NET-01` |
| `AI-03` | AI | Inference session manager | Cancellation, memory budgets and lifecycle work | M4 | CORE-01, HW-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AI-04` | AI | Text generation | Supported model output verified | M4 | CORE-01, HW-02 | `VERIFIED` | CPU `llama.cpp v1.2.0` (`30.24–63.38 tok/s` `0.4.2-m4`, `52.13 tok/s` `0.4.3-m4`); GPU is `GPU-04` |
| `AI-05` | AI | Embeddings/reranking | Vector and retrieval interfaces tested | M4 | CORE-01, HW-02 | `VERIFIED` | 128-dim lexical hash + real `dim=896` neural embeddings (`0.4.3-m4` `a7ca117`) |
| `AI-06` | AI | Vision/OCR | Input handling, quality and privacy tested | M4 | CORE-01, HW-02 | `IMPLEMENTED_UNVERIFIED` | Canonical scope |
| `AI-07` | AI | Speech/audio | Offline behavior and device constraints documented | M4 | CORE-01, HW-02 | `IMPLEMENTED_UNVERIFIED` | Canonical scope |
| `AI-08` | AI | Image/multimodal generation | Each supported pipeline separately qualified | M4.x / M8 | CORE-01, HW-02 | `IMPLEMENTED_UNVERIFIED` | Umbrella multimodal/image gen (`SD 1.5 Q8_0` rejected by `llama.cpp`); runtime is `AI-13` |
| `AI-09` | AI Models | GGUF KV architecture parser & separate model quota | Reads `general.architecture`/tensor prefixes (flags SD/VLM/LLM) + own `models/` quota | M4 | `AI-01`, `AI-02` | `VERIFIED` | `0.5.0-m4` (`9f9e6c0821be`, `st-d4809349`): `qwen2.5-1.5b` parsed `v3 arch=qwen2 category=LLM tensors=339 kv=26 loadable=true`; `workspaceQuota=8192MiB modelQuota=8192MiB` separated; Step 9 PASS (optional real SD 1.5 GGUF re-test pending) |
| `AI-10` | AI Models | Hugging Face Hub search, metadata & resumable download | Filter by arch/quant/format; HTTP Range pause/resume; SHA-256 verify | M4 / M7 | `NET-01`, `AI-02`, `AI-09` | `NOT_STARTED` | Online Hugging Face Hub search & HTTP Range resume (requires `NET-01` ADR flavor split) — Requires Online Mode / ADR; verify: Resume + corrupt-hash reject test |
| `AI-11` | AI Models | Multi-source repo adapters (GitHub/ModelScope/Ollama/ONNX) | Distinct repository vs registry vs hosted API metadata; checksum enforced | M7 | `AI-10` | `NOT_STARTED` | License & TOS review per source; verify: Adapter contract tests |
| `AI-12` | AI Models | Backend compatibility pre-flight estimator | Predicts RAM/storage/runtime (`llama.cpp`/`sd.cpp`/`whisper`/`LiteRT`/`QNN`) before download | M4 / M7 | `AI-09`, `HW-01` | `NOT_STARTED` | Honest estimates, never universal claim; verify: Matrix unit tests |
| `AI-13` | AI Models | Multi-backend Stable Diffusion (`CPU`/`GPU`/`NPU`) | `sd.cpp` CPU baseline + gated Vulkan/OpenCL (`GpuGuard`) + optional QNN HTP (`SM8735`) | M4.x / M8 | `AI-08`, `AI-09`, `GPU-04`, `NPU-02` | `NOT_STARTED` | Adreno Vulkan `#2` risk; QNN not GGUF; verify: `SD 1.5 Q8_0` CPU + thermal + cancel |
| `AI-14` | AI Providers | Modular OpenAI-compatible provider client | Custom URL, OpenAI, OpenRouter, Groq, Together, Fireworks, local `llama-server`/`Ollama` | M7 | `NET-01`, `SEC-02` | `NOT_STARTED` | TLS required (loopback HTTP opt-in); verify: Mock HTTP + redaction test |
| `AI-15` | AI Providers | Anthropic & Google Gemini native adapters | Streaming, cancellation, error mapping & token accounting | M7 | `AI-14`, `NET-01` | `NOT_STARTED` | Online Mode consent required; verify: Contract + timeout tests |
| `AI-16` | AI Providers | Provider key vault & redaction guarantee | Keys strictly in Android Keystore; excluded from logs/prompts/ZIP exports | M7 | `SEC-02`, `OPS-01` | `NOT_STARTED` | Never DataStore plaintext; verify: Leak test in `LogRedactor` |
| `AGT-01` | Agents | Local agent orchestrator | Bounded, cancellable task graph with durable state | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-02` | Agents | Tool permission broker | Typed allow-list and per-tool capability enforcement | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-03` | Agents | Risk-tiered confirmation | Sensitive/destructive/external actions require policy-defined approval | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-04` | Agents | Multi-agent supervisor | Separate scopes, quotas and no privilege transfer between agents | M6 / M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-05` | Agents | Prompt-injection defense | Untrusted files/content cannot expand tool authority | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-06` | Agents | Agent audit and replay | Redacted action history and deterministic policy replay | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-07` | Agents | Offline execution mode | No undeclared network calls while offline mode is active | M4 | AI-03, AND-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AGT-08` | Agents | Dual-domain tool orchestration | One bounded agent task can call independently authorized Android and Workstation tools | M6 / M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-09` | Agents | Agent profile manager | Built-in and user-defined profiles declare model, role, tools and resource budgets | M6 / M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-10` | Agents | Signed Tool Pack manager | Manifest, schema, licence, signature/hash, compatibility and revocation are enforced | M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-11` | Agents | Isolated extension runtime | Untrusted extension code cannot access host APIs or undeclared capabilities | M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-12` | Agents | Cross-domain data handoff | Android URI grants and workspace copies remain explicit, scoped, cancellable and audited | M7 | AI-03, AND-01 | `NOT_STARTED` | Canonical scope |
| `AGT-13` | Agents | External AI agent catalog & provenance registry | Official upstream (`OpenCode`, `Aider`, `Goose`, `Cline`) vs `COMMUNITY_FORK` badges | M6 / M7 | `AGT-09`, `SEC-07` | `NOT_STARTED` | Docker agents (`OpenHands`) remote-only; verify: Schema + signature verify test |
| `AGT-14` | Agents | Agent installation, update & dependency manager | Checks `L1`/Python/Node/Rust/RAM/disk/keys before install; clean uninstall | M6 / M7 | `AGT-13`, `LNX-12`, `NET-01` | `NOT_STARTED` | Online consent required; verify: Install→update→remove drill |
| `AGT-15` | Agents | Per-agent config, provider & workspace scoping | Isolated tool allow-list, quotas, provider binding, zero privilege sharing | M6 / M7 | `AGT-04`, `AGT-14` | `NOT_STARTED` | `AgentPolicyBroker` mandatory; verify: Cross-agent escalation test |
| `AGT-16` | Agents | Agent runtime monitor & cost/token telemetry | Live step/token/latency/error trace with Pause & Cancel | M6 / M7 | `AGT-06`, `AGT-14` | `NOT_STARTED` | Redacted logs only; verify: Cancel + redaction test |
| `LNX-01` | Linux | App-owned rootfs manager | Install, verify, update, snapshot and remove isolated rootfs instances | M2 | CORE-02 | `VERIFIED` | VERIFIED for `LocalRootfsStore` contract & archive safety (`rootfs=0`); multi-instance UI is `LNX-11` |
| `LNX-02` | Linux | Pluggable execution engine | Engine can be replaced without Termux dependency | M2 | CORE-02 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `LNX-03` | Linux | ARM64 distribution support | Supported rootfs and package managers pass compatibility suite | M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-04` | Linux | Linux process supervisor | Signals, process groups, resource limits and cleanup verified | M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-05` | Linux | Filesystem bridge | User-selected SAF access only; no implicit shared-storage scan | M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-06` | Linux | Linux service adapter | Guest services map to Android-compatible supervised jobs | M5 / M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-07` | Linux | GUI/display bridge | Named GUI workloads render on qualified device/driver combinations | M6.5 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-08` | Linux | Linux compatibility database | Per-package compatibility tier and failure reason recorded | M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-09` | Linux | Workstation agent tool adapters | Shell, files, packages, services, Git and build tools are scoped to declared userspace/workspace | M6 | CORE-02 | `NOT_STARTED` | Canonical scope |
| `LNX-10` | Linux | Multi-distro catalog (Alpine/Debian/Ubuntu/Arch/Fedora) | Verified ARM64 manifests, digests, licenses & per-distro install flow | M6 | `LNX-03`, `ADR-0002` | `NOT_STARTED` | Non-root L1 ptrace only; verify: Install/boot test per distro |
| `LNX-11` | Linux | Multi-instance rootfs lifecycle & quotas | Independent roots, separate storage quota, remove & clean recovery | M6 | `LNX-01`, `LNX-03` | `NOT_STARTED` | Multi-instance UI, quotas & concurrent lifecycle built on `LNX-01` store contract — App-private storage; verify: Quota + concurrent lifecycle test |
| `LNX-12` | Linux | Distro package manager adapters (APT/Pacman/APK/DNF) | Unified list/install/update/remove UX with source policy & script warning | M6 | `LNX-10`, `PKG-04`, `NET-01` | `NOT_STARTED` | Online consent for repo fetches; verify: Package smoke test per manager |
| `LNX-13` | Linux | Environment backup, restore, import & export | `tar.zst`/SAF portable archive with SHA-256 verification & rollback | M6 | `LNX-11`, `OPS-02` | `NOT_STARTED` | No broad storage scan; verify: Full backup→wipe→restore drill |
| `LNX-14` | Linux | Tar-based environment snapshots | Create/diff/restore named snapshots (honestly non-CoW unless FS supports) | M6 | `LNX-13` | `NOT_STARTED` | Disk usage doubled on snapshot; verify: Restore integrity test |
| `LNX-15` | Linux | Per-environment config, SSH & service manager | Locale/env/DNS, loopback SSH (M7), supervised service hooks (M5) | M5 / M6 / M7 | `LNX-06`, `LNX-11` | `NOT_STARTED` | Zero auto-exposed listeners; verify: Isolation + stop-all test |
| `LNX-16` | Linux | Alternative execution-engine comparison matrix | Document/gate optional `chroot` (root), `Termux` adapter, AVF (restricted) | M6 | `ADR-0002`, `INT-02` | `NOT_STARTED` | Root/VM excluded from core; verify: Compatibility & security note |
| `DSK-01` | Desktop | Display server / compositor bridge (X11/Wayland/RFB) | Native `SurfaceView`/`TextureView` transport (zero Termux:X11 dep, no raw WebView X11) | M6.5 | `LNX-07`, `LNX-10` | `NOT_STARTED` | L1 guest required; verify: Frame render + resize + close test |
| `DSK-02` | Desktop | Lightweight DE profiles (XFCE/LXQt/LXDE/MATE/WM) | Curated install profiles, memory footprints & launcher config | M6.5 | `DSK-01`, `LNX-12` | `NOT_STARTED` | 12 GB RAM target; GNOME/KDE excluded; verify: Launch + idle RAM test |
| `DSK-03` | Desktop | Rendering acceleration (Software/VirGL/Zink/Turnip) | Software fallback default; Adreno 825 Turnip/Freedreno opt-in after KGSL spike | M6.5 | `DSK-01`, `GPU-01` | `NOT_STARTED` | SELinux `/dev/kgsl-3d0` check on HyperOS; verify: Render correctness + `glmark2` |
| `DSK-04` | Desktop | Multi-session desktop manager & recovery | Start/stop/switch/persist/recover multiple desktop sessions cleanly | M6.5 | `DSK-01` | `NOT_STARTED` | OS memory pressure / process death; verify: Kill→recover drill |
| `DSK-05` | Desktop | Resolution, HiDPI scaling & rotation handling | Live resize without crashing X11/Wayland clients | M6.5 | `DSK-01` | `NOT_STARTED` | Aspect ratio / notch insets; verify: Portrait/landscape/resize test |
| `DSK-06` | Desktop | Keyboard, mouse, touch, IME & pointer capture | Bangla/English IME, wheel scroll, drag, hardware mouse capture | M6.5 | `DSK-01`, `TERM-01` | `NOT_STARTED` | Android pointer capture API 26+; verify: Input matrix on `25053RT47C` |
| `DSK-07` | Desktop | Consent-gated clipboard & scoped file transfer | Explicit user action only; zero background clipboard scraping | M6.5 | `DSK-01`, `LNX-05` | `NOT_STARTED` | Android 10+ background clipboard lock; verify: Copy/paste + SAF transfer test |
| `DSK-08` | Desktop | Desktop diagnostics & browser-tab usability | Live FPS/transport/renderer/mem readout + guest browser stability | M6.5 | `DSK-01`, `OPS-01` | `NOT_STARTED` | Software renderer FPS limits; verify: Diagnostic export check |
| `FLT-01` | Floating | Mode A Full Desktop experience | Immersive full-screen desktop with drawer & extra-keys overlay | M6.5 | `DSK-01` | `NOT_STARTED` | System bars / IME inset safe; verify: UI + instrumentation test |
| `FLT-02` | Floating | Mode B Embedded Mini Desktop viewport | In-app resizable `TextureView` PiP-like pane, multi-window/tab & full-screen expand | M6.5 | `DSK-01` | `NOT_STARTED` | Not raw `WebView` X11; verify: Compose resize/nav persistence test |
| `FLT-03` | Floating | Mode C Floating Desktop (`PiP` & optional overlay) | Passive PiP (no overlay perm) + interactive `SYSTEM_ALERT_WINDOW` opt-in | M6.5 | `FLT-02`, `AND-05` | `NOT_STARTED` | ADR amendment for `SYSTEM_ALERT_WINDOW`; API 35+ `FGS_SAW_RESTRICTIONS`; verify: Detach/resize/reattach + denial test |
| `FLT-04` | Floating | Messenger-style Floating Bubble & quick panel | Draggable bubble (size/visibility cfg) opening Agent/Desktop/Tasks/Terminal panel | M6.5 | `FLT-03`, `AND-09` | `NOT_STARTED` | Opt-in overlay; zero process-lock claim; verify: Drag/snap/collapse + HyperOS test |
| `FLT-05` | Floating | Honest FGS & task continuity lifecycle | Typed Android 14+ FGS (`specialUse`/`dataSync` 6h timeout), stop notice, state restore | M5 / M6.5 | `SVC-03`, `AND-09`, `AND-10` | `NOT_STARTED` | API 35+ `Service.onTimeout()`; verify: Doze/force-stop/timeout test |
| `FLT-06` | Floating | Overlay privacy & consent disclosures | Prominent disclosure, one-tap disable, sensitive-screen warning | M6.5 | `FLT-03`, `SEC-01` | `NOT_STARTED` | Play policy compliance; verify: Review + revocation test |
| `GUI-01` | Automation | Guest X11 automation (`xdotool`/`XTest`/`scrot`) | Pointer/key/window/screenshot strictly inside app-owned guest X11 display | M6.5 | `DSK-01`, `AGT-02` | `NOT_STARTED` | Guest display only (not host Android); verify: Action + audit trace test |
| `GUI-02` | Automation | Guest Wayland & `AT-SPI2` automation | Compositor virtual-input/screencopy protocols + semantic UI tree | M6.5 | `DSK-01` | `NOT_STARTED` | No `/dev/uinput` without root; verify: Protocol probe + fallback |
| `GUI-03` | Automation | Optional ADB authorized UI automation | Developer-only paired wireless debugging adapter; off by default | M7 | `AND-06`, `SEC-05` | `NOT_STARTED` | User pairing required; verify: Consent + revoke test |
| `GUI-04` | Automation | Sandboxed autonomous guest-desktop agent loop | Observe→propose→`AgentPolicyBroker` (`R0`–`R4`)→confirm→act→recover | M6.5 / M7 | `GUI-01`, `AGT-01`–`05` | `NOT_STARTED` | Android `AccessibilityService` **excluded**; verify: Prompt-injection + kill-switch test |
| `AND-01` | Android | Capability discovery broker | Reports provider, permission, identity, API and support state | M1 | APP-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AND-02` | Android | Shizuku adapter | Binder lifecycle, UID/permission checks, typed operations and fallback verified | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `AND-03` | Android | Shizuku UserService bridge | Isolated service lifecycle, death/reconnect and API limitations tested | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `AND-04` | Android | Accessibility workflow service | User-directed, disclosed, scoped and revocable workflows pass policy review | M8 | APP-01 | `NOT_STARTED` | Canonical scope |
| `AND-05` | Android | Special access center | Accessibility, notification listener, overlay, usage, VPN and exact alarm states explained | M5 / M6.5 | APP-01 | `NOT_STARTED` | Canonical scope |
| `AND-06` | Android | Android system integration adapters | Public SDK APIs used before privileged alternatives; version matrix tested | M1–M8 | APP-01 | `IN_PROGRESS` | API 36 public SDK flows covered; API 29–35 version matrix remains open |
| `AND-07` | Android | Permission and capability audit log | Sensitive operations have actor, scope, result and redacted evidence | M1 | APP-01 | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `AND-08` | Android | Boot restoration policy | Only eligible, previously enabled work restored within API/OEM policy | M5 | APP-01 | `NOT_STARTED` | Android OS boot policy & API/OEM rules governing `AUTO-02` & `SVC-02` |
| `AND-09` | Android | Persistent service notification | Accurate status and stop/pause controls; no false process-lock claim | M5 | APP-01 | `NOT_STARTED` | Persistent notification UI & honest stop controls for `SVC-03` / `FLT-05` |
| `AND-10` | Android | OEM background diagnostics | Battery/autostart restrictions detected where possible and explained | M5 | APP-01 | `NOT_STARTED` | OEM autostart/battery explanation UX (incl. HyperOS) surfaced from `SVC-04` |
| `AND-11` | Android | Native agent tool adapters | Typed Android tools enforce public API/special-access/Shizuku/Accessibility policy | M5 / M6 | APP-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-01` | Automation | Cron-like schedule editor | Create, inspect, pause and remove schedules | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-02` | Automation | Durable scheduler | Jobs persist across process death/reboot as permitted | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Scheduler persistence layer; pair with `SVC-02` (service restart) & `AND-08` (OS boot policy) |
| `AUTO-03` | Automation | Triggers and constraints | Time, network, charging and event constraints work | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-04` | Automation | Retries and idempotency | Failure/retry behavior is deterministic | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-05` | Automation | Run history/notifications | Status, logs and user controls visible | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-06` | Automation | Permissioned actions | Jobs cannot exceed granted capabilities | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-07` | Automation | Dependency workflows | Job DAG, ordering, retries and failure propagation tested | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `AUTO-08` | Automation | Event-triggered workflows | Events are authenticated, scoped, deduplicated and auditable | M5 | CORE-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `SVC-01` | Services | Background service manager | Service states and resource use visible | M5 | CORE-02, AND-09 | `NOT_STARTED` | Canonical scope |
| `SVC-02` | Services | Boot restoration | Eligible work restored within platform rules | M5 | CORE-02, AND-09 | `NOT_STARTED` | Service-level boot restart; governed by `AND-08` OS policy & `AUTO-02` job store |
| `SVC-03` | Services | Foreground service integration | Correct service type, notification and stop behavior | M5 | CORE-02, AND-09 | `NOT_STARTED` | Typed Android 14+ FGS lifecycle (`onTimeout` API 35+); pairs with `AND-09` notification UX |
| `SVC-04` | Services | Battery/Doze/OEM diagnostics | Restrictions detected and explained | M5 | CORE-02, AND-09 | `NOT_STARTED` | Doze/battery restriction detection engine; pairs with `AND-10` OEM guidance UX |
| `SVC-05` | Services | Crash recovery/health checks | Bounded restart policy and health probes | M5 | CORE-02, AND-09 | `NOT_STARTED` | Canonical scope |
| `SVC-06` | Services | Service health dashboard | State, uptime, resource usage and restart reason visible | M5 | CORE-02, AND-09 | `NOT_STARTED` | Canonical scope |
| `SVC-07` | Services | User-controlled persistence profiles | Startup, background and battery behavior configured per service | M5 | CORE-02, AND-09 | `NOT_STARTED` | Canonical scope |
| `WS-01` | Workspace | Git repository connect/clone | HTTPS/SSH operations verified | M6 | CORE-01, LNX-03 | `NOT_STARTED` | Canonical scope |
| `WS-02` | Workspace | Git status/diff/branch | Safe operations and conflict handling | M6 | CORE-01, LNX-03 | `NOT_STARTED` | Canonical scope |
| `WS-03` | Workspace | Build/test task runner | Output, cancellation and resource limits | M6 | CORE-01, LNX-03 | `NOT_STARTED` | Canonical scope |
| `WS-04` | Workspace | Project templates and environments | Reproducible project setup with provenance and cleanup | M6 | CORE-01, LNX-03 | `NOT_STARTED` | Canonical scope |
| `WS-05` | Workspace | Local build farm/task queue | Concurrent tasks bounded, observable and cancellable | M6 | CORE-01, LNX-03 | `NOT_STARTED` | Canonical scope |
| `PKG-01` | Packages | Package registry | Trusted metadata and signatures verified | M6 | LNX-03, SEC-07 | `NOT_STARTED` | Canonical scope |
| `PKG-02` | Packages | Install/update/remove/rollback | Atomicity and recovery tested | M6 | LNX-03, SEC-07 | `NOT_STARTED` | Canonical scope |
| `PKG-03` | Packages | Software centre | Search, detail, install and update UX | M6 | LNX-03, SEC-07 | `NOT_STARTED` | Canonical scope |
| `PKG-04` | Packages | Rootfs package source policy | Repository signatures, TLS, pinning and trust policy enforced | M6 | LNX-03, SEC-07 | `NOT_STARTED` | Canonical scope |
| `DEV-01` | Developer | Full developer toolchain | Supported compilers, runtimes, language servers, formatters, linters and build systems are discoverable and testable per environment | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `DEV-02` | Developer | AI-assisted development workflows | Agent can inspect/edit approved workspace, run tests/builds and report evidence within scoped permissions | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `DEV-03` | Developer | Distribution-aware library compatibility | zlib, OpenSSL, ncurses, readline, libffi, SQLite and dependencies are qualified per distro/ABI | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `DEV-04` | Developer | Native build toolchain | Clang/LLVM, CMake, Ninja, Make and pkg-config are installable and verified on supported targets | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `DEV-05` | Developer | Language runtime catalogue | Python, Node.js, Java/Kotlin, Rust, Go and PHP support is reported per distribution and architecture | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `DEV-06` | Developer | Toolchain package provenance | Package source, version, signature/hash, licence and dependency graph are inspectable | M6 | LNX-03, PKG-02 | `NOT_STARTED` | Canonical scope |
| `HOST-01` | Hosting | Local HTTP/API hosting | Bind address, port, lifecycle and health controls | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-02` | Hosting | Authenticated LAN access | TLS and network boundaries documented | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-03` | Hosting | SSH/SFTP remote access | Secure explicit enable/disable | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-04` | Hosting | Public reachability adapters | Optional tunnel/reverse proxy, never default | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-05` | Hosting | Local development preview | User-controlled local preview with lifecycle and auth | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-06` | Hosting | Service exposure controller | Loopback default; LAN/public exposure requires explicit approval | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `HOST-07` | Hosting | Reverse proxy/tunnel adapters | Optional, authenticated, removable and off by default | M7 | SEC-03, SVC-01 | `NOT_STARTED` | Canonical scope |
| `INT-01` | Integration | Versioned local management API | Authenticated contract and compatibility tests | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `INT-02` | Integration | Optional Ternux adapter | Disconnecting it does not affect core app | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `INT-03` | Integration | Extension framework | Capability permissions and isolation | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `INT-04` | Integration | MCP/tool adapters | Explicit permissions and audit trail | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `INT-05` | Integration | Shizuku fork compatibility layer | Fork-specific API differences isolated and documented | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `INT-06` | Integration | Android share/intent adapters | Explicit inbound/outbound data and URI permission handling | M7 | AND-01, SEC-05 | `NOT_STARTED` | Canonical scope |
| `NET-01` | Network | Offline / Online Mode switch & ADR policy gate | Offline default (zero sockets); ADR choice: `offline`/`connected` flavors vs runtime lock | M4.x / M7 | `SEC-01`, `SEC-03` | `NOT_STARTED` | Current manifest forbids `INTERNET`; verify: Hygiene + socket-block test |
| `NET-02` | Network | Explicit download consent, Wi-Fi & bandwidth policy | Size/quota preview, Wi-Fi-only toggle, pause/cancel, metered warning | M7 | `NET-01` | `NOT_STARTED` | Works gracefully offline; verify: Throttled/offline fallback test |
| `NET-03` | Network | Download integrity & rollback quarantine | Atomic staging + SHA-256/signature verify before moving to `models/`/`rootfs/` | M6 / M7 | `NET-01`, `SEC-07` | `NOT_STARTED` | Zero partial activation; verify: Corrupt byte + mid-drop test |
| `NET-04` | Network | Per-domain network audit & offline fallback | Log domain/bytes/outcome (no payload/keys); fallback cleanly when disconnected | M7 | `NET-01`, `OPS-01` | `NOT_STARTED` | Zero hidden telemetry; verify: Audit export verification |
| `OPS-01` | Operations | Logs/diagnostics | Redacted export and retention controls | M1 | — | `VERIFIED` | Schema v4 ZIP + `0.5.0-m4` 13-step Self-Test (`.txt`/`.json` `schema_version = 1`); `0.5.4-m4` bumps the export to **Schema v5** with per-case benchmark rows (status/backend/metric/reason) |
| `OPS-02` | Operations | Backup/restore | Integrity validation and restore drill | M6 | APP-01 | `NOT_STARTED` | Canonical scope |
| `OPS-03` | Operations | Signed update/rollback | Safe migration and rollback tested | M8 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-01` | Security | Threat model/permission inventory | Trust boundaries and mitigations documented | M1 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `SEC-02` | Security | Secret vault | Secrets encrypted, scoped and excluded from logs | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-03` | Security | Network exposure controls | Loopback/off by default; explicit opt-in | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-04` | Security | Extension isolation | Untrusted code cannot inherit unrestricted authority | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-05` | Security | Privileged action policy engine | Capability, identity, risk and confirmation enforced centrally | M5 / M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-06` | Security | Linux workload isolation profile | Isolation strength and residual risk reported honestly | M6 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-07` | Security | Rootfs/model/package provenance | Digests, source, licence and signature status verified | M4 | — | `VERIFIED` | CI + `25053RT47C` (API 36) |
| `SEC-08` | Security | Local service authentication | Management APIs reject unauthenticated callers | M7 | APP-01 | `NOT_STARTED` | Canonical scope |
| `SEC-09` | Security | Accessibility privacy guard | Sensitive UI exclusion, data minimization and visible stop controls | M8 | APP-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-01` | Quality | Device/API compatibility matrix | Claims tied to tested device/build combinations | M1–M8 | OPS-01 | `IN_PROGRESS` | API 36 `25053RT47C` covered (incl. 13-step Self-Test in `0.5.0-m4`); `0.5.3-m4` adds `ai_answer_language_bangla` so each benchmark run records Bangla answer evidence (previously only English generations existed); API 29–35 hardware open |
| `QUAL-02` | Quality | Performance/thermal qualification | Sustained workloads and thresholds recorded | M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-03` | Quality | Release readiness suite | Regression, security and rollback gates pass | M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-04` | Quality | Background lifecycle matrix | Reboot, force-stop, Doze, restricted battery and OEM tests pass | M5 / M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-05` | Quality | Shizuku/API compatibility matrix | Provider/API/UID/permission behavior tested across supported builds | M7 / M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-06` | Quality | Linux userspace compatibility suite | Rootfs, PTY, process, package and build workloads qualified | M6 / M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `QUAL-07` | Quality | Agent security evaluation | Prompt injection, tool abuse and confirmation bypass tests pass | M4 / M8 | OPS-01 | `NOT_STARTED` | Canonical scope |
| `COMP-01` | Compute | CPU native compute | SIMD/threading and sustained workload correctness measured | M3 / M4 | HW-02 | `NOT_STARTED` | Umbrella sustained gate complementing `CPU-01..05` |
| `COMP-02` | Compute | GPU compute provider | Actual compute execution and correctness proven, not inferred from graphics | M3 / M4 | HW-02 | `NOT_STARTED` | Umbrella sustained compute gate complementing `GPU-01..06` |
| `COMP-03` | Compute | NPU provider adapters | Provider identity, actual placement and correctness proven per device | M8 | HW-02 | `NOT_STARTED` | Umbrella NPU placement gate complementing `NPU-01..05` |
| `COMP-04` | Compute | Rendering/media pipeline | Image/video/audio generation and rendering have bounded resource controls | M4.x / M8 | HW-02 | `NOT_STARTED` | Umbrella media/render gate complementing `AI-08`, `AI-13`, `GPU-06`, `DSP-03` |
| `COMP-05` | Compute | Thermal/resource governor | CPU/GPU/NPU workloads throttle, pause or fall back safely | M8 | HW-02 | `NOT_STARTED` | Umbrella thermal governor gate complementing `CORE-05`, `NPU-05`, `QUAL-02` |

| `BENCH-01` | Benchmark | GPU compute expansion (FP16/FP32/INT8, GEMM 32–1024, dispatch, transfer) | Per-size GPU throughput, dispatch overhead and host round-trip measured; kernel gaps reported as `UNSUPPORTED` | M4.x | `GPU-03`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4` rows were invalid above 65535 elements (one workgroup per element, `LocalSize 1`); `0.5.3-m4` fixes the dispatch grid (`LocalSize 64`, `ceil(n/64)`), adds `gpu_supported_vector_cap`, and reports GPU rejections as `UNSUPPORTED` with the backend reason; FP16/FP32/INT8 GEMM stays `UNSUPPORTED` (no shaderc) |
| `BENCH-02` | Benchmark | Vulkan qualification suite | API/queue/SPIR-V correctness, sync and CPU-reference validation kept separate from initialization | M4.x | `GPU-01`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: bit-exact validation retained; GPU timestamps and pipeline-creation split `NOT_TESTED` with reasons |
| `BENCH-03` | Benchmark | Sustained & thermal qualification (1/5/10 min) | Sustained vs burst ratio, throttle detection, memory-pressure sampling, safety abort | M4.x | `COMP-05`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: 1 s windows, first/last quartile ratio, SEVERE+ abort; power sensor `UNAVAILABLE` |
| `BENCH-04` | Benchmark | CPU suite (single/multi-core, FP32/FP64, GEMM, threading) | Single-thread int, FP32 dot, FP64 dot, GEMM sizes, 2–4 thread scaling, measurement overhead | M4.x | `CPU-01`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: 256/512/1024 GEMM opt-in; SIMD isolation `UNSUPPORTED` (documented) |
| `BENCH-05` | Benchmark | Memory & internal-storage suite | Allocation latency, seq read/write, copy, strided access, app-private storage I/O with cleanup | M4.x | `CORE-01`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: 5 memory + 4 storage cases; external/SD storage never scanned |
| `BENCH-06` | Benchmark | AI/ML micro-benchmarks (INT8/FP16/FP32, conv, attention, FFN, tok/s, TTFT) | Synthetic micro-benchmarks plus real LLM tok/s and TTFT when a model is loaded | M4.x | `AI-04`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: INT8 dot, software FP16 GEMM, 3×3 conv, 8-head attention, FFN, `LlmTimingProbe` |
| `BENCH-07` | Benchmark | NPU / accelerator qualification | Detection vs accessible runtime vs verified execution kept separate; fallback validated | M8 | `NPU-01..04`, `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: NNAPI/QNN/LiteRT `UNAVAILABLE` with reasons; zero NPU throughput claimed |
| `BENCH-08` | Benchmark | Accuracy & reproducibility engine | Warm-up, N iterations, median/mean/min/max/P95/stddev/CV, loop overhead, environment metadata, serializable export | M4.x | `HW-03` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: `BenchmarkStatistics` + `BenchmarkEnvironment`, 11 unit tests |
| `BENCH-09` | Benchmark | Performance comparison & scoring policy | Separate categories, explicit same-workload ratios, documented no-composite-score policy | M4.x | `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: 8 category summaries + CPU-vs-GPU / single-vs-multi comparisons; no weighting by design |
| `BENCH-10` | Benchmark | Benchmark UI, history & export | Per-case cards, live progress, statuses, charts, history comparison, exportable report | M5 | `BENCH-09` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: cards + progress + category matrix + status badges; charts/history persistence pending M5 SQLite |
| `BENCH-11` | Benchmark | Benchmark safety & resource management | Cancellation in every long case, configurable workloads, RAM caps, thermal gate, no settings changes/reboots | M4.x | `BENCH-08` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: polling cancellation, presets, RAM-derived budget, thermal gate, temp cleanup |
| `BENCH-12` | Benchmark | Benchmark acceptance & regression gate | Existing M3 suite unchanged + new suite tests + documented coverage report | M4.x | `BENCH-01..11` | `IMPLEMENTED_UNVERIFIED` | `0.5.2-m4`: audit + implementation report; `0.5.3-m4`: owner run `29 verified / 0 failed / 1 unsupported`; `0.5.4-m4`: every case is exported (Schema v5) so acceptance can be checked from the export instead of the source |

## Governance Rules

1. Register every new feature here with a stable unique ID **before** writing production code.
2. Never split this file back into multiple competing tables — add rows directly to the single master table above.
3. Promoting any ID to `VERIFIED` requires CI pass **and** redacted physical-device evidence linked in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).
4. DroidNux owns its standalone local AI and workstation stack; optional adapters (`Termux`, `Shizuku`, cloud providers) never block offline core operation.
