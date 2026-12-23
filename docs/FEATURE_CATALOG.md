# DroidNux Feature Catalogue

Canonical inventory of intended product capabilities. Initial status for every feature is NOT_STARTED; planning documents do not imply implementation.

Status vocabulary: NOT_STARTED, IN_PROGRESS, IMPLEMENTED_UNVERIFIED, VERIFIED, BLOCKED, DEFERRED, OUT_OF_SCOPE. VERIFIED requires linked evidence and a stated support scope.

| ID | Domain | Feature | Acceptance summary | Status |
|---|---|---|---|---|
| APP-01 | App | Native application shell | Installs and launches independently | NOT_STARTED |
| APP-02 | App | Dashboard and navigation | Runtime, service and job state visible | NOT_STARTED |
| APP-03 | App | Responsive accessible UI | Adaptive layouts, semantics and keyboard checks pass | NOT_STARTED |
| APP-04 | App | Bangla/English localization | Locale consistency and review pass | NOT_STARTED |
| APP-05 | App | Onboarding and permission center | Permissions explained and requested just-in-time | NOT_STARTED |
| APP-06 | App | Theme system | Light/dark themes and preferences persist | NOT_STARTED |
| CORE-01 | Core | App-owned workspace | Private storage layout, quotas and recovery defined | NOT_STARTED |
| CORE-02 | Core | Process/runtime supervisor | Start, stop, status and recovery are testable | NOT_STARTED |
| CORE-03 | Core | Service registry | Dependencies, health and lifecycle declared | NOT_STARTED |
| CORE-04 | Core | IPC and event system | Versioned and authenticated interfaces | NOT_STARTED |
| CORE-05 | Core | Resource manager | CPU, memory, storage, thermal and battery budgets | NOT_STARTED |
| TERM-01 | Terminal | Native terminal UI | Interactive input, scrollback and accessibility | NOT_STARTED |
| TERM-02 | Terminal | PTY/process I/O | Interactive process and resize behavior correct | NOT_STARTED |
| TERM-03 | Terminal | Sessions and tabs | Multiple sessions and explicit restore semantics | NOT_STARTED |
| TERM-04 | Terminal | Independent command environment | No Termux/PRoot dependency | NOT_STARTED |
| TERM-05 | Terminal | SSH client | Host verification and key isolation | NOT_STARTED |
| HW-01 | Hardware | Capability discovery | API, provider, driver and evidence level reported | NOT_STARTED |
| CPU-01 | CPU | CPU execution backend | Correctness, threading and sustained tests pass | NOT_STARTED |
| GPU-01 | GPU | GPU compute backend | Supported API produces correct output on qualified devices | NOT_STARTED |
| GPU-02 | GPU | GPU memory/synchronization | Resource lifecycle and fallback tested | NOT_STARTED |
| NPU-01 | NPU | NPU provider discovery | Provider and access verified per device | NOT_STARTED |
| NPU-02 | NPU | NPU execution backend | Correctness, placement, cancellation and soak tests pass | NOT_STARTED |
| NPU-03 | NPU | NPU fallback/recovery | Unsupported paths fail safely and observably | NOT_STARTED |
| HW-02 | Hardware | Unified runtime broker | Routing uses capability and qualification metadata | NOT_STARTED |
| HW-03 | Hardware | Benchmark suite | Correctness, latency, throughput and thermals measured | NOT_STARTED |
| AI-01 | AI | Model catalogue | Source, licence, format, size and compatibility recorded | NOT_STARTED |
| AI-02 | AI | Model import/download | Resumable transfer, checksum and storage controls | NOT_STARTED |
| AI-03 | AI | Inference session manager | Cancellation, memory budgets and lifecycle work | NOT_STARTED |
| AI-04 | AI | Text generation | Supported model output verified | NOT_STARTED |
| AI-05 | AI | Embeddings/reranking | Vector and retrieval interfaces tested | NOT_STARTED |
| AI-06 | AI | Vision/OCR | Input handling, quality and privacy tested | NOT_STARTED |
| AI-07 | AI | Speech/audio | Offline behavior and device constraints documented | NOT_STARTED |
| AI-08 | AI | Image/multimodal generation | Each supported pipeline separately qualified | NOT_STARTED |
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
| OPS-01 | Operations | Logs/diagnostics | Redacted export and retention controls | NOT_STARTED |
| OPS-02 | Operations | Backup/restore | Integrity validation and restore drill | NOT_STARTED |
| OPS-03 | Operations | Signed update/rollback | Safe migration and rollback tested | NOT_STARTED |
| SEC-01 | Security | Threat model/permission inventory | Trust boundaries and mitigations documented | NOT_STARTED |
| SEC-02 | Security | Secret vault | Secrets encrypted, scoped and excluded from logs | NOT_STARTED |
| SEC-03 | Security | Network exposure controls | Loopback/off by default; explicit opt-in | NOT_STARTED |
| SEC-04 | Security | Extension isolation | Untrusted code cannot inherit unrestricted authority | NOT_STARTED |
| QUAL-01 | Quality | Device/API compatibility matrix | Claims tied to tested device/build combinations | NOT_STARTED |
| QUAL-02 | Quality | Performance/thermal qualification | Sustained workloads and thresholds recorded | NOT_STARTED |
| QUAL-03 | Quality | Release readiness suite | Regression, security and rollback gates pass | NOT_STARTED |

## Rules
- Add a feature here before implementation.
- Feature status changes must be reflected in PROGRESS.md with evidence.
- IMPLEMENTED_UNVERIFIED is not VERIFIED.
- Hardware evidence distinguishes discovery, initialization, correct execution, sustained stability and release qualification.
