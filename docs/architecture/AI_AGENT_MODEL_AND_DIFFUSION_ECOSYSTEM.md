# AI Agent Ecosystem, Model Hub, External Providers & Stable Diffusion Runtime

- **Document status:** Product & architecture design expansion — **documentation ONLY (implementation NOT started except verified `llama.cpp v1.2.0` CPU LLM & `dim=896` neural embeddings).**
- **Owner-requested addition:** Dedicated **Stable Diffusion CPU / GPU / NPU runtime architecture** motivated directly by the owner's `0.4.3-m4-debug` test importing `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`1,763,578,176 B`, `sha=d0555243938c`, GGUF `v3 tensors=1131 kv=0`).
- **Cross-references:** [`LOCAL_AI_AGENTS.md`](LOCAL_AI_AGENTS.md) · [`ADR-0004`](decisions/ADR-0004-hardware-runtime-broker.md) · [`ADR-0005`](decisions/ADR-0005-local-agent-authority.md) · [`ADR-0011`](decisions/ADR-0011-hosting-network-exposure.md) · [`HARDWARE_INTELLIGENCE_MATRIX.md`](../hardware/HARDWARE_INTELLIGENCE_MATRIX.md) · [`0.4.3-m4` evidence](../testing/evidence/0.4.3-m4-2026-12-24/).

---

## 1. Stable Diffusion Image-Generation Runtime (`AI-08`, `CPU / GPU / NPU`)

### Why `0.4.3-m4` rejected `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf`
`llama.cpp` executes **autoregressive decoder/encoder-decoder text LLMs**, whereas Stable Diffusion 1.5 GGUF bundles **diffusion weights (UNet + CLIP text encoder + VAE)** with `1131` tensors and `kv=0` metadata pairs. `llama_model_load_from_file` rightly refused it (`20:50:22.787Z`). Two immediate pre-runtime improvements belong in M4 (`AUD-02`/`AUD-03`):
1. **GGUF Architecture Pre-Flight Validator:** Parse GGUF KV keys (`general.architecture`) and tensor-name prefixes (`model.diffusion_model.*`, `cond_stage_model.*`, `first_stage_model.*`) to classify files accurately as `LLM`, `EMBEDDING`, `VLM_MMPROJ`, `DIFFUSION_SD`, or `UNKNOWN_GGUF` **before** trying `llama.cpp`, and show clear UX messaging (*"Diffusion model detected — requires Stable Diffusion runtime, not llama.cpp"*).
2. **Dedicated Model Storage Quota:** Separate `models/` quota (e.g., default `4–8 GiB` capped by free space minus reserve) from the `512 MiB` `workspace/` quota (`CoreModels.kt:217`) that triggered `MODEL_QUOTA_EXCEEDED` on `0.4.3-m4`.

### Multi-Backend Diffusion Runtime Architecture (Pinned Candidates & Real Caveats)

| Backend | Candidate Engine / Format | License | Real-World Evidence & Caveats (2026) | Recommended DroidNux Role |
|---|---|---|---|---|
| **CPU (Mandatory Baseline)** | [`leejet/stable-diffusion.cpp`](https://github.com/leejet/stable-diffusion.cpp) (latest tag `master-1307-0a45f1e`, `2026-12-24`), accepts `.gguf`, `.safetensors`, `.ckpt` | **MIT** | ARMv8.2+ dot-product CPU supported; `--vae-tiling`, `--flash-attn`, `--offload-to-cpu` cut RAM sharply (`~1.8 GB` disk for SD 1.5 Q8_0; fits `12 GB` RAM easily!). Separate CMake `ExternalProject` or `SD_USE_UPSTREAM_GGML=ON` required so `ggml` targets don't collide with `llama.cpp`. | **Primary baseline (`M4.x` / `AI-08a`)** — works on ALL `arm64-v8a` devices; honest latency expectations (tens of seconds for 512×512 20-step SD 1.5; much faster with SD-Turbo/LCM 1–4 steps!). |
| **GPU — Vulkan (`SD_VULKAN=ON`)** | `stable-diffusion.cpp` Vulkan (`ggml-vulkan`) | **MIT** | **CRITICAL CAVEAT:** [`leehack/stable-diffusion-native#2`](https://github.com/leehack/stable-diffusion-native/issues/2) (Sep 2026) documented **`SIGSEGV` inside Adreno `libllvm-qgl.so` (`CreateQGLCProgram`)** and Mali-G68 null `vkGetBufferDeviceAddress` (on driver `apiVersion < 1.2`), plus `NDK r29 glslc` lacking cooperative-matrix support (requires `shaderc` host build). | **Experimental opt-in (`AI-08b`)** — MUST gate behind `GpuGuard` crash latch, explicit `device.apiVersion >= 1.2` check, and physical-device test on Adreno 825 (`25053RT47C`) before enabling! |
| **GPU — OpenCL (`SD_OPENCL=ON`)** | `stable-diffusion.cpp` OpenCL / MNN OpenCL | **MIT / Apache-2.0** | Needs `<uses-native-library android:name="libOpenCL.so" android:required="false"/>` + ICD stub link (never bundle vendor `.so`). In `leehack#2`, SDXS OpenCL ran **slower than CPU (`8.2 s` vs `6.1 s`)** on Adreno 750 and SD-Turbo hit `ggml_abort`. MNN OpenCL is an alternate cross-vendor candidate (`Adreno`/`Mali`). | **Research / opt-in benchmark (`AI-08b`)** — only promote if measured faster AND thermal-safe vs CPU on `25053RT47C`. |
| **NPU — Qualcomm HTP (`QNN` / ORT QNN EP)** | Qualcomm AI Hub **SD 1.5 QNN context binary** or **ONNX Runtime QNN EP** | Proprietary QNN runtime / Apache-2.0 ORT | Reference benchmark (`leehack#2`, citing Qualcomm S24 data): **UNet `76 ms/step`, VAE `152 ms`** — dramatically faster and cooler than CPU/GPU. **Caveats:** **NOT `.gguf`** (requires pre-compiled per-SoC context binaries!), proprietary QNN `.so` licensing & APK bloat, and **`SM8735` SoC enum compatibility MUST be verified in QAIRT SDK first!** | **Optional Snapdragon module (`AI-08c`, depends on `NPU-02`)** — deliver via optional downloadable pack or separate build variant once `SM8735` QNN licensing & access are confirmed. |

**Safety & UX bounds for `AI-08`:** resolution cap (default `512×512`), step cap, cancellable step callback, RAM pre-flight check (warn when `availMem < 3.5 GB`), `--vae-tiling` ON by default on mobile, thermal pause at `SEVERE`, zero background lock, and explicit backend badge (`CPU` / `Vulkan-Exp` / `OpenCL-Exp` / `QNN-NPU`).

*Note on `ggml` target collision:* `llama.cpp v1.2.0`, `whisper.cpp v1.9.6` (MIT, `96ec4d98`), and `stable-diffusion.cpp` all define CMake `ggml*` targets. Build each as a **separate isolated `ExternalProject` / pre-scoped static library** (or verify ABI compatibility with `WHISPER_USE_SYSTEM_GGML` / `SD_USE_UPSTREAM_GGML`) so upgrades stay decoupled.

---

## 2. AI Agent Ecosystem & Installation Manager (`AGT-13`–`16`)

Prefer **official upstream releases**; clearly label community forks as `COMMUNITY_FORK` with provenance/SHA-256 verification. **Do NOT claim arbitrary Linux agents run as native Android apps.**

| Agent (Upstream) | License | Runtime Needed | Internet / Keys | Local Model Support | Integration Path on DroidNux |
|---|---|---|---|---|---|
| **OpenCode** (`anomalyco/opencode`, official) | MIT | Linux userland (L1) / binary (`arm64`) | Optional (BYOK or offline) | Ollama / `llama.cpp` / OpenAI-compat (`75–200+` catalog) | L1 PRoot/CLI inside DroidNux (`M6/M7`); read-only `plan` vs `build` modes align well with `R0–R2`! |
| **Aider** (`aider-chat`, official) | Apache-2.0 | Linux userland + **Python** + `git` | Optional | Ollama / OpenAI-compat | L1 PRoot (`pip` venv); git-native atomic commit/undo matches `WS-01/02` |
| **Goose** (`aaif-goose/goose`, Linux Foundation) | Apache-2.0 | Linux userland (Rust CLI; desktop needs GUI) | Optional | Ollama / OpenAI-compat / 70+ MCP | L1 PRoot CLI + MCP adapter (`INT-04`); heavy Rust desktop optional under `M6.5` |
| **Cline CLI** (`cline`, official; JetBrains plugin closed) | Apache-2.0 (core) | Linux userland + **Node.js** | Optional (BYOK only; Cline Cloud deprecated Dec 2026) | Ollama / LM Studio / OpenAI-compat | L1 PRoot headless CLI (`Plan`/`Act` approval matches `R2`) |
| **OpenHands** (official) | MIT | **Docker/VM** or heavy Python web control plane | Optional | `100+` providers | **Not runnable as native/PRoot Docker** on stock Android (needs remote host/server via `M7`) |
| **Community forks** (e.g., `Ternux`/mobile forks) | Varies (audit per fork) | Varies | Varies | Varies | Cataloged separately with `COMMUNITY_FORK` badge; disabled by default |

**Agent Installation Manager (`AGT-13`–`16`):** catalog JSON with signed metadata, official repo URL, license, ABI/runtime dependencies (`L1`, `Node`, `Python`, `Rust`, `Docker`, `Root`, `Internet`, `API key`, `Local runtime`), pinned versions, install/update/uninstall, per-agent sandboxed workspace & provider config, tool-broker integration (`AgentPolicyBroker`), resource/cost telemetry, and runtime compatibility pre-check before download.

---

## 3. AI Model Ecosystem & Repositories (`AI-09`–`13`)

Clearly distinguish four concepts that users often conflate:
1. **Model Repositories (artifact hosting):** **Hugging Face** (REST Hub API, search/filter by architecture/quant/format `GGUF`/`safetensors`/`ONNX`/`LiteRT`), **GitHub Releases** (pinned runtime/model drops), **ModelScope** (region-friendly mirror), **Open ONNX/LiteRT zoos**.
2. **Model Registries (curated metadata/manifests):** **Ollama Library** (registry/manifest schema — note Ollama's blob format maps cleanly to GGUF manifests, **not** running Docker/Ollama server blindly), DroidNux's local `ModelRegistryStore` + future compatibility index.
3. **Inference Providers (external compute routing):** **OpenRouter**, **Groq**, **Together AI**, **Fireworks AI** (route requests across hosted open weights).
4. **Hosted First-Party API Providers:** **OpenAI**, **Anthropic**, **Google Gemini**, plus **self-hosted OpenAI-compatible endpoints** (`vLLM`, `llama-server`, `Ollama`, LAN workstation).

**Model download & validation contract:**
- **Explicit Online Mode consent** before any HTTP call; **pause/resume (`HTTP Range`)**, progress, free-space + quota pre-check, **SHA-256 verification before activating**, atomic rename, format/architecture compatibility check (`GGUF` KV inspection, `safetensors`, `ONNX`, `LiteRT`), removal, and SAF import/export. **Never claim universal model compatibility** — always show target runtime (`llama.cpp` / `sd.cpp` / `whisper.cpp` / `LiteRT` / `QNN`) + RAM estimate + quant tag (`Q4_0`, `Q4_K_M`, `Q8_0`, `INT8`, `W4A16`).

---

## 4. External AI Provider Integration (`AI-14`–`16`)

- Modular `AiProviderClient` interface behind explicit **Online Mode** opt-in:
  - OpenAI-compatible generic adapter (covers OpenAI, OpenRouter, Groq, Together, Fireworks, local `llama-server`/`Ollama`/`vLLM`).
  - Anthropic Messages adapter.
  - Google Gemini adapter.
  - Custom endpoint URL + TLS enforcement (plain `http://` restricted strictly to `127.0.0.1`/LAN with explicit user warning!).
- **Secret handling (`SEC-02`):** API keys stored exclusively inside **Android Keystore–encrypted vault** (never `DataStore` plaintext, never model prompts, never `logs.jsonl`, never diagnostic exports — `LogRedactor` enforces pattern scrubbing!).

---

## 5. Offline-First & Network Permission Architecture (`NET-01`–`04`)

> **Important ADR / Manifest conflict documented transparently:** Current DroidNux APKs (`0.1.0-m1` through `0.4.3-m4`) enforce a **zero-`INTERNET` manifest invariant** checked in `scripts/verify_repo_hygiene.sh`. Enabling **Online Mode** (Hugging Face, APT/Pacman/APK, agent installs, remote AI APIs) **cannot** happen silently — it requires an **explicit owner-approved ADR update** choosing one of:
> - **Recommended Option A (Build Flavors):** `offline` flavor (zero `INTERNET` permission, guaranteed air-gapped!) + `connected` flavor (declares `INTERNET`, default toggle **OFF** until user enables Online Mode).
> - **Option B (Single APK + Runtime Kill-Switch):** Declares `INTERNET` guarded by strict `OfflineNetworkPolicy` (zero sockets when `offlineOnly = true`), verified by integration tests. Trades away the OS-level zero-`INTERNET` guarantee.

| Mode | Capabilities | Network Boundary |
|---|---|---|
| **Offline Mode (Default)** | Installed L1 Linux envs, imported/cached GGUF/SD/Whisper models, local agents, local tools, offline desktop & X11 automation, local CPU/GPU/NPU compute | Zero outbound sockets; `external.network.fetch` blocked (`AGENT_POLICY_DENIED`) |
| **Online Mode (Explicit Opt-In)** | Model search/download, distro/rootfs download, Linux package managers (`apt`/`apk`/`pacman`/`dnf`), agent installs, remote AI APIs, software updates | Per-domain consent, download size + storage quota preview, SHA-256 verification, bandwidth/Wi-Fi-only toggle, retry/resume, graceful offline fallback |

---

## 6. Local Model Runtime Matrix (Unified Summary)

| Runtime | Primary Modalities | Formats | Backends | Status in DroidNux |
|---|---|---|---|---|
| `llama.cpp v1.2.0` (MIT) | LLM chat, neural embeddings | `GGUF` | CPU (`VERIFIED`); `ggml-vulkan` / OpenCL (`CONDITIONAL`) | **Bundled (`0.4.2`/`0.4.3-m4`)** |
| `whisper.cpp v1.9.6` (MIT) | Offline speech-to-text (ASR) | `GGML bin` | CPU; GPU (`CONDITIONAL`) | Planned (`AI-07`, isolated CMake) |
| `stable-diffusion.cpp` (MIT) | Text-to-image / img2img | `GGUF`, `safetensors`, `ckpt` | CPU (`M4.x`); Vulkan/OpenCL (`CONDITIONAL`, see `#2`) | Planned (`AI-08`, owner-requested) |
| `LiteRT` (Apache-2.0) | Vision, OCR, audio, embeddings, LLMs | `.tflite`, `.litertlm` | CPU (XNNPACK), GPU, NPU (`SM8735` list gap!) | Planned (`NPU-01/02`, `AI-06`) |
| `ONNX Runtime` (MIT) | CV, audio, embeddings, SD QNN EP | `.onnx` | CPU, QNN EP (`CONDITIONAL`) | Research candidate |
| `Qualcomm QNN / QAIRT` (Proprietary) | Compiled HTP NPU models (LLM, SD 1.5, Vision) | Context `.bin` | Hexagon HTP NPU | Research / optional module (`NPU-02`, `AI-08c`) |
