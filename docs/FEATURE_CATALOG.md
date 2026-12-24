# DroidNux Feature Catalogue

Canonical inventory of intended product capabilities (132 total IDs). **36 entries are `VERIFIED`** — 11 M1 (`APP-01`–`06`, `CORE-01`, `OPS-01`, `SEC-01`, `AND-01`, `AND-07`; CI + Xiaomi `25053RT47C` M1 acceptance), **7 M2 (`CORE-02`, `TERM-01`–`04`, `LNX-01`–`02`; `TERM-01a..e` 5/5 PASS & `exit` auto-close verified on `0.4.1-m4` `7444b28` / CI `51640774732`)**, **7 M3 (`HW-01`, `CPU-01`, `GPU-01`, `GPU-02` [w/ synthetic fallback drill], `HW-02`, `HW-03`, `NPU-03`; Adreno 825 / Vulkan `1.3.284` / API 36)**, and **11 M4 foundation/security (`AI-01`–`03`, `AI-05` [lexical hash baseline, non-neural], `AGT-01`–`03`, `AGT-05`–`07`, `SEC-07`; `0.4.1-m4` Schema v4 `15/15 PASS`)**; **3 entries are `IN_PROGRESS`** (`AND-06`, `QUAL-01`, `AI-04` [`llama.cpp v1.2.0` CPU JNI in `0.4.2-m4`]); **4 entries are `IMPLEMENTED_UNVERIFIED`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08` — honest unbundled adapters); **89 entries remain `NOT_STARTED`** (`NPU-02`, `AGT-04`, `LNX-03`–`09`, M5–M8).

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
| AI-04 | AI | Text generation | Supported model output verified | IN_PROGRESS |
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
