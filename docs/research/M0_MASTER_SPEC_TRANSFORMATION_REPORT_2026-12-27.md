# DroidNux Master Specification Transformation Report

- **Date:** 2026-12-27 (UTC)
- **Repository:** `soobujmiah/droidnux`
- **Current session branch:** `arena/c196d606-droidnux`
- **Known baseline:** `9ecfe29b73e880872200bb7994328fb8418e6485`
- **Baseline version:** `0.6.12-m5`, `versionCode = 31`
- **Working-tree state:** M1/E24 source remediation and documentation edits are **uncommitted**. No new release or version bump is claimed.

## 1. Purpose and update rule

This report records the current repository-audit and security/reliability work against the owner’s transformation request. It is a milestone companion, not a new feature catalog and not a device qualification report.

The current request selects **M0 repository audit / M1 security-reliability remediation**. It does **not** select a later M2–M8 transformation milestone. The older product plan remains in [`docs/ROADMAP.md`](../ROADMAP.md) as a clearly labelled legacy roadmap; its M0–M8 labels must not be confused with this transformation ledger.

Documentation is updated in this order:

1. Record the exact baseline, finding status, feature status, and evidence level.
2. Update the feature catalog, roadmap, progress ledger, current-state snapshot, README, documentation map, and evidence report together.
3. Implement one bounded vertical slice.
4. Run the relevant checks, record exact results, and update the documents again.
5. Never promote a feature to `VERIFIED` without the required CI and physical-device evidence.

No progress percentage is fabricated. Counts below describe feature records, not completion percentage.

## 2. Current feature-record counts

The canonical catalog contains **211 unique feature IDs** in one master table. The 2026-12-27 reconciliation makes three explicit status corrections:

- `GPU-04` is normalized from the non-standard `VERIFIED (device)` label to `VERIFIED` **only for its recorded historical GPU build/runtime and E6 device scope**. This is not a new promotion and does not certify the uncommitted patch. `GPU-07` remains `IN_PROGRESS` for numerics, parity, speed, and current-device acceptance.
- `AI-06`, `AI-07`, and `AI-08` move from `IMPLEMENTED_UNVERIFIED` to `NOT_STARTED`. Source inspection found typed, unavailable adapter descriptors—not working vision/OCR, speech/audio, or multimodal generation pipelines. The descriptors remain useful contracts, but they are not feature completion.
- `AI-16` moves from `NOT_STARTED` to `IN_PROGRESS` for the active M1-SEC-06 encrypted-remote-credential source slice. This records active implementation work only; it is not a `VERIFIED` promotion and does not close real Keystore/DataStore or device gates.

| Status | Count | Meaning in this snapshot |
|---|---:|---|
| `VERIFIED` | **39** | Historical, explicitly scoped CI/device acceptance only. The current uncommitted patch does not inherit or extend those claims. |
| `IN_PROGRESS` | **4** | `AND-06`, `QUAL-01`, `GPU-07`, and `AI-16` (M1-SEC-06 source remediation; runtime pending). |
| `IMPLEMENTED_UNVERIFIED` | **18** | `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, and `BENCH-01..12`; implementation exists but required acceptance evidence is incomplete. |
| `NOT_STARTED` | **150** | Includes the contract-only `AI-06`, `AI-07`, and `AI-08` pipelines and all other unimplemented records. |
| **Total** | **211** | **211 unique IDs, zero duplicates.** |

## 3. Current transformation milestone ledger

| Milestone | Status | Done / evidenced | Not done / next gate |
|---|---|---|---|
| **M0 — Repository Audit** | **DONE — scoped audit record delivered** | The 2026-12-24 full-repository ledger and the 2026-12-27 security/reliability refresh are linked from the documentation map. The refreshed audit records 13 technical findings (including `M1-SEC-06`) plus `DOC-01`, with source dispositions and evidence tiers. | Audit completion does **not** mean every finding is fixed. Current-patch CI and runtime validation remain separate M1 gates. |
| **M1 — Security & Reliability Remediation** | **IN_PROGRESS** | Source fixes and regression tests exist for the investigated findings, including the encrypted credential write/recovery slice. Current host checks: core **270/270**, credential storage host-stub tests **4/4**, HTTP **11/11**, Bionic **1/1**, focused ViewModel/cipher/probe compiles RC=0, and the temporary encrypted DataStore harness passed. | Real Gradle/Android/Robolectric/DataStore/device validation; real Keystore upgrade/corruption drills; canary export/backup device tests; native stress. M1 is **not complete**. |
| **M2–M8 — Broader Transformation** | **NOT_STARTED / NOT SELECTED** | — | The latest request does not choose a specific later milestone. No later milestone is started by this documentation pass. The legacy product roadmap remains available for planning, not as evidence of transformation completion. |

## 4. New confirmed security finding

### M1-SEC-06 — Baseline remote API keys were stored in plaintext DataStore values

- **Baseline evidence:** `DataStoreSettingsRepository.kt` wrote `Keys.REMOTE_API_KEY` and per-provider `remote_keys_*` values with `stringPreferencesKey`; the inspected baseline implementation had no Keystore-backed encryption envelope around those values.
- **Current source slice:** `RemoteCredentialCipher.kt` defines a versioned Android Keystore AES/GCM envelope with fresh IVs and authenticated decryption. New legacy/ring writes use encrypted values; plaintext legacy/ring snapshots remain unknown and require explicit Save/re-entry. Blank recovery cannot erase the only legacy/unknown credential, and cipher/write failures return failure rather than false success.
- **Impact:** Android sandboxing and backup exclusion reduce exposure but do **not** satisfy the standing requirement that secrets not be stored in unencrypted storage. Legacy plaintext values remain until explicit re-entry; private-storage disclosure or device compromise can still expose them.
- **Status:** **CONFIRMED BASELINE FINDING; SOURCE REMEDIATION IN_PROGRESS; RUNTIME PENDING.** M1 therefore remains open and `AI-16` is `IN_PROGRESS`, not `VERIFIED`.
- **Canonical feature mapping:** `SEC-02`, `AI-16`, and `NET-05`. `M1-SEC-06` is an audit-finding ID, not a new feature ID; the existing catalog ID `SEC-06` remains Linux workload isolation.
- **Remaining remediation:** prove real Android Keystore/DataStore behavior, legacy-upgrade and corruption recovery, ciphertext-at-rest, and no plaintext leakage in logs, exports, or backups. Do not silently destroy the only recovery credential during migration.
- **Verification:** real Android Keystore/DataStore tests on emulator and physical device, plus legacy-upgrade, corruption, canary export/backup, CI, and device drills. The fake-cipher host harness is not a substitute.

The finding is also recorded in [`M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md`](M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md).

## 5. Ordered next slices

1. **DONE — documentation-first reconciliation:** synchronize this report, progress, roadmap, catalog, current-state snapshot, README, documentation map, and evidence digest; record completed versus incomplete work.
2. **DONE — M1-SEC-06 source slice (not runtime verified):** encrypted legacy/ring writes, explicit legacy recovery, blank-recovery safeguards, and host ciphertext-at-rest tests are present. **NOT DONE:** real Keystore/DataStore, canary export/backup, CI, emulator, and physical-device qualification.
3. **NEXT — M1 runtime validation:** restore Gradle/Android SDK access and run `:core:test`, `:app:testDebugUnitTest`, lint, CPU/GPU builds, and the required emulator/device matrix, including legacy upgrade/corruption and canary checks. Keep host/stub results separate from those results.
4. **LATER — M2–M8:** not selected by the latest request. Do not infer a redesign, voice, Linux, hosting, or release milestone from this report.

## 6. Evidence boundary

The current host results are evidence for the checked-out source only. They are not a Gradle build, Android SDK compilation, Robolectric/DataStore execution, CI result, emulator result, or physical-device qualification. Historical device evidence remains linked from [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) and is not rewritten as evidence for this uncommitted patch.

Exact current host results and their limitations are listed in [`docs/PROGRESS.md`](../PROGRESS.md) and [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).
