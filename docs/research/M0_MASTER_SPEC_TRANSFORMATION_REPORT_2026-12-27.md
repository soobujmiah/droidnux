# DroidNux Master Specification Transformation Report

- **Date:** 2026-12-27 (UTC)
- **Repository:** `soobujmiah/droidnux`
- **Current session branch:** `arena/17035b9a-droidnux`
- **Known original audit baseline:** `9ecfe29b73e880872200bb7994328fb8418e6485`
- **Current branch base:** `c935c5f2b402f1fe46f67473d5d971c4495f647f` (PR #43 merged)
- **Baseline version:** `0.6.12-m5`, `versionCode = 31`
- **Current source state:** PR #43 is merged; PR #44 is open with the original M2 source and incremental Xeno X3–X6 slices under owner-selected `x3_x7_owner`. Source CI passed at `4e6a76b` (push `52352706117`, PR `52352712058`); X7 owner-device acceptance remains pending. Later requirements remain pending rather than rejected. This report does not claim a new release or version bump.
- **Historical M1 CI evidence commit:** `5ea5abc237c5331227dd694234ae00424d7e47aa`; final PR #43 documentation commit `c3b14ead0ddfc73bc53c13e9feea9fa01054421c` also passed CI. Neither is evidence for the new design slice.

## 1. Purpose and update rule

This report records the current repository-audit and security/reliability work against the owner’s transformation request. It is a milestone companion, not a new feature catalog and not a device qualification report.

The current request retains **M0 repository audit / M1 security-reliability remediation** and **transformation M2 — Design System**, and now explicitly selects **`x3_x7_owner`** for incremental X3–X7 implementation using real `MainUiState`. It retains truthful assistant presence, task navigation, consistent subsystems, real telemetry, accessibility, tests and documentation without fabricating voice, tool, sensor or telemetry state. X3–X6 source/CI work is **IN_PROGRESS**, X7 owner acceptance is **PENDING**, and later transformation M3–M8 work is **pending, not rejected or complete**. The older product plan remains in [`docs/ROADMAP.md`](../ROADMAP.md) as a clearly labelled legacy roadmap; its M0–M8 labels must not be confused with this transformation ledger. The design specification is [`docs/architecture/DROIDNUX_DESIGN_SYSTEM.md`](../architecture/DROIDNUX_DESIGN_SYSTEM.md), with assistant/navigation/voice/sound contracts in [`docs/architecture/ASSISTANT_EXPERIENCE.md`](../architecture/ASSISTANT_EXPERIENCE.md).

Documentation is updated in this order:

1. Record the exact baseline, finding status, feature status, and evidence level.
2. Update the feature catalog, roadmap, progress ledger, current-state snapshot, README, documentation map, and evidence report together.
3. Implement one bounded vertical slice.
4. Run the relevant checks, record exact results, and update the documents again.
5. Never promote a feature to `VERIFIED` without the required CI and physical-device evidence.

No progress percentage is fabricated. Counts below describe feature records, not completion percentage.

## 2. Current feature-record counts

The canonical catalog contains **211 unique feature IDs** in one master table. The 2026-12-27 reconciliation makes three explicit status corrections:

- `GPU-04` is normalized from the non-standard `VERIFIED (device)` label to `VERIFIED` **only for its recorded historical GPU build/runtime and E6 device scope**. This is not a new promotion and does not certify the PR #43 patch. `GPU-07` remains `IN_PROGRESS` for numerics, parity, speed, and current-device acceptance.
- `AI-06`, `AI-07`, and `AI-08` move from `IMPLEMENTED_UNVERIFIED` to `NOT_STARTED`. Source inspection found typed, unavailable adapter descriptors—not working vision/OCR, speech/audio, or multimodal generation pipelines. The descriptors remain useful contracts, but they are not feature completion.
- `AI-16` moves from `NOT_STARTED` to `IN_PROGRESS` for the active M1-SEC-06 encrypted-remote-credential source slice. This records active implementation work only; it is not a `VERIFIED` promotion and does not close real Keystore/DataStore or device gates.

| Status | Count | Meaning in this snapshot |
|---|---:|---|
| `VERIFIED` | **39** | Historical, explicitly scoped CI/device acceptance only. Neither merged PR #43 nor the current M2 design slice automatically extends those claims. |
| `IN_PROGRESS` | **4** | `AND-06`, `QUAL-01`, `GPU-07`, and `AI-16` (M1-SEC-06 source remediation and PR #43 CI passed; real-device instrumentation compiled, Keystore/device execution pending). |
| `IMPLEMENTED_UNVERIFIED` | **18** | `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, and `BENCH-01..12`; implementation exists but required acceptance evidence is incomplete. |
| `NOT_STARTED` | **150** | Includes the contract-only `AI-06`, `AI-07`, and `AI-08` pipelines and all other unimplemented records. |
| **Total** | **211** | **211 unique IDs, zero duplicates.** |

## 3. Current transformation milestone ledger

| Milestone | Status | Done / evidenced | Not done / next gate |
|---|---|---|---|
| **M0 — Repository Audit** | **DONE — scoped audit record delivered** | The 2026-12-24 full-repository ledger and the 2026-12-27 security/reliability refresh are linked from the documentation map. The refreshed audit records 13 technical findings (including `M1-SEC-06`) plus `DOC-01`, with source dispositions and evidence tiers. | Audit completion does **not** mean every finding is fixed. PR #43 CI is green; device/runtime validation remains a separate M1 gate. |
| **M1 — Security & Reliability Remediation** | **IN_PROGRESS** | Source fixes/regression tests and encrypted credential write/recovery are committed for PR #43. Real Gradle/lint/APK and CPU/GPU CI checks passed; **3 real Android credential instrumentation tests compiled**. Supplemental host checks: credential storage **4/4**, HTTP **11/11**, Bionic **1/1**, focused compiles, and temporary encrypted DataStore harness. | Execute the new tests on emulator/physical device; real Android Keystore/GCM and device DataStore upgrade/corruption drills; canary export/backup; native stress. M1 is **not complete**. |
| **M2 — Design System (transformation)** | **IN_PROGRESS** | PR #44 original design language, tokens, reusable components, responsive Command Center, real-state assistant core, shared subsystem headers and captured-value system snapshot; incremental Xeno X3–X6 source is present under `x3_x7_owner`; source CI passed at `4e6a76b` (historical `941ca8e` results remain separate) | Emulator/physical-device visual, gesture, accessibility and performance checks before X7 acceptance; voice/audio and invented tool/sensor/telemetry states are not complete |
| **M3–M8 — Broader Transformation** | **NOT_STARTED / PENDING** | — | Full application-wide requirements remain open; no later milestone is rejected, completed or inferred from the design slice. The legacy product roadmap remains planning context, not completion evidence. |

## 4. New confirmed security finding

### M1-SEC-06 — Baseline remote API keys were stored in plaintext DataStore values

- **Baseline evidence:** `DataStoreSettingsRepository.kt` wrote `Keys.REMOTE_API_KEY` and per-provider `remote_keys_*` values with `stringPreferencesKey`; the inspected baseline implementation had no Keystore-backed encryption envelope around those values.
- **Current source slice:** `RemoteCredentialCipher.kt` defines a versioned Android Keystore AES/GCM envelope with fresh IVs and authenticated decryption. New legacy/ring writes use encrypted values; plaintext legacy/ring snapshots remain unknown and require explicit Save/re-entry. Blank recovery cannot erase the only legacy/unknown credential, and cipher/write failures return failure rather than false success.
- **Impact:** Android sandboxing and backup exclusion reduce exposure but do **not** satisfy the standing requirement that secrets not be stored in unencrypted storage. Legacy plaintext values remain until explicit re-entry; private-storage disclosure or device compromise can still expose them.
- **Status:** **CONFIRMED BASELINE FINDING; SOURCE REMEDIATION + PR #43 CI PASSED; REAL KEYSTORE/DEVICE RUNTIME PENDING.** M1 therefore remains open and `AI-16` is `IN_PROGRESS`, not `VERIFIED`.
- **Canonical feature mapping:** `SEC-02`, `AI-16`, and `NET-05`. `M1-SEC-06` is an audit-finding ID, not a new feature ID; the existing catalog ID `SEC-06` remains Linux workload isolation.
- **Remaining remediation:** prove real Android Keystore/DataStore behavior, legacy-upgrade and corruption recovery, ciphertext-at-rest, and no plaintext leakage in logs, exports, or backups. Do not silently destroy the only recovery credential during migration.
- **Verification:** PR #42 real Gradle/Robolectric credential tests and PR #43 CI passed; PR #43 also compiled three real Android Keystore/DataStore instrumentation tests. Their emulator/physical-device execution, legacy-upgrade/corruption drills, canary export/backup, and device evidence remain required. The fake-cipher host/Robolectric harness and CI compilation are not substitutes for real Keystore or device evidence.

The finding is also recorded in [`M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md`](M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md).

## 5. Ordered next slices

1. **DONE — documentation-first reconciliation:** synchronize this report, progress, roadmap, catalog, current-state snapshot, README, documentation map, and evidence digest; record completed versus incomplete work.
2. **DONE — M1-SEC-06 source slice, PR #43 CI, and real-device test coverage:** encrypted legacy/ring writes, explicit legacy recovery, blank-recovery safeguards, host ciphertext-at-rest tests, real Gradle/Robolectric tests, lint, CPU/GPU APK checks, and **3 compiled androidTest cases** are present. **NOT DONE:** emulator/physical-device execution and real Android Keystore/GCM/device DataStore qualification.
3. **IN PROGRESS — transformation M2 plus `x3_x7_owner`:** source CI passed at `4e6a76b`; obtain emulator/physical-device visual, gesture, accessibility and performance evidence before X7 acceptance. Keep voice/audio, tool, sensor and invented telemetry states unimplemented until separately authorized and verified slices exist.
4. **AFTER X7 DESIGN ACCEPTANCE — M1 device/runtime validation:** execute `RemoteCredentialAndroidTest.kt` on an emulator/physical device, then run real Android Keystore/GCM and device DataStore legacy upgrade/corruption/recovery drills, canary export/backup, physical-device tests, and native stress. Keep CI/Robolectric evidence separate from device evidence.
5. **PENDING — transformation M3–M8 and remaining application-wide requirements:** continue in authorized slices; do not infer voice, Linux, hosting, telemetry or release completion from this design report.

## 6. Evidence boundary

PR #43 host, Robolectric, Gradle, lint, APK, SPIR-V, and instrumentation-**compilation** results are distinct evidence classes. They are not real Android Keystore/GCM, emulator instrumentation execution, or physical-device qualification. Historical device evidence remains linked from [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) and is not rewritten as evidence for the PR #43 patch.

**Historical** PR #44 source at `941ca8e` passed pull-request run `52325503804` and push run `52325492217`: core **270/270**, app/Robolectric/Compose **62/62**, lint **0 errors / 91 warnings**, instrumentation compilation, debug/release APK, alignment, provenance and GPU checks. Current Xeno static checks pass with **537 EN/BN keys per locale**. Earlier `920fa13`/`c009539` failures were corrected; Xeno source CI at `4e6a76b` passed push run `52352706117` and PR run `52352712058`. Exact numeric test/lint counts and APK hashes were not readable because log/artifact downloads returned `EOF`. No emulator/physical-device qualification or X7 acceptance is claimed. Evidence and limitations are listed in [`docs/PROGRESS.md`](../PROGRESS.md) and [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).
