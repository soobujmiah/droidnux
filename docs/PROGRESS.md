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
