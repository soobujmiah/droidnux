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

These are planned capabilities, not implemented features. Five architecture ADRs are proposed, not accepted. The Linux execution engine and maintained Shizuku fork have not yet been audited against their exact source repositories. M0 remains open.

Documentation baseline snapshot: 119 planned feature IDs, 9 milestone gates, and 5 proposed ADRs. All product features remain NOT_STARTED; M0 remains IN_PROGRESS. The documentation branch is under Draft PR #1 review and has not been merged.

## LAI cross-project reuse assessment

LAI already contains the native llama.cpp/JNI runtime, inference contracts, CPU scheduling, GGUF model lifecycle, generation metrics, and Shizuku/Accessibility modules. DroidNux's initial AI feature plan overlaps these capabilities. The proposed ownership model assigns AI runtime/model/backend qualification to LAI and general Linux workstation, terminal, workspace, package, hosting and task orchestration to DroidNux.

No runtime integration exists yet. The preferred integration is a versioned embedded Android library; DroidNux must not require LAI app installation or copy LAI source. LAI's current CPU correctness gate is open; Vulkan/OpenCL/NPU are not qualified as LAI inference backends. See docs/research/LAI_DROIDNUX_REUSE_AUDIT.md.

LAI also documents Linux/Terminal and Developer AI as future roadmap items. Their ownership overlap requires explicit cross-repository owner acceptance and a later LAI roadmap reconciliation; this DroidNux PR does not modify LAI.
