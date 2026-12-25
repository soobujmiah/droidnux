# DroidNux Documentation Map & Agent Update Matrix

Single navigation hub connecting every authoritative document in `soobujmiah/droidnux`. **One topic = one authoritative home.** Secondary docs summarize and link back rather than duplicating full tables.

## Document Graph (Single Source of Truth)

```text
README.md (public overview & quick links)
 ├── CURRENT_STATE.md (compact live YAML snapshot)
 ├── AI_ASSISTANT.md (engineering & safety contract for agents)
 ├── docs/DOCUMENTATION_MAP.md (this file — doc graph & update rules)
 ├── docs/PRODUCT_BLUEPRINT.md (vision, boundaries, invariants)
 ├── docs/FEATURE_CATALOG.md  <── SINGLE canonical table (195 unique IDs, 0 duplicates)
 ├── docs/ROADMAP.md          <── SINGLE step-by-step blueprint (M0–M8 + M4.x + M6.5)
 ├── docs/PROGRESS.md         <── Live counts, audit status (AUD-01..10) & ordered queue
 ├── docs/BUILD_RELEASE_DIAGNOSTICS.md (CI artifacts, Schema v5 ZIP & Self-Test v1 spec)
 ├── docs/testing/
 │    ├── DEVICE_EVIDENCE_AND_TEST_REPORTS.md <── SINGLE master digest (0.1.0-m1 → 0.5.0-m4)
 │    ├── evidence/README.md                  <── Raw archive index
 │    ├── evidence/0.4.2-m4-2026-12-24/       <── Verbatim owner export (SHA-256 matched)
 │    ├── evidence/0.4.3-m4-2026-12-24/       <── Verbatim owner export (SHA-256 matched)
 │    ├── M{1,2}_OWNER_ACCEPTANCE_CHECKLIST.md (historical milestone checklists)
 │    ├── M{3}_HARDWARE_QUALIFICATION_REPORT.md / M4_AI_PLATFORM_QUALIFICATION_REPORT.md (deep-dive reports)
 │    ├── M2X_COMPATIBILITY_AND_SIGNING_REPORT.md
 │    ├── M{1,2,3}_TESTING_STRATEGY.md / M0_DEVICE_SPIKE_RUNBOOK.md / REAL_DEVICE_VALIDATION.md
 ├── docs/architecture/
 │    ├── OVERVIEW.md / ANDROID_CAPABILITY_STACK.md / LINUX_ENVIRONMENT.md / LOCAL_AI_AGENTS.md
 │    ├── AGENT_TOOL_DOMAINS_AND_EXTENSIONS.md
 │    ├── LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md
 │    ├── AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md
 │    ├── M1_API_COMPATIBILITY_MATRIX.md / M2_IMPLEMENTATION.md / M3_IMPLEMENTATION.md
 │    └── decisions/README.md (13 accepted ADRs: ADR-0001..0005, ADR-0007..0014)
 ├── docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md (`SM8735` CPU/GPU/NPU/DSP/ISP/Sensors)
 ├── docs/research/
 │    ├── FULL_REPOSITORY_AUDIT_2026-12-24.md (traceable audit ledger AUD-01..10)
 │    ├── M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md
 │    └── M0_*.md / M3_FINAL_HANDOFF_REPORT.md (historical point-in-time records)
 ├── docs/security/THREAT_MODEL.md & SECURITY.md
 └── SKB / Governance: SKB_KNOWLEDGE_SYNC.md · PROJECT_CLASSIFICATION.yaml · PROJECT_MANIFEST.yaml · operations/membership/droidnux.md
```

## Agent Update Matrix (Mandatory Lockstep Rules)

Whenever you make a change in column 1, **you MUST also update every file listed in column 2** in the same PR:

| When You Change… | Also Update (in the same PR) |
|---|---|
| **Feature added, split, or status changed** | `docs/FEATURE_CATALOG.md` (single master table only!) → `docs/PROGRESS.md` (exact counts) → `CURRENT_STATE.md` → `README.md` (if headline verified count changes) |
| **Milestone code / app version bump (`versionName` / `versionCode`)** | `app/build.gradle.kts` → `docs/PROGRESS.md` → `CURRENT_STATE.md` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` (add pending row + checklist) → `README.md` |
| **Owner device diagnostic export received** | Save verbatim redacted files under `docs/testing/evidence/<version>-<date>/` with `checksums.sha256` & `README.md` → `docs/testing/evidence/README.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` → promote eligible IDs in `docs/FEATURE_CATALOG.md` → `docs/PROGRESS.md` → `CURRENT_STATE.md` |
| **New architecture decision, permission (`INTERNET`, `SYSTEM_ALERT_WINDOW`), or native engine (`zproot`, `sd.cpp`, `whisper.cpp`)** | New/superseded ADR in `docs/architecture/decisions/` + `decisions/README.md` → `docs/ROADMAP.md` (deps/exit gate) → `docs/security/THREAT_MODEL.md` (if trust boundary changes) → `PROJECT_CLASSIFICATION.yaml` (if SDK/capabilities change) |
| **`GPU-04` ggml-vulkan offload, `n_gpu_layers` plumbing, or the `gpu-offload-apk` artifact** | `docs/architecture/GPU_LLM_VULKAN_OFFLOAD.md` (§2–§4) → `docs/FEATURE_CATALOG.md` (`GPU-04`) → `docs/PROGRESS.md` + `CURRENT_STATE.md` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` §9.2 → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` |
| **CI workflow, artifact names, or diagnostic schema changed** | `.github/workflows/android-ci.yml` → `docs/BUILD_RELEASE_DIAGNOSTICS.md` → `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` |
| **EN/BN UI strings or navigation changed** | Both `app/src/main/res/values/strings.xml` AND `app/src/main/res/values-bn/strings.xml` (1:1 key & `%1$s/%1$d` placeholder parity) → `DroidNuxComposeNavigationTest.kt` & `DroidNuxInstrumentationSmokeTest.kt` |
| **SDK pins (`minSdk`/`targetSdk`/`compileSdk`), AGP, Kotlin, Compose** | `gradle/libs.versions.toml` / `app/build.gradle.kts` → `PROJECT_CLASSIFICATION.yaml` → `docs/architecture/M1_API_COMPATIBILITY_MATRIX.md` → `README.md` badges |
| **Audit finding resolved (`AUD-xx`)** | `docs/PROGRESS.md` (audit table) → `docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md` (resolution note) → `CURRENT_STATE.md` |

## Anti-Staleness Verification Checklist (Before Every PR)

1. `docs/FEATURE_CATALOG.md` has **1 master table**, **0 duplicate IDs**, and status counts matching `PROGRESS.md`, `CURRENT_STATE.md`, and `README.md`.
2. Zero broken relative `.md` links.
3. Zero stale references claiming merged PRs are "pending merge", old version codes are "latest", or `android-ci.yml` does not exist.
4. `app/src/main/res/values/strings.xml` and `values-bn/strings.xml` have exact 1:1 key and format-placeholder parity.
5. `scripts/verify_repo_hygiene.sh` passes cleanly.
6. Never fabricate `VERIFIED` status before CI **and** redacted physical-device evidence exist.
