# DroidNux Progress Tracker

Human-maintained live ledger of milestone, feature, audit, and build progress. Canonical IDs live in [`FEATURE_CATALOG.md`](FEATURE_CATALOG.md), step-by-step plans in [`ROADMAP.md`](ROADMAP.md), and build/device proof in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).

## Current State (`2027-01-01`)

- **Branch:** `arena/a47e91c2-droidnux`; **session base:** `2193ba5` (`main`, PRs #45–#51 all merged). **Documentation-stale audit (2027-01-01):** `CURRENT_STATE.md`, `ROADMAP.md` and this file's previous header still described PR #45 as current although main had advanced through PR #46 (F-SEC-05 permission trim), #47 (Self-Test 20→25), #48 (25→38), #49 (UI motion slice 1), #50 (verdict calibration + report persistence), #51 (UI slice 2, `2193ba5`). This slice reconciles those documents and adds UI slice 3. No earlier merged claim was invalidated; the stale references are corrected here.
- **Baseline version:** `0.6.12-m5`, `versionCode = 31`. Owner device run `st-9cf67b93` (build `7c54b5f`) verified the calibrated 39-step Self-Test: pass=36 warn=1 fail=0 skip=2, no app-health failures. Current branch (PR #52) adds **UI slice 3 — staggered intra-screen entrances + pending-state shimmer** (`XenoEntrance.kt`, HomeScreen application, 5 Robolectric/Compose tests) plus this documentation reconciliation. No new release, version bump, or feature promotion.
- **Current selected scope:** master-audit roadmap — **P0 M1 runtime/device validation** (emulator CI ✅ run 52632684384 → physical device → canary drills), then GPU-07-A device acceptance. Owner-selected `x3_x7_owner` X3–X6 source merged via PR #44 and extended by UI slices 1–3; X7 owner-device acceptance **PENDING**. No specific M3–M8 transformation milestone is selected yet.
- **Canonical catalog:** **211 unique IDs, 0 duplicates** in [`FEATURE_CATALOG.md`](FEATURE_CATALOG.md).

| Status | Count | Current meaning |
|---|---:|---|
| `VERIFIED` | **39** | Historical, explicitly scoped CI/device evidence only; not current-patch qualification. |
| `IN_PROGRESS` | **4** | `AND-06`, `QUAL-01`, `GPU-07`, `AI-16` (M1-SEC-06 source remediation + real-device instrumentation compiled; execution pending). |
| `IMPLEMENTED_UNVERIFIED` | **19** | `GPU-03` (persistent Vulkan pool, slice A), `NPU-01`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, `BENCH-01..12`. |
| `NOT_STARTED` | **149** | Includes contract-only `AI-06`, `AI-07`, `AI-08`; no working media pipeline is claimed. |
| **Total** | **211** | **39 + 4 + 19 + 149 = 211.** |

`GPU-04` is normalized from `VERIFIED (device)` to `VERIFIED` with its historical E6 device scope stated explicitly. `AI-06/07/08` were downgraded to `NOT_STARTED` because source inspection found only unavailable typed descriptors. `AI-16` moved to `IN_PROGRESS` for the active M1-SEC-06 source slice; no feature was promoted to `VERIFIED`.

### Extraterrestrial X0–X7 Owner-Authorized Increment (`2026-12-27`)

- **X0 audit / X1 architecture:** [EXTRATERRESTRIAL_UI_UX.md](architecture/EXTRATERRESTRIAL_UI_UX.md) records the proposed application-wide design track and real-state/rendering constraints. These remain design artifacts, not standalone Android implementation evidence.
- **X2 prototype:** [extraterrestrial-command-center-prototype.html](design/extraterrestrial-command-center-prototype.html) is a complete design artifact. Static HTML/SVG, 88 EN/BN text pairs, 9 ARIA pairs, JavaScript syntax and temporary JSDOM interaction checks passed; no real browser render, Android build, emulator, physical-device or performance claim is made.
- **X3 assistant / X4 subsystems / X5 interaction and motion:** **IN_PROGRESS**. PR #44 contains incremental Compose source integrations under owner-selected `x3_x7_owner`, using real `MainUiState` and preserving existing callbacks/routes. Source CI passed at `4e6a76b`; screen, gesture, accessibility and device verification remain pending.
- **X6 verification:** **IN_PROGRESS**. Static/hygiene checks and source Gradle/Compose/lint/APK/GPU CI passed at `4e6a76b`; named emulator/physical-device evidence and visual/performance captures remain pending.
- **X7 final acceptance:** **PENDING / NOT_STARTED**. Owner device testing follows the successful source CI at `4e6a76b`. PR #44 remains open and no feature-catalog status changes are made by this overlay.

### Transformation Milestone Ledger

| Milestone | Status | Done | Not done / exit gate |
|---|---|---|---|
| **M0 — Repository Audit** | **DONE — scoped audit record** | 2026-12-24 full-repository ledger + 2026-12-27 security/reliability refresh; 13 technical findings (including `M1-SEC-06`) plus `DOC-01` | Audit completion does not mean all findings are fixed; PR #43 CI is green, while device/runtime gates remain separate. |
| **M1 — Security & Reliability Remediation** | **IN_PROGRESS** | Source fixes/regression tests; encrypted credential write/recovery slice; real Gradle/lint/APK and CPU/GPU CI checks passed; **3 real Android credential instrumentation tests compiled in PR #43**; 2026-12-29 slice adds diagnostic capability/checklist redaction + canary test, merged-permission CI gate, and an **emulator execution job** (executed PASS 2026-12-29, run 52632684384 — `RemoteCredentialAndroidTest` 3/3 on API 36 emulator, E2 only; Self-Test extended 20 → 25 steps 2026-12-30: credential envelope, diagnostic export canary, real WorkManager enqueue, model pin verification, backup exclusion) | Emulator execution passed (E2, run 52632684384); execute on physical device next; real Android Keystore/GCM and device DataStore upgrade/corruption drills; canary export/backup; native stress. M1 is not complete. |
| **M2 — Design System (transformation)** | **IN_PROGRESS** | PR #44 original graphite/teal tokens, shared components, responsive Command Center, real-state assistant core, shared subsystem headers, captured-value system snapshot, EN/BN resources and tests — **merged 2026-12-29 (`6df6e8c`, head `f07232d`, CI green)**; historical CI at `941ca8e`, incremental Xeno X3–X6 source CI at `4e6a76b` | Emulator/physical-device responsive, gesture, large-font, reduced-motion and TalkBack checks; X7 acceptance pending; remaining application-wide capabilities and voice/audio implementation are not complete |
| **M3–M8 — Broader Transformation** | **NOT_STARTED / PENDING** | — | Full application-wide requirements remain open; no later milestone is rejected, completed or inferred from the design slice. |

### Current M1 Finding Disposition

| Finding | Source work done | Still not done / evidence boundary |
|---|---|---|
| `SEC-01` private prompt/token diagnostics | Native payload fields removed; restored-log sanitizer regression present; PR #43 CI built the native APKs; **2026-12-29: capability title/detail/limitations and checklist `autoEvidence` redacted in both export builders (previously `capabilities.json` raw) + `canaryCredentialsNeverReachAnyExportSurface` regression test** | Canary regression test executed in CI (run 52632684384); canary diagnostics export on physical device still pending |
| `SEC-02` DataStore backup exclusion | Allowlist-only backup/extraction XML; static XML and Robolectric backup-rule regression passed in PR #42 app **49/49** (historical); PR #43 unit-test task passed | Actual cloud-backup/device-transfer canary test pending; `M1-SEC-06` encrypted-credential source remediation is separately `IN_PROGRESS` |
| `REL-01` native handle lifetime | Lock across native use; reentrant/concurrent guards | PR #43 CI built the NDK; historical JNI-stub harness only; real JNI/Android stress pending |
| `SEC-03` key-ring migration/rotation/recovery | Fail-closed ring policy, migration guards, explicit recovery, checked writes | PR #42 exact core **270/270** and app/Robolectric **49/49** results plus temporary encrypted DataStore harness passed; PR #43 unit-test tasks passed; real Android/device 401/429 drills pending |
| `SEC-04` model-store integrity | 20 unique SHA-256 pins; corrupt-registry refusal; strict custom hashes | Independent pin provenance, real download/mismatch/quota UI tests pending |
| `REL-02` Vulkan cleanup | Uncertain completion retains objects/library | PR #43 CI built the Android NDK/APK and ran Khronos `spirv-val`; real driver fault injection and physical-GPU tests pending |
| `REL-03` malformed remote responses | Strict codecs; empty/malformed streams fail; query/model-fetch hardening; OkHttp call cancellation | PR #42 exact app/Robolectric **49/49** result and HTTP **11/11** host pass; PR #43 unit-test task passed; real provider/Android/device tests pending |
| `REL-04` Bionic output/wait errors | Replay tail, honest failures, cancellation cleanup | Bionic **1/1** host pass; real JNI/Android process tests pending |
| `REL-05` supervisor reservation/spawn race | Reservation through spawn, lifecycle epoch, cancellation cleanup | PR #42 exact core **270/270**; PR #43 core unit-test task passed; device stress pending |
| `SEC-05` workspace metadata deletion | Protected metadata tree enforced by manager and UI | PR #42 exact core **270/270**; PR #43 core unit-test task passed; UI/SAF device coverage pending |
| `PTY-01` JNI spawn allocation failure | Cleanup kills/reaps child on allocation/region failure | Historical C11 syntax/host checks and PR #43 Android NDK build passed; JNI fault injection/device test pending |
| `CI-01` validation strength | Removed warning-only SPIR-V step; GPU job requires validator; **2026-12-29: merged-APK permission denylist hard-fails CI (F-SEC-05) and `instrumentation-emulator` job executes `:app:connectedDebugAndroidTest` on API 36** | PR #43 push/PR CI passed required `spirv-val`, unit tests, lint, instrumentation compilation and APK checks; emulator execution executed PASS (run 52632684384, E2); device execution remains pending; **F-SEC-05 trim: BOOT_COMPLETED + bare FOREGROUND_SERVICE removed at source and asserted absent (CI denylist + Self-Test step 13 + emulator enqueue proof)** |
| `DOC-01` stale/historical claims | **DONE:** documentation-first reconciliation; catalog counts/links/whitespace, XML/string parity, archive index, and hygiene checks passed | Repeat lockstep checks after every later slice; no runtime claim |
| **`M1-SEC-06` remote credential storage** | **SOURCE SLICE DONE:** versioned Android Keystore AES/GCM envelope; synchronized first-use key creation and non-secret-alias refusal; encrypted legacy/ring writes; strict legacy/unknown snapshots; explicit replacement; blank-recovery safeguards; fake-cipher ciphertext-at-rest/recovery harness; Robolectric credential tests, PR #42 CI, and PR #43 real-device instrumentation compilation passed | **IN_PROGRESS / RUNTIME PENDING:** legacy plaintext is not auto-migrated and requires explicit re-entry; real Android Keystore/GCM/device DataStore execution, canary log/export/backup, emulator and physical-device execution remain open; the three new androidTest cases are compiled but not executed; maps to `SEC-02`/`AI-16`/`NET-05` |

### Current M2 / Xeno X3–X6 Slice — CI Evidence / Pending Gates

- **Source slices present:** centralized tokens/theme, shared components, responsive Command Center, real-state spatial assistant entity/core, compact AI presence, incremental subsystem integrations, a `SystemSnapshotCard` backed by captured `MainUiState`/`DeviceProfile`/`HardwareCapabilitySnapshot` values with explicit checking/unavailable states and no inferred GPU compute, operation/telemetry components, reduced-motion policy, EN/BN strings and state/Compose tests. No voice, tool, sensor or telemetry state is fabricated.
- **Current static checks passed:** EN/BN XML parsing (**537 strings per locale**), zero duplicate/missing keys, zero placeholder multiset mismatches, `git diff --check`, and `scripts/verify_repo_hygiene.sh`. `home_workspace_usage` has one Bengali placeholder-sequence difference (`%2$s/%1$s/%3$d` versus `%1$s/%2$s/%3$d`) with the same argument mapping; it is not a missing/duplicated placeholder.
- **Historical PR #44 CI at `941ca8e` passed:** pull-request main job [`161830836238`](https://github.com/soobujmiah/droidnux/actions/runs/52325503804/job/161830836238) (`52325503804`, 10m58s) and push main job [`161830796323`](https://github.com/soobujmiah/droidnux/actions/runs/52325492217/job/161830796323) (`52325492217`, 13m35s); push GPU job [`161830796827`](https://github.com/soobujmiah/droidnux/actions/runs/52325492217/job/161830796827) passed in 5m2s. Exact results: core **270/270**, app/Robolectric/Compose **62/62**, lint **0 errors / 91 warnings**, instrumentation-test compilation, debug/release APK, 16 KiB alignment, provenance and GPU APK/Vulkan checks. That source had **523 strings per locale** and is separate from the `4e6a76b` Xeno source CI and pending device evidence.
- **Validation history and current source CI:** `920fa13` failed unit-test Kotlin compilation on the missing `assertCountEquals` import; `c009539` replaced that collection assertion with a direct semantics-node count, then failed the `Quick Actions` initial-viewport assertion after the taller Command Center was introduced. Source commit `4e6a76b` uses scroll-aware visibility checks, removes pointer consumption, and fixes the angle-conversion initializer. Push run `52352706117` and PR run `52352712058` passed; exact numeric test/lint counts and APK hashes were not readable because log/artifact downloads returned `EOF`. Device evidence remains pending.
- **Not yet evidenced:** emulator/physical-device visual checks, large-font, reduced-motion, TalkBack, gestures and performance; remaining application-wide subsystem/capability and real voice/audio work. X3–X6 remain `IN_PROGRESS`, X7 remains `PENDING`; no catalog status promotion or device qualification is claimed.

### GPU-03 Slice A — Persistent Vulkan Compute Context (PR #53, `2027-01-01`)

- **Code:** `runtime_vulkan.c` rewritten around a process-wide, mutex-serialized persistent context: loader/instance/device/queue/command-pool cached for the process lifetime; pipeline cache keyed by FNV-1a-64 over SPIR-V (approx-LRU, max 4, Vulkan-independent core `vk_pool_core.h` host-tested in CI with `-Werror`); persistently-mapped grow-only host-visible buffer pair (per-dispatch `memcpy` upload/download); per-call descriptor pool/set, command buffer and fence only.
- **Honesty preserved:** the exec error-code family is byte-identical to the pre-pool implementation, so `RuntimeBroker` CPU fallback and `UNSUPPORTED` reporting are unchanged. Poisoning destroys the context only after a confirmed device-idle drain (next dispatch rebuilds transparently); unconfirmed GPU completion quarantines the context (never reused, never destroyed), exactly the old deliberate-retain policy.
- **Drill API + tests:** `dn_vulkan_context_reset()` / `NativeRuntimeBridge.resetVulkanContext()`; new host unit test `test_vk_pool_core.c` (3 cases) in CI; new emulator instrumentation `VulkanPersistentContextAndroidTest` — 33-dispatch soak with varied sizes (incl. buffer-pool growth 4 KiB→512 KiB and capacity reuse), reset→rebuild drill, post-reset probe; honest `assumeTrue` skip where no Vulkan compute device exists.
- **Catalog:** `GPU-03` `NOT_STARTED` → `IMPLEMENTED_UNVERIFIED`; counts **39/4/19/149 of 211**.
- **Not claimed:** GPU timestamps, the 4 MiB cap raise, reference-device throughput vs the old per-dispatch baseline, and any `VERIFIED` promotion — emulator soak is E2 evidence, not device acceptance.

### PR #42 CI Evidence (merged; source commit `445c4f6`)

Both runs below executed source commit `445c4f665c1aa444066c721cfd82ebe36953f1ff`; the documentation-only reconciliation does not change that evidence scope.

| Check | Exact result | Evidence boundary |
|---|---|---|
| PR #42 main CI run [`52256698892`](https://github.com/soobujmiah/droidnux/actions/runs/52256698892) | **SUCCESS** — unit tests, Robolectric, lint, instrumentation compilation, debug/release APKs, 16 KiB alignment and packaging | Real GitHub Actions/Gradle result; no emulator or physical-device execution |
| Push CI run [`52256692849`](https://github.com/soobujmiah/droidnux/actions/runs/52256692849) | **SUCCESS** — main CPU job and GPU job | GPU job required Khronos `spirv-val` and verified Vulkan linkage; no physical-GPU claim |
| Core JVM | **270/270 passed, 0 failed, 0 skipped** | Real Gradle/JUnit; supplemental temporary host runner is no longer the only core evidence |
| App JVM/Robolectric | **49/49 passed, 0 failed, 0 skipped** | Includes real AndroidX DataStore/Robolectric credential and backup-rule regressions with the fake cipher; not real Android Keystore |
| Android lint | **0 errors, 89 warnings** | Debug lint passed; warnings remain documented by CI |
| APK artifacts | Debug **61,401,259 B**; unsigned release **20,537,807 B** | Release is unsigned/not installable; no production signing claim |

### Historical PR #43 CI Evidence (Merged)

Both runs below executed source commit `5ea5abc237c5331227dd694234ae00424d7e47aa`; the documentation-only follow-up does not change that source evidence scope.

| Check | Exact result | Evidence boundary |
|---|---|---|
| PR #43 pull request run [`52262245205`](https://github.com/soobujmiah/droidnux/actions/runs/52262245205) | **SUCCESS** — unit tests, lint, instrumentation compilation, debug/release APK tasks | Real GitHub Actions/Gradle result; no emulator or physical-device execution |
| PR #43 push run [`52262236214`](https://github.com/soobujmiah/droidnux/actions/runs/52262236214) | **SUCCESS** — main CPU and GPU jobs | Required Khronos `spirv-val` and Vulkan linkage passed; no physical-GPU claim |
| Real Android credential instrumentation | `RemoteCredentialAndroidTest.kt`: **3 tests compiled; device execution pending** | Production cipher/DataStore test sources compiled; no real Keystore/device runtime claim |

### Supplemental Host Evidence (Not Android Qualification)

| Check | Exact result | Limitation |
|---|---|---|
| Core main/test compilation + host runner | **270/270 passed, 0 failed across 37 classes** | Temporary JUnit-compatible runner/source-built dependencies; not Gradle or real JUnit |
| Remote credential cipher host compile | **RC=0** | Temporary Android API stubs; real Android Keystore/GCM was not executed |
| Credential storage host-stub tests | **4/4 passed** | Production test sources compiled and ran with temporary Android/Robolectric/DataStore stubs; not real Robolectric or Keystore |
| Keystore capability probe host compile | **RC=0** | Temporary Android API stubs; provider availability is not runtime qualification |
| Temporary encrypted DataStore harness | **PASSED** | Fake cipher + AndroidX-compatible in-memory stubs; covers ciphertext-at-rest, round-trip, legacy/corrupt recovery, blank-preservation, cipher failure, and silent no-op; not real Keystore/DataStore/Robolectric |
| Focused ViewModel compile | **RC=0, warnings only** | Temporary Android/app stubs; not a full app build |
| Remote HTTP loopback tests | **11/11 passed** | Host loopback; not real provider/device networking |
| Bionic cancellation regression | **1/1 passed** | Temporary descriptor stub; not real JNI/Android |
| Baseline CI | Historical run `52161132595` green with **42 JVM tests** | Baseline commit only; not evidence for PR #43 |

### Ordered Next-Step Queue

1. **DONE — documentation-first reconciliation:** this report, transformation report, roadmap, full catalog, current-state snapshot, README, documentation map, and evidence digest are synchronized with explicit done/not-done status.
2. **DONE — `M1-SEC-06` source slice, PR #43 CI, and real-device test coverage:** encrypted legacy/ring writes, explicit legacy recovery, blank-recovery safeguards, host ciphertext-at-rest tests, real Gradle/Robolectric tests, lint, CPU/GPU APK checks, and **3 compiled androidTest cases** are present. **NOT DONE:** emulator/physical-device execution and real Android Keystore/GCM/device DataStore qualification.
3. **DONE — owner scope selection for `x3_x7_owner`:** X0–X2 remain design artifacts; incremental X3–X6 implementation is authorized using real `MainUiState`, without fabricating voice, tool, sensor or telemetry state. Do not treat static/JSDOM checks as visual device acceptance.
4. **IN PROGRESS — X3–X6 source and X6 verification:** source CI passed at `4e6a76b`; obtain emulator/physical-device visual, gesture, large-font, reduced-motion, TalkBack and performance evidence. Complete X7 only through owner review of actual evidence; voice/audio, tool, sensor and invented telemetry states remain unimplemented.
5. **AFTER THE DESIGN GATE — M1 device/runtime validation:** execute `RemoteCredentialAndroidTest.kt` on an emulator/physical device, then run real Android Keystore/GCM and device DataStore legacy upgrade/corruption/recovery drills, canary export/backup, physical-device tests, and native stress. Preserve the distinction between CI/Robolectric evidence and device evidence.
6. **PENDING — transformation M3–M8 and remaining application-wide requirements:** continue as authorized implementation slices; they are unfinished, not rejected or implied complete by M2.

## Historical Release Ledger (`2026-12-25` onward; superseded for current status)

> Everything below this line is a historical release/audit appendix. Headings such as “this PR” refer to those old releases, not the current branch. Current status and the executable queue are only the sections above.

- **`0.5.7-m4` (this increment, E6 fixes):** the first complete Standard suite on the device measured **17.79 tok/s on `llama.cpp-vulkan`** (CPU baseline 2.45 tok/s → 7.3×) with 724 ms TTFT and `gpuWarmupMs=11344`, and the checklist auto-passed 7 checks. The same export showed a **garbled Bangla answer even at greedy sampling**, a `stability_ok=false` derived from a quality failure, and a prompt that told the model GPU offload did not exist. `0.5.7-m4` adds a GPU-vs-CPU **coherence A/B** (word-likeness guard, CPU reference reload, session switched to CPU when the GPU text is noise), honest `stability_ok`, capability-aware prompts, build-aware capability prose, µs latency formatting and a two-source benchmark summary. E6 evidence: [`testing/evidence/0.5.6-m4-device-2026-12-25/`](testing/evidence/0.5.6-m4-device-2026-12-25/README.md).
- **`0.5.6-m4` (GPU-04 hardening after owner run E5):** RAM-gated GPU offload (`2 × GGUF + 1024 MB`, reproduces the 3B crash and the 0.5B success on the same 4191 MB free RAM), a 1-token Vulkan smoke decode + `gpuWarmupMs` inside the model load (shaderc compiled ggml's shaders on first use — the first GPU embedding call cost **14.3 s**), honest `READY_GPU_LOADED` + `llm_backend`/`gpu_latch_state` export fields, and machine-evidence auto-pass for the qualification checklist (`pass=0 pending=16` while the same export proved GPU compute). E5 evidence: [`testing/evidence/0.5.5-m4-device-2026-12-25/`](testing/evidence/0.5.5-m4-device-2026-12-25/README.md).
- **`main` HEAD (merged baseline):** `41c06ed` (**PR #19 merged `2026-12-25T13:30:08Z`** — `0.5.5-m4`, `versionCode = 14`; previous merges `20f5eb6` = PR #17 / `0.5.4-m4`, `cf10a81` = PR #18 / docs, `088cc2e` = PR #15 / `0.5.3-m4`).
- **`0.5.5-m4` merged (`versionCode = 14`, GPU-04):** PR #19 → `main` `41c06ed`; branch CI [`51791009610`](https://github.com/soobujmiah/droidnux/actions/runs/51791009610) green on **both** jobs — `build-and-verify` (unit tests `core 133 / app 27` 0 failures, Khronos `spirv-val` PASS, Lint errors **0**, `versionName = 0.5.5-m4-debug`, debug APK `21,377,574 B` = artifact `17851461126`, unsigned release `8,118,063 B` = `17850812456`) and the new **`gpu-offload-apk`** job (artifact **`droidnux-gpu-debug-apk` `17851027647`, `23,271,918 B`**) whose verification step passed with `lib/arm64-v8a/libdroidnux_llama.so=24,604,488 B align=0x4000 vulkan=linked markers=ggml_vk_,ggml_vulkan,glslang` — i.e. `ggml-vulkan` + `shaderc`/`glslang`/`SPIRV-Tools` are really inside the shipped `.so`, and no `libvulkan.so` is packaged.
- **`0.5.5-m4` scope:** `-DDROIDNUX_GPU_OFFLOAD=ON` build path (NDK `libvulkan.so` stub + sha256-pinned Vulkan-Headers `1.3.296` for `vulkan.hpp`, which the NDK does not ship), `n_gpu_layers` plumbed through JNI, `GpuOffloadPolicy` + crash latch + explicit opt-in, and the benchmark/chat/self-test backend labels taken from the native handle (`llama.cpp-vulkan` vs `llama.cpp-cpu`). CPU-only artifacts remain the default — the GPU APK is a separate, arm64-only artifact.
- **`0.5.3-m4` merged:** PR #15 → `main` `088cc2e` (`versionCode = 12`, `versionName = 0.5.3-m4-debug`); branch CI [`51756441388`](https://github.com/soobujmiah/droidnux/actions/runs/51756441388) green and post-merge `main` CI [`51758382598`](https://github.com/soobujmiah/droidnux/actions/runs/51758382598) green — Khronos `spirv-val` PASS, host C11 (incl. new `test_vk_dispatch`), unit tests `core 117 / app 24` with 0 failures, Lint errors 0. Artifacts: debug APK `17839265021`, unsigned release `17838573239`, reports `17838596710`.
- **`0.5.2-m4` merged & owner-tested:** PR #14 → `main` `4d4e962` (`versionCode = 11`); CI [`51741542837`](https://github.com/soobujmiah/droidnux/actions/runs/51741542837) green (`9m2s`), post-merge `main` CI [`51742743771`](https://github.com/soobujmiah/droidnux/actions/runs/51742743771) green; on-device Self-Test `st-9af48da8` **`13/13 PASS`** (`2200 ms`) — [evidence](testing/evidence/0.5.2-m4-2026-12-26/README.md).
- **`0.5.4-m4` merged (`versionCode = 13`):** PR #17 → `main` `20f5eb6`; branch CI [`51767333873`](https://github.com/soobujmiah/droidnux/actions/runs/51767333873) and post-merge `main` CI [`51769263098`](https://github.com/soobujmiah/droidnux/actions/runs/51769263098) green — unit tests `core 123 / app 24` (0 failures), Khronos `spirv-val` PASS, Lint errors 0, `versionName = 0.5.4-m4-debug`. Artifacts: debug APK `17843000847`, unsigned release `17842492238`, reports `17842721607`.
- **`0.5.4-m4` scope: the expanded benchmark suite is now exported (Schema v5 `benchmarks` section + one summary line per case), and every `NOT_TESTED`/`UNAVAILABLE` case is logged with its reason — so an export answers "which GPU size verified / which case is not tested" without a follow-up question.
- **`0.5.3-m4` device acceptance (`2026-12-25T10:00:04Z`, build `da7b73f`):** extended suite **29 verified / 0 failed / 1 unsupported / 1 unavailable / 1 not tested** (39 cases, `69,195 ms`) versus `24/4/1/1/1` on `4d4e962`; Self-Test `st-d130a7fa` 13/13; GPU `VERIFY_COMPUTE` 20× with zero fallbacks — [evidence](testing/evidence/0.5.3-m4-device-2026-12-25/README.md).
- **`0.5.3-m4` (previous increment, `versionCode = 12`):** fixes the GPU defect found by reading the owner's second diagnostic export (the dispatcher treated elements as workgroups with `LocalSize = 1`, so every workload above 65535 elements was rejected as "limits insufficient" and fell back to the CPU), makes GPU benchmark rows report `UNSUPPORTED` with the backend's reason instead of an unexplained `FAILED`, and adds the `ai_answer_language_bangla` case so every benchmark run produces Bangla evidence for `QUAL-01` — [evidence](testing/evidence/0.5.3-m4-2026-12-23/README.md).
- **Historical branch (superseded):** `arena/c2858532-droidnux` — `0.5.5-m4` GPU-04 (`ggml-vulkan` build + guarded runtime) increment.
- **Historical catalog counts at that release (superseded; current catalog is 211 unique IDs):**
  - **`VERIFIED`: `38`** (11 M1 + 7 M2 + 7 M3 + 13 M4)
  - **`IN_PROGRESS`: `3`** (`AND-06`, `QUAL-01`, `GPU-04` — build/runtime landed `0.5.5-m4`, device speed/thermal pending)
  - **`IMPLEMENTED_UNVERIFIED`: `16`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, `BENCH-01..12`)
  - **`NOT_STARTED`: `150`**
- **Reference device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`) · Android 16 (API 36), `arm64-v8a` · Adreno 825 (Vulkan `1.3.284`).

## Historical Legacy Milestone Tracker (not the current transformation overlay)

| Milestone | Status | Latest Evidence | Exit Gate |
|---|---|---|---|
| **M0 — Product & architecture baseline** | **COMPLETE** | 13 accepted ADRs, threat model, research register, `SYNC_NOT_REQUIRED` decision | Closed `2026-12-24` |
| **M1 — Native platform foundation** | **COMPLETE** (API 36) | PR #2 `d8a17d1` / CI `51451434249`; `11/11 VERIFIED` on `25053RT47C` | Owner accepted `2026-12-24`; API 29–35 open under `QUAL-01` |
| **M2 — Independent execution & terminal** | **COMPLETE** (L0 Bionic) | PR #3 `e19cf6a` + `0.4.1-m4` CI `51640774732` (`TERM-01a..e` 5/5 PASS); `7/7 VERIFIED` (`LNX-01` = store/contract scope) | L1 distro spike (`ADR-0002`) scheduled in M6 |
| **M3 — Hardware runtime platform** | **7/8 `VERIFIED`** | PR #5 `15fdfd2` / CI `51550642406` + `0.4.1-m4` CI `51640774732` (`GPU-02` synthetic fallback drill PASS) | `NPU-01`/`02` require QNN/LiteRT SDK decision |
| **M4 — Local AI, hygiene & self-test** | **IN_PROGRESS** | PR #11 (`0.5.0-m4`) + PR #12 (`0.5.1-m4`, `st-c1ca782f` `13/13 PASS`) + PR #14 (`0.5.2-m4`) + **`0.5.3-m4`** (GPU kernel/dispatch correctness + honest GPU rows + automated Bangla evidence) | One Standard benchmark run on `0.5.3-m4` to accept the GPU rows and the Bangla case; disposition `AI-06..08` |
| **M4.x — Media & GPU compute runtimes** | **IN_PROGRESS** | `GPU-04` ggml-vulkan build + guarded runtime merged (`0.5.5-m4`, CI-verified backend linkage); device GPU tok/s pending. Design in [`HARDWARE_INTELLIGENCE_MATRIX.md`](hardware/HARDWARE_INTELLIGENCE_MATRIX.md) & [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) | `GPU-03/04`, `whisper.cpp v1.9.6`, `sd.cpp` CPU |
| **M5 — Automation, services & sensor rules** | `NOT_STARTED` | — | SQLite+FTS5, typed FGS, cron scheduler, sensors |
| **M6 — Linux distros, dev workspace & packages** | `NOT_STARTED` | [`M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md`](research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md) | `ADR-0002` device spike → multi-distro L1 |
| **M6.5 — Graphical desktop, floating UI & GUI automation** | `NOT_STARTED` | [`LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md) | Requires M6 L1 + ADR for `SYSTEM_ALERT_WINDOW` |
| **M7 — Online mode, hub, providers & hosting** | `NOT_STARTED` | — | Requires `NET-01` ADR flavor split |
| **M8 — Production hardening & release** | `NOT_STARTED` | — | API 29–36 matrix, thermal soak, signed RC |

## Historical Audit Findings Status (`AUD-01` – `AUD-10`; superseded by the current M1 table above)

Source: [`research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](research/FULL_REPOSITORY_AUDIT_2026-12-24.md).

| Audit ID | Severity | Finding | Status (`0.5.0-m4`, PR #11) |
|---|---|---|---|
| `AUD-01` | Medium | `AppContainer.kt` hardcoded `embeddings=LOCAL_HASH_128` | **FIXED IN CODE (pending CI + device)** — emits dynamic `LOCAL_HASH_128+LLAMA_CPP_NEURAL_{READY,AVAILABLE}` |
| `AUD-02` | Medium | Default `512 MiB` quota shared between `workspace/` and `models/` | **FIXED IN CODE (pending CI + device)** — separate `model_storage_quota_mb` (default `4096 MiB` / Auto) persisted in DataStore + UI picker |
| `AUD-03` | Medium | `GgufHeaderParser` only read 24-byte header (SD 1.5 GGUF hit `llama.cpp`) | **FIXED IN CODE (`AI-09`, pending CI + device)** — bounded 1 MiB GGUF v2/v3 KV parser (`general.architecture`, `general.name`, `GgufModelCategory`) + load guard |
| `AUD-04` | Low | `0.4.3-m4` mid-stream `Stop` cancel log not yet captured | **OPEN (device test)** — included in `0.5.0-m4` Self-Test step 10 |
| `AUD-05` | Low | `FEATURE_CATALOG.md` split across 6 tables + umbrella overlaps | **FIXED** — consolidated into **1 single canonical master table** (`195` unique IDs) with overlap map |
| `AUD-06` | Low | Stale `CapabilityModels.kt:247` `"placeholder"` comment & stale progress counts | **FIXED** — `CapabilityModels.kt` updated + all docs reconciled to `37/2/5/151` |
| `AUD-07` | Low | `SKB_KNOWLEDGE_SYNC.md` `NaN` typo, stale `PROJECT_CLASSIFICATION.yaml` & `operations/membership/droidnux.md` | **FIXED** — typo removed, API pins updated (`29`/`36`/`37.2`), membership doc reflects live CI pending owner reassessment |
| `AUD-08` | Medium | Missing `DEVICE_EVIDENCE_AND_TEST_REPORTS.md` & `DOCUMENTATION_MAP.md` | **FIXED** — both created and cross-linked across `README.md`, `AI_ASSISTANT.md`, `evidence/README.md` |
| `AUD-09` | High (open) | No production release signing secrets in CI | **OPEN (M8 / owner decision)** — CI uploads debug APK + unsigned R8 release APK |
| `AUD-10` | Medium (open) | API 29–35 physical-device coverage & `SM8735` QNN/LiteRT gap | **OPEN (`QUAL-01` / M4.x / M8)** |

## Historical Ordered Next-Step Queue (superseded; do not execute from this appendix)

1. **`0.5.7-m4` coherence + suite run (owner, one run)** — Schema v5 is already accepted by export E4, so the only open question is the GPU path. Install the `0.5.7-m4` GPU debug APK (arm64), import a **≤ 1 GB** GGUF (`llama-3.2-3b` needs 4860 MB free and is refused on CPU with a reason), load it, then run the **Standard** suite once — the new `ai_llm_backend_coherence` row answers whether the garbled answers come from the checkpoint or from ggml-vulkan, enable **Offload layers to GPU** in `AI → Models`, load the model (expect `backend=GPU(vulkan,gpuLayers=99)`), then one Standard run: `ai_llm_tokens_per_second` must be labelled `llama.cpp-vulkan` and beat the `2.45 tok/s` CPU baseline. If Adreno crashes, the relaunch must show `LATCHED` and stay on CPU — that is a successful latch test. Contract: [`architecture/GPU_LLM_VULKAN_OFFLOAD.md`](architecture/GPU_LLM_VULKAN_OFFLOAD.md) §4.
2. **`GPU-03` persistent pipeline / buffer pool (next code slice)** — `runtime_vulkan.c` still creates `VkInstance`/`VkDevice`/buffers/pipeline/fence on every dispatch, which is why `vec_transform_i32_4096` reports `0.66 MOps/s` (`12.45 ms`) despite the correct grid. Cache the context + pipeline and add GPU timestamp queries. Acceptance: same-workload GPU-vs-CPU row, repeated-dispatch soak, and a fallback drill proving a poisoned context still degrades to CPU.
3. **Bundled `shaderc` + vectorised kernels (`BENCH-01/02`, `GPU-04` path)** — FP16/FP32/INT8 and GEMM kernels currently report `UNSUPPORTED` with a reason; this slice replaces the precompiled-only kernel story and enables `ggml-vulkan` behind `GpuGuard`.
4. **M5 slice 5A (`CPU-04` SQLite + FTS5 benchmark/job history)** — the benchmark results are currently export-only; durable history with charts unblocks trend reporting across builds.
5. **`AI-06/07/08` disposition and `QUAL-01` API 29–35 matrix** — decide vision/OCR and speech disposition; close the API-level gap when hardware is available.

## `0.5.4-m4` scope (this PR)

| Area | Change | Evidence |
|---|---|---|
| Export schema | `DiagnosticSchema.CURRENT_SCHEMA_VERSION = 5`; new `benchmarks` section (suite version, preset, run timestamp, duration, all six status counts, thermal before/after, stability, scoring policy, limitations, up to 80 case rows + omitted count) | `DiagnosticBundleBuilderTest` (rows in summary + JSON, bounded, inconsistent counts rejected) |
| Case rows | `DiagnosticBenchmarkMapping` maps `ExtendedBenchmarkReport` → export rows (case id, status, backend, provider, workload, metric, value, median/p95/samples, correct/verified, fallback, reason, limitation, metadata) and renders one line per case in `summary.txt` | `DiagnosticBenchmarkMappingTest` (4 tests) |
| Attribution | every `FAILED`/`UNSUPPORTED`/`NOT_TESTED`/`UNAVAILABLE` case is logged with its reason at run end | ViewModel log filter widened |
| Schema guard | validator rejects mismatched status counts, mismatched row count, negative counts, blank preset/timestamp | `DiagnosticBundleBuilderTest` |
| Version | `versionCode = 13`, `versionName = 0.5.4-m4` | `app/build.gradle.kts` |

## `0.5.3-m4` scope (this PR)

| Area | Change | Evidence |
|---|---|---|
| Kernel | `scripts/generate_spirv_kernel.py` now declares `LocalSize = 64` (was `1`) and the asset is regenerated from it; CI validates the module with Khronos `spirv-val` and fails on drift from the generator | `test_vk_dispatch` scans the asset (`OpIMul=1`, `OpFMul=0`, `OpISub=0`) in CI |
| Dispatch | New `vk_dispatch.{c,h}`: grid = `ceil(elements / LocalSize)`, limited by the device's real `maxComputeWorkGroupCount`/`maxComputeWorkGroupSize`; error text now carries elements, LocalSize and both limits | `test_vk_dispatch` grid cases incl. the old `LocalSize = 1` rejection as a regression |
| Benchmark honesty | GPU cases preflight the dispatch; a rejection or CPU fallback becomes `UNSUPPORTED` + reason, new `gpu_supported_vector_cap` row, per-case `WARN` logs for every `FAILED`/`UNSUPPORTED` | `ExtendedBenchmarkSuiteTest` (GPU rejection, working GPU, cap row) |
| Bangla evidence | `ai_answer_language_bangla` runs `AssistantPrompt` + `AnswerQualityGuard` + one strict retry and records `expected_language`/`quality_ok`/`issues`/`retried`/excerpt | `ExtendedBenchmarkSuiteTest` (pass, fail, no-model cases) |
| Version | `versionCode = 12`, `versionName = 0.5.3-m4` | `app/build.gradle.kts` |

## `0.5.2-m4` scope (PR #13)

| Area | Change | Evidence |
|---|---|---|
| Answer path | Purpose prompt + language detection + Bangla sampling clamp + quality guard + single strict retry | `core/ai/AssistantPrompt.kt`, 21 unit tests |
| Benchmark core | `BenchmarkStatistics`, `BenchmarkModels`, `ExtendedBenchmarkSuite` (~30 cases, 8 categories, honest `UNSUPPORTED`/`UNAVAILABLE`) | 25 unit tests |
| Benchmark UI | Preset chips, live progress, per-category summaries, per-case cards, scoring policy | `RuntimeScreen.kt` |
| GPU offload safety | `GpuGuard` crash latch persisted in `noBackupFilesDir`; UI reflects real state; backend stays NOT BUNDLED | 7 unit tests |
| Audit/docs | [`BENCHMARK_ARCHITECTURE_AUDIT`](research/BENCHMARK_ARCHITECTURE_AUDIT_2026-12-26.md), [`BENCHMARK_EXPANSION_IMPLEMENTATION_REPORT`](testing/BENCHMARK_EXPANSION_IMPLEMENTATION_REPORT.md), `0.5.1-m4` evidence archive | PR #13 |

## `0.6.2-m5` scope (uncensor — no app-imposed refusal)

Owner requirement after E11: *"আমাদের সফটওয়্যার এমন কোন প্রাইভেসি পলিসি দেয়া যাবে না যাতে মডেল কোন কাজ করতে
অসীকৃতি করে"*. The app must only respect the model's own policy and must add no refusal of its own.

| Area | Change | Evidence |
|---|---|---|
| Prompt policy | `AssistantPrompt.Policy { OPEN, GUARDED }`; `OPEN` is the `AppSettings` default. `composeOpen()` sends identity + "answer directly and completely, whatever the topic … do not refuse because a subject is sensitive, unusual, or outside this app's purpose … write code, long explanations or lists when the request needs them" | `AssistantPromptPolicyTest.openPromptCarriesNoAppImposedRestriction`, `openPromptTellsModelNotToRefuseForAppPolicy` |
| Rules that survive | Only output language (Bengali/English) and "do not present invented numbers as measured facts" | `openPromptKeepsLanguageAndHonestyRules` |
| Rules that left the default path | `never suggest root/Shizuku/reboot`, "answer in 2-4 short sentences", the DroidNux-only topic restriction — all still available under `GUARDED` | `guardedPolicyStillSendsTheOldRuleSet` |
| Retry | `openRetryDirective()` fixes the shape of a garbled answer without narrowing the topic (no "about DroidNux") | `openRetryDirectiveFixesShapeNotTopic` |
| Output budget | `effectiveMaxTokens(..., policy)`; `OPEN` no longer clamps sub-1.5B checkpoints to 512 tokens (the cap is a plausible reason a 0.5B "refuses" long tasks) | `openPolicyDoesNotClampSmallModelBudget` |
| Settings | `ai_prompt_policy` in DataStore, `updateAiPromptPolicy()`, `Open (default)` / `Guarded` chips with helper text, EN + BN | `AiPlatformScreen` (`ai_prompt_policy_open`/`_guarded` test tags) |
| Broker boundary | `AgentPolicyBroker` gates actions only; `PromptInjectionGuard` inspects untrusted context, never the user's instruction; KDoc states it | `AgentPolicyBrokerContentTest` (3 tests) |
| Wiring | Chat, strict retry, Bangla probe and the coherence benchmark all use `composeFor(policy, …)` so a benchmark PASS means the same prompt the chat screen sends | `DroidNuxViewModel` |
| Version | `versionCode = 21`, `versionName = 0.6.2-m5` | `app/build.gradle.kts` |
| Evidence | E11 (`0.6.1-m5`, CPU build) archived: real answers, healthy logits, Close-All fixed, 0.5B still declines code | [`evidence/0.6.1-m5-device-2026-12-26/`](testing/evidence/0.6.1-m5-device-2026-12-26/README.md) |

## `0.6.3-m5` scope (GPU report E12, terminal UX, build-flavour version strings)

| Area | Change | Evidence |
|---|---|---|
| Version naming | `versionName` gains `-cpu` / `-gpu` from the same `droidnuxGpuOffload` flag that compiles ggml-vulkan, so an APK can never be reported against the wrong build | `app/build.gradle.kts` (`buildFlavorTag`, `appVersionBase`) |
| Shortcut bar | Extra keys first, utility chips last; the fixed `Esc`/`Tab` chips are gone (they duplicated the bar); `&` + symbol defaults restored; Keys dialog moved to the header; one source of truth for the default ids | `TerminalExtraKeys.DEFAULT_KEY_IDS`, `TerminalExtraKeysTest.defaultKeyRowHasNoDuplicatesAndKeepsShellSymbols` |
| Key-row clamp | `updateTerminalKeyLayout` clamped rows to `1..2` while the dialog offered three — choosing 3 rows silently became 2 | `DataStoreSettingsRepository` |
| Tabs | `renameSession` / `moveSession` in the supervisor, `⋮` menu per tab (Rename / Move left / Move right / Close), next free `Shell N` instead of `size + 1` | `ProcessSupervisorTest.supervisor_renamesAndReordersTabs` |
| GPU backend hygiene | GPU build frees the llama backend registry after unload and re-initialises it on the next load; CPU-only builds take no new path | `app/src/main/cpp/llama_jni.cpp` |
| Honest diagnostics | `Pipeline …` gains `nearUniform=yes(top1=…)` plus a warning when the first-token distribution is flat | same file |
| Evidence | E12 (GPU build, same commit as E11) archived: GPU babble plus a CPU-after-GPU babble, top-1 probability 0.0052 | [`evidence/0.6.1-m5-gpu-device-2026-12-26/`](testing/evidence/0.6.1-m5-gpu-device-2026-12-26/README.md) |

## Status Vocabulary & Update Rules

- `NOT_STARTED` · `IN_PROGRESS` · `IMPLEMENTED_UNVERIFIED` · `VERIFIED` · `BLOCKED` · `DEFERRED` · `OUT_OF_SCOPE`.
- CI pass proves **buildability only** — never device acceptance.
- Always update docs in lockstep via [`DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md).
- Never hand-edit generated `.repo/` state while SKB membership remains `SYNC_NOT_REQUIRED`.

## `0.6.12-m5` scope (E28 — owner E27 export follow-up)

Owner export E27 (`0.6.11-m5`, `bd266adc`, 2026-12-27T18:59Z) proved the E27 remote-save fix (Nara chat `ok=true` twice) and a passing GPU safe probe, but left five defects: graphics case NOT_TESTED, GPU still precision-safe-slow (0.47 tok/s vs CPU 7.8), the 1.5B Q4_K_M native GPU-load crash blocking all GPU via the global latch, terminal pressed keys with no visible state, and the in-app floating ticker pill. `0.6.12-m5` (code 31) addresses each and adds durable benchmark history:

| Area | Change | Evidence |
|---|---|---|
| GPU Graphics verified | Real OpenGL ES workload for `gpu_graphics_frame_time`: offscreen pbuffer, animated fullscreen quad, 120 frames (`glFinish` timing), readback checksum must change; VERIFIED with ms/frame + FPS or FAILED with the GL reason | `AndroidGlesGraphicsBenchmark`, `GraphicsFrameProbe` core contract, 2 new `ExtendedBenchmarkSuiteTest` cases |
| GPU max speed first | Fast Vulkan paths attempted on the first GPU load of a class (probe still guards; per-class `failed:` demotes to safe next process) instead of needing a prior-process safe PASS | VM load path; E28 export must show `tuningMode=fast` + tok/s |
| Per-model crash isolation | Previous-process IN_FLIGHT latch auto-recovers: that exact model gets a `crash:<file>` mark and loads on CPU thereafter, global latch clears, other models keep offloading; manual reset clears marks but keeps per-class verdicts | `AppContainer` crash lines, VM `refreshGpuOffloadState` recovery (once/process, never mid-load) |
| Thermal guard (AI) | Live thermal reads: SEVERE+ blocks local model load and generation, stops an in-flight answer cleanly (partial kept, "Stopped: too hot"); cool devices never throttled | `freshThermalLevel`/`thermalBlocksAi` in VM load + generate + stream paths |
| Terminal layout + press feedback | Default 2 rows in the owner arrangement (row 1 Esc Ctrl Alt Tab ↑ Home End ^C…; row 2 PgUp PgDn Ins ← ↓ →…, ↑ exactly above ↓); E24/E27 stored defaults migrate; tapped key flashes solid-primary ~0.7s + live pressed fill | `TerminalExtraKeys` E28 default + migration, `DEFAULT_KEY_ROW_COUNT = 2`, `TerminalKeysOrderAndZoomTest` |
| No ticker | Floating top pill removed; statuses are an inline dismissible Home card; benchmark/diagnostic/integrity completions post one silent LOW-importance shade notification (task notifications toggle) | `DroidNuxApp` banner deleted, `AndroidNotificationHelper.notifyTaskEvent` |
| Benchmark history (new) | Completed Extended runs persisted (newest 20, DataStore) and listed on Runtime with clear; first durable slice toward CPU-04 | `BenchmarkHistoryCodec` + tests, VM record/restore, Runtime section |
| Multi-chat polish | Session rows: title + preview + count/date + Current badge; rename (persisted) | `ChatSessionStore` titles, `ChatSessionsDialog` E28 rows |
| Self-Test completeness (2026-12-30) | 25 → 39 steps: capability registry, audit readback, log-store bounds, settings/locale, key-ring fail-closed snapshot, network gate, remote codecs (synthetic), prompt policy, rootfs provenance, diagnostics-persist parse, Model Store catalog, **local LLM battery** (EN/BN factual + arithmetic + language + decode tok/s on the real chat path, auto-loads first loadable GGUF), extended-bench quick with read-only LLM probes — load a model, run Self-Test once, copy the report; counts unchanged pending owner device run | `DroidNuxViewModel.runFullSelfTest`, `SelfTestCoverage`, `SelfTestCoverageTest` |
| UI motion slice 1 (2026-12-30) | Dynamic Self-Test step counts (EN/BN, no more stale 13/20), animated operation ribbon (crossfade/slide text, idle dim, pulse dot, reduced-motion aware), animated radial meters, spring press physics on home tiles | `HomeScreen`, `SettingsScreen`, `XenoTelemetry`, `CommonComponents`, strings EN/BN |
| Self-Test verdict calibration + report persistence (2026-12-30) | Battery FAIL→WARN for model-limited factual misses (health failures still FAIL), fps 0=auto accepted, planned-optional capabilities no longer WARN; last self-test report persisted/restored across restarts; switch tone-down + hero shrink (owner screenshot declutter). Device run st-5f3aa4ef: pass=33 warn=2 fail=1 skip=3 (battery 4/8, BN factuals model-limited) | `DroidNuxViewModel`, `AppDiagnosticsPersistence`, `AppContainer`, `AiPlatformScreen`, `CommandCenterHeader` |
| UI slice 2 reactive (2026-12-30) | Backdrop breathes while generating + thermal-warm tint/halo from real state; AssistantCore label/detail animated transitions + GENERATING entity pulse; reduced-motion respected everywhere. Device-verified calibration on st-9cf67b93 in same pass | `XenoCommandBackdrop`, `DroidNuxApp`, `AssistantCore` |
| Version | `versionCode = 31`, `versionName = 0.6.12-m5` (strings 464/464 EN/BN) | `app/build.gradle.kts` |
| Evidence | E27 owner export archived in the E28 evidence README with the E28 device test script | [`evidence/0.6.12-m5-e28-2026-12-27/`](testing/evidence/0.6.12-m5-e28-2026-12-27/README.md) |
