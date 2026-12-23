# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: planned
strategic_priority: null
maturity: product definition and architecture planning
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: documentation baseline merged; M0 source research and threat model recorded; no application implementation or CI APK pipeline verified
active_blockers:
  - owner acceptance of provisional minSdk recommendation before M1 SDK freeze
  - implementation of milestone-scoped GitHub Actions build and diagnostic export
next_gate: finish M0 documentation and owner decisions, then implement M1 through cloud CI and owner-run APK acceptance
```

DroidNux is an independent Android-native personal computing and automation platform in planning. The repository contains its product requirements, feature inventory, roadmap, progress ledger, architecture proposals, security baseline, research register, M0 feasibility report, threat model and validation plan.

No application source, runtime, terminal, CPU/GPU/NPU backend, scheduler, boot restoration or hosting feature is claimed as implemented or device-qualified. No GitHub Actions APK pipeline is currently claimed as operational.

Current milestone: M0 — Product and architecture baseline (**IN_PROGRESS**).

## Delivery and acceptance policy

DroidNux will use a cloud/GitHub-based milestone delivery workflow for the current development phase:

1. Implement one milestone or explicitly scoped milestone increment at a time.
2. Build the Android artifact in GitHub Actions/CI; local builds are not required.
3. Publish the exact APK with source commit, workflow/run reference, build metadata and SHA-256 digest.
4. The owner downloads and installs/tests the APK on the target device.
5. The APK provides an in-app diagnostic export containing the minimum evidence needed to investigate the tested build.
6. The owner supplies the test outcome and exported diagnostic report.
7. Engineering triages the report, fixes or documents the findings, and produces the next candidate.
8. A milestone is complete only after its documented acceptance criteria pass and the owner’s test report is reviewed.

A successful CI build proves buildability only. It does not prove runtime correctness, hardware acceleration, permission behavior, performance or milestone acceptance. Local build/test may be introduced later if a concrete need arises.

Diagnostic export must be privacy-preserving: no secrets, tokens, credentials, message contents, unrelated files, or unrestricted storage scans. The owner explicitly initiates export and reviews the report before sharing it.

## Scope constraints

- No core dependency on Termux, PRoot, root or Ternux.
- Android remains the host operating system.
- Local AI, model lifecycle, inference engines and hardware backends are DroidNux-owned capabilities.
- CPU, GPU and NPU require separate capability and execution qualification.
- Android background execution is subject to platform and OEM policy.
- Network hosting is opt-in, authenticated and secure by default.
- Shared storage and SD-card access require explicit user selection and authorization.

## Documentation baseline

- Owner acceptance: 13 architecture decision baselines recorded as accepted on 2026-12-24. This does not claim implementation or device qualification.
- Pull request #1 was squash-merged into main on 2026-12-24.
- Merge commit: a1346703b079fe8d436d5e53bca094e87085c545.
- Product feature catalogue: 132 planned feature IDs; all remain NOT_STARTED.
- Roadmap: 9 milestone gates (M0–M8); M0 remains IN_PROGRESS.
- Architecture decisions: 13 active ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014); all 13 baselines were owner-accepted on 2026-12-24.
- M0 research, threat-model, owner-decision and remaining-gates documents are committed.
- M0 remaining-gates plan: [docs/research/M0_REMAINING_GATES.md](docs/research/M0_REMAINING_GATES.md).
- Build, release and diagnostic contract: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md).
- Formal SKB membership confirmation remains outstanding; no SKB bootstrap or registry registration has been performed.
- Provisional M1 SDK recommendation: minSdk 29, pending owner acceptance; targetSdk 36+ for Google Play under current policy.

## M0 research findings

The exact Shizuku fork documented in the historical device audit is thedjchi/Shizuku. Its latest public repository notice says maintenance is paused; provider selection is deferred because no Shizuku provider is required for M0 or core operation.

Linux execution-engine source research compares Android-native Bionic tools, PRoot-compatible execution, zproot and AVF. No concrete engine is selected until the relevant milestone implementation is tested by the owner from a CI-produced APK.

The Snapdragon 8s Gen 4 product page advertises a Hexagon NPU, but no NPU access or model execution on this device is claimed. NNAPI is deprecated from Android 15; QNN/LiteRT support requires exact provider/model/device qualification.

AccessibilityService is excluded from autonomous AI-agent tools because current Google Play policy prohibits Accessibility API use by apps that autonomously initiate, plan and execute actions. Any separate non-assistive use requires a narrow policy-reviewed purpose, declaration, prominent disclosure and affirmative consent.

## Multi-domain agent and developer environment

The product plan includes one local agent orchestrator with independently permissioned Android Native and DroidNux Workstation tool domains, explicit cross-domain data handoff, built-in/user-defined agent profiles, signed Tool Packs, isolated extension execution, AI-assisted development workflows and distribution-aware developer tooling. All remain planned requirements.
