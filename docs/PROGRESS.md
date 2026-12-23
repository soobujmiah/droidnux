# DroidNux Progress Tracker

Human-maintained product progress ledger. It does not replace deterministic Git/build/test state in .repo.

## Overall state

- Product stage: M0 baseline complete; ready for implementation
- Current milestone: M1 — Native platform foundation (NOT_STARTED)
- Completed milestones: M0 — Product and architecture baseline
- Verified product features: None
- Reference device: Redmi Turbo 4 Pro / Android 16; target for owner acceptance testing when relevant milestone APKs are ready
- Delivery model: GitHub Actions/CI build, owner-run APK testing, diagnostic export and report-driven iteration
- Local builds and local agent-run device tests: not required in the current phase
- Next gate: implement M1 native foundation and GitHub Actions APK pipeline; owner acceptance will use the exact CI-generated APK and diagnostic export.

## Milestone tracker

| Milestone | Status | Evidence | Exit review |
|---|---|---|---|
| M0 — Product and architecture baseline | COMPLETE | Product/architecture baseline, 13 accepted ADRs, research register, threat model, cloud delivery/diagnostic contract and owner-approved SYNC_NOT_REQUIRED decision | Documentation exit criteria and applicable owner decisions recorded; runtime/device evidence deferred to implementing milestones |
| M1 — Native platform foundation | NOT_STARTED | — | CI APK + owner acceptance report |
| M2 — Independent execution and terminal | NOT_STARTED | — | CI APK + owner acceptance report |
| M3 — Hardware runtime platform | NOT_STARTED | — | CI APK + owner acceptance report; backend evidence required |
| M4 — Local AI and model platform | NOT_STARTED | — | CI APK + owner acceptance report; model/backend evidence required |
| M5 — Automation and persistent services | NOT_STARTED | — | CI APK + owner acceptance report |
| M6 — Developer workspace and software ecosystem | NOT_STARTED | — | CI APK + owner acceptance report |
| M7 — Hosting, networking and integrations | NOT_STARTED | — | CI APK + owner acceptance report |
| M8 — Production hardening and release | NOT_STARTED | — | Release candidate + owner acceptance report |

## Feature status vocabulary

- NOT_STARTED: no implementation claim.
- IN_PROGRESS: work started; issue/branch/PR reference required.
- IMPLEMENTED_UNVERIFIED: code exists but acceptance is incomplete.
- VERIFIED: acceptance passed for a stated scope; test/device evidence required.
- BLOCKED: named dependency prevents progress.
- DEFERRED: explicitly postponed with decision and revisit condition.
- OUT_OF_SCOPE: owner-approved exclusion.

The canonical feature-level inventory is FEATURE_CATALOG.md. All 132 entries remain NOT_STARTED.

## Milestone delivery and acceptance protocol

1. Scope implementation to one milestone or a clearly identified increment; link all work to feature IDs.
2. Build through GitHub Actions/CI. Do not make local builds a prerequisite.
3. Attach the exact APK, SHA-256 digest, source commit, workflow/run URL, build variant and version metadata.
4. Owner downloads and tests the APK on the intended device.
5. Owner exports the in-app diagnostic bundle and provides a concise test report.
6. Triage each finding as fixed, known limitation, blocked or deferred; preserve reproduction steps and artifact identity.
7. Rebuild and return a candidate for retest when required.
8. Mark a milestone complete only when all milestone acceptance criteria pass, required evidence is attached, and the owner report is reviewed.

CI success is not runtime acceptance. A milestone may require real device evidence for platform lifecycle, terminal behavior, GPU/NPU placement, model correctness, networking or security. That evidence is collected by owner testing of CI-generated APKs, not by requiring local builds or autonomous agent interaction.

## Diagnostic evidence requirements

Each APK must provide an explicit, user-initiated diagnostic export suitable for the features present in that milestone. At minimum, include app/build version, source commit, build/run identifier, Android API level, device/ABI summary, feature capability state, relevant subsystem/provider versions, structured error codes, operation state and sanitized app-owned logs. Add performance/resource measurements only where the milestone requires them.

Never export secrets, access tokens, credentials, private message/content data, unrelated files, or unrestricted storage contents. Redact identifiers where not necessary. Show the export scope and allow the owner to review it before sharing. Diagnostic collection must be bounded, app-private by default and governed by explicit consent.

## Update protocol

For each meaningful implementation change:
1. Link the change to feature IDs in FEATURE_CATALOG.md.
2. Update feature status only to the level supported by evidence.
3. Record evidence, supported scope, date and remaining gaps.
4. Update milestone status only after its full exit criteria pass and owner test evidence is reviewed.
5. Update CURRENT_STATE.md for strategic state, blockers and next gate.
6. Never hand-edit generated commit/build/test fields in `.repo/`; do not create generated state while membership is `SYNC_NOT_REQUIRED`. If membership is later re-evaluated as eligible and explicitly approved, verify deterministic sync through the canonical SKB process.
7. Add or supersede ADRs when architecture decisions change.

## M0 execution snapshot — 2026-12-24 (closed)

| Gate | State | Evidence / remaining work |
|---|---|---|
| Product intent, scope and non-goals | DOCUMENTED | Product blueprint and catalogue |
| Feature catalogue structure | VERIFIED (catalogue only) | 132 unique IDs; all NOT_STARTED |
| Roadmap | DOCUMENTED | M0–M8 and exit gates |
| Android lifecycle research | RESEARCHED | Official docs synthesized; Android 16 job quotas and long-running Worker caveats recorded; final minSdk deferred to M1; runtime behavior tested by owner against applicable milestone APK |
| Shizuku fork research | RESEARCHED / DEFERRED | Historical fork identified; maintenance pause found; no provider required for core/M0 |
| Linux engine research | RESEARCHED | PRoot, zproot and AVF compared; implementation/owner APK validation deferred to execution milestone |
| CPU/GPU/NPU research | RESEARCHED | Qualcomm, QNN, LiteRT and NNAPI sources reviewed; implementation/owner APK validation deferred to hardware milestones |
| Threat model | DOCUMENTED | Assets, trust boundaries, R0–R4 and mandatory controls |
| ADR decisions | ACCEPTED | All 13 active ADR baselines owner-accepted on 2026-12-24; evidence gates remain open |
| Google Play Accessibility policy | RESEARCHED | AI-agent autonomous AccessibilityService control prohibited; no Accessibility tool surface planned |
| SKB membership | DECIDED | Owner approved SYNC_NOT_REQUIRED; no bootstrap, generated state or registry registration; reassess after M1 CI/build-test signal |
| Physical-device validation | DEFERRED TO MILESTONE APKs | Owner tests each applicable CI-generated APK and returns diagnostic reports; no local build requirement |
| Build/test evidence | NOT_YET_AVAILABLE | No application source or authoritative APK workflow currently verified |

## M0 closure and M1 entry

M0 has no remaining documentation or owner-decision blocker. The owner-approved SKB outcome is SYNC_NOT_REQUIRED and is not a product delivery blocker. Final minSdk selection is deliberately deferred to M1 until the API-feature matrix and supported-device strategy are reviewed; minSdk 29 is a candidate, not an accepted commitment. Physical-device validation is performed by the owner using milestone APKs, not by requiring local builds.

M0 is COMPLETE as a documentation/research/architecture baseline. No runtime capability is marked implemented or verified. M1 remains NOT_STARTED until implementation work begins.

## Documentation baseline snapshot

- Stable feature catalogue entries: 132 (all NOT_STARTED).
- Long-term milestone gates: 9 (M0–M8; M0 COMPLETE, M1 NOT_STARTED).
- Architecture decisions: 13 active ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014); all owner-accepted on 2026-12-24.
- M0 research report: docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md (baseline complete; runtime tests deferred).
- M0 owner decision sheet: docs/research/M0_OWNER_DECISION_SHEET.md.
- M0 remaining gates: docs/research/M0_REMAINING_GATES.md.
- Build, release and diagnostics: docs/BUILD_RELEASE_DIAGNOSTICS.md.
- Threat model: docs/security/THREAT_MODEL.md.
- Device spike runbook: docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md.

## Independence policy

- DroidNux implementation, testing, release and support must remain self-contained.
- Local AI runtime, model lifecycle and hardware qualification are DroidNux-owned capabilities.
- Optional external integrations may save effort but cannot block core development or operation.
- Any external adapter requires explicit versioning, licence/security review and a standalone fallback.
