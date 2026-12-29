# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: "2026-12-29 master audit delivered; M1 runtime/device gates open; first implementation slice on arena/2f0ca539-droidnux (diagnostic redaction + canary test, merged-permission CI gate, emulator instrumentation job) — CI execution pending, no feature promoted"
documentation_date: 2026-12-29
active_branch: arena/2f0ca539-droidnux
current_branch_base: c935c5f2b402f1fe46f67473d5d971c4495f647f
current_pr: "none yet (slice on arena/2f0ca539-droidnux, branched from main c935c5f)"
previous_pr: "44 (OPEN design-system PR on arena/17035b9a-droidnux; CI green, device-unproven, not merged)"
merged_recent: "43 (merged; merge commit c935c5f); 42 (merged; d5ae9df)"
baseline_commit: c935c5f2b402f1fe46f67473d5d971c4495f647f
main_head_at_baseline: c935c5f2b402f1fe46f67473d5d971c4495f647f
original_audit_baseline_commit: 9ecfe29b73e880872200bb7994328fb8418e6485
candidate_version: "0.6.12-m5 (versionCode 31); no new version or release claimed"
working_tree: "Diagnostic capability/checklist redaction fix + canary regression test; CI merged-permission denylist assertion; emulator job executing :app:connectedDebugAndroidTest; documentation lockstep (211-ID, Schema v5, INTERNET opt-in, 20-step Self-Test); no new release or version bump is claimed"
current_selected_scope: "2026-12-29 master-audit roadmap: P0 M1 runtime validation first (emulator -> device -> canary), then GPU-07-A device acceptance; no later M2–M8 milestone selected"
transformation_m0: "DONE — scoped audit record delivered; audit completion is not remediation completion"
transformation_m1: "IN_PROGRESS — encrypted credential source slice present; emulator execution added (pending CI), physical-device execution and canary proofs remain open"
transformation_m2_to_m8: "NOT_STARTED / NOT_SELECTED"
maturity: "Historical device evidence covers scoped native shell, L0 terminal, CPU/Vulkan runtime, CPU LLM/embeddings, and selected GPU offload behavior; it is not evidence for the current patch. PR #43 has real Gradle/CI evidence and compiled instrumentation coverage but no emulator or physical-device execution; the 2026-12-29 slice wires emulator execution (CI result pending) and adds no device evidence"
feature_counts:
  verified: 39
  in_progress: 4
  implemented_unverified: 18
  not_started: 150
  total_unique_ids: 211
  duplicates: 0
verified_scope_note: "39 VERIFIED rows are historical, explicitly scoped CI/device claims. GPU-04 is normalized to VERIFIED only for its recorded build/runtime + E6 device scope; GPU-07 remains IN_PROGRESS."
status_corrections:
  - "GPU-04: VERIFIED (device) -> VERIFIED with historical scope explicitly recorded; no new promotion"
  - "AI-06, AI-07, AI-08: IMPLEMENTED_UNVERIFIED -> NOT_STARTED because only unavailable typed descriptors exist"
current_host_evidence:
  core: "270/270 passed, 0 failed across 37 classes; temporary host runner, not Gradle/real JUnit"
  encrypted_datastore_harness: "PASSED with fake cipher and temporary in-memory AndroidX-compatible stubs; not real Keystore/DataStore"
  credential_cipher_compile: "RC=0 with temporary Android API stubs; real Keystore/GCM not executed"
  credential_storage_host_stub_tests: "4/4 passed with temporary Android/Robolectric/DataStore stubs; not real Robolectric/Keystore"
  keystore_capability_probe_compile: "RC=0 with temporary Android API stubs"
  viewmodel_focused_compile: "RC=0 with warnings only; temporary stubs, not a full app build"
  remote_http: "11/11 passed on host loopback"
  bionic_cancellation: "1/1 passed with temporary descriptor stub"
  baseline_ci: "Historical run 52161132595 green with 42 JVM tests; not current-patch CI"
previous_pr_42_ci_evidence:
  pr: "42"
  source_commit: "445c4f665c1aa444066c721cfd82ebe36953f1ff"
  pull_request_run: "52256698892 — SUCCESS: Build, Test, Lint & Package APKs"
  push_run: "52256692849 — SUCCESS: main CPU and GPU jobs"
  core_jvm: "270/270 passed, 0 failed, 0 skipped (real Gradle/JUnit)"
  app_robolectric: "49/49 passed, 0 failed, 0 skipped (real Gradle/Robolectric)"
  lint: "0 errors, 89 warnings; debug lint passed"
  apk: "Debug and unsigned release APK assembly, 16 KiB ELF alignment, permissions and provenance checks passed"
  gpu_apk: "Push-run GPU debug APK passed required Khronos spirv-val and Vulkan linkage checks"
current_pr_43_ci_evidence:
  pr: "43"
  source_commit: "5ea5abc237c5331227dd694234ae00424d7e47aa"
  pull_request_run: "52262245205 — SUCCESS: Build, Test, Lint & Package APKs"
  push_run: "52262236214 — SUCCESS: main CPU and GPU jobs"
  instrumentation_compile: "PASS: RemoteCredentialAndroidTest.kt compiled; device/emulator execution not performed"
  unit_test_tasks: "PASS: core and app unit-test tasks completed; exact XML reports are in CI"
  lint: "PASS: Android lint task completed"
  apk_gpu: "PASS: debug/release APK tasks and GPU spirv-val/Vulkan linkage checks"
master_audit_slice_2026_12_29:
  report: "docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md"
  diagnostic_redaction: "capabilities.json no longer encoded raw; checklist autoEvidence redacted; computeAppliedRules covers capability/checklist/audit free text; canary regression test canaryCredentialsNeverReachAnyExportSurface (execution pending CI)"
  ci_permission_gate: "merged-APK permission denylist hard-fails CI (17 forbidden permissions + type-specific FOREGROUND_SERVICE_*; INTERNET exactly once)"
  emulator_job: "instrumentation-emulator job runs :app:connectedDebugAndroidTest on API 36 google_apis x86_64 (E2 evidence only); result pending first CI run on this branch"
  doc_fixes: "211-ID canonical count (F-DOC-01), CURRENT_STATE/BUILD_RELEASE_DIAGNOSTICS refreshed to 0.6.12-m5/Schema v5/INTERNET opt-in/20-step Self-Test (F-DOC-02)"
active_blockers:
  - "M1-SEC-06: encrypted-write/recovery source slice and three real Android instrumentation tests are implemented; PR #43 CI compilation is green; legacy plaintext requires explicit re-entry; real Android Keystore/GCM execution, device DataStore upgrade/corruption, canary export/backup, and physical-device execution remain pending (emulator execution wired 2026-12-29, CI result pending)"
  - "Real JNI/NDK stress, physical-GPU correctness/thermal tests, API 29–35 device coverage, and production release signing remain open"
  - "Emulator instrumentation execution is wired in CI (2026-12-29) but its first run is pending; physical-device validation for the current patch is pending; instrumentation-test compilation passed in CI but is not device execution"
  - "GPU-07 numerics/parity/fast-path speed and current device acceptance remain open"
  - "API 29–35 physical-device coverage remains open under QUAL-01/AND-06"
  - "Production release signing secrets remain unconfigured; unsigned release artifacts are not a signed release"
next_gate: "Confirm the instrumentation-emulator CI job passes on this branch (E2), then execute RemoteCredentialAndroidTest.kt on a physical device and complete M1-SEC-06 Keystore/GCM and device DataStore legacy recovery, corruption, ciphertext-at-rest, canary export/backup, and native stress validation; do not mark AI-16 VERIFIED without required evidence. Then GPU-07-A (one-run fast tok/s + parity MATCH + coherence PASS)."
owner_device_pending: "The E28/0.6.12-m5 checklist is a pending device test plan, not a passed current device run; see docs/testing/evidence/0.6.12-m5-e28-2026-12-27/"
prompt_policy: "Existing product decision preserved: AssistantPrompt Policy.OPEN is the default; the agent broker gates actions, not the user's content. Security and permission invariants still apply."
security_invariants: "Offline-first operation; opt-in/disclosed networking; no hidden telemetry; no secrets in logs/exports/backups/unencrypted storage; no automatic permission escalation/root/SD-card access/reboot/reset/restart/destructive action; SAF for authorized external documents; preserved Android sandbox boundaries"
evidence_level: "Current patch (arena/2f0ca539-droidnux, from main c935c5f): real Gradle/JUnit/Robolectric/lint/APK CI plus compiled instrumentation coverage (historical PR #43, E1/E2); emulator execution wired 2026-12-29 (first run pending); physical-device execution remains separate and is not inherited from historical runs."
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **211 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 39** — historical scoped CI/device evidence; includes `GPU-04` only for its recorded historical GPU build/runtime + E6 device scope.
- **`IN_PROGRESS`: 4** — `AND-06`, `QUAL-01`, `GPU-07`, `AI-16` (M1-SEC-06 source remediation + real-device instrumentation coverage; execution pending).
- **`IMPLEMENTED_UNVERIFIED`: 18** — `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, `BENCH-01..12`.
- **`NOT_STARTED`: 150** — includes `AI-06`, `AI-07`, `AI-08`; only unavailable typed media descriptors exist.

## Authoritative Entry Points

- 2026-12-29 master engineering audit + first implementation slice: [`docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md`](docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md)
- Documentation graph & mandatory update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Current transformation roadmap + labelled legacy plan: [`docs/ROADMAP.md`](docs/ROADMAP.md)
- Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Transformation report: [`docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md`](docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md)
- Refreshed security/reliability audit: [`docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md`](docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md)
- Consolidated evidence & current host results: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md)
- Raw archive index: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Historical full-repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
