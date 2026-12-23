# Multi-Domain AI Agents, Tool Calling and Extensions

**Status:** Product architecture proposal; no implementation or device qualification is claimed.

## 1. Objective

DroidNux provides one local AI agent platform that can operate across two first-class execution domains:

1. **Android Native Domain** — user-approved Android application and device capabilities exposed through native APIs and narrowly scoped adapters.
2. **DroidNux Workstation Domain** — DroidNux-owned Linux-compatible userspace, terminal, package environment, filesystem, developer toolchain, services and hosting.

An agent may plan a bounded workflow that calls tools in both domains. Example: receive a user-approved Android share intent, inspect the selected document, run a Linux-side parser or build task, and return a result to the native UI. Every cross-domain transition is explicit, typed, auditable and permission-checked.

## 2. Shared agent platform

The common agent control plane contains:
- Local model/inference session manager and backend broker.
- Agent profiles, task planner, bounded task graph and resumable run state.
- Tool registry with versioned JSON schemas and input/output validation.
- Policy/permission broker with per-user, per-agent, per-tool and per-resource scopes.
- Approval UX, cancellation, timeout, quotas, audit and redacted diagnostics.
- Context adapters for user-selected files, workspace projects and approved Android data.
- Evaluation harness for tool correctness, prompt injection, refusal and recovery tests.

The model proposes a tool call; the broker decides whether it can run. Tool output is untrusted input to the next model step.

## 3. Tool domains

### Android Native Domain

Potential tool families:
- android.app: launch an app or open a user-approved deep link.
- android.storage: read/write a URI explicitly granted by the user through SAF or a share intent.
- android.package: inspect visible package metadata and initiate user-approved install/update flows where supported.
- android.notification: create or manage DroidNux notifications; notification-listener access is a separate optional feature.
- AccessibilityService is excluded from the agent tool registry. Any separate deterministic, human-defined non-assistive integration requires policy review, Play Console declaration, prominent disclosure and affirmative consent; it must never enable AI-agent autonomous UI actions.
- android.device: selected settings/status and public SDK capabilities.
- android.media, android.camera, android.sensor, android.network: only with feature-specific runtime permission and user-visible rationale.
- android.privileged: narrow Shizuku operations when the optional provider is installed, permission is granted and identity is verified.

No tool may automate consent/security dialogs, bypass authentication, extract credentials/OTP, silently install packages, scrape unrelated app data or exceed Android's granted permissions. Android restrictions, OEM behavior and process death remain real constraints.

### DroidNux Workstation Domain

Potential tool families:
- linux.shell: command execution through a controlled PTY/process supervisor.
- linux.files: app-owned workspace/rootfs file operations with path and quota checks.
- linux.packages: package search/install/update/remove through configured distribution repositories.
- linux.services: start/stop/status for declared, supervised services.
- linux.network: loopback-first local networking and explicitly approved LAN access.
- linux.git: clone/fetch/status/diff/branch/commit/push with credential-safe policies.
- linux.build: compile, test, package and run projects in resource-bounded jobs.
- linux.gui: launch qualified Linux GUI workloads through the selected display bridge.

The Linux environment is not Android root. Tools run with the actual UID, namespaces, filesystem and syscall restrictions of the selected engine. Destructive commands and commands affecting data outside the workspace require stronger approval.

### Developer and compute tools

Expose structured capabilities for:
- Editors, language servers, formatters, linters and test runners.
- C/C++/LLVM/Clang, CMake, Ninja, Make, pkg-config and native build utilities.
- Python, Node.js, Java/Kotlin, Rust, Go and other runtimes when installed and qualified.
- Git, SSH, GPG/signing, artifact packaging and release preparation.
- CPU/GPU/NPU workload execution, rendering and media pipelines through qualified backend APIs.

Tool availability is discovered at runtime. A package being available in a repository does not mean it is installed or compatible.

## 4. Agent and extension installation model

DroidNux should support:
- Built-in system agents maintained and shipped with DroidNux.
- User-created agent profiles containing goals, prompts, model preferences and declared tool scopes.
- Signed, versioned agent/Tool Packs with manifests, schemas, compatibility declarations, permissions, licences and integrity hashes.
- Optional isolated extension runtimes (for example, a qualified WebAssembly runtime) for portable untrusted extensions.
- Explicit external app/API/MCP adapters, disabled until configured and permissioned.

An agent profile is not automatically executable code. A Tool Pack must declare its implementation type and trust level. Do not load arbitrary APK/Dex/native code into the main app process. Android APK installation remains a separate user-mediated Android flow. Extension signing, sandboxing, update, revocation and rollback are required before third-party distribution.

## 5. Cross-domain workflows

The orchestrator may compose Android and Workstation tools in one task graph, but each node retains its own authority. Example:

1. User shares a file to DroidNux.
2. Android storage adapter receives a temporary URI grant.
3. Agent asks permission to copy the selected file into a chosen workspace.
4. Workstation tools inspect and process the copy.
5. Build/test tools execute in a bounded job.
6. Result is returned through the native UI or an explicit Android share action.

URI grants must not be silently converted into broad storage access. Cross-domain data transfer is explicit, scoped, logged and cancellable.

## 6. NPU and local model execution

The local model broker may select CPU, GPU or NPU only when the exact model/operator/precision path is supported and qualified. NPU inference can improve latency or energy efficiency for compatible workloads, but it does not itself grant more Android permissions or make tool execution privileged. Agent tool execution remains governed by the capability broker.

Qualification must record actual backend placement, correctness, latency, memory, thermal behavior, cancellation and sustained stability. If NPU support is unavailable, the user sees a truthful fallback to another qualified backend.

## 7. Package ecosystem and Linux compatibility

The Linux userspace should provide a distribution-aware package manager and compatibility inventory. Research and qualify common package/runtime families such as:
- Base tools: shell, coreutils, grep/sed/awk, tar, gzip, xz, zip/unzip, procps and util-linux.
- Libraries: zlib, OpenSSL, ncurses, readline, libffi, SQLite and distribution-specific dependencies.
- Developer tools: Git, OpenSSH, curl/wget, pkg-config, Clang/LLVM, CMake, Ninja, Make and language toolchains.
- Runtimes: Python, Node.js, Java/Kotlin, Rust, Go and PHP where supported by the selected distribution.

Do not equate Termux package compatibility with GNU/Linux compatibility. Android's Bionic libc, a selected rootfs's glibc/musl, dynamic linker paths, ELF ABI, kernel features, seccomp and execution-engine behavior must be assessed separately. Package support is per distribution, architecture and runtime environment, not a blanket promise.

## 8. Security and lifecycle

- Separate Android, Linux, developer, network and compute capability namespaces.
- Least privilege and just-in-time consent; no permission inheritance between agents.
- Read-only by default where possible; workspace-scoped write access.
- R0–R4 risk classification; destructive, sensitive, public-network and external side effects require explicit confirmation.
- Per-agent CPU, memory, storage, token, network and time budgets.
- Prompt-injection defenses for files, repositories, package metadata and tool output.
- Secrets injected only into the smallest required tool operation and never exposed to model context by default.
- All tool calls cancellable, deadline-bound and auditable with redaction.
- Android background execution remains subject to OS/OEM lifecycle restrictions.

## 9. Acceptance criteria

- One local agent can discover and call approved tools from both domains.
- Android and Workstation permission grants are independently enforced.
- Cross-domain workflow tests verify URI grants, copy boundaries, cancellation and audit.
- Untrusted agent/Tool Pack cannot gain undeclared permissions or load arbitrary code into the host process.
- Prompt injection cannot expand tool authority.
- Linux package compatibility is tested per architecture/distribution.
- CPU/GPU/NPU reports the backend actually used; NPU is not advertised without device evidence.
- Agent workflows work offline when all required models/tools/packages are already available.
