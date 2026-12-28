# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: "M0 scoped audit delivered; M1 source remediation implemented; PR #43 merged; transformation M2 design slice IN_PROGRESS; device/runtime gates open"
documentation_date: 2026-12-27
active_branch: arena/17035b9a-droidnux
current_branch_base: c935c5f2b402f1fe46f67473d5d971c4495f647f
current_pr: "design slice not yet opened"
previous_pr: "43 (merged; merge commit c935c5f2b402f1fe46f67473d5d971c4495f647f)"
baseline_commit: c935c5f2b402f1fe46f67473d5d971c4495f647f
main_head_at_baseline: c935c5f2b402f1fe46f67473d5d971c4495f647f
original_audit_baseline_commit: 9ecfe29b73e880872200bb7994328fb8418e6485
candidate_version: "0.6.12-m5 (versionCode 31); no new version or release claimed"
working_tree: "Transformation M2 design specification and source slice in progress; no new release or version bump is claimed"
current_selected_scope: "M0 repository audit / M1 security-reliability remediation plus transformation M2 Design System first; M3–M8 not selected"
transformation_m0: "DONE — scoped audit record delivered; audit completion is not remediation completion"
transformation_m1: "IN_PROGRESS — encrypted credential source slice and real-device instrumentation coverage are present; legacy re-entry and real Android/device execution remain open; device validation follows the design gate"
transformation_m2: "IN_PROGRESS — original design system, Command Center and real-state assistant-core source slice; CI/device/accessibility evidence pending; voice/audio not implemented"
transformation_m3_to_m8: "NOT_STARTED / NOT_SELECTED"
maturity: "Historical device evidence covers scoped native shell, L0 terminal, CPU/Vulkan runtime, CPU LLM/embeddings, and selected GPU offload behavior; it is not evidence for PR #43 or the new design patch. PR #43 has real Gradle/CI evidence and compiled instrumentation coverage but no emulator or physical-device execution. The M2 design slice requires separate CI and device/accessibility evidence"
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
active_blockers:
  - "M1-SEC-06: encrypted-write/recovery source slice and three real Android instrumentation tests are implemented; PR #43 CI compilation is green; legacy plaintext requires explicit re-entry; real Android Keystore/GCM, device DataStore upgrade/corruption, canary export/backup, emulator and physical-device execution remain pending"
  - "Real JNI/NDK stress, physical-GPU correctness/thermal tests, API 29–35 device coverage, and production release signing remain open"
  - "Emulator instrumentation execution and physical-device validation for the current patch are pending; instrumentation-test compilation passed in CI but is not device execution"
  - "GPU-07 numerics/parity/fast-path speed and current device acceptance remain open"
  - "API 29–35 physical-device coverage remains open under QUAL-01/AND-06"
  - "Production release signing secrets remain unconfigured; unsigned release artifacts are not a signed release"
next_gate: "Execute RemoteCredentialAndroidTest.kt on a real emulator/physical device, then complete M1-SEC-06 Keystore/GCM and device DataStore legacy recovery, corruption, ciphertext-at-rest, canary export/backup, and native stress validation; do not mark AI-16 VERIFIED without required evidence"
owner_device_pending: "The E28/0.6.12-m5 checklist is a pending device test plan, not a passed current device run; see docs/testing/evidence/0.6.12-m5-e28-2026-12-27/"
prompt_policy: "Existing product decision preserved: AssistantPrompt Policy.OPEN is the default; the agent broker gates actions, not the user's content. Security and permission invariants still apply."
security_invariants: "Offline-first operation; opt-in/disclosed networking; no hidden telemetry; no secrets in logs/exports/backups/unencrypted storage; no automatic permission escalation/root/SD-card access/reboot/reset/restart/destructive action; SAF for authorized external documents; preserved Android sandbox boundaries"
evidence_level: "PR #43 is merged historical evidence: real Gradle/JUnit/Robolectric/lint/APK CI plus compiled real-device instrumentation coverage (E1/E2), with emulator/physical-device execution still separate. The new M2 design slice has static XML/hygiene checks only so far; its Gradle/Compose/CI/device evidence is pending"
current_design_evidence: "PENDING — PR #44 compile attempts at 20f4248 and 7d785bc failed; latest fix removes invalid toFloat import and uses explicit Float radians conversion, pending new CI. Static EN/BN parity (501 keys each), XML parsing, git diff --check and repository hygiene passed; no design unit/Compose/lint/APK/emulator/physical-device success claimed"
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **211 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 39** — historical scoped CI/device evidence; includes `GPU-04` only for its recorded historical GPU build/runtime + E6 device scope.
- **`IN_PROGRESS`: 4** — `AND-06`, `QUAL-01`, `GPU-07`, `AI-16` (M1-SEC-06 source remediation + real-device instrumentation coverage; execution pending).
- **`IMPLEMENTED_UNVERIFIED`: 18** — `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, `BENCH-01..12`.
- **`NOT_STARTED`: 150** — includes `AI-06`, `AI-07`, `AI-08`; only unavailable typed media descriptors exist.

## Authoritative Entry Points

- Documentation graph & mandatory update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Current transformation roadmap + labelled legacy plan: [`docs/ROADMAP.md`](docs/ROADMAP.md)
- Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Transformation report: [`docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md`](docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md)
- Design system: [`docs/architecture/DROIDNUX_DESIGN_SYSTEM.md`](docs/architecture/DROIDNUX_DESIGN_SYSTEM.md)
- Assistant, navigation, voice and sound contracts: [`docs/architecture/ASSISTANT_EXPERIENCE.md`](docs/architecture/ASSISTANT_EXPERIENCE.md)
- Refreshed security/reliability audit: [`docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md`](docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md)
- Consolidated evidence & current host results: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md)
- Raw archive index: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Historical full-repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
