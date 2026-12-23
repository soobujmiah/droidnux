# DroidNux Progress Tracker

Human-maintained product progress ledger. It does not replace deterministic Git/build/test state in .repo.

## Overall state
- Product stage: M0 — Product and architecture baseline
- Current milestone: M0
- Completed milestones: None
- Verified product features: None
- Reference device: Redmi Turbo 4 Pro / Android 16; target for future qualification only
- Next gate: finish M0 research, architecture decisions, risk review, measurable acceptance criteria and owner approval.

## Milestone tracker
| Milestone | Status | Evidence | Exit review |
|---|---|---|---|
| M0 — Product and architecture baseline | IN_PROGRESS | Initial blueprint, catalogue, roadmap and architecture docs | Pending |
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

The canonical feature-level inventory is FEATURE_CATALOG.md. All entries currently start at NOT_STARTED.

## Update protocol
For each meaningful implementation change:
1. Link the change to feature IDs in FEATURE_CATALOG.md.
2. Update feature status only to the level supported by evidence.
3. Record evidence, supported scope, date and remaining gaps.
4. Update milestone status only after its full exit criteria pass.
5. Update CURRENT_STATE.md for strategic state, blockers and next gate.
6. Never hand-edit generated commit/build/test fields in .repo; verify deterministic sync.
7. Add or supersede ADRs when architecture decisions change.

## Evidence log
No application implementation or device-validation evidence has been recorded.

| Date | Feature/milestone | Evidence | Result | Remaining gap |
|---|---|---|---|---|
| 2026-12-24 | Initial product planning | Product and governance documentation | Planning only; no implementation claimed | M0 research and ADRs |

## Expanded scope baseline

The feature catalogue also tracks Android capability adapters, app-owned Linux userspace, local AI agents, CPU/GPU/NPU compute, media, hosting, multi-domain Android/Workstation tool calling, installable agent/Tool Packs, extension isolation and a full developer toolchain. These additions are requirements only; all new feature IDs remain NOT_STARTED.

## M0 research and governance blockers

- Audit the owner's maintained Shizuku fork: repository identity, licence, API delta, maintenance, server lifecycle and compatibility.
- Select the Accessibility use cases and complete Android distribution-policy review.
- Prototype and compare Linux userspace execution engines on the reference device.
- Complete the Android capability threat model and agent tool authority review.
- Select the target/minimum SDK only after API and distribution research.
- Complete formal SKB membership, approval, bootstrap and deterministic verification using the canonical SKB workflow.
- Obtain owner decisions for proposed ADR-0001 through ADR-0005 and ADR-0007 through ADR-0014 before treating architecture as accepted.

No milestone has been closed by this documentation expansion. M0 remains IN_PROGRESS.

## Documentation baseline snapshot

- Stable feature catalogue entries: 132 (all NOT_STARTED).
- Long-term milestone gates: 9 (M0–M8; M0 IN_PROGRESS).
- Proposed architecture decisions: 13 active ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014; none owner-accepted yet).
- Dedicated architecture/research/testing/security documents: Android capability stack, Linux userspace, local AI agents, M0 research register, physical-device validation and SECURITY.md.

## Independence policy

- DroidNux implementation, testing, release and support must remain self-contained.
- Local AI runtime, model lifecycle and hardware qualification are DroidNux-owned capabilities.
- Optional external integrations may save effort but cannot block core development or operation.
- Any external adapter requires explicit versioning, licence/security review and a standalone fallback.
