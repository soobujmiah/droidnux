# DroidNux Progress Tracker

Human-maintained product progress ledger. It does not replace deterministic Git/build/test state in .repo.

## Overall state

- Product stage: M0 — Product and architecture baseline
- Current milestone: M0
- Completed milestones: None
- Verified product features: None
- Reference device: Redmi Turbo 4 Pro / Android 16; target for future qualification only
- Next gate: owner confirmation of SKB membership and provisional minSdk recommendation, then owner-controlled physical-device feasibility experiments.

## Milestone tracker

| Milestone | Status | Evidence | Exit review |
|---|---|---|---|
| M0 — Product and architecture baseline | IN_PROGRESS | Product/architecture baseline, source research report, threat model and acceptance matrix | Owner and device gates pending |
| M1 — Native platform foundation | NOT_STARTED | — | Not eligible |
| M2 — Independent execution and terminal | NOT_STARTED | — | Not eligible |
| M3 — Hardware runtime platform | NOT_STARTED | — | Not eligible |
| M4 — Local AI and model platform | NOT_STARTED | — | Not eligible |
| M5 — Automation and persistent services | NOT_STARTED | — | Not eligible |
| M6 — Developer workspace and software ecosystem | NOT_STARTED | — | Not eligible |
| M7 — Hosting, networking and integrations | NOT_STARTED | — | Not eligible |
| M8 — Production hardening and release | NOT_STARTED | — | Not eligible |

## Feature status vocabulary

- NOT_STARTED: no implementation claim.
- IN_PROGRESS: work started; issue/branch/PR reference required.
- IMPLEMENTED_UNVERIFIED: code exists but acceptance is incomplete.
- VERIFIED: acceptance passed for a stated scope; test/device evidence required.
- BLOCKED: named dependency prevents progress.
- DEFERRED: explicitly postponed with decision and revisit condition.
- OUT_OF_SCOPE: owner-approved exclusion.

The canonical feature-level inventory is FEATURE_CATALOG.md. All 132 entries remain NOT_STARTED.

## Update protocol

For each meaningful implementation change:
1. Link the change to feature IDs in FEATURE_CATALOG.md.
2. Update feature status only to the level supported by evidence.
3. Record evidence, supported scope, date and remaining gaps.
4. Update milestone status only after its full exit criteria pass.
5. Update CURRENT_STATE.md for strategic state, blockers and next gate.
6. Never hand-edit generated commit/build/test fields in .repo; verify deterministic sync.
7. Add or supersede ADRs when architecture decisions change.

## M0 execution snapshot — 2026-12-24

| Gate | State | Evidence / remaining work |
|---|---|---|
| Product intent, scope and non-goals | DOCUMENTED | Product blueprint and catalogue |
| Feature catalogue structure | VERIFIED (catalogue only) | 132 unique IDs; all NOT_STARTED |
| Roadmap | DOCUMENTED | M0–M8 and exit gates |
| Android lifecycle research | RESEARCHED | Official docs synthesized; Android 16 job quotas and long-running Worker caveats recorded; target SDK and OEM/device test pending |
| Shizuku fork research | RESEARCHED / DEFERRED | Historical fork identified; maintenance pause found; no provider required for core/M0 |
| Linux engine research | RESEARCHED | PRoot, zproot and AVF compared; device prototype pending |
| CPU/GPU/NPU research | RESEARCHED | Qualcomm, QNN, LiteRT and NNAPI sources reviewed; SM8735 qualification pending |
| Threat model | DOCUMENTED | Assets, trust boundaries, R0–R4 and mandatory controls |
| ADR decisions | ACCEPTED | All 13 active ADR baselines owner-accepted on 2026-12-24; evidence gates remain open |
| Google Play Accessibility policy | RESEARCHED | AI-agent autonomous AccessibilityService control prohibited; no Accessibility tool surface planned |
| SKB membership | OWNER_PENDING | Proposed SYNC_NOT_REQUIRED; no bootstrap or registration performed |
| Physical-device validation | NOT_RUN | Redmi Turbo 4 Pro / Android 16 |
| Build/test evidence | UNKNOWN | No application source or authoritative build/test workflow |

## M0 blockers

- Owner confirmation of proposed SKB membership outcome.
- Physical-device engine prototype and Linux compatibility measurements.
- Confirm actual Shizuku provider if it differs from the historical thedjchi fork.
- Owner accepts or revises provisional minSdk 29 recommendation before M1; targetSdk 36+ for Google Play submissions under current policy.
- Complete Accessibility use-case and distribution-policy review.
- Validate QNN/LiteRT/NPU access and model placement on SM8735.
- Adversarial agent/tool and extension sandbox tests remain future implementation gates.

No milestone has been closed. M0 remains IN_PROGRESS.

## Documentation baseline snapshot

- Stable feature catalogue entries: 132 (all NOT_STARTED).
- Long-term milestone gates: 9 (M0–M8; M0 IN_PROGRESS).
- Architecture decisions: 13 active ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014); all owner-accepted on 2026-12-24.
- M0 research report: docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md.
- M0 owner decision sheet: docs/research/M0_OWNER_DECISION_SHEET.md.
- M0 remaining gates: docs/research/M0_REMAINING_GATES.md.
- M0 remaining gates: docs/research/M0_REMAINING_GATES.md.
- Threat model: docs/security/THREAT_MODEL.md.
- Device spike runbook: docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md.

## Independence policy

- DroidNux implementation, testing, release and support must remain self-contained.
- Local AI runtime, model lifecycle and hardware qualification are DroidNux-owned capabilities.
- Optional external integrations may save effort but cannot block core development or operation.
- Any external adapter requires explicit versioning, licence/security review and a standalone fallback.
