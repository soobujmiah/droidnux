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
