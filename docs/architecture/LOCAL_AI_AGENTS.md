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
7. Execution adapters: terminal/Linux runtime, Git, files, Android APIs, Shizuku, Accessibility workflows, scheduler, hosting and integrations.
8. Evaluation/observability: deterministic tests, tool traces, safety tests, performance and failure attribution.

## Authority model

- A model proposal is not permission.
- Tools are allow-listed and typed; unrestricted command strings are not available by default.
- Each tool declares capability, data scope, network scope, risk and confirmation requirements.
- Destructive operations, credential access, public exposure, system changes and external transmission require explicit confirmation.
- Shizuku calls use a narrow capability allow-list; agents never receive raw Binder handles.
- Accessibility workflows are user-authored, disclosed and package/action-scoped.
- No hidden automation, permission-dialog automation, security challenge bypass or credential/OTP extraction.
- User can pause all agents, revoke a tool, cancel a run and inspect the action log.

## Risk classes

| Class | Example | Policy |
|---|---|---|
| R0 Read-only | inspect app-owned project metadata | allowed within declared scope |
| R1 Reversible | create branch, generate build output | bounded and logged |
| R2 External effect | network request, push branch | explicit integration grant and confirmation policy |
| R3 Sensitive | secrets, private files, privileged system APIs | just-in-time consent and narrow scope |
| R4 Destructive/high impact | delete data, change system state, public exposure | per-action confirmation; no autonomous execution by default |

## Local-first data handling

Local inference is default. Cloud inference is off unless the user selects a provider and approves data flow. Prompts, terminal output, source files and model context are not sent remotely by default. Model downloads and package fetches require provenance, checksum and clear network indication. Secrets use a dedicated vault/Keystore-backed component and are injected only into the smallest required operation. Logs store metadata and redacted summaries, not raw prompt or file contents by default.

## Resource and reliability controls

Per-agent CPU, memory, token, storage, network and execution-time budgets; thermal-aware scheduling; cancellation/deadline propagation; idempotency keys; durable job state; bounded retries; circuit breakers. Agents cannot keep themselves alive by abusing notifications, wake locks, Accessibility or foreground services. Process death is a normal failure mode; resumable state is persisted transactionally.

Multi-agent collaboration is optional and bounded. Each agent has a named role, scoped tools, separate context and resource quota. A supervisor validates outputs and mediates shared state. Agents cannot grant capabilities to one another or self-escalate.

## Acceptance criteria

Local model deterministic smoke test passes per qualified backend. Tool schemas reject malformed/out-of-scope requests. Permission revocation applies before the next privileged operation. Destructive actions are blocked without confirmation. Prompt injection cannot expand tool permissions. Agent runs can be cancelled and inspected. Offline mode makes no undeclared network request.

## LAI runtime boundary

DroidNux does not implement a second local inference engine or model catalogue. Model execution, GGUF lifecycle, inference scheduler, CPU/GPU/NPU AI backend qualification and AI provider routing belong to LAI. DroidNux calls the versioned LAI runtime API for inference and owns the workstation task graph and execution tools.

The DroidNux permission broker remains authoritative for DroidNux terminal, filesystem, package, hosting and Android system actions. LAI inference does not grant tool permission. LAI app permissions/audit grants are not transferable to DroidNux. The embedded-runtime path must work without LAI app installation.
