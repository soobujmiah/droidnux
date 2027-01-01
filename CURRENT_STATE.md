# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: "2027-01-01 slice 2: PR #52 (UI slice 3 + doc reconciliation) merged with all-CI-green evidence; GPU-03 slice A (persistent Vulkan compute context + pipeline cache + mapped buffer pool + reset drill + emulator soak test) on PR #53, catalog GPU-03 NOT_STARTED->IMPLEMENTED_UNVERIFIED (counts 39/4/19/149 of 211); M1 device gates and X7 acceptance remain open"
documentation_date: 2027-01-01
active_branch: arena/e9c24d15-droidnux
current_branch_base: 2193ba57c49d73a51e8945b28c15e8a572e5a98a
current_pr: "53 (GPU-03 slice A persistent Vulkan pool on arena/e9c24d15-droidnux; branched from main after PR #52 merge)"
previous_pr: "52 (merged 2027-01-01) — UI slice 3 staggered entrance + pending-state shimmer + PR#46-51 doc reconciliation; CI green run 53177640600 (core 271/271, app 71/71, emulator+GPU jobs PASS)"
merged_recent: "52 (merged); 51 (merged; 2193ba5); 50 (merged); 49 (merged); 48 (merged); 47 (merged); 46 (merged); 45 (merged)"
baseline_commit: c935c5f2b402f1fe46f67473d5d971c4495f647f
main_head_at_baseline: c935c5f2b402f1fe46f67473d5d971c4495f647f
original_audit_baseline_commit: 9ecfe29b73e880872200bb7994328fb8418e6485
candidate_version: "0.6.12-m5 (versionCode 31); no new version or release claimed"
working_tree: "Main (2193ba5) contains merged PRs #45-#51: master-audit slice 1 (redaction + permission gate + emulator job), F-SEC-05 manifest trim, Self-Test expansion 20->39 steps, UI motion slices 1-2, verdict calibration + report persistence; device run st-9cf67b93 verified the calibrated Self-Test. This branch (PR #53) implements GPU-03 slice A: runtime_vulkan.c rewritten around a mutex-serialized persistent context (instance/device/queue/command pool cached for the process), SPIR-V-hash pipeline cache (approx-LRU, host-tested in CI via vk_pool_core.h/test_vk_pool_core.c), persistently-mapped grow-only buffer pool, identical exec error-code family so broker CPU fallback is unchanged, poisoning destroy-or-quarantine policy, dn_vulkan_context_reset() + JNI resetVulkanContext() drill API, and VulkanPersistentContextAndroidTest (33-dispatch soak + reset/rebuild drill + post-reset probe, honest skip without Vulkan compute). GPU timestamps and the 4 MiB cap raise remain open. No new release or version bump is claimed"
current_selected_scope: "2026-12-29 master-audit roadmap: P0 M1 runtime validation first (emulator -> device -> canary), then GPU-07-A device acceptance; Xeno X3–X6 source merged via PR #44 under owner-selected x3_x7_owner with X7 owner-device acceptance pending; no later M2–M8 transformation milestone selected"
transformation_m0: "DONE — scoped audit record delivered; audit completion is not remediation completion"
transformation_m1: "IN_PROGRESS — encrypted credential source slice present; emulator execution by PR #45 executed green on API 36 (run 52632684384, E2 only), physical-device execution and canary proofs remain open"
transformation_m2: "IN_PROGRESS — Xeno X3–X6 source merged via PR #44 (6df6e8c); emulator/physical-device visual, gesture, large-font, reduced-motion and TalkBack evidence and X7 acceptance remain pending; voice/audio and invented tool/sensor/telemetry states are not implemented"
transformation_m3_to_m8: "NOT_STARTED / PENDING — full application-wide requirements remain open; no completion or rejection is inferred"
maturity: "Historical device evidence covers scoped native shell, L0 terminal, CPU/Vulkan runtime, CPU LLM/embeddings and selected GPU offload behavior; it is not evidence for PR #43, PR #44 or the PR #45 slice. PR #43 has real Gradle/CI evidence and compiled instrumentation coverage; Xeno source CI is green at f07232d (merged); the 2026-12-29 slice's emulator execution passed on API 36 CI (run 52632684384, E2 evidence only). Emulator/physical-device execution for the Xeno slices remains unverified; X3–X6 are IN_PROGRESS and X7 awaits owner acceptance"
feature_counts:
  verified: 39
  in_progress: 4
  implemented_unverified: 19
  not_started: 149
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
  diagnostic_redaction: "capabilities.json no longer encoded raw; checklist autoEvidence redacted; computeAppliedRules covers capability/checklist/audit free text; canary regression test canaryCredentialsNeverReachAnyExportSurface (executed in core suite, CI run 52632684384)"
  ci_permission_gate: "merged-APK permission denylist hard-fails CI (19 forbidden permissions + type-specific FOREGROUND_SERVICE_*; INTERNET exactly once)"
  permission_trim: "F-SEC-05 trim (2026-12-29): RECEIVE_BOOT_COMPLETED + bare FOREGROUND_SERVICE removed via tools:node in app manifest (only unique OneTimeWork scheduled, on demand); asserted absent by CI denylist, Self-Test step 13 hard-fail, hygiene remove-form exception, and WorkManagerTrimAndroidTest enqueue proof on emulator (E2; device execution pending)"
  selftest_expansion: "Self-Test extended 20 -> 25 steps (2026-12-30, branch arena/b8b6a127-droidnux): credential_envelope (Keystore round-trip/tamper/plaintext rejection + at-rest canary), diagnostic_export_canary (bundle-level sentinel scan), workmanager_enqueue (real unique work awaited to terminal), model_pin_verify (installed SHA-256 vs catalog pins, honest SKIPPED), backup_exclusion (DataStore outside workspace/metadata) added to DroidNuxViewModel.runFullSelfTest + SelfTestCoverage.selfTestStepIds; meta step renumbered 20 -> 25 and enforces declared==ran; BUILD_RELEASE_DIAGNOSTICS §10 updated; on-device execution of new steps pending"
  selftest_completeness: "Self-Test extended 25 -> 38 steps (2026-12-30, branch arena/151e7c3d-droidnux): capability_registry, audit_trail, logstore_bounds, settings_persist, locale_theme, remote_keyring (fail-closed snapshot, counts/lengths only), network_gate, remote_codecs (synthetic, offline), prompt_policy, rootfs_provenance, diagnostics_persist, model_store_catalog, extended_bench_quick (BENCH quick preset, 5-min budget) added so the owner verifies everything from one copied report; meta step renumbered 25 -> 38; SelfTestCoverage HW-03/AI-01 mappings extended; counts unchanged (39/4/18/150 of 211), on-device execution pending owner run"
  selftest_llm_battery: "Self-Test extended 38 -> 39 steps (2026-12-30, same branch): llm_eval_battery runs 8 real-chat-path cases (EN/BN capital, arithmetic, general knowledge, language adherence + quality guard, decode tok/s) auto-loading the first loadable GGUF and leaving it loaded for extended_bench_quick, whose suite now receives read-only llm/lang/coherence probes (Runtime-benchmark constructions; the coherence probe CPU-reload/latch path deliberately excluded as destructive); restore block unloads only what the battery loaded; meta step renumbered 38 -> 39; owner workflow: load a model (or import one), run Self-Test once, copy report; counts unchanged pending owner run"
  ui_motion_slice1: "UI interaction slice 1 (2026-12-30, branch arena/10f59306-droidnux): stale Self-Test counts (13 checks / 20-step / Runs 20) replaced with dynamic SelfTestCoverage.selfTestStepIds.size in EN+BN strings; XenoOperationRibbon gains AnimatedContent text transitions, idle dimming and a reduced-motion-aware pulse dot; XenoRadialMeter fractions animate (700ms tween); ActionTileCard gains spring press-scale (0.96) physics. Owner device screenshots confirmed zero wired motion; further slices (live-reactive backdrop, screen transitions, shimmer) queued. Coverage counts unchanged (39/4/18/150)"
  device_verification_7c54b5f: "Owner-copied Self-Test st-9cf67b93 (build 7c54b5f) verified: pass=36 warn=1 fail=0 skip=2 Overall WARN exactly as calibrated (battery 5/8 WARN factualMisses=3 healthFail=false avg 5.65 tok/s GPU; tabs drill PASS this run; fps auto + planned-cap fixes confirmed on device). Duration 131.9s (battery 88s + bench 40s). No app-health failures."
  ui_slice2_reactive: "UI slice 2 live-reactive (2026-12-30, branch arena/13ec07a3-droidnux, merged as PR #51/2193ba5): XenoCommandBackdrop now breathes while generating (real isGeneratingText) and warms cyan->amber->orange with real ThermalPolicyLevel (animated color + soft halo), static when idle/cool or reduced-motion; AssistantCore state label/detail crossfade-slide on presentation change and the entity pulses (1.0-1.05) only while GENERATING. NavHost fade/slide transitions already existed; slice 3 = staggered intra-screen entrances + shimmer next."
  ui_slice3_entrance: "UI slice 3 (2027-01-01, branch arena/a47e91c2-droidnux, PR #52): new XenoEntrance.kt adds xenoStaggeredEntrance(step) (soft rise/fade, per-step delay capped at 6 steps = 720ms max, zero-delay static under reduced motion) and xenoShimmer(active) (translucent sweep drawn ONLY while a value is genuinely pending; nothing drawn under reduced motion or when inactive). Applied to HomeScreen: header/telemetry/quick-actions/snapshot/storage/task sections stagger in; the System Snapshot section shimmers only while state.hardwareSnapshot == null ('Checking…'). 5 new Robolectric/Compose tests (XenoEntranceTest): stagger cap bounds, reduced-motion immediate visibility, full-motion render, shimmer pending->captured, shimmer-off under reduced motion. Emulator/physical-device visual verification pending; catalog counts unchanged (39/4/18/150 of 211)"
  selftest_verdict_calibration: "Device run st-5f3aa4ef verified (2026-12-30): llm_eval_battery 4/8 FAILED its old <5 threshold on model-limited BN factuals while generation/language health passed; locale_theme wrongly WARNed targetFps=0 (valid auto sentinel, DEFAULT_TARGET_FPS=0); capability_registry WARNed on the planned-optional local_hosting descriptor. Calibrated: battery FAIL only on health failures (gen error/empty/cancel, language script/quality), factual misses WARN with per-case detail; fps accepts 0=auto; registry warns only on required NOT_IMPLEMENTED. Same run: bench quick PASS 43s, battery 112s dominant, skips honest (owner tab open, unpinned user model, no rootfs). Also added: last Self-Test report persisted (diagnostics/selftest_report.json) and restored at startup so Command tile/Diagnostics survive restarts; auto-accel switch toned down; Command hero entity 176dp->120dp. branch arena/d5e66dc8-droidnux"
  pr52_ci_evidence: "PR #52 (commit a4b856b) CI executed green 2027-01-01: push run 53177640600 — Build/Test/Lint/APK PASS (14m15s; core 271/271, app 71/71 unit tests, 0 failures), Instrumentation emulator API 36 PASS (4m32s), GPU ggml-vulkan APK PASS (6m3s, spirv-val + Vulkan linkage); PR run 53177644002 PASS (GPU job skipped for pull_request, per workflow). First push attempt 53176625109 failed on a test-API compile error in XenoEntranceTest (fixed) and a transient GPU-job vkGetPhysicalDeviceFeatures2 link failure that did not reproduce on identical native inputs (re-run green; no native code was changed by this PR). PR #52 is OPEN awaiting owner merge authorization; not merged"
  emulator_job: "instrumentation-emulator job runs :app:connectedDebugAndroidTest on API 36 google_apis x86_64 (E2 evidence only); executed PASS 2026-12-29 (run 52632684384, after KVM boot fix 51e9e0c and smoke-test scroll fix f26035a); RemoteCredentialAndroidTest 3/3 passed on emulator — physical-device execution still pending"
  doc_fixes: "211-ID canonical count (F-DOC-01), CURRENT_STATE/BUILD_RELEASE_DIAGNOSTICS refreshed to 0.6.12-m5/Schema v5/INTERNET opt-in/20-step Self-Test (F-DOC-02)"
active_blockers:
  - "M1-SEC-06: encrypted-write/recovery source slice and three real Android instrumentation tests are implemented; PR #43 CI compilation is green; legacy plaintext requires explicit re-entry; real Android Keystore/GCM execution, device DataStore upgrade/corruption, canary export/backup, and physical-device execution remain pending (emulator execution passed 2026-12-29, run 52632684384 — E2 only)"
  - "Real JNI/NDK stress, physical-GPU correctness/thermal tests, API 29–35 device coverage, and production release signing remain open"
  - "Emulator instrumentation execution passed on API 36 (2026-12-29, run 52632684384 — E2 evidence only, not physical-device qualification); physical-device validation for the current patch remains pending"
  - "GPU-07 numerics/parity/fast-path speed and current device acceptance remain open"
  - "API 29–35 physical-device coverage remains open under QUAL-01/AND-06"
  - "Production release signing secrets remain unconfigured; unsigned release artifacts are not a signed release"
next_gate: "Instrumentation-emulator CI passes (E2, run 52632684384); obtain owner emulator/physical-device visual, gesture, large-font, reduced-motion, TalkBack and performance evidence for the merged Xeno slices before X7 acceptance; then execute RemoteCredentialAndroidTest.kt on a physical device and complete M1-SEC-06 Keystore/GCM and device DataStore legacy recovery, corruption, ciphertext-at-rest, canary export/backup, and native stress validation; do not mark AI-16 VERIFIED without required evidence. Then GPU-07-A (one-run fast tok/s + parity MATCH + coherence PASS)"
owner_device_pending: "The E28/0.6.12-m5 checklist is a pending device test plan, not a passed current device run; see docs/testing/evidence/0.6.12-m5-e28-2026-12-27/"
prompt_policy: "Existing product decision preserved: AssistantPrompt Policy.OPEN is the default; the agent broker gates actions, not the user's content. Security and permission invariants still apply."
security_invariants: "Offline-first operation; opt-in/disclosed networking; no hidden telemetry; no secrets in logs/exports/backups/unencrypted storage; no automatic permission escalation/root/SD-card access/reboot/reset/restart/destructive action; SAF for authorized external documents; preserved Android sandbox boundaries"
evidence_level: "PR #43 (merged): real Gradle/JUnit/Robolectric/lint/APK CI plus compiled instrumentation coverage (E1/E2). Xeno source at f07232d (merged via PR #44): real Gradle/JUnit/Robolectric/Compose CI, lint, APK and GPU evidence. PR #45 slice: emulator execution passed 2026-12-29 (run 52632684384, E2). Emulator/physical-device execution remains separate and is not inherited from historical runs"
current_design_evidence: "CURRENT STATIC PASS — 537 EN/BN keys per locale, zero duplicate/missing keys, zero placeholder multiset mismatches, git diff --check and repository hygiene. One Bengali placeholder sequence is reordered with identical argument mapping. SOURCE CI PASS at 4e6a76b — push run 52352706117 and PR run 52352712058; device evidence remains pending"
extraterrestrial_design_track: "Owner-selected x3_x7_owner: X0 audit and X1 architecture complete; X2 prototype complete; X3 assistant, X4 subsystems and X5 interaction/motion source slices IN_PROGRESS (merged via PR #44); X6 verification IN_PROGRESS; X7 final acceptance PENDING. Separate from historical M0–M8 execution/terminal milestones"
extraterrestrial_design_artifacts:
  architecture: "docs/architecture/EXTRATERRESTRIAL_UI_UX.md"
  prototype: "docs/design/extraterrestrial-command-center-prototype.html"
extraterrestrial_design_evidence: "2026-12-27 static HTML/SVG validation, 88 EN/BN text pairs, 9 EN/BN ARIA pairs, node JavaScript syntax check, temporary JSDOM interaction smoke, git diff --check and repository hygiene passed. No real browser visual render, emulator, physical-device or performance claim for this design artifact; separate Android CI results are tracked below"
current_pr_44_ci_evidence:
  pr: "44"
  merged: "2026-12-29 as merge commit 6df6e8ca992f4f2c9c2b5458912bc8eed3414fb1 (head f07232d); final-head CI: main run 52355248159 PASS (11m15s), GPU run 52355240579 PASS (5m34s); device/X7 acceptance pending"
  current_source: "4e6a76b188d44b5a7703db09d9234f86491483af — source CI evidence; documentation-only reconciliation may advance the branch head"
  current_push_run: "52352706117 — SUCCESS; main job 161924198355 (10m56s); GPU job 161924198014 (7m21s)"
  current_pull_request_run: "52352712058 — SUCCESS; main job 161924217839 (11m2s); GPU job skipped for pull_request"
  current_compile_tests_lint_apk_gpu: "PASS at 4e6a76b — repository hygiene, host PTY/CPU/SPIR-V checks, core/app unit and Robolectric/Compose tests, Android lint, instrumentation compilation, debug/release APK, 16 KiB alignment, provenance and artifact uploads; exact numeric test/lint counts and APK hashes were not readable because log/artifact downloads returned EOF"
  historical_source_commit: "941ca8e47199d9dbed4115926779cc8e3beb92b7"
  historical_pull_request_run: "52325503804 — SUCCESS (523 strings/locale)"
  historical_push_run: "52325492217 — SUCCESS, main CPU and GPU jobs (523 strings/locale)"
  historical_results: "core 270/270; app 62/62; lint 0 errors/91 warnings; instrumentation compilation; debug/release APK; 16 KiB alignment; provenance and GPU checks"
  failed_current_attempts: "920fa13 failed compileDebugUnitTestKotlin on assertCountEquals; c009539 compiled but failed the Quick Actions initial-viewport assertion; source commit `4e6a76b` uses direct semantics count, scroll-aware navigation visibility checks, and the gesture/initializer correction"
  device_execution: "PENDING — no emulator or physical-device execution or X7 acceptance claimed"
  artifact_provenance: "Current APK validation and SHA-256 provenance steps passed; exact current hashes were not readable because artifact download returned EOF. Historical hashes remain in docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md"
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **211 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 39** — historical scoped CI/device evidence; includes `GPU-04` only for its recorded historical GPU build/runtime + E6 device scope.
- **`IN_PROGRESS`: 4** — `AND-06`, `QUAL-01`, `GPU-07`, `AI-16` (M1-SEC-06 source remediation + real-device instrumentation coverage; execution pending).
- **`IMPLEMENTED_UNVERIFIED`: 19** — `GPU-03` (persistent Vulkan pool, slice A), `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, `BENCH-01..12`.
- **`NOT_STARTED`: 149** — includes `AI-06`, `AI-07`, `AI-08`; only unavailable typed media descriptors exist.

## Authoritative Entry Points

- 2026-12-29 master engineering audit + first implementation slice: [`docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md`](docs/research/MASTER_ENGINEERING_AUDIT_2026-12-29.md)
- Documentation graph & mandatory update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Current transformation roadmap + labelled legacy plan: [`docs/ROADMAP.md`](docs/ROADMAP.md)
- Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Transformation report: [`docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md`](docs/research/M0_MASTER_SPEC_TRANSFORMATION_REPORT_2026-12-27.md)
- Design system: [`docs/architecture/DROIDNUX_DESIGN_SYSTEM.md`](docs/architecture/DROIDNUX_DESIGN_SYSTEM.md)
- Extraterrestrial X0–X7 design audit/architecture/roadmap: [`docs/architecture/EXTRATERRESTRIAL_UI_UX.md`](docs/architecture/EXTRATERRESTRIAL_UI_UX.md)
- X2 self-contained Command Center design prototype: [`docs/design/extraterrestrial-command-center-prototype.html`](docs/design/extraterrestrial-command-center-prototype.html)
- Assistant, navigation, voice and sound contracts: [`docs/architecture/ASSISTANT_EXPERIENCE.md`](docs/architecture/ASSISTANT_EXPERIENCE.md)
- Refreshed security/reliability audit: [`docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md`](docs/research/M0_SECURITY_RELIABILITY_AUDIT_2026-12-27.md)
- Consolidated evidence & current host results: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md)
- Raw archive index: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Historical full-repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
