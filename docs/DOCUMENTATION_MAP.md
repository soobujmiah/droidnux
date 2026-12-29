# DroidNux Documentation Map & Agent Update Matrix

Single navigation hub connecting every authoritative document in `soobujmiah/droidnux`. **One topic = one authoritative home.** Secondary docs summarize and link back rather than duplicating full tables.

> **Current reconciliation (2026-12-29):** the catalog has **211 unique IDs** and current counts **39 `VERIFIED` / 4 `IN_PROGRESS` / 18 `IMPLEMENTED_UNVERIFIED` / 150 `NOT_STARTED`** (unchanged). `AI-16` is active M1-SEC-06 source work, not verified. The 2026-12-29 master engineering audit ([`research/MASTER_ENGINEERING_AUDIT_2026-12-29.md`](research/MASTER_ENGINEERING_AUDIT_2026-12-29.md)) is the current audit record. PR #44 (Xeno design system) merged 2026-12-29 (`6df6e8c`, source CI green at `f07232d`); emulator/physical-device qualification and X7 acceptance remain pending. EN/BN currently contains **537 keys per locale**. The old product roadmap is retained as a labelled legacy appendix.
>
> **Owner-authorized Xeno overlay (2026-12-27):** [`architecture/EXTRATERRESTRIAL_UI_UX.md`](architecture/EXTRATERRESTRIAL_UI_UX.md) records the **X0–X7** extraterrestrial design track, and [`design/extraterrestrial-command-center-prototype.html`](design/extraterrestrial-command-center-prototype.html) is the self-contained X2 design prototype. The owner-selected **`x3_x7_owner`** scope authorized incremental X3–X6 implementation using real `MainUiState`; that source is merged via PR #44, while X7 final acceptance is **PENDING** owner device review. This overlay does not replace the historical M0–M8 roadmap or promote feature statuses. It does not fabricate voice, tool, sensor or telemetry state.

## Document Graph (Single Source of Truth)

```text
README.md (public overview & quick links)
 ├── CURRENT_STATE.md (compact live YAML snapshot)
 ├── AI_ASSISTANT.md (engineering & safety contract for agents)
 ├── docs/DOCUMENTATION_MAP.md (this file — doc graph & update rules)
 ├── docs/PRODUCT_BLUEPRINT.md (vision, boundaries, invariants)
 ├── docs/architecture/
 │    ├── DROIDNUX_DESIGN_SYSTEM.md <── authoritative tokens, visual language, motion & accessibility
 │    ├── ASSISTANT_EXPERIENCE.md <── navigation, real assistant states, voice/sound design-only contracts
 │    └── EXTRATERRESTRIAL_UI_UX.md <── owner-authorized X0–X7 audit/architecture/roadmap overlay (2026-12-27)
 ├── docs/design/
 │    └── extraterrestrial-command-center-prototype.html <── self-contained X2 design prototype; not live app state
 ├── docs/FEATURE_CATALOG.md  <── SINGLE canonical table (211 unique IDs, 0 duplicates)
 ├── docs/ROADMAP.md          <── current M0/M1 transformation overlay + labelled legacy M0–M8 plan
 ├── docs/PROGRESS.md         <── live counts, current findings, done/not-done queue
 ├── docs/research/
 │    ├── M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md <── transformation ledger (historical)
 │    ├── M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md <── M1 findings/evidence tiers (historical)
 │    ├── MASTER_ENGINEERING_AUDIT_2026-12-29.md <── CURRENT master audit + roadmap + first-slice record
 │    ├── FULL_REPOSITORY_AUDIT_2026-12-24.md <── historical AUD-01..10 ledger
 │    ├── M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md
 │    └── M0_*.md / M3_FINAL_HANDOFF_REPORT.md (historical point-in-time records)
 ├── docs/BUILD_RELEASE_DIAGNOSTICS.md (CI artifacts, Schema v5 ZIP & Self-Test v1 spec)
 ├── docs/testing/
 │    ├── DEVICE_EVIDENCE_AND_TEST_REPORTS.md <── consolidated CI/device digest (PR #43 historical + PR #44 merged-source CI; 2026-12-29 slice pending CI; device evidence pending)
 │    ├── evidence/README.md                  <── complete raw archive index
 │    ├── evidence/<version>-<date>/          <── verbatim redacted owner exports / change evidence
 │    ├── M{1,2}_OWNER_ACCEPTANCE_CHECKLIST.md (historical milestone checklists)
 │    ├── M{3}_HARDWARE_QUALIFICATION_REPORT.md / M4_AI_PLATFORM_QUALIFICATION_REPORT.md
 │    ├── M2X_COMPATIBILITY_AND_SIGNING_REPORT.md
 │    └── M{1,2,3}_TESTING_STRATEGY.md / M0_DEVICE_SPIKE_RUNBOOK.md / REAL_DEVICE_VALIDATION.md
 ├── docs/architecture/
 │    ├── OVERVIEW.md / ANDROID_CAPABILITY_STACK.md / LINUX_ENVIRONMENT.md / LOCAL_AI_AGENTS.md
 │    ├── AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md
 │    ├── LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md
 │    ├── AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md
 │    ├── M1_API_COMPATIBILITY_MATRIX.md / M2_IMPLEMENTATION.md / M3_IMPLEMENTATION.md
 │    └── decisions/README.md (13 accepted ADRs: ADR-0001..0005, ADR-0007..0014)
 ├── docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md (`SM8735` CPU/GPU/NPU/DSP/ISP/Sensors)
 ├── docs/security/THREAT_MODEL.md and root SECURITY.md
 └── SKB / Governance: SKB_KNOWLEDGE_SYNC.md · PROJECT_CLASSIFICATION.yaml · PROJECT_MANIFEST.yaml · operations/membership/droidnux.md
```

## Agent Update Matrix (Mandatory Lockstep Rules)

**Documentation first, then implementation, then documentation again.** Whenever you make a change in column 1, **you MUST also update every file listed in column 2** in the same change. Record **DONE**, **IN_PROGRESS**, **PENDING**, or **NOT_STARTED** explicitly; never imply completion from source edits alone.

| When You Change… | Also Update (in the same change) |
|---|---|
| **Any implementation slice** | Before coding: update the relevant roadmap/report and ordered queue. After coding: `docs/PROGRESS.md` → relevant audit/report → `CURRENT_STATE.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` with exact executed results and pending gates. |
| **Design tokens, navigation, assistant presence, motion or sound contract** | `docs/architecture/DROIDNUX_DESIGN_SYSTEM.md` and/or `ASSISTANT_EXPERIENCE.md` → `docs/ROADMAP.md` → `docs/PROGRESS.md` → `CURRENT_STATE.md` → `README.md` → EN/BN string parity and Compose/navigation tests → evidence digest with exact CI/device limits. Voice/audio remains design-only unless its own implementation slice is authorized. |
| **X0–X7 extraterrestrial design or implementation changes** | `architecture/EXTRATERRESTRIAL_UI_UX.md` and, for X2 changes, `design/extraterrestrial-command-center-prototype.html` → this map → `docs/ROADMAP.md` X-overlay → `docs/PROGRESS.md`, `CURRENT_STATE.md`, `README.md` and the relevant architecture/evidence documents → repeat HTML/SVG, EN/BN/ARIA, Compose, lint/APK/GPU and interaction checks as applicable. Keep X7 `PENDING` until named emulator/physical-device evidence exists; the source CI pass at `4e6a76b` is not device acceptance, and static/JSDOM checks are never a substitute for it. |
| **Feature added, split, downgraded, or status changed** | `docs/FEATURE_CATALOG.md` (single master table only!) → `docs/PROGRESS.md` (exact counts) → `CURRENT_STATE.md` → `README.md` (if headline verified count changes) → transformation report if a milestone is affected. Downgrades must cite source evidence; promotions require CI + physical-device evidence. |
| **Milestone code / app version bump (`versionName` / `versionCode`)** | `app/build.gradle.kts` → `docs/PROGRESS.md` → `CURRENT_STATE.md` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` (add pending row + checklist) → `README.md` → transformation report if the milestone changes. |
| **Owner device diagnostic export received** | Save verbatim redacted files under `docs/testing/evidence/<version>-<date>/` with `checksums.sha256` & `README.md` → `docs/testing/evidence/README.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` → promote eligible IDs in `docs/FEATURE_CATALOG.md` → `docs/PROGRESS.md` → `CURRENT_STATE.md`. |
| **New architecture decision, permission (`INTERNET`, `SYSTEM_ALERT_WINDOW`), or native engine (`zproot`, `sd.cpp`, `whisper.cpp`)** | New/superseded ADR in `docs/architecture/decisions/` + `decisions/README.md` → `docs/ROADMAP.md` (deps/exit gate) → `docs/security/THREAT_MODEL.md` (if trust boundary changes) → `PROJECT_CLASSIFICATION.yaml` (if SDK/capabilities change) → current transformation report if scope changes. |
| **`GPU-04` ggml-vulkan offload, `n_gpu_layers` plumbing, or the `gpu-offload-apk` artifact** | `docs/architecture/GPU_LLM_VULKAN_OFFLOAD.md` (§2–§4) → `docs/FEATURE_CATALOG.md` (`GPU-04`/`GPU-07`) → `docs/PROGRESS.md` + `CURRENT_STATE.md` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` §9.2 → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`. |
| **CI workflow, artifact names, or diagnostic schema changed** | `.github/workflows/android-ci.yml` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`; record current CI separately from host/stub checks. |
| **Remote credential storage, migration, rotation, recovery, or backup rule changed** | `docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md` → `docs/PROGRESS.md` (`M1-SEC-06` and related findings) → `docs/FEATURE_CATALOG.md` (`SEC-02`/`AI-16`/`NET-05` as applicable) → `CURRENT_STATE.md` → `README.md` security status → evidence digest with exact Android/device tests. |
| **EN/BN UI strings or navigation changed** | Both `app/src/main/res/values/strings.xml` AND `app/src/main/res/values-bn/strings.xml` (1:1 key & `%1$s/%1$d` placeholder parity) → `DroidNuxComposeNavigationTest.kt` & `DroidNuxInstrumentationSmokeTest.kt` → progress/evidence docs. |
| **SDK pins (`minSdk`/`targetSdk`/`compileSdk`), AGP, Kotlin, Compose** | `gradle/libs.versions.toml` / `app/build.gradle.kts` → `PROJECT_CLASSIFICATION.yaml` → `docs/architecture/M1_API_COMPATIBILITY_MATRIX.md` → `README.md` badges. |
| **Audit finding resolved (`AUD-xx`, `SEC-xx`, `REL-xx`, `PTY-xx`, `CI-xx`, `DOC-xx`, `M1-SEC-06`)** | `docs/PROGRESS.md` current finding table → the relevant 2026-12-27 audit/transformation report → `CURRENT_STATE.md` → `README.md` if the public security status changes → evidence digest with exact test results. Do not rewrite historical audit entries as if they were current. |

## Anti-Staleness Verification Checklist (Before Every Change Is Considered Complete)

1. `docs/FEATURE_CATALOG.md` has **1 master table**, **211 unique IDs**, **0 duplicate IDs**, and status counts **39/4/18/150** matching the current sections of `PROGRESS.md`, `CURRENT_STATE.md`, and `README.md`.
2. Zero broken relative `.md` links; historical appendices are explicitly labelled and are not mistaken for current status.
3. Zero current-state claims that merged PRs are “pending merge”, old version codes are “latest”, or `android-ci.yml` does not exist. Baseline CI and current-patch CI are separate.
4. `app/src/main/res/values/strings.xml` and `values-bn/strings.xml` have exact 1:1 key and format-placeholder parity.
5. `scripts/verify_repo_hygiene.sh` passes cleanly (or any failure is recorded explicitly).
6. Never fabricate `VERIFIED` status before CI **and** redacted physical-device evidence exist. Host, stub, emulator, CI, and physical-device results remain distinct.
7. Every current source slice has a done/not-done entry in `docs/PROGRESS.md`; every pending device/CI gate remains unchecked until actual evidence is archived.
