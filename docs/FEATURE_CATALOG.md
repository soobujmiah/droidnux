# DroidNux Feature Catalogue

Canonical inventory of intended product capabilities (**195 total unique IDs**: 132 original M0–M8 IDs + 63 expanded Hardware/Stable-Diffusion/Linux/Desktop/Floating/Automation/Agent/Model/Network IDs added during the `2026-12-24` documentation-only audit). **37 entries are `VERIFIED`** — 11 M1 (`APP-01`–`06`, `CORE-01`, `OPS-01`, `SEC-01`, `AND-01`, `AND-07`), **7 M2 (`CORE-02`, `TERM-01`–`04`, `LNX-01`–`02` [contract/store scope; see audit note below])**, **7 M3 (`HW-01`, `CPU-01`, `GPU-01`, `GPU-02`, `HW-02`, `HW-03`, `NPU-03`)**, and **12 M4 (`AI-01`–`03` [offline SAF import scope], `AI-04` [CPU `llama.cpp v1.2.0`, `30.24–63.38 tok/s` verified on `0.4.2-m4` `852398a` / `51648584630` and `52.13 tok/s` on `0.4.3-m4` `a7ca117` / `51662160979`], `AI-05` [lexical 128-dim baseline + real `dim=896` neural embeddings verified on `0.4.3-m4` `a7ca117`], `AGT-01`–`03`, `AGT-05`–`07`, `SEC-07`)**; **2 entries are `IN_PROGRESS`** (`AND-06`, `QUAL-01`); **4 entries are `IMPLEMENTED_UNVERIFIED`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08` — honest unbundled adapters); **152 entries remain `NOT_STARTED`** (89 original + 63 newly documented expansion IDs).

> **Honest audit scope notes (`2026-12-24`, [`FULL_REPOSITORY_AUDIT_2026-12-24.md`](research/FULL_REPOSITORY_AUDIT_2026-12-24.md)):**
> - `LNX-01` is `VERIFIED` for its **`LocalRootfsStore` contract & unit-tested archive safety** (`installed_rootfs_count = 0`; live distro install/snapshot/update UI is NOT built — tracked under `LNX-03`, `LNX-10`–`16`).
> - `AI-02` is `VERIFIED` for **offline SAF streaming import + SHA-256 + quota check** (HTTP resumable download is NOT built — tracked under `AI-10`/`NET-01`).
> - `AI-08` received a real `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (`1.76 GB`, `v3 tensors=1131 kv=0`) test in `0.4.3-m4` — safely rejected by `llama.cpp`; dedicated Stable Diffusion CPU/GPU/NPU runtimes are designed in [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md).
> - `COMP-01`–`05` are umbrella sustained-runtime / multi-backend gates complementing granular `HW`/`CPU`/`GPU`/`NPU` IDs (no duplicate code claims).

Status vocabulary: NOT_STARTED, IN_PROGRESS, IMPLEMENTED_UNVERIFIED, VERIFIED, BLOCKED, DEFERRED, OUT_OF_SCOPE. VERIFIED requires linked evidence and a stated support scope.

| ID | Domain | Feature | Acceptance summary | Status |
|---|---|---|---|---|
| APP-01 | App | Native application shell | Installs and launches independently | VERIFIED |
| APP-02 | App | Dashboard and navigation | Runtime, service and job state visible | VERIFIED |
| APP-03 | App | Responsive accessible UI | Adaptive layouts, semantics and keyboard checks pass | VERIFIED |
| APP-04 | App | Bangla/English localization | Locale consistency and review pass | VERIFIED |
| APP-05 | App | Onboarding and permission center | Permissions explained and requested just-in-time | VERIFIED |
| APP-06 | App | Theme system | Light/dark themes and preferences persist | VERIFIED |
| CORE-01 | Core | App-owned workspace | Private storage layout, quotas and recovery defined | VERIFIED |
| CORE-02 | Core | Process/runtime supervisor | Start, stop, status and recovery are testable | VERIFIED |
| CORE-03 | Core | Service registry | Dependencies, health and lifecycle declared | NOT_STARTED |
| CORE-04 | Core | IPC and event system | Versioned and authenticated interfaces | NOT_STARTED |
| CORE-05 | Core | Resource manager | CPU, memory, storage, thermal and battery budgets | NOT_STARTED |
| TERM-01 | Terminal | Native terminal UI | Interactive input, scrollback and accessibility | VERIFIED |
| TERM-02 | Terminal | PTY/process I/O | Interactive process and resize behavior correct | VERIFIED |
| TERM-03 | Terminal | Sessions and tabs | Multiple sessions and explicit restore semantics | VERIFIED |
| TERM-04 | Terminal | Independent command environment | No Termux/PRoot dependency | VERIFIED |
| TERM-05 | Terminal | SSH client | Host verification and key isolation | NOT_STARTED |
| HW-01 | Hardware | Capability discovery | API, provider, driver and evidence level reported | VERIFIED |
| CPU-01 | CPU | CPU execution backend | Correctness, threading and sustained tests pass | VERIFIED |
| GPU-01 | GPU | GPU compute backend | Supported API produces correct output on qualified devices | VERIFIED |
| GPU-02 | GPU | GPU memory/synchronization | Resource lifecycle and fallback tested | VERIFIED |
| NPU-01 | NPU | NPU provider discovery | Provider and access verified per device | IMPLEMENTED_UNVERIFIED |
| NPU-02 | NPU | NPU execution backend | Correctness, placement, cancellation and soak tests pass | NOT_STARTED |
| NPU-03 | NPU | NPU fallback/recovery | Unsupported paths fail safely and observably | VERIFIED |
| HW-02 | Hardware | Unified runtime broker | Routing uses capability and qualification metadata | VERIFIED |
| HW-03 | Hardware | Benchmark suite | Correctness, latency, throughput and thermals measured | VERIFIED |
| AI-01 | AI | Model catalogue | Source, licence, format, size and compatibility recorded | VERIFIED |
| AI-02 | AI | Model import/download | Resumable transfer, checksum and storage controls | VERIFIED |
| AI-03 | AI | Inference session manager | Cancellation, memory budgets and lifecycle work | VERIFIED |
| AI-04 | AI | Text generation | Supported model output verified | VERIFIED |
| AI-05 | AI | Embeddings/reranking | Vector and retrieval interfaces tested | VERIFIED |
| AI-06 | AI | Vision/OCR | Input handling, quality and privacy tested | IMPLEMENTED_UNVERIFIED |
| AI-07 | AI | Speech/audio | Offline behavior and device constraints documented | IMPLEMENTED_UNVERIFIED |
| AI-08 | AI | Image/multimodal generation | Each supported pipeline separately qualified | IMPLEMENTED_UNVERIFIED |
| AUTO-01 | Automation | Cron-like schedule editor | Create, inspect, pause and remove schedules | NOT_STARTED |
| AUTO-02 | Automation | Durable scheduler | Jobs persist across process death/reboot as permitted | NOT_STARTED |
| AUTO-03 | Automation | Triggers and constraints | Time, network, charging and event constraints work | NOT_STARTED |
| AUTO-04 | Automation | Retries and idempotency | Failure/retry behavior is deterministic | NOT_STARTED |
| AUTO-05 | Automation | Run history/notifications | Status, logs and user controls visible | NOT_STARTED |
| AUTO-06 | Automation | Permissioned actions | Jobs cannot exceed granted capabilities | NOT_STARTED |
| SVC-01 | Services | Background service manager | Service states and resource use visible | NOT_STARTED |
| SVC-02 | Services | Boot restoration | Eligible work restored within platform rules | NOT_STARTED |
| SVC-03 | Services | Foreground service integration | Correct service type, notification and stop behavior | NOT_STARTED |
| SVC-04 | Services | Battery/Doze/OEM diagnostics | Restrictions detected and explained | NOT_STARTED |
| SVC-05 | Services | Crash recovery/health checks | Bounded restart policy and health probes | NOT_STARTED |
| WS-01 | Workspace | Git repository connect/clone | HTTPS/SSH operations verified | NOT_STARTED |
| WS-02 | Workspace | Git status/diff/branch | Safe operations and conflict handling | NOT_STARTED |
| WS-03 | Workspace | Build/test task runner | Output, cancellation and resource limits | NOT_STARTED |
| PKG-01 | Packages | Package registry | Trusted metadata and signatures verified | NOT_STARTED |
| PKG-02 | Packages | Install/update/remove/rollback | Atomicity and recovery tested | NOT_STARTED |
| PKG-03 | Packages | Software centre | Search, detail, install and update UX | NOT_STARTED |
| HOST-01 | Hosting | Local HTTP/API hosting | Bind address, port, lifecycle and health controls | NOT_STARTED |
| HOST-02 | Hosting | Authenticated LAN access | TLS and network boundaries documented | NOT_STARTED |
| HOST-03 | Hosting | SSH/SFTP remote access | Secure explicit enable/disable | NOT_STARTED |
| HOST-04 | Hosting | Public reachability adapters | Optional tunnel/reverse proxy, never default | NOT_STARTED |
| INT-01 | Integration | Versioned local management API | Authenticated contract and compatibility tests | NOT_STARTED |
| INT-02 | Integration | Optional Ternux adapter | Disconnecting it does not affect core app | NOT_STARTED |
| INT-03 | Integration | Extension framework | Capability permissions and isolation | NOT_STARTED |
| INT-04 | Integration | MCP/tool adapters | Explicit permissions and audit trail | NOT_STARTED |
| OPS-01 | Operations | Logs/diagnostics | Redacted export and retention controls | VERIFIED |
| OPS-02 | Operations | Backup/restore | Integrity validation and restore drill | NOT_STARTED |
| OPS-03 | Operations | Signed update/rollback | Safe migration and rollback tested | NOT_STARTED |
| SEC-01 | Security | Threat model/permission inventory | Trust boundaries and mitigations documented | VERIFIED |
| SEC-02 | Security | Secret vault | Secrets encrypted, scoped and excluded from logs | NOT_STARTED |
| SEC-03 | Security | Network exposure controls | Loopback/off by default; explicit opt-in | NOT_STARTED |
| SEC-04 | Security | Extension isolation | Untrusted code cannot inherit unrestricted authority | NOT_STARTED |
| QUAL-01 | Quality | Device/API compatibility matrix | Claims tied to tested device/build combinations | IN_PROGRESS |
| QUAL-02 | Quality | Performance/thermal qualification | Sustained workloads and thresholds recorded | NOT_STARTED |
| QUAL-03 | Quality | Release readiness suite | Regression, security and rollback gates pass | NOT_STARTED |

## Rules
- Add a feature here before implementation.
- Feature status changes must be reflected in PROGRESS.md with evidence.
- IMPLEMENTED_UNVERIFIED is not VERIFIED.
- Hardware evidence distinguishes discovery, initialization, correct execution, sustained stability and release qualification.

## Additional platform and workstation capabilities

The following IDs extend the canonical inventory. Verified/active entries (`AND-01`, `AND-06`, `AND-07`, `LNX-01`, `LNX-02`, `AGT-01`–`03`, `AGT-05`–`07`, `SEC-07`) reflect CI + Xiaomi `25053RT47C` evidence; remaining `LNX-03`–`09`, `DEV-01`–`06`, `COMP-01`–`05`, `AUTO-07`–`08`, `SVC-06`–`07`, `WS-04`–`05`, `PKG-04`, `HOST-05`–`07`, `INT-05`–`06`, `SEC-05`/`06`/`08`/`09`, `QUAL-04`–`07`, `AGT-04`/`08`–`12`, `AND-08`–`11` entries remain `NOT_STARTED`.

| ID | Domain | Feature | Acceptance summary | Status |
|---|---|---|---|---|
| AND-01 | Android | Capability discovery broker | Reports provider, permission, identity, API and support state | VERIFIED |
| AND-02 | Android | Shizuku adapter | Binder lifecycle, UID/permission checks, typed operations and fallback verified | NOT_STARTED |
| AND-03 | Android | Shizuku UserService bridge | Isolated service lifecycle, death/reconnect and API limitations tested | NOT_STARTED |
| AND-04 | Android | Accessibility workflow service | User-directed, disclosed, scoped and revocable workflows pass policy review | NOT_STARTED |
| AND-05 | Android | Special access center | Accessibility, notification listener, overlay, usage, VPN and exact alarm states explained | NOT_STARTED |
| AND-06 | Android | Android system integration adapters | Public SDK APIs used before privileged alternatives; version matrix tested | IN_PROGRESS |
| AND-07 | Android | Permission and capability audit log | Sensitive operations have actor, scope, result and redacted evidence | VERIFIED |
| AND-08 | Android | Boot restoration policy | Only eligible, previously enabled work restored within API/OEM policy | NOT_STARTED |
| AND-09 | Android | Persistent service notification | Accurate status and stop/pause controls; no false process-lock claim | NOT_STARTED |
| AND-10 | Android | OEM background diagnostics | Battery/autostart restrictions detected where possible and explained | NOT_STARTED |
| LNX-01 | Linux | App-owned rootfs manager | Install, verify, update, snapshot and remove isolated rootfs instances | VERIFIED |
| LNX-02 | Linux | Pluggable execution engine | Engine can be replaced without Termux dependency | VERIFIED |
| LNX-03 | Linux | ARM64 distribution support | Supported rootfs and package managers pass compatibility suite | NOT_STARTED |
| LNX-04 | Linux | Linux process supervisor | Signals, process groups, resource limits and cleanup verified | NOT_STARTED |
| LNX-05 | Linux | Filesystem bridge | User-selected SAF access only; no implicit shared-storage scan | NOT_STARTED |
| LNX-06 | Linux | Linux service adapter | Guest services map to Android-compatible supervised jobs | NOT_STARTED |
| LNX-07 | Linux | GUI/display bridge | Named GUI workloads render on qualified device/driver combinations | NOT_STARTED |
| LNX-08 | Linux | Linux compatibility database | Per-package compatibility tier and failure reason recorded | NOT_STARTED |
| AGT-01 | Agents | Local agent orchestrator | Bounded, cancellable task graph with durable state | VERIFIED |
| AGT-02 | Agents | Tool permission broker | Typed allow-list and per-tool capability enforcement | VERIFIED |
| AGT-03 | Agents | Risk-tiered confirmation | Sensitive/destructive/external actions require policy-defined approval | VERIFIED |
| AGT-04 | Agents | Multi-agent supervisor | Separate scopes, quotas and no privilege transfer between agents | NOT_STARTED |
| AGT-05 | Agents | Prompt-injection defense | Untrusted files/content cannot expand tool authority | VERIFIED |
| AGT-06 | Agents | Agent audit and replay | Redacted action history and deterministic policy replay | VERIFIED |
| AGT-07 | Agents | Offline execution mode | No undeclared network calls while offline mode is active | VERIFIED |
| COMP-01 | Compute | CPU native compute | SIMD/threading and sustained workload correctness measured | NOT_STARTED |
| COMP-02 | Compute | GPU compute provider | Actual compute execution and correctness proven, not inferred from graphics | NOT_STARTED |
| COMP-03 | Compute | NPU provider adapters | Provider identity, actual placement and correctness proven per device | NOT_STARTED |
| COMP-04 | Compute | Rendering/media pipeline | Image/video/audio generation and rendering have bounded resource controls | NOT_STARTED |
| COMP-05 | Compute | Thermal/resource governor | CPU/GPU/NPU workloads throttle, pause or fall back safely | NOT_STARTED |
| AUTO-07 | Automation | Dependency workflows | Job DAG, ordering, retries and failure propagation tested | NOT_STARTED |
| AUTO-08 | Automation | Event-triggered workflows | Events are authenticated, scoped, deduplicated and auditable | NOT_STARTED |
| SVC-06 | Services | Service health dashboard | State, uptime, resource usage and restart reason visible | NOT_STARTED |
| SVC-07 | Services | User-controlled persistence profiles | Startup, background and battery behavior configured per service | NOT_STARTED |
| WS-04 | Workspace | Project templates and environments | Reproducible project setup with provenance and cleanup | NOT_STARTED |
| WS-05 | Workspace | Local build farm/task queue | Concurrent tasks bounded, observable and cancellable | NOT_STARTED |
| PKG-04 | Packages | Rootfs package source policy | Repository signatures, TLS, pinning and trust policy enforced | NOT_STARTED |
| HOST-05 | Hosting | Local development preview | User-controlled local preview with lifecycle and auth | NOT_STARTED |
| HOST-06 | Hosting | Service exposure controller | Loopback default; LAN/public exposure requires explicit approval | NOT_STARTED |
| HOST-07 | Hosting | Reverse proxy/tunnel adapters | Optional, authenticated, removable and off by default | NOT_STARTED |
| INT-05 | Integration | Shizuku fork compatibility layer | Fork-specific API differences isolated and documented | NOT_STARTED |
| INT-06 | Integration | Android share/intent adapters | Explicit inbound/outbound data and URI permission handling | NOT_STARTED |
| SEC-05 | Security | Privileged action policy engine | Capability, identity, risk and confirmation enforced centrally | NOT_STARTED |
| SEC-06 | Security | Linux workload isolation profile | Isolation strength and residual risk reported honestly | NOT_STARTED |
| SEC-07 | Security | Rootfs/model/package provenance | Digests, source, licence and signature status verified | VERIFIED |
| SEC-08 | Security | Local service authentication | Management APIs reject unauthenticated callers | NOT_STARTED |
| SEC-09 | Security | Accessibility privacy guard | Sensitive UI exclusion, data minimization and visible stop controls | NOT_STARTED |
| QUAL-04 | Quality | Background lifecycle matrix | Reboot, force-stop, Doze, restricted battery and OEM tests pass | NOT_STARTED |
| QUAL-05 | Quality | Shizuku/API compatibility matrix | Provider/API/UID/permission behavior tested across supported builds | NOT_STARTED |
| QUAL-06 | Quality | Linux userspace compatibility suite | Rootfs, PTY, process, package and build workloads qualified | NOT_STARTED |
| QUAL-07 | Quality | Agent security evaluation | Prompt injection, tool abuse and confirmation bypass tests pass | NOT_STARTED |

## Catalogue governance

Every feature must map to a milestone, owner decision where applicable, implementation issue/PR, acceptance procedure and evidence record. A feature may be split into sub-features only by adding stable IDs here first. Planned features do not imply Android API availability or device support.

## Standalone product ownership

DroidNux owns and develops its complete product stack, including local AI, model lifecycle, inference engines, hardware backends, Linux userspace, terminal, automation and workstation services. Optional third-party integrations may be added behind versioned adapters, but no external project is a required runtime or development dependency. All feature statuses remain NOT_STARTED until DroidNux-specific acceptance evidence exists.

## Multi-domain agents and full developer environment

The following additional stable IDs cover cross-domain agent execution, installable agent definitions and the developer toolchain. All remain NOT_STARTED.

| ID | Domain | Feature | Acceptance summary | Status |
|---|---|---|---|---|
| AGT-08 | Agents | Dual-domain tool orchestration | One bounded agent task can call independently authorized Android and Workstation tools | NOT_STARTED |
| AGT-09 | Agents | Agent profile manager | Built-in and user-defined profiles declare model, role, tools and resource budgets | NOT_STARTED |
| AGT-10 | Agents | Signed Tool Pack manager | Manifest, schema, licence, signature/hash, compatibility and revocation are enforced | NOT_STARTED |
| AGT-11 | Agents | Isolated extension runtime | Untrusted extension code cannot access host APIs or undeclared capabilities | NOT_STARTED |
| AGT-12 | Agents | Cross-domain data handoff | Android URI grants and workspace copies remain explicit, scoped, cancellable and audited | NOT_STARTED |
| AND-11 | Android | Native agent tool adapters | Typed Android tools enforce public API/special-access/Shizuku/Accessibility policy | NOT_STARTED |
| LNX-09 | Linux | Workstation agent tool adapters | Shell, files, packages, services, Git and build tools are scoped to declared userspace/workspace | NOT_STARTED |
| DEV-01 | Developer | Full developer toolchain | Supported compilers, runtimes, language servers, formatters, linters and build systems are discoverable and testable per environment | NOT_STARTED |
| DEV-02 | Developer | AI-assisted development workflows | Agent can inspect/edit approved workspace, run tests/builds and report evidence within scoped permissions | NOT_STARTED |
| DEV-03 | Developer | Distribution-aware library compatibility | zlib, OpenSSL, ncurses, readline, libffi, SQLite and dependencies are qualified per distro/ABI | NOT_STARTED |
| DEV-04 | Developer | Native build toolchain | Clang/LLVM, CMake, Ninja, Make and pkg-config are installable and verified on supported targets | NOT_STARTED |
| DEV-05 | Developer | Language runtime catalogue | Python, Node.js, Java/Kotlin, Rust, Go and PHP support is reported per distribution and architecture | NOT_STARTED |
| DEV-06 | Developer | Toolchain package provenance | Package source, version, signature/hash, licence and dependency graph are inspectable | NOT_STARTED |

## Expanded Product & Hardware Intelligence Catalogue (`2026-12-24`, Documentation-Only)

All 63 IDs below are **`NOT_STARTED`** and mapped directly into the existing `M4–M8` roadmap ([`ROADMAP.md`](ROADMAP.md)). Design details live in [`HARDWARE_INTELLIGENCE_MATRIX.md`](hardware/HARDWARE_INTELLIGENCE_MATRIX.md), [`LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md), and [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md).

### Hardware Intelligence: CPU, GPU, NPU, DSP, ISP & Sensing (22 IDs)

| ID | Domain | Feature | Acceptance summary | Status | Target | Dependencies | Platform restrictions | Testing requirements |
|---|---|---|---|---|---|---|---|---|
| CPU-02 | CPU | ARM64 NEON / DotProd / I8MM optimized kernels | Hand-tuned SIMD + optional OpenMP kernels beat scalar baseline with bit/tolerance check | NOT_STARTED | M4 / M8 | `CPU-01` | `arm64-v8a` ISA feature check | Unit + host + `25053RT47C` benchmark |
| CPU-03 | CPU | Signal / audio / image CPU primitives | FFT, resampling, `libyuv`/resize, classical CV (Sobel/ORB) run offline | NOT_STARTED | M4 / M6 | `CPU-01` | Memory/latency bounded | Unit + golden vector tests |
| CPU-04 | CPU | Embedded SQLite + FTS5 metadata & index store | Durable catalog, logs, job history & lexical search replace flat JSON where needed | NOT_STARTED | M5 / M6 | `CORE-01` | App-private storage | Migration + corruption recovery test |
| CPU-05 | CPU | Compression / crypto native helpers | `zstd`/`lz4` archive & Keystore/Ed25519 signing/verification primitives | NOT_STARTED | M6 | `CORE-01`, `SEC-02` | CPU-first (side-channel safe) | KAT + fuzz/round-trip tests |
| GPU-03 | GPU | Persistent Vulkan pipeline & buffer pool | Reuse `VkInstance`/`VkPipeline` across dispatches; raise 4 MiB cap safely | NOT_STARTED | M4 / M8 | `GPU-01`, `GPU-02` | Vulkan `1.2+` device apiVersion | Repeated soak + fallback drill |
| GPU-04 | GPU | `ggml-vulkan` / GPU LLM offload + `GpuGuard` | Cached `shaderc` build, crash latch in `noBackupFilesDir`, verified speed/thermal vs CPU | NOT_STARTED | M4 | `GPU-03`, `AI-04` | Adreno `CreateQGLCProgram` crash risk | Device opt-in smoke + kill-switch test |
| GPU-05 | GPU | Optional OpenCL compute backend (Adreno/Mali) | `<uses-native-library libOpenCL.so required=false>`, stub ICD only, never bundle `.so` | NOT_STARTED | M4 / M8 | `HW-02` | Android 12–16 linker namespace; OEM-dep | Device probe + CPU parity test |
| GPU-06 | GPU | Image/video shader pipeline (`AGSL`/GLES/Vulkan) | Filter/warp/resize + zero-copy `HardwareBuffer` preview | NOT_STARTED | M6.5 / M8 | `GPU-01` | `AGSL` requires API 33+ | Golden pixel + FPS/thermal test |
| NPU-04 | NPU | Model-independent tensor op graph probe | Verify whether QNN/LiteRT supports standalone MatMul/Conv/Quant ops on `SM8735` | NOT_STARTED | M4 / M8 | `NPU-01` | Vendor SDK license & `SM8735` enum | Device placement proof |
| NPU-05 | NPU | Hybrid CPU/GPU/NPU scheduler & `GpuGuard` | Route prefill/decode/ops with thermal + RAM caps and automatic fallback | NOT_STARTED | M8 | `NPU-02`, `GPU-04`, `COMP-05` | Unified LPDDR5X contention | Soak + thermal throttle test |
| DSP-01 | DSP | Low-latency audio I/O (`AAudio` / Oboe) | Playback/capture streams with device-change callback & clean teardown | NOT_STARTED | M4 / M6.5 | `AND-06` | `RECORD_AUDIO` + FGS mic (API 34+) | Loopback + underrun telemetry |
| DSP-02 | DSP | Traditional audio DSP (AEC/NS/AGC/FFT/VAD) | Hardware `audiofx` when present with software fallback; zero ML claim | NOT_STARTED | M4 / M6.5 | `DSP-01` | OEM HAL preprocessing variance | SNR + latency unit/device tests |
| DSP-03 | DSP | Offline AI voice pipeline (`whisper.cpp` STT / TTS) | Isolated CMake build (`v1.9.6` MIT), explicit `USER_MODEL` label, offline mic capture | NOT_STARTED | M4 | `AI-07`, `DSP-01` | `ggml` target collision vs `llama.cpp` | Audio WER + RTF + cancel test |
| DSP-04 | DSP | Audio enhancement AI models (RNNoise / denoise) | Optional `USER_MODEL` noise suppression distinct from traditional `DSP-02` | NOT_STARTED | M8 | `DSP-02` | CPU/NPU budget | PESQ/latency + fallback test |
| DSP-05 | DSP | Linux guest audio bridge → `AAudio`/Oboe | PulseAudio/PipeWire loopback socket into Android audio stream | NOT_STARTED | M6.5 | `DSK-01`, `DSP-01` | App-sandbox socket only | Latency + suspend/resume test |
| ISP-01 | ISP | Camera2/CameraX pipeline + `ImageAnalysis` | Opt-in `CAMERA` stream feeds CPU/Vulkan/AI without raw ISP assumptions | NOT_STARTED | M6 / M8 | `AND-06` | `CAMERA` permission + while-in-use FGS | Lifecycle + frame-drop test |
| ISP-02 | ISP | CameraX/Camera2 OEM Extensions (`HDR`/`Night`/`Bokeh`) | Query device-supported extensions honestly; label `OEM_MODEL`/firmware | NOT_STARTED | M8 | `ISP-01` | OEM-dependent; spectra raw ISP locked | Extension availability matrix |
| ISP-03 | ISP | Zero-copy `HardwareBuffer` camera → compute | Direct YUV/RGBA handoff into Vulkan/GLES shaders | NOT_STARTED | M8 | `ISP-01`, `GPU-06` | API 29+, format/stride alignment | Device soak + memory leak check |
| SNS-01 | Sensors | `SensorManager` discovery + FIFO batching | Accel/gyro/mag/prox/wake-up inventory & batched listener lifecycle | NOT_STARTED | M5 / M8 | `AND-01` | Non-wake-up pauses in suspend | Listener leak + power test |
| SNS-02 | Sensors | Mathematical sensor fusion (Kalman/Madgwick) | Orientation/motion estimation with zero ML weights | NOT_STARTED | M5 / M8 | `SNS-01` | CPU-only sub-ms | Synthetic waveform unit tests |
| SNS-03 | Sensors | Context-aware rules (thermal/battery/motion) | Rule engine adjusts jobs/compute safely within Android policy | NOT_STARTED | M5 | `SNS-01`, `AUTO-03` | No hidden wake-locks | Policy unit + device test |
| SNS-04 | Sensors | Optional ML activity/gesture adapter | Strictly labelled `SYSTEM_MODEL` (`ACTIVITY_RECOGNITION` API 29+) | NOT_STARTED | M8 | `SNS-01`, `AND-06` | Always-Sensing Camera OEM-locked | Permission denial + fallback test |

### Linux Distributions, Desktop, Floating UI & GUI Automation (25 IDs)

| ID | Domain | Feature | Acceptance summary | Status | Target | Dependencies | Platform restrictions | Testing requirements |
|---|---|---|---|---|---|---|---|---|
| LNX-10 | Linux | Multi-distro catalog (Alpine/Debian/Ubuntu/Arch/Fedora) | Verified ARM64 manifests, digests, licenses & per-distro install flow | NOT_STARTED | M6 | `LNX-03`, `ADR-0002` | Non-root L1 ptrace only | Install/boot test per distro |
| LNX-11 | Linux | Multi-instance rootfs lifecycle & quotas | Independent roots, separate storage quota, remove & clean recovery | NOT_STARTED | M6 | `LNX-01`, `LNX-03` | App-private storage | Quota + concurrent lifecycle test |
| LNX-12 | Linux | Distro package manager adapters (APT/Pacman/APK/DNF) | Unified list/install/update/remove UX with source policy & script warning | NOT_STARTED | M6 | `LNX-10`, `PKG-04`, `NET-01` | Online consent for repo fetches | Package smoke test per manager |
| LNX-13 | Linux | Environment backup, restore, import & export | `tar.zst`/SAF portable archive with SHA-256 verification & rollback | NOT_STARTED | M6 | `LNX-11`, `OPS-02` | No broad storage scan | Full backup→wipe→restore drill |
| LNX-14 | Linux | Tar-based environment snapshots | Create/diff/restore named snapshots (honestly non-CoW unless FS supports) | NOT_STARTED | M6 | `LNX-13` | Disk usage doubled on snapshot | Restore integrity test |
| LNX-15 | Linux | Per-environment config, SSH & service manager | Locale/env/DNS, loopback SSH (M7), supervised service hooks (M5) | NOT_STARTED | M5 / M6 / M7 | `LNX-06`, `LNX-11` | Zero auto-exposed listeners | Isolation + stop-all test |
| LNX-16 | Linux | Alternative execution-engine comparison matrix | Document/gate optional `chroot` (root), `Termux` adapter, AVF (restricted) | NOT_STARTED | M6 | `ADR-0002`, `INT-02` | Root/VM excluded from core | Compatibility & security note |
| DSK-01 | Desktop | Display server / compositor bridge (X11/Wayland/RFB) | Native `SurfaceView`/`TextureView` transport (zero Termux:X11 dep, no raw WebView X11) | NOT_STARTED | M6.5 | `LNX-07`, `LNX-10` | L1 guest required | Frame render + resize + close test |
| DSK-02 | Desktop | Lightweight DE profiles (XFCE/LXQt/LXDE/MATE/WM) | Curated install profiles, memory footprints & launcher config | NOT_STARTED | M6.5 | `DSK-01`, `LNX-12` | 12 GB RAM target; GNOME/KDE excluded | Launch + idle RAM test |
| DSK-03 | Desktop | Rendering acceleration (Software/VirGL/Zink/Turnip) | Software fallback default; Adreno 825 Turnip/Freedreno opt-in after KGSL spike | NOT_STARTED | M6.5 | `DSK-01`, `GPU-01` | SELinux `/dev/kgsl-3d0` check on HyperOS | Render correctness + `glmark2` |
| DSK-04 | Desktop | Multi-session desktop manager & recovery | Start/stop/switch/persist/recover multiple desktop sessions cleanly | NOT_STARTED | M6.5 | `DSK-01` | OS memory pressure / process death | Kill→recover drill |
| DSK-05 | Desktop | Resolution, HiDPI scaling & rotation handling | Live resize without crashing X11/Wayland clients | NOT_STARTED | M6.5 | `DSK-01` | Aspect ratio / notch insets | Portrait/landscape/resize test |
| DSK-06 | Desktop | Keyboard, mouse, touch, IME & pointer capture | Bangla/English IME, wheel scroll, drag, hardware mouse capture | NOT_STARTED | M6.5 | `DSK-01`, `TERM-01` | Android pointer capture API 26+ | Input matrix on `25053RT47C` |
| DSK-07 | Desktop | Consent-gated clipboard & scoped file transfer | Explicit user action only; zero background clipboard scraping | NOT_STARTED | M6.5 | `DSK-01`, `LNX-05` | Android 10+ background clipboard lock | Copy/paste + SAF transfer test |
| DSK-08 | Desktop | Desktop diagnostics & browser-tab usability | Live FPS/transport/renderer/mem readout + guest browser stability | NOT_STARTED | M6.5 | `DSK-01`, `OPS-01` | Software renderer FPS limits | Diagnostic export check |
| FLT-01 | Floating | Mode A Full Desktop experience | Immersive full-screen desktop with drawer & extra-keys overlay | NOT_STARTED | M6.5 | `DSK-01` | System bars / IME inset safe | UI + instrumentation test |
| FLT-02 | Floating | Mode B Embedded Mini Desktop viewport | In-app resizable `TextureView` PiP-like pane, multi-window/tab & full-screen expand | NOT_STARTED | M6.5 | `DSK-01` | Not raw `WebView` X11 | Compose resize/nav persistence test |
| FLT-03 | Floating | Mode C Floating Desktop (`PiP` & optional overlay) | Passive PiP (no overlay perm) + interactive `SYSTEM_ALERT_WINDOW` opt-in | NOT_STARTED | M6.5 | `FLT-02`, `AND-05` | ADR amendment for `SYSTEM_ALERT_WINDOW`; API 35+ `FGS_SAW_RESTRICTIONS` | Detach/resize/reattach + denial test |
| FLT-04 | Floating | Messenger-style Floating Bubble & quick panel | Draggable bubble (size/visibility cfg) opening Agent/Desktop/Tasks/Terminal panel | NOT_STARTED | M6.5 | `FLT-03`, `AND-09` | Opt-in overlay; zero process-lock claim | Drag/snap/collapse + HyperOS test |
| FLT-05 | Floating | Honest FGS & task continuity lifecycle | Typed Android 14+ FGS (`specialUse`/`dataSync` 6h timeout), stop notice, state restore | NOT_STARTED | M5 / M6.5 | `SVC-03`, `AND-09`, `AND-10` | API 35+ `Service.onTimeout()` | Doze/force-stop/timeout test |
| FLT-06 | Floating | Overlay privacy & consent disclosures | Prominent disclosure, one-tap disable, sensitive-screen warning | NOT_STARTED | M6.5 | `FLT-03`, `SEC-01` | Play policy compliance | Review + revocation test |
| GUI-01 | Automation | Guest X11 automation (`xdotool`/`XTest`/`scrot`) | Pointer/key/window/screenshot strictly inside app-owned guest X11 display | NOT_STARTED | M6.5 | `DSK-01`, `AGT-02` | Guest display only (not host Android) | Action + audit trace test |
| GUI-02 | Automation | Guest Wayland & `AT-SPI2` automation | Compositor virtual-input/screencopy protocols + semantic UI tree | NOT_STARTED | M6.5 | `DSK-01` | No `/dev/uinput` without root | Protocol probe + fallback |
| GUI-03 | Automation | Optional ADB authorized UI automation | Developer-only paired wireless debugging adapter; off by default | NOT_STARTED | M7 | `AND-06`, `SEC-05` | User pairing required | Consent + revoke test |
| GUI-04 | Automation | Sandboxed autonomous guest-desktop agent loop | Observe→propose→`AgentPolicyBroker` (`R0`–`R4`)→confirm→act→recover | NOT_STARTED | M6.5 / M7 | `GUI-01`, `AGT-01`–`05` | Android `AccessibilityService` **excluded** | Prompt-injection + kill-switch test |

### AI Agent Ecosystem, Model Hub, Stable Diffusion, Providers & Network Modes (16 IDs)

| ID | Domain | Feature | Acceptance summary | Status | Target | Dependencies | Platform restrictions | Testing requirements |
|---|---|---|---|---|---|---|---|---|
| AGT-13 | Agents | External AI agent catalog & provenance registry | Official upstream (`OpenCode`, `Aider`, `Goose`, `Cline`) vs `COMMUNITY_FORK` badges | NOT_STARTED | M6 / M7 | `AGT-09`, `SEC-07` | Docker agents (`OpenHands`) remote-only | Schema + signature verify test |
| AGT-14 | Agents | Agent installation, update & dependency manager | Checks `L1`/Python/Node/Rust/RAM/disk/keys before install; clean uninstall | NOT_STARTED | M6 / M7 | `AGT-13`, `LNX-12`, `NET-01` | Online consent required | Install→update→remove drill |
| AGT-15 | Agents | Per-agent config, provider & workspace scoping | Isolated tool allow-list, quotas, provider binding, zero privilege sharing | NOT_STARTED | M6 / M7 | `AGT-04`, `AGT-14` | `AgentPolicyBroker` mandatory | Cross-agent escalation test |
| AGT-16 | Agents | Agent runtime monitor & cost/token telemetry | Live step/token/latency/error trace with Pause & Cancel | NOT_STARTED | M6 / M7 | `AGT-06`, `AGT-14` | Redacted logs only | Cancel + redaction test |
| AI-09 | AI Models | GGUF KV architecture parser & separate model quota | Reads `general.architecture`/tensor prefixes (flags SD/VLM/LLM) + own `models/` quota | NOT_STARTED | M4 | `AI-01`, `AI-02` | Addresses `AUD-02` & `AUD-03` | Unit test w/ LLM + SD 1.5 header |
| AI-10 | AI Models | Hugging Face Hub search, metadata & resumable download | Filter by arch/quant/format; HTTP Range pause/resume; SHA-256 verify | NOT_STARTED | M4 / M7 | `NET-01`, `AI-02`, `AI-09` | Requires Online Mode / ADR | Resume + corrupt-hash reject test |
| AI-11 | AI Models | Multi-source repo adapters (GitHub/ModelScope/Ollama/ONNX) | Distinct repository vs registry vs hosted API metadata; checksum enforced | NOT_STARTED | M7 | `AI-10` | License & TOS review per source | Adapter contract tests |
| AI-12 | AI Models | Backend compatibility pre-flight estimator | Predicts RAM/storage/runtime (`llama.cpp`/`sd.cpp`/`whisper`/`LiteRT`/`QNN`) before download | NOT_STARTED | M4 / M7 | `AI-09`, `HW-01` | Honest estimates, never universal claim | Matrix unit tests |
| AI-13 | AI Models | Multi-backend Stable Diffusion (`CPU`/`GPU`/`NPU`) | `sd.cpp` CPU baseline + gated Vulkan/OpenCL (`GpuGuard`) + optional QNN HTP (`SM8735`) | NOT_STARTED | M4.x / M8 | `AI-08`, `AI-09`, `GPU-04`, `NPU-02` | Adreno Vulkan `#2` risk; QNN not GGUF | `SD 1.5 Q8_0` CPU + thermal + cancel |
| AI-14 | AI Providers | Modular OpenAI-compatible provider client | Custom URL, OpenAI, OpenRouter, Groq, Together, Fireworks, local `llama-server`/`Ollama` | NOT_STARTED | M7 | `NET-01`, `SEC-02` | TLS required (loopback HTTP opt-in) | Mock HTTP + redaction test |
| AI-15 | AI Providers | Anthropic & Google Gemini native adapters | Streaming, cancellation, error mapping & token accounting | NOT_STARTED | M7 | `AI-14`, `NET-01` | Online Mode consent required | Contract + timeout tests |
| AI-16 | AI Providers | Provider key vault & redaction guarantee | Keys strictly in Android Keystore; excluded from logs/prompts/ZIP exports | NOT_STARTED | M7 | `SEC-02`, `OPS-01` | Never DataStore plaintext | Leak test in `LogRedactor` |
| NET-01 | Network | Offline / Online Mode switch & ADR policy gate | Offline default (zero sockets); ADR choice: `offline`/`connected` flavors vs runtime lock | NOT_STARTED | M4.x / M7 | `SEC-01`, `SEC-03` | Current manifest forbids `INTERNET` | Hygiene + socket-block test |
| NET-02 | Network | Explicit download consent, Wi-Fi & bandwidth policy | Size/quota preview, Wi-Fi-only toggle, pause/cancel, metered warning | NOT_STARTED | M7 | `NET-01` | Works gracefully offline | Throttled/offline fallback test |
| NET-03 | Network | Download integrity & rollback quarantine | Atomic staging + SHA-256/signature verify before moving to `models/`/`rootfs/` | NOT_STARTED | M6 / M7 | `NET-01`, `SEC-07` | Zero partial activation | Corrupt byte + mid-drop test |
| NET-04 | Network | Per-domain network audit & offline fallback | Log domain/bytes/outcome (no payload/keys); fallback cleanly when disconnected | NOT_STARTED | M7 | `NET-01`, `OPS-01` | Zero hidden telemetry | Audit export verification |
