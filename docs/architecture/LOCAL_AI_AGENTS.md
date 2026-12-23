# Local AI and Agent Runtime Architecture

**Status:** Product requirement and security design baseline; implementation is not claimed.

## Goal

DroidNux hosts local models and user-controlled agents that can reason over approved workspace content, invoke permitted tools, execute development tasks, operate scheduled workflows and coordinate services. An agent is an orchestrator, not an authority.

## Layered design

1. Model catalogue and provenance: source, licence, digest, quantisation, context, tokenizer and backend support.
2. Inference broker: CPU/GPU/NPU/remote provider selection, resource limits and fallback.
3. Session manager: cancellation, streaming, context budget, persistence and redaction.
4. Agent orchestrator: plans, tool calls, task state, bounded loops and resumability.
5. Tool registry: typed schemas, capability requirements, risk class and audit metadata.
6. Permission broker: consent, scope, expiry, confirmation and revocation.
7. Execution adapters: terminal/Linux runtime, Git, files, public Android APIs, optional Shizuku, scheduler, hosting and integrations. AccessibilityService is not an agent execution adapter.
8. Evaluation/observability: deterministic tests, tool traces, safety tests, performance and failure attribution.

## Authority model

- A model proposal is not permission.
- Tools are allow-listed and typed; unrestricted command strings are not available by default.
- Each tool declares capability, data scope, network scope, risk and confirmation requirements.
- Destructive operations, credential access, public exposure, system changes and external transmission require explicit confirmation.
- Shizuku calls use a narrow capability allow-list; agents never receive raw Binder handles.
- AccessibilityService is not exposed as an AI-agent tool. Any separate non-assistive integration requires a narrow policy-reviewed use case, declaration, prominent disclosure and affirmative consent.
- No hidden automation, permission-dialog automation, security challenge bypass or credential/OTP extraction.
- User can pause all agents, revoke a tool, cancel a run and inspect the action log.

## Risk classes

| Class | Example | Policy |
|---|---|---|
| R0 Read-only | inspect explicitly selected workspace data or public metadata | allowed within declared scope; audit metadata |
| R1 Reversible | write inside an approved workspace, create a branch or generate build output | bounded; diff/snapshot and audit |
| R2 Elevated local change | install a package, mutate rootfs, configure a service or run a broad build | explicit confirmation and bounded execution |
| R3 Sensitive capability | access secrets, invoke a privileged Android provider or use a sensitive special permission | just-in-time consent, exact typed operation and audit |
| R4 Destructive/high impact | delete data, perform irreversible migration, publish externally or expose a public network service | per-action confirmation; no autonomous execution |

Risk classification is assigned by the policy broker, not by the model or extension. This table is aligned with docs/security/THREAT_MODEL.md.

## Local-first data handling

Local inference is default. Cloud inference is off unless the user selects a provider and approves data flow. Prompts, terminal output, source files and model context are not sent remotely by default. Model downloads and package fetches require provenance, checksum and clear network indication. Secrets use a dedicated vault/Keystore-backed component and are injected only into the smallest required operation. Logs store metadata and redacted summaries, not raw prompt or file contents by default.

## Resource and reliability controls

Per-agent CPU, memory, token, storage, network and execution-time budgets; thermal-aware scheduling; cancellation/deadline propagation; idempotency keys; durable job state; bounded retries; circuit breakers. Agents cannot keep themselves alive by abusing notifications, wake locks, Accessibility or foreground services. Process death is a normal failure mode; resumable state is persisted transactionally.

Multi-agent collaboration is optional and bounded. Each agent has a named role, scoped tools, separate context and resource quota. A supervisor validates outputs and mediates shared state. Agents cannot grant capabilities to one another or self-escalate.

## Acceptance criteria

Local model deterministic smoke test passes per qualified backend. Tool schemas reject malformed/out-of-scope requests. Permission revocation applies before the next privileged operation. Destructive actions are blocked without confirmation. Prompt injection cannot expand tool permissions. Agent runs can be cancelled and inspected. Offline mode makes no undeclared network request.

## DroidNux-owned AI and agent boundary

DroidNux owns its model catalogue, model import/download and integrity checks, inference runtime, CPU/GPU/NPU backend qualification, inference scheduling, agent orchestration and tool interfaces. These components must be independently buildable, testable and releasable. Optional provider or runtime adapters may be introduced behind stable interfaces, but the built-in local path must remain functional without external applications or services.

## Dual-domain tool execution

The agent platform exposes two first-class domains through one orchestrator:

- Android Native tools: public Android SDK capabilities, user-granted SAF/share URIs, package metadata and user-approved install flows, notifications, optional narrow Shizuku-backed operations. AccessibilityService is excluded from autonomous agent tools under current Google Play policy.
- Workstation tools: Linux shell/PTY, app-owned files, package manager, Git, build/test toolchain, services, local hosting and qualified compute/rendering pipelines.

Agents may compose tools across domains in one task graph. Each tool call is independently authorized by the central broker; an Android grant never implies Linux access and a Linux grant never implies Android authority. Data crossing domains requires explicit URI/copy scope and audit. Tools have versioned schemas, risk labels, deadlines, cancellation and quotas.

## Agent profiles and installable Tool Packs

Support built-in agents, user-created profiles and signed/versioned Tool Packs. A profile declares its model, role and requested tools; it is not executable code. A Tool Pack declares implementation type, manifest, schemas, compatibility, licence, integrity and capabilities. Untrusted extensions must run in a qualified isolated runtime. Never load arbitrary APK/Dex/native code into the host process. External app/API/MCP adapters are optional and disabled until configured. Revocation and rollback are mandatory.

## Developer environment integration

Agents can inspect and edit approved workspace files, run formatters/linters/tests, use language servers, invoke compilers and build systems, manage Git branches and prepare artifacts. Toolchains include C/C++/LLVM, CMake, Ninja, Make, pkg-config and supported language runtimes. Package and library availability is discovered at runtime; Termux package names or ABI assumptions are not a compatibility guarantee. Build jobs have workspace boundaries, resource budgets and explicit confirmation for external effects such as push, release or public deployment.

## Accelerator boundary

The local model broker may select CPU/GPU/NPU only after model/operator compatibility and backend qualification. NPU inference may improve performance or energy use for supported workloads, but does not elevate agent privileges. The tool permission broker remains authoritative regardless of inference backend.
