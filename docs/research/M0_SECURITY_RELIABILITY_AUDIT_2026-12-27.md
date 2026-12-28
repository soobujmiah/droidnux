# M0 Security and Reliability Audit — DroidNux

- **Assessment date:** 2026-12-27 (UTC)
- **Baseline:** `9ecfe29b73e880872200bb7994328fb8418e6485` on `main`
- **Working branch:** `arena/102a1969-droidnux`
- **Working-tree state:** M1 source, regression tests, real-device instrumentation coverage, and documentation are committed for **PR #43**. The original audit baseline was clean before this work; the current branch base is PR #42 merge commit `d5ae9df`.
- **Scope:** security/reliability findings and the active model-store remediation. This is an audit and source-remediation record, not a device qualification report.

## 1. Status definitions and bottom line

| Status | Meaning in this report |
|---|---|
| **CONFIRMED** | A check was executed in this session, or a previously recorded CI result is explicitly identified as historical. It is not a claim about the current PR #43 patch unless stated otherwise. |
| **SOURCE-CONFIRMED** | Direct source/data inspection establishes the finding or remediation. It does not mean the defect was reproduced on Android or a device. |
| **PENDING-RUNTIME** | Source/CI evidence may be present, but the specifically named emulator test, physical-device test, real Keystore/device DataStore drill, or native/fault injection is still required. |
| **UNVERIFIED** | Evidence is insufficient, an upstream source is unavailable, or a specific runtime claim has not been tested. |

**Bottom line:** the scoped M0 audit is delivered and M1 remediation is applied in source, but M1 is **not complete**. **M1-SEC-06** records the baseline plaintext credential finding; the current source slice adds a versioned Android Keystore AES/GCM envelope, encrypted legacy/ring writes, explicit legacy recovery, and blank-recovery safeguards. **PR #42 exact CI evidence remains historical:** core **270/270**, app/Robolectric **49/49**, lint **0 errors**, APK and GPU checks passed (runs `52256698892` and `52256692849`). **PR #43 CI is green** at source commit `5ea5abc` (runs `52262245205` and `52262236214`); its job API confirms unit tests, lint, instrumentation compilation, debug/release APK tasks, and GPU/SPIR-V checks. PR #43 also compiled **three real Android credential instrumentation tests**, but did not execute them on an emulator/device. Supplemental host/stub checks remain distinct. Real Android Keystore/GCM, device DataStore upgrade/corruption drills, canary log/export/backup checks, emulator instrumentation execution, physical-device validation, and native stress remain **PENDING-RUNTIME**.

## 2. Baseline and executed evidence

### Baseline identifiers

- App version at baseline: `0.6.12-m5`, versionCode `31`; minSdk 29, targetSdk 36, compileSdk 37.2.
- Toolchain declared by the project: Gradle 9.6.0, AGP 9.5.3, Kotlin 2.5.0.
- Historical GitHub run `52161132595` had both `Build, Test, Lint & Package APKs` and `GPU LLM offload APK` successful at commit `9ecfe29b73e880872200bb7994328fb8418e6485`. This is a **baseline** result, not a result for PR #43; current PR results are listed separately above.

### PR #42 CI evidence (merged; source commit `445c4f6`)

Both runs targeted source commit `445c4f665c1aa444066c721cfd82ebe36953f1ff`; this is historical evidence, not current device qualification.

| Run | Result | Scope / boundary |
|---|---|---|
| [`52256698892`](https://github.com/soobujmiah/droidnux/actions/runs/52256698892) (pull request) | **SUCCESS** | Real Gradle core **270/270**, app/Robolectric **49/49**, lint **0 errors**, instrumentation compilation, debug/release APKs, 16 KiB alignment and packaging; no emulator/device execution |
| [`52256692849`](https://github.com/soobujmiah/droidnux/actions/runs/52256692849) (push) | **SUCCESS** | Main CPU job and GPU job; required Khronos `spirv-val` and Vulkan linkage passed; no physical-GPU claim |

### Current PR #43 CI evidence

Both runs targeted source commit `5ea5abc237c5331227dd694234ae00424d7e47aa`; the documentation-only follow-up does not change that source evidence scope.

| Run | Result | Scope / boundary |
|---|---|---|
| [`52262245205`](https://github.com/soobujmiah/droidnux/actions/runs/52262245205) (pull request) | **SUCCESS** | Unit tests, lint, instrumentation compilation, and debug/release APK tasks passed; no emulator/device execution |
| [`52262236214`](https://github.com/soobujmiah/droidnux/actions/runs/52262236214) (push) | **SUCCESS** | Main CPU and GPU jobs passed; required Khronos `spirv-val` and Vulkan linkage passed; no physical-GPU claim |
| `RemoteCredentialAndroidTest.kt` | **3 tests compiled; device execution pending** | Production Keystore/DataStore test sources compiled in CI; no real Keystore/device runtime claim |

References to PR #42 in the findings below are historical evidence at `445c4f6`; the current PR #43 evidence is recorded above.

### Checks executed for this audit

| Check | Result |
|---|---|
| Historical host GCC C11 PTY core tests (`pty_core.c` + `test_pty_core.c`, `-Wall -Wextra -Werror`) | **HISTORICAL HOST PASS**: `ALL HOST PTY CORE TESTS PASSED`; not rerun after the latest ring edits. |
| Historical host GCC C11 CPU runtime kernel tests | **HISTORICAL HOST PASS**: `ALL HOST CPU RUNTIME KERNEL TESTS PASSED`; not rerun after the latest ring edits. |
| Historical host GCC C11 structural SPIR-V validator tests | **HISTORICAL HOST PASS**: `ALL HOST SPIR-V VALIDATOR TESTS PASSED`. This is not full Khronos validation or a current-source rerun. |
| Historical host GCC C11 Vulkan dispatch/kernel-shape tests | **HISTORICAL HOST PASS**: `vk_dispatch host test: OK (LocalSize=64, OpIMul=1, OpFMul=0, OpISub=0)`; not rerun after the latest ring edits. |
| Catalog static check | **CONFIRMED PASS**: 20 entries, 20 unique IDs, 20 unique pins; every pin is exactly 64 lowercase hexadecimal characters. |
| XML parsing and backup-rule checks | **CONFIRMED HOST PASS**: English/Bengali strings and both backup XML files parse; neither backup policy has a `datastore/` include rule; both include `workspace/metadata/`. |
| Historical JSONL privacy scan | **CONFIRMED PASS**: scanned `docs/testing/evidence/**/logs.jsonl`; zero entries contained legacy `prompt=`, `firstTokens=`, or `topLogits=` payloads. Markdown evidence still contains historical examples and is not treated as current diagnostic output. |
| Historical PR #42 Kotlin static delimiter scan | **CONFIRMED PASS**: 27 changed/new Kotlin files, zero delimiter errors. This is a lightweight scan, not Kotlin parsing or compilation; compiler checks are listed separately. |
| `git diff --check` | **CONFIRMED PASS** on the final working tree. |
| Fresh current-source core JVM compile/tests | **CONFIRMED HOST PASS**: core main and test compilation returned RC=0; **270/270 across 37 classes**, including repository-contract and plaintext-snapshot regressions. Used temporary JUnit-compatible assertions/runner and source-built dependencies; this is not a Gradle or real-JUnit run. |
| Remote credential cipher host compile | **CONFIRMED HOST COMPILE PASS**: production cipher source returned RC=0 with temporary Android API stubs. Real Android Keystore/GCM execution was not performed. |
| Credential storage host-stub tests | **CONFIRMED HOST STUB PASS**: `RemoteCredentialStorageTest` compiled and ran **4/4** with temporary Android/Robolectric/DataStore stubs. This is not a real Robolectric or Keystore run. |
| Keystore capability probe host compile | **CONFIRMED HOST COMPILE PASS**: the updated probe returned RC=0 with temporary Android API stubs; provider availability is not encryption/runtime qualification. |
| Focused ViewModel host type-check | **CONFIRMED HOST COMPILE PASS**: production `DroidNuxViewModel.kt` and its directly used app sources compiled RC=0 with temporary Android/AndroidX/app API stubs. This catches Kotlin/type errors only; it is not an Android SDK, Gradle, Robolectric, or device build. |
| Fresh current-source HTTP loopback tests | **CONFIRMED HOST PASS**: 11/11, including malformed/empty responses, credential-safe redirects, and cancellation during a blocking stream read. |
| Fresh current-source Bionic JVM regression | **CONFIRMED HOST PASS**: 1/1 cancellation-after-spawn cleanup with a fake PTY bridge and a temporary Android descriptor stub. Not a real JNI/Android test. |
| Historical pure app GPU/Vulkan policy tests | **HISTORICAL HOST PASS**: 9/9. Not rerun after the latest ring edits. |
| Fresh encrypted DataStore temporary in-memory harness | **CONFIRMED HOST PASS**: ciphertext-at-rest and round-trip for legacy/ring writes, absent/empty/malformed snapshots, provider-ID isolation, strict entries-only reads, invalid writes, atomic corrupt-ring refusal, explicit replacement, blank-recovery preservation, cipher-failure atomicity, injected save failure, and silent-no-op verification. Uses a fake cipher and AndroidX-compatible in-memory stubs; it is not real Keystore, AndroidX DataStore, Robolectric, or cryptography validation. |
| Historical NativeLlamaBridge temporary JNI-stub race harness | **HISTORICAL HOST PASS**: concurrent operation rejection, deferred unload, and callback-reentrant unload; not a real JNI/Android test or a current-source rerun. |
| Historical Android-branch Vulkan C11 syntax + temporary driver fault injection | **HISTORICAL HOST PASS**: strict syntax check and normal cleanup, timeout+drain cleanup, and uncertain-completion retention for wait/submit failures. Not a physical-GPU test or current-source rerun. |
| Historical PTY JNI C11 syntax check | **HISTORICAL HOST PASS**: `pty_jni.c` passed `-Wall -Wextra -Werror -fsyntax-only` with JNI headers; allocation-failure fault injection remains pending. |

No large model files were downloaded to obtain hashes. Hub recursive-tree/revision metadata supplied file sizes and LFS `oid`/`sha256` values. Those values are upstream integrity metadata, **not publisher signatures or proof of publisher authentication**. A digest computed from downloaded bytes only proves what was downloaded; it does not authenticate the publisher.

## 3. Findings and M1 disposition

### SEC-01 — Private prompt/token content in diagnostics

- **Baseline status: SOURCE-CONFIRMED.** `app/src/main/cpp/llama_jni.cpp` built diagnostics containing a rendered prompt preview and first-token pieces; `DroidNuxViewModel.kt` appended the complete diagnostic string to the app log. Regex-based log redaction does not make arbitrary prompt content safe.
- **M1 source disposition:** native diagnostics now contain template/count/BOS metadata and numerical distribution health only (`promptChars` and `top1Probability`); prompt text, token pieces, and top-token text are no longer added. ViewModel comments and the bridge contract were updated. Restored log history is also sanitized, and legacy `ai-llm` entries containing the old prompt/token payload fields are dropped before they can be exported again.
- **Executed static evidence:** the committed historical `logs.jsonl` scan found zero legacy private-diagnostic entries. This does not prove that arbitrary old Markdown examples or device-held files are safe.
- **Validation:** the fresh core JVM suite (270/270) includes the restored-log sanitizer regression, PR #42 CI built the native APKs, and the production native diagnostics static scan found no legacy prompt/token payload fields. **PENDING-RUNTIME:** a diagnostics-export test on Android containing a canary prompt/token must still confirm neither appears in logs or exports. Upstream llama.cpp lifecycle behavior remains **UNVERIFIED** because `third_party/llama.cpp` is absent in this checkout.

### SEC-02 — DataStore credentials/chat sessions in Android backup

- **Baseline status: SOURCE-CONFIRMED.** Both `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` included the whole `datastore/` file domain. `DataStoreSettingsRepository.kt` stores `REMOTE_API_KEY`, key-ring material, and chat-session JSON in that file.
- **M1 source disposition:** cloud backup, device transfer, and legacy full-backup rules now include only `workspace/metadata/`; the DataStore is excluded by omission. English and Bengali privacy text was corrected to stop claiming DataStore settings are backed up.
- **Validation:** XML parsing and the backup include-rule static check pass; `DroidNuxPlatformTest` contains the backup-rule regression. The Robolectric backup-rule regression passed in PR #42 app **49/49**. **PENDING-RUNTIME:** actual Android cloud-backup/device-transfer behavior still requires an emulator/device test, including confirmation that no API key or chat-session canary is exported.

### REL-01 — Native llama handle can be freed during use

- **Baseline status: SOURCE-CONFIRMED.** `NativeLlamaBridge.generateChat` copied `nativeHandle` under `lock`, released the monitor, and then called `nativeGenerateChat`; `unloadModel` could free that handle in the interval. `embedText` had the same copy-then-use pattern. Native `g_exec_mutex` does not close every Kotlin/JNI interleaving.
- **M1 source disposition:** a `ReentrantLock` is held across native generation/embedding. Concurrent load/generate/embed calls fail instead of queuing behind a decode; loaded-state reads are volatile and GPU-status queries use `tryLock` so they do not stall the UI dispatcher. Reentrant load/generate/embed calls are rejected during generation, and a callback-triggered unload is deferred until native generation exits. Cancellation remains available through `requestCancel`.
- **Validation:** a historical temporary JNI-stub race harness passed concurrent operation rejection, deferred unload, and callback-reentrant unload checks; it was not rerun after the latest ring edits. **PENDING-RUNTIME / UNVERIFIED upstream:** real JNI/Android concurrent unload/generation stress, lock-order/UAF reproduction, `loadModel` early-return paths, and the pinned upstream lifecycle still require validation; `third_party/llama.cpp` is absent in this checkout.

### SEC-03 — Removed/cooled legacy keys can be reused

- **Baseline status: SOURCE-CONFIRMED.** `syncLegacyRemoteKey` fell back to `entries.first()` when every ring key was cooling. Remote generation also appended the legacy key unconditionally and could add the first cooled ring entry. An empty ring could remigrate the legacy key after its last entry was removed.
- **M1 source disposition:** an explicit empty-ring marker distinguishes an initialized ring from an explicitly emptied ring; legacy synchronization clears rather than resurrects removed/cooled keys and now checks the configuration-update result. `RemoteKeyRingPolicy.candidatesForRequest` is the single candidate-selection path: complete-ring validation, usable ring keys only for authenticated requests, matching legacy fallback only for a proven-never-initialized empty ring, and no credential from another provider for no-auth requests. Missing pre-marker, inconsistent, malformed, and entries-only states are unknown and fail closed; ordinary add/remove mutations also refuse unknown snapshots. Checked compatibility writes verify the persisted snapshot; ordinary DataStore writes atomically refuse corrupt values, while a deliberate full-settings Save can explicitly replace them. Migration re-reads and the stale-UI pre-gate removal prevent failed saves from being treated as success, and legacy migration validates the exact untrimmed credential. Full-settings Save preflights ring capacity, persists the ring before the legacy config, and explicitly reports a later config-write failure as a partial update.
- **Migration limitation:** a pre-marker DataStore install whose ring was already emptied by the old implementation is indistinguishable from a legacy-only install when both the ring value and marker are absent. Such state is now `initialized=null`, so it is not automatically migrated or used anonymously; the user must explicitly re-enter a key to initialize the ring. This is intentionally fail-closed, not a claim that every historical state is safe to migrate.
- **Validation:** the fresh core suite includes null/unknown, malformed legacy/ring, inconsistent initialization, removed/cooled, optional-Bearer, migration-candidate, and repository-default regressions (270/270). The temporary DataStore harness passed absent/empty/malformed snapshots, provider-ID isolation, strict entries-only reads, invalid writes, atomic corrupt-ring refusal, explicit recovery, injected save failure, and silent-no-op write verification; real Gradle/Robolectric regressions for DataStore behavior passed in PR #42 app **49/49**. **PENDING-RUNTIME:** strict 401/429/cooldown/recovery and legacy-upgrade behavior still needs real Android transport/device tests.

### SEC-04 — Model-store integrity and registry fail-open behavior

- **Baseline status: SOURCE-CONFIRMED.** Curated entries had no publisher-provided expected hash; custom URLs had no required expected hash; `importFromStream` received `expectedSha256 = null` on the store path. Registry JSON decode failure was converted to an empty list, allowing later writes to replace a corrupt registry.
- **M1 source disposition:** all 20 curated entries now carry expected SHA-256 values obtained from Hub LFS metadata. Curated and custom downloads normalize the value, refuse missing/malformed values, and pass it to `importFromStream`; the custom URL UI collects SHA-256. Registry mutations refuse unreadable/corrupt state, `listModels` fails explicitly, and `listModelsOrNull` lets UI/diagnostic callers report unavailable state instead of silently displaying an empty registry.
- **Confirmed static checks:** 20/20 pins have the required format and are unique; no `expectedSha256 = null` remains in the ViewModel store path. Existing quota handling and the curated 256 MiB confirmation were not changed.
- **Validation:** the fresh core JVM suite includes malformed-digest and corrupt-registry regressions (270/270), and the catalog static check passes 20/20 unique 64-hex pins. PR #42 real Gradle compilation passed. **PENDING-RUNTIME:** independent pin revalidation, mismatch/malformed-hash download tests, and quota/confirmation UI tests remain. Hub LFS metadata is not a cryptographic publisher signature; custom users must supply a hash from a trusted publisher source.

### REL-02 — Vulkan post-submit cleanup

- **Baseline status: SOURCE-CONFIRMED lead.** `runtime_vulkan.c` could reach cleanup after `vkQueueSubmit` succeeded but `vkWaitForFences` failed or timed out, then destroy the fence, command pool, buffers, memory, and device while GPU work might still be active.
- **M1 source disposition:** cleanup is conditional on a successful wait or a successful `vkDeviceWaitIdle` drain. If completion cannot be confirmed, the function retains the Vulkan objects and loaded library rather than risking destruction under active GPU work. A mapping failure after a successful fence wait remains a separate path; the earlier claim that it was unsafe was **UNVERIFIED**.
- **Validation:** historical host checks passed a strict Android-branch C11 syntax check with public Vulkan headers and a temporary driver fault-injection harness covering normal cleanup, timeout+drain cleanup, and uncertain-completion retention for wait/submit failures. Android NDK compilation passed in PR #42 CI. **PENDING-RUNTIME:** real driver/device-lost fault injection and physical-GPU testing remain required; host stub results do not qualify the Android cleanup path.

### REL-03 — Malformed remote responses become empty success

- **Baseline status: SOURCE-CONFIRMED.** `RemoteChatHttpClient` ignored malformed SSE deltas and returned `ok=true` for empty/malformed streams; malformed non-stream bodies could also become empty success. Cancellation was checked between blocking reads with 180-second timeouts.
- **M1 source disposition:** strict codec variants are used by the HTTP transport. Malformed JSON, empty assistant text, and empty/malformed streams return key-free failures. Valid role-only events and `[DONE]` remain accepted; a valid text delta still streams.
- **Model discovery hardening:** Gemini query credentials are URL-encoded, pasted endpoint query strings are removed when a known endpoint suffix is normalized, and model-list fetches use per-request identities so superseded responses cannot publish stale results.
- **Validation:** fresh `RemoteChatHttpClientTest` host run passed **11/11**, including malformed/empty responses, credential-safe redirects, and cancellation during an active blocking stream read. PR #42 real Gradle app/Robolectric suite passed **49/49** with the OkHttp cancellation transport; the core suite also covers query encoding and endpoint normalization. **PENDING-RUNTIME:** real Android network stacks, provider behavior, model-discovery races, and device cancellation remain to be tested.

### REL-04 — Bionic process output and wait errors

- **Baseline status: SOURCE-CONFIRMED.** `BionicExecutionEngine` used a non-replaying output `SharedFlow`, so output emitted before supervisor collection could be lost. A `waitProcess` error was converted to `EXITED` with exit code zero.
- **M1 source disposition:** output has a bounded 64-chunk replay tail. Wait errors and thrown wait failures now produce `ProcessState.FAILED` with `TASK_EXECUTION_FAILED` and an explicit unknown-state message instead of fake success; coroutine cancellation is rethrown. Bionic spawn cancellation now preserves cancellation, cleans up the native fd/child, and re-checks cancellation before descriptor adoption.
- **Validation:** the fresh Bionic JVM regression passed **1/1** for cancellation after native spawn, including fd/child cleanup and reap. **PENDING-RUNTIME:** immediate-output, injected-wait-error, real JNI/Android process tests, and device stress remain required. Replay is bounded and is not a claim of lossless retention for arbitrarily long pre-subscription output.

### REL-05 — Supervisor reservation/spawn race

- **Baseline status: SOURCE-CONFIRMED.** The concurrent-session count was checked and released before `engine.spawn`, allowing concurrent callers to pass the limit check before any session was registered.
- **M1 source disposition:** a pending-start reservation is held through spawn and atomic registration. Cancellation after a handle is created closes it and releases the reservation; cleanup uses non-cancellable cleanup context. A lifecycle epoch makes stop/close-all invalidate pending starts, and the epoch check is atomic with registration so a stale spawn cannot register afterward. The registered session supplies its own capacity slot rather than being double-counted as pending.
- **Validation:** the fresh core JVM suite ran the `ProcessSupervisorTest` regressions as part of **270/270** passing tests. **PENDING-RUNTIME:** device stress and races between a newly registered session and stop-all remain **PENDING-RUNTIME** cases.

### SEC-05 — Workspace metadata deletion protection

- **Baseline status: SOURCE-CONFIRMED.** `LocalWorkspaceManager.deleteEntry` protected only the schema marker, and `WorkspaceScreen` hid deletion only for that same literal path; integrity reports, SAF grants, and future metadata were not consistently protected.
- **M1 source disposition:** `WorkspaceLayout.isProtectedPath` covers the app-owned `metadata/` tree and is called by both manager deletion and the UI. Path normalization handles slash variants; invalid dot/empty/traversal segments are left to `SafePathValidator`, which still rejects traversal and symlink escapes.
- **Validation:** `LocalWorkspaceManagerTest` schema, integrity, SAF, future-metadata, and backslash regressions ran in the fresh core suite (**270/270**). **PENDING-RUNTIME:** UI/SAF deletion behavior still needs device coverage.

### M1-SEC-06 — Baseline remote API keys were stored in plaintext DataStore values

- **Baseline status: SOURCE-CONFIRMED.** `DataStoreSettingsRepository.kt` stored the legacy credential in `Keys.REMOTE_API_KEY` and each provider ring in a `remote_keys_*` `stringPreferencesKey`. The inspected baseline write/read paths did not apply an Android Keystore encryption envelope. Backup exclusion does not encrypt data in the app-private DataStore file.
- **M1 source disposition:** **IN_PROGRESS / SOURCE IMPLEMENTED, RUNTIME PENDING.** `RemoteCredentialCipher.kt` adds a versioned Android Keystore AES/GCM envelope with fresh IVs, authenticated decryption, synchronized first-use key creation, and refusal of a non-secret alias instead of replacement. New legacy and ring writes use encrypted values; malformed, unreadable, and legacy plaintext rings are fail-closed and require explicit Save/re-entry. Ordinary writes refuse unknown/corrupt rings; explicit replacement is separate; blank recovery cannot erase the only legacy/unknown credential. This is not covered by the earlier ring-migration fixes in `SEC-03` alone. The existing catalog IDs `SEC-06` (Linux workload isolation), `SEC-02` (secret vault), `AI-16` (provider key vault), and `NET-05` (network gate) must not be conflated. `AI-16` is now `IN_PROGRESS`; the broader `SEC-02` vault remains open.
- **Remaining remediation:** prove authenticated Keystore-backed encryption for legacy and ring credentials, explicit legacy-plaintext migration/recovery, fail-closed unreadable-ciphertext handling, and tests proving ciphertext-at-rest and no plaintext in logs, exports, or backups. Preserve an explicit recovery path rather than deleting the only credential during migration.
- **Validation:** the production cipher source compiled with temporary Android API stubs (RC=0), the updated Keystore capability probe compiled (RC=0), `RemoteCredentialStorageTest` passed **4/4** with temporary host stubs and as part of PR #42 real Robolectric app **49/49** (fake cipher), and the fake-cipher in-memory harness passed ciphertext-at-rest, round-trip, legacy/corrupt recovery, blank-preservation, cipher-failure, and silent-no-op checks. PR #42 CI also passed lint and CPU/GPU APK checks. The probe reports provider availability separately from encryption/runtime qualification. **PENDING-RUNTIME:** real Android Keystore/GCM, device DataStore upgrade/corruption, ciphertext-at-rest, canary export/backup, emulator, and physical-device drills.

### PTY-01 — JNI spawn-result allocation failure leaks child

- **Baseline status: SOURCE-CONFIRMED.** `pty_jni.c` closed the master descriptor when `NewIntArray` failed but did not kill/reap the already spawned child. A later array-region exception had the same ownership problem.
- **M1 source disposition:** a cleanup helper closes the descriptor, sends `SIGKILL`, and performs a bounded non-blocking reap loop; array-region exceptions use the same path.
- **Validation:** historical host PTY core tests passed, `pty_jni.c` passed a strict C11 JNI syntax check, and PR #42 CI built the Android NDK/APK artifacts. **PENDING-RUNTIME:** the JNI allocation-failure path still needs fault injection and device process/reap testing.

### CI-01 — Validation can be weaker than its name implies

- **Baseline status: SOURCE-CONFIRMED.** The main workflow warned instead of failing when Khronos `spirv-val` was missing, and instrumentation tests were compiled but not executed.
- **M1 source disposition:** the warning-only CPU step was removed. The GPU job now requires an executable `spirv-val` and fails if it cannot validate the checked-in kernel. The structural C11 validator remains a separate host check.
- **Validation: CI CONFIRMED:** PR #42 push/PR runs passed the edited workflow, required Khronos `spirv-val`, unit tests, lint, instrumentation compilation, and APK checks. **PENDING-RUNTIME:** instrumentation compilation is still not device execution; an emulator/device job is required before claiming instrumentation pass.

### DOC-01 — Historical claims are not current evidence

- **Baseline status: SOURCE-CONFIRMED.** `README.md`, `CURRENT_STATE.md`, `docs/FEATURE_CATALOG.md`, and `docs/PROGRESS.md` mix historical hardware/version/feature claims with the current `0.6.12-m5` / 211-ID catalog state. Historical device reports also describe diagnostics that this patch intentionally removes for privacy.
- **M1 disposition:** this audit explicitly separates baseline evidence, current source edits, executed checks, and pending validation. The 2026-12-27 documentation-first pass reconciles the transformation report, progress ledger, roadmap overlay, full catalog, current-state snapshot, README, documentation map, and evidence digest. Historical device reports remain historical evidence and are not treated as proof of current behavior.
- **Validation: CONFIRMED DOCUMENTATION PASS.** The catalog has 211 unique IDs/0 duplicates and counts 39/4/18/150; changed-document relative-link check found 0 broken links; whitespace check found 0 errors; XML parsing and 465-key EN/BN parity passed; all 24 evidence directories are indexed; `scripts/verify_repo_hygiene.sh` passed. No runtime claim is made here. Any later source or evidence change must repeat the lockstep update in `docs/DOCUMENTATION_MAP.md`.

## 4. Controls confirmed from source (not runtime qualification)

The following were present in the inspected source and should not be mistaken for tested guarantees:

- Remote generation is gated by network opt-in, offline mode, and remote-chat settings.
- The agent broker evaluates policy drills before tool actions.
- Rootfs digest and zip-slip checks exist, and workspace symlink/path checks exist.
- Release signing is conditional on secrets; unsigned release APKs remain possible.

**Status for all of the above: SOURCE-CONFIRMED; PR #42 and PR #43 CI results are recorded separately; runtime/device verification remains PENDING-RUNTIME.**

## 5. Regression tests added for PR #42 and PR #43

| Area | Test/evidence added | Execution state |
|---|---|---|
| Model registry/store | `ModelAndAiPlatformTest`: malformed expected digest and corrupt-registry refusal; `RemoteChatAndStoreTest`: all pins and a known Qwen2-VL pin | **CONFIRMED HOST PASS** in the fresh 270/270 core run; real Gradle CI passed in PR #42 |
| Remote chat policy/repository | `RemoteKeyRingTest`: malformed legacy/ring, inconsistent initialization, removed/cooled, no-auth, optional-Bearer and migration candidates; `SettingsRepositoryKeyRingTest`: fail-closed defaults and verified compatibility writes; `RemoteChatAndStoreTest`: URL encoding and pasted-endpoint normalization | **CONFIRMED HOST + CI PASS**: fresh core 270/270 and PR #42 app/Robolectric 49/49; provider/device transport pending |
| Remote HTTP/Bionic | `RemoteChatHttpClientTest`: loopback malformed/empty/valid responses and redirects; `BionicExecutionEngineTest`: cancellation cleanup | **CURRENT HOST + PR #42 CI PASS**: HTTP 11/11 host and app/Robolectric 49/49; real Android/JNI/device runs pending |
| Process supervision | `ProcessSupervisorTest`: gated concurrent starts, cancellation after spawn, and stop-all during pending spawn | **CONFIRMED HOST PASS**: fresh core 270/270; device stress pending |
| Restored diagnostics | `LogRedactorAndStoreTest`: legacy private payload removal and sanitized persistence on seed | **CONFIRMED HOST PASS** in core 270/270; historical JSONL static scan passed separately |
| Workspace | `LocalWorkspaceManagerTest`: complete metadata deletion guard and invalid-segment handling | **CONFIRMED HOST PASS** in core 270/270; UI/SAF device coverage pending |
| Backup/DataStore and remote credentials | `DroidNuxPlatformTest`: backup XML exclusions, empty marker, malformed value, invalid write, corrupt-ring refusal/recovery, provider-ID isolation; `RemoteCredentialStorageTest` + fake-cipher harness: ciphertext-at-rest, round-trip, legacy/blank recovery, cipher failure | **CURRENT HOST STUB + PR #42 CI PASS**: encrypted harness passed, `RemoteCredentialStorageTest` **4/4** host-stub and app/Robolectric **49/49**; real Android Keystore/device DataStore and canary export/backup remain **PENDING-RUNTIME** |
| Real Android credential instrumentation | `RemoteCredentialAndroidTest.kt`: fresh-IV/wrong-key/tamper checks, explicit legacy ring replacement, fail-closed tampered-ring handling, and blank-save recovery safeguards | **COMPILED IN PR #43 CI; NOT EXECUTED** on emulator/physical device; real Keystore/DataStore runtime remains **PENDING-RUNTIME** |
| Native/Vulkan/JNI | Historical host PTY/CPU/SPIR-V/dispatch tests, JNI syntax check, temporary bridge race harness, and Vulkan driver cleanup fault injection; PR #42 CI built NDK/APK artifacts and ran Khronos `spirv-val` | **HISTORICAL HOST + CURRENT CI PASS**; real JNI/Android stress and physical-GPU fault injection remain **PENDING-RUNTIME / UNVERIFIED** |

## 6. Explicitly unverified or still-pending leads

- Upstream llama.cpp backend lifecycle and native UAF stress; `third_party/llama.cpp` is absent.
- Real Android provider redirect behavior and credential handling beyond the host loopback tests.
- WorkManager timestamp stability and background execution on device.
- Main-dispatcher blocking refreshes and full-terminal-snapshot performance leads.
- Real legacy pre-marker DataStore upgrade behavior, including an already-emptied ring whose old value is indistinguishable from a legacy-only installation; the new fail-closed behavior must be exercised on a device upgrade.
- Physical GPU/Vulkan correctness, NPU access, emulator instrumentation, and device-only PTY/process behavior.
- PR #42 and PR #43 real Gradle/Android compilation, unit tests, lint, APK assembly, and CI passed. Production release signing and emulator/physical-device execution remain separate pending items.
- Independent publisher-pin revalidation and a trusted custom-hash provenance workflow.
- **M1-SEC-06:** the encrypted-write/recovery source slice, fake-cipher host tests, Robolectric credential tests, PR #42 CI, and PR #43 CI passed. PR #43 compiled three real Android credential instrumentation tests; their emulator/physical-device execution and real Keystore/device DataStore drills remain **PENDING-RUNTIME**.

## 7. Required next verification

1. **DONE — PR #42 and PR #43 host/stub and real CI checks:** PR #42 exact core **270/270**, app/Robolectric **49/49**, lint **0 errors**, APK/GPU checks passed; PR #43 unit-test, lint, instrumentation-compilation, APK, and GPU tasks passed. Do not treat these as device execution.
2. **NEXT — execute the new real-device credential tests:** run `RemoteCredentialAndroidTest.kt` on an emulator or physical device. CI compilation is not a Keystore/DataStore runtime result.
3. Run emulator instrumentation and physical-device tests for backup exclusion, model download mismatch/quota/256 MiB confirmation, remote 401/429 recovery, PTY output/wait failures, workspace deletion, and native unload/generation stress.
4. Revalidate every curated pin against publisher metadata without downloading large model bytes, and document the trust/provenance process for custom SHA-256 values.
5. Complete `M1-SEC-06` real Android Keystore/GCM and device DataStore validation before calling M1 complete; test legacy re-entry/migration, corruption refusal, explicit recovery, blank-credential preservation, ciphertext-at-rest, and canary export/backup.
6. Update stale historical documentation only with evidence tied to the exact commit and test run; repeat the documentation lockstep after every subsequent slice.
