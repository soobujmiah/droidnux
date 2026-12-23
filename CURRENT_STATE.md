# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: planned
strategic_priority: null
maturity: product definition and architecture planning
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: initial product documentation committed; no application implementation or device runtime verification
active_blockers:
  - M0 architecture research and owner-approved ADRs are incomplete
  - SKB onboarding, membership record and deterministic state tooling are pending
next_gate: complete M0 research, architecture decisions, repository governance onboarding and owner review
```

DroidNux is an independent Android-native personal computing and automation platform in planning. The repository currently contains product requirements, feature inventory, roadmap, progress tracking and initial architecture documentation.

No application source, runtime, terminal, CPU/GPU/NPU backend, scheduler, boot restoration or hosting feature is claimed as implemented.

Current milestone: M0 — Product and architecture baseline.

Scope constraints: no core Termux/PRoot/root/Ternux dependency; Android remains the host OS; hardware backends require independent qualification; background execution is subject to Android/OEM policy; network hosting is opt-in and secure by default.

Next gate: complete platform/runtime research, threat model, architecture alternatives and owner-approved ADRs; then define M1 implementation acceptance criteria.

## Expanded product requirements

The planning baseline now includes optional Shizuku integration (including UserService), user-directed Accessibility workflows, Android special-access adapters, persistent service notifications, boot/background diagnostics, app-owned Linux rootfs/runtime, local AI agents with a permission broker, compute/rendering pipelines and local hosting controls.

These are planned capabilities, not implemented features. Thirteen active architecture ADRs are proposed, not accepted. The Linux execution engine and maintained Shizuku fork have not yet been audited against their exact source repositories. M0 remains open.

Documentation baseline snapshot: 132 planned feature IDs, 9 milestone gates, and 13 active proposed ADRs. All product features remain NOT_STARTED; M0 remains IN_PROGRESS. The documentation branch is under Draft PR #1 review and has not been merged.

## Multi-domain agent and developer environment scope

The product plan now includes a single local agent orchestrator with independently permissioned Android Native and DroidNux Workstation tool domains, cross-domain workflows, built-in/user-defined agent profiles, signed Tool Packs, isolated extension execution, AI-assisted development workflows and a distribution-aware developer toolchain. Package/library families include zlib, OpenSSL, ncurses, readline, libffi and SQLite, plus native build tools and language runtimes where compatible. These remain planned requirements; no feature is implemented or qualified. See docs/architecture/AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md and proposed ADR-0014.
