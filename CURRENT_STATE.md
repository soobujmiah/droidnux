# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: planned
strategic_priority: null
maturity: product definition and architecture planning
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: documentation baseline merged; no application implementation or device runtime verification
active_blockers:
  - M0 architecture research and owner-approved ADRs are incomplete
  - SKB onboarding, membership record and deterministic state tooling are pending
next_gate: complete M0 research, architecture decisions, repository governance onboarding and owner review
```

DroidNux is an independent Android-native personal computing and automation platform in planning. The repository contains its product requirements, feature inventory, roadmap, progress ledger, architecture proposals, security baseline, research register and physical-device validation plan.

No application source, runtime, terminal, CPU/GPU/NPU backend, scheduler, boot restoration or hosting feature is claimed as implemented or device-qualified.

Current milestone: M0 — Product and architecture baseline (**IN_PROGRESS**).

## Scope constraints

- No core dependency on Termux, PRoot, root or Ternux.
- Android remains the host operating system.
- Local AI, model lifecycle, inference engines and hardware backends are DroidNux-owned capabilities.
- CPU, GPU and NPU require separate capability and execution qualification.
- Android background execution is subject to platform and OEM policy.
- Network hosting is opt-in, authenticated and secure by default.
- Shared storage and SD-card access require explicit user selection and authorization.

## Documentation baseline

- Pull request #1 was squash-merged into `main` on 2026-12-24.
- Merge commit: `a1346703b079fe8d436d5e53bca094e87085c545`.
- Product feature catalogue: 132 planned feature IDs; all remain NOT_STARTED.
- Roadmap: 9 milestone gates (M0–M8); M0 remains IN_PROGRESS.
- Architecture decisions: 13 proposed ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014); none is owner-accepted.
- Formal SKB onboarding and deterministic repository-state synchronization remain outstanding.

## Expanded product requirements

The planning baseline includes optional Shizuku integration (including UserService), user-directed Accessibility workflows, Android special-access adapters, background lifecycle diagnostics, app-owned Linux rootfs/runtime, local AI agents with a permission broker, compute/rendering pipelines, local hosting controls, signed Tool Packs, isolated extension execution and an AI-assisted developer environment.

These are planned requirements, not implemented features. The Linux execution engine and the owner's maintained Shizuku fork have not yet been audited against their exact source repositories.

## Multi-domain agent and developer environment

The product plan includes one local agent orchestrator with independently permissioned Android Native and DroidNux Workstation tool domains, explicit cross-domain data handoff, built-in/user-defined agent profiles, signed Tool Packs, isolated extension execution, AI-assisted development workflows and distribution-aware developer tooling. Package/library families include zlib, OpenSSL, ncurses, readline, libffi and SQLite, plus native build tools and language runtimes where compatible.

All capabilities remain planned until implementation and acceptance evidence exists.
