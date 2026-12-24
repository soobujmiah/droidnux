# DroidNux M3 Final Acceptance & Stabilization Report (`0.3.0-m3`, `versionCode = 4`)

> **Historical point-in-time record (PR #5 / PR #6 `7b39afd`, now merged):** For current status (`0.4.3-m4` merged `bff76e2`; `0.5.0-m4` PR #11) see [`../PROGRESS.md`](../PROGRESS.md) and [`../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).

> **Notice:** Claude Code handoff / migration is **cancelled** per owner instruction. The current Agent continues stabilization and subsequent owner-approved work directly on `soobujmiah/droidnux`.

```yaml
repository: soobujmiah/droidnux
merged_main: 15fdfd28c9ded6bace02f96155b39635b7f75612
m3_pr: "#5 (MERGED, 2026-12-24T08:58:46Z)"
m3_post_merge_ci: "51550642406 (Android M3 CI, SUCCESS)"
stabilization_branch: arena/4168f481-droidnux
device_export_verified: "2026-12-24T09:20:56.435Z (Xiaomi 25053RT47C, Android 16 / API 36, arm64-v8a, Adreno 825)"
m3_status: PARTIALLY_DEVICE_QUALIFIED
release_signing: unsigned-release-not-installable
```

## 1. M3 Implementation & Physical-Device Outcome
- Merged in PR #5 (`15fdfd2`): hardware capability registry (`HW-01`), C11 + JVM CPU baseline (`CPU-01`), offline precompiled 848 B SPIR-V 1.0 kernel + Khronos `spirv-val` + `dlopen("libvulkan.so")` compute (`GPU-01`, `GPU-02`), unbundled `NpuRuntimeAdapter` (`NPU-01`, `NPU-03`, `NPU-02 NOT_STARTED`), `RuntimeBroker` (`HW-02`), `RuntimeBenchmarkSuite` + Diagnostic Schema v3 (`HW-03`), Compose `RuntimeScreen` (EN/BN).
- Owner-provided real-device Schema v3 export (`summary-3.txt`, `manifest-4.json`, `capabilities-4.json`, `droidnux-logs.txt`, all **64/64 SHA-256 verified** vs `droidnux-checksums.txt`) proves **CPU native (`libdroidnux_runtime.so`)** and **Vulkan `1.3.284` SPIR-V compute on `Adreno (TM) 825`** executed bit-exact with `errors=0`, `stability=true`, `cancel=true`, and safe `NPU=UNAVAILABLE`.

## 2. Updated Feature Catalogue Counts (`132` rows)
- **`VERIFIED`: `23`** (`11` M1 + `6` M2 + `6` M3: `HW-01`, `CPU-01`, `GPU-01`, `HW-02`, `HW-03`, `NPU-03` — scoped to `Xiaomi 25053RT47C` / Android 16 API 36).
- **`IN_PROGRESS`: `3`** (`TERM-01` — 5/5 functional checks PASS on `3c7b6a5`, IME-resize debounce fix awaiting quick owner re-check; `QUAL-01`; `AND-06`).
- **`IMPLEMENTED_UNVERIFIED`: `2`** (`GPU-02` — no on-device GPU-failure→CPU fallback yet; `NPU-01` — hint only, no vendor SDK).
- **`NOT_STARTED`: `104`** (`NPU-02` + all 103 M4–M8 rows).

## 3. Session Lifecycle Investigation (`4 × TERMINATED_BY_LIFECYCLE`, `sig=9`)
- **Expected user action, NOT a crash or automatic OS kill.** Only call site is `DroidNuxViewModel.stopAllTerminalSessions()` behind the `TerminalScreen` **Stop All** confirmation dialog.
- At `09:19:09.7Z–09:19:09.9Z` the owner stopped 4 active shells (`52b81c8ddf34`, `c08725acc78d`, `8a3580688819`, `e75b99726e3a`), then opened 5th shell `86531b94b7ff` (`pid=16985`).
- `active_sessions=0`, `total_sessions_tracked=1`, `last_elapsed_ms=29773` is consistent: 3 stopped tabs + `86531b94b7ff` were closed by user (`closeSession()` removed them from `sessionsMap`), leaving only stopped tab `52b81c8ddf34` (`29.77 s`).
- **Minor real defects fixed on `arena/4168f481-droidnux`:**
  1. `ProcessSupervisor.stopAll()` now computes real `elapsedMillis` (was hardcoded `0L`) and accepts `trigger` (UI passes `"user_stop_all"`).
  2. `ProcessSupervisor.closeSession()` now writes an `INFO/supervisor` log (`Closed session=<id> priorState=<state>`).
  3. `ProcessSupervisor.getTerminalBuffer()` now reads a thread-safe `ConcurrentHashMap`.
  4. `BionicExecutionEngine.NativePtyRunningHandle.close()` uses a bounded 5 × 10 ms non-blocking `waitpid` reap loop.
  5. `DroidNuxViewModel` refreshes `capabilities` on `runComputeVerification()`, `runRuntimeBenchmarks()`, and `buildDiagnosticInput()` so `capabilities.json` matches live `manifest.json` (eliminating the stale `GPU=NONE` contradiction observed in `capabilities-4.json`).
  6. `DroidNuxViewModel.buildDiagnosticInput()` enriches `benchmarkSummary` with `med=...ms`, `p95=...ms`, `iters`, `warmup`, `thermal=BEFORE->AFTER`, and `fallback=...`.
  7. `DiagnosticModels.kt` labels runtime `osPageSize=4096B` distinctly from CI `16 KiB` ELF alignment and cleans stale M1–M2 capability descriptions (`AndroidCapabilityProbes.kt`, `AppContainer.kt`, `CapabilityModels.kt`, `BionicExecutionEngine.kt`).

## 4. Security, Architecture & Post-Merge CI Baseline
- Post-merge `main` `15fdfd2` CI `51550642406`: host C11 (`pty_core`, `runtime_cpu`, `spirv_validator`) PASS, Khronos `spirv-val` PASS, `:core` `42/42`, `:app` `22/22`, lint `0E/18W`, `8/8` `.so` = `0x4000`, Debug APK `17754805070` (`a644453819613345d3c744519c1171a62928deb45efaefdeb89d0969dab14555`), unsigned release `17753518700` (`bb87a08a9ad1275a5c588b05b0c40b6d2a528cea6ba6afb19c37c3cafd7fbe52`).
- Zero `INTERNET`, zero broad storage, zero `AccessibilityService`, zero `shaderc`, zero QNN/LiteRT/NNAPI-default, zero root/Termux/PRoot dependency, zero ADR changes (`ADR-0002` stays `PENDING_DEVICE_SPIKE`).

- **Note:** PR #6's first APK (`4bef1487e02e` / run `51558212318`) was verified by the owner on Xiaomi `25053RT47C` (`2026-12-24T12:04:16.416Z`: `trigger=user_stop_all`, `osPageSize=4096B`, live `capabilities-5.json` `E1` match). Per owner request, PR #6 now also adds an **in-app On-Device Verification Checklist** (11 checks with persisted PASS/FAIL/SKIP/note + read-only hints), one-tap **Copy Full Report (For Dev / Agent)** (full redacted logs + `manifest.json` + `capabilities.json` + checklist + audit + SHA-256 checksums, no ZIP required), **Save Full (.txt)**, and `VulkanGpuComputeBackend.syncDiscovery()` so `vkCompute=true` isn't falsely labeled `"unavailable"` before verification.

## 5. Remaining Owner Actions Before M4
1. Review stabilization PR (`arena/4168f481-droidnux`) — not auto-merged.
2. Execute `TERM-01` live-typing verification checklist on Xiaomi `25053RT47C` (Line/IME mode, live char visibility before Enter, Bangla/Indic composition, Backspace, Enter dedupe, Paste, Live PTY mode, Ctrl+C, Tab, Arrow keys, soft keyboard overlap, external keyboard if available).
3. Optionally export a fresh Schema v3 bundle from the stabilization PR APK to confirm refreshed `capabilities.json` (`workstation.compute_broker`), `median_ms`/`p95_ms`/`thermal`, and an on-device `AUTO` / fallback trace (`GPU-02`, `HW-02`, `HW-03`).
4. Approve M4 scope (model/runtime/licence choice & whether `NPU-02` targets a specific vendor SDK) before starting M4.
