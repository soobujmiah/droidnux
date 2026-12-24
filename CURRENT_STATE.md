# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m3-partially-device-qualified-stabilization-pr
strategic_priority: null
maturity: M0–M2.x + M3 (0.3.0-m3 / versionCode 4) merged on main (PR #5, 15fdfd28c9ded6bace02f96155b39635b7f75612, post-merge CI 51550642406 SUCCESS); physical-device Schema v3 export on Xiaomi 25053RT47C (2026-12-24T09:20:56.435Z) verified CPU native + Vulkan 1.3.284 SPIR-V compute + NPU safe refusal (HW-01, CPU-01, GPU-01, NPU-03 VERIFIED); follow-up stabilization fixes on arena/4168f481-droidnux; zero M4–M8 features started
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: M2.x main 046a50d (run 51538923515 PASS) + M3 main 15fdfd2 (post-merge CI 51550642406 PASS, core 42/42, app 22/22, lint 0E/18W, 8/8 .so 0x4000, Khronos spirv-val PASS) + owner Xiaomi 25053RT47C Schema v3 export (summary-3.txt / manifest-4.json / capabilities-4.json / droidnux-logs.txt, all 4 SHA-256 matched 64/64 against droidnux-checksums.txt)
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; Robolectric JVM checks are not hardware proof)
  - TERM-01 live-typing verification on Xiaomi 25053RT47C still open (IN_PROGRESS; no terminal input report submitted yet)
  - AND-06 remains IN_PROGRESS (public SDK adapters; full version-matrix verification pending)
  - L1 Linux userspace engine (zproot MIT 12de5d196953 vs PRoot GPL-2.0 v5.5.0) awaits isolated device spike (ADR-0002 PENDING_DEVICE_SPIKE)
  - M3 partial gaps: GPU-02 (no on-device GPU-failure->CPU fallback trace yet), NPU-01 (hardware hint only; no vendor SDK bundled); NPU-02 NOT_STARTED. `HW-02` & `HW-03` promoted to `VERIFIED` on `3c7b6a5` / `51589121990` (`2026-12-24T14:07:09.738Z`, live `AUTO` GPU selection + `med`/`p95`/`thermal`/`fallback` benchmarks).
  - `TERM-01` owner report (`3c7b6a5`): 5/5 functional checks PASS (IME live preview, Bangla composition, Enter dedupe/Paste, Live PTY Ctrl+C/Tab/Arrows, non-overlapping soft keyboard); owner reported slow keyboard opening — root cause fixed via 120 ms PTY `onSizeChanged` resize debounce in `TerminalScreen.kt`. Exited tabs intentionally remain open for output review (`TERM-01` stays `IN_PROGRESS` pending quick keyboard-open speed re-check).
next_gate: Owner review of stabilization PR (arena/4168f481-droidnux) + optional Xiaomi 25053RT47C re-test (TERM-01 live-typing checklist + updated Schema v3 export verifying fresh capabilities.json & latency/p95/thermal fields) before approving M4 scope
```

DroidNux is an independent Android-native personal computing and automation platform. M0–M3 are merged on `main` (`15fdfd28c9ded6bace02f96155b39635b7f75612`). **Claude Code handoff is cancelled**; the current Agent continues stabilization and future owner-approved work.

## Current milestone

M0 — Product and architecture baseline: **COMPLETE**.

M1 — Native platform foundation: **COMPLETE (owner-accepted 2026-12-24; scope: CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK).**
- Working branch: `arena/1205c954-droidnux` (PR #2 -> `main`, branched from `ad56a9cdf92be33abc8baec089e4b85e18690be3`).
- Verified M1 CI runs: `Android M1 CI` run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) (`a1c0b7e`), PR #2 run [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) (`5a7bcd2` = merge of `ce95aca` onto `ad56a9c`), and docs run [`51518643036`](https://github.com/soobujmiah/droidnux/actions/runs/51518643036) (`9529238`).
  - `:core:test`: `18` tests, `0` failures, `0` errors, `0` skipped.
  - `:app:testDebugUnitTest` (Robolectric API 35 + WorkManager + DataStore + Compose UI): `8` tests, `0` failures, `0` errors, `0` skipped.
  - `:app:lintDebug`: `0` errors, `17` warnings.
  - `:app:compileDebugAndroidTestKotlin`: passed (not executed on device/emulator in CI).
  - PR #2 tested artifact (`51451434249`): `droidnux-m1-debug.apk` (`io.droidnux.app.debug`, `0.1.0-m1-debug`, code `1`, `41,832,011` B, SHA-256 `1ce2205be913efb3df4eadce4ca40db343e396689c4279480745504a44dda98c`); unsigned R8 release APK `app-release-unsigned.apk` (`3,900,934` B, SHA-256 `08f3906ddf3a8eaaae210686b14a7404c5a8e0072d8caca3cdef00f8f836811b`).
- Physical-device acceptance (**ACCEPTED 2026-12-24**):
  - Device: **Xiaomi `25053RT47C`** (Redmi Turbo 4 Pro), **Android 16 (API 36)**, `arm64-v8a` only (`11,233 MB` RAM, `61,544 MB` workspace partition free).
  - Cryptographically verified exports (`2026-12-24T05:30:10.499Z`):
    - `manifest.json` SHA-256 `e02050c7f1006435191219afb4daea57602015b839e62f92248b3fe3ddb6cf28` — exact 64/64 match against `checksums.sha256` screenshot.
    - `capabilities.json` SHA-256 `aecb7bbbf0cb8614de5e309149ce166c9ee74c0d0de35f5e451e6d7880185443` — exact 64/64 match against `checksums.sha256` screenshot.
    - `logs.jsonl` screenshot: 8 clean entries (`bootstrap`, two `WORKSPACE_INTEGRITY_CHECK` runs completing in `~18 ms` and `~12 ms`, `Notification permission result granted=true`), zero errors/secrets. Hash shown in WPS screenshot: `3ab349b927230c1fe038125561ec824c598951986d38475887f3499e5135e245` (not independently recomputed because uploader blocks `.jsonl`/`.sha256`).
  - Owner confirmed acceptance on `2026-12-24` and directed moving forward to M2. Sub-items without separate attached logs (offline restart, TalkBack/large fonts, Bangla copy review, theme restart, SAF import/revoke, `../` rejection, `POST_NOTIFICATIONS` denial path) are accepted on owner verbal confirmation; API 29–35 hardware remains untested (`QUAL-01` `IN_PROGRESS`).
  - Follow-up UX items carried into M2+: uploader-friendly `.txt` diagnostic option/copy-summary for hosts blocking `.jsonl`/`.sha256`, singular/plural formatting (`"1 files"` -> `"1 file"`), 17 benign Lint warnings, and optional JaCoCo/Kover coverage tooling.

M2 — Independent execution and terminal: **COMPLETE (owner-accepted 2026-12-24; scope: CI run `51527469971` + Xiaomi `25053RT47C` / Android 16 API 36 debug APK, with noted `TERM-01` live-typing UX follow-up).**
- Verified CI run: [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) (`7deef2c75b89f78b6a73a47b26c1dacb217f7f0f`): host `gcc -std=c11 -Wall -Wextra -Werror` PTY test PASS; `:core:test` `25/25` PASS; `:app:testDebugUnitTest` `9/9` PASS; `:app:lintDebug` `0` errors / `16` warnings; `:app:compileDebugAndroidTestKotlin` PASS; `readelf -lW` `0x4000` (16 KiB) alignment PASS across `arm64-v8a` & `x86_64` (`libdroidnux_pty.so` + transitive `.so` libs).
- Artifact (`51527469971`): `droidnux-m2-debug.apk` (`io.droidnux.app.debug`, `0.2.0-m2-debug`, code `2`, `42,327,733` B, SHA-256 `0c5a4038e56edfb68dfc58b9124baf187c28b0a8f339fc48ed37565e1d5550b5`); unsigned R8 release APK `app-release-unsigned.apk` (`4,099,467` B, SHA-256 `c44578cddfe8ebfcbfb5ea0045bba12aabd24e3339f91b8c515d48fb1af7aeaa`).
- Physical-device evidence (`2026-12-24T06:54:56.367Z`, **Xiaomi `25053RT47C`**, Android 16 / API 36, `arm64-v8a`, `3,725/11,233 MB` RAM avail, `61,494 MB` free, `thermal_status: NONE`):
  - Uploaded files (local SHA-256 computed): `summary.txt` (`e01324ed62f68758560b0098f1adbf864b29341074afa2edfc219f8f93e64497`), `manifest-2.json` (`00f7a81f33495a9ed6fda2b8150bea73c81d5f570e5f521d4c3fc57182028121`), `capabilities-2.json` (`f75e86069b82f58a7dcd773a93ae6ee3004943d5b310569cf5e315d1e732b370`).
  - `workstation.terminal_pty`: `AVAILABLE` (`E1`), `libdroidnux_pty.so` (`page_size_bytes: 4096`), 3 real PTY sessions spawned (`pid=22664`, `pid=23060`, `pid=23161`), 1 closed cleanly (`active_sessions: 2`), `errors: []`, `seccomp_failures: 0`.
  - M1 carry-overs verified live: `"Verified 6 dirs, 1 file (healthy)"` (`~11 ms`) and `"Verified 6 dirs, 2 files (healthy)"` (`~8 ms`); Schema v2 `execution` section + `.txt` `summary.txt` export working.
  - Honest domain separation: `workstation.linux_userspace` = `NOT_CONFIGURED` (`L0_ONLY`, `rootfs=0`), M3–M8 = `NOT_IMPLEMENTED`, `android.post_notifications` = `PERMISSION_REQUIRED`.
- Owner-reported carry-over findings (recorded honestly, not hidden):
  1. **`TERM-01` UX defect (`IN_PROGRESS`):** text typed in the separate input field did not show live inside the terminal viewport until Enter submitted it as a command. Fix via live PTY character streaming and/or `imePadding()` + inline cursor echo.
  2. Four stale `"in M1"` wording strings remain in `AndroidCapabilityProbes.kt` read-only capability descriptions.
  3. Owner noted remaining features worked satisfactorily overall and authorized closing M2; individual sub-items without separate attached logs (rotation `stty size`, `sleep 30` + `^C`, `exit 42`, `Stop All`, Bangla/TalkBack/theme checks) are accepted on owner verbal confirmation (`last_exit_code` was `null` at export time).
- M2.4 comparative spike report: [docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md](docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md) (`zproot` MIT `12de5d196953` vs `PRoot` GPL-2.0 `25dc6a313489` / `v5.5.0`; neither bundled).
- Docs: [docs/architecture/M2_IMPLEMENTATION.md](docs/architecture/M2_IMPLEMENTATION.md), [docs/testing/M2_TESTING_STRATEGY.md](docs/testing/M2_TESTING_STRATEGY.md), [docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md](docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md).

## Delivery and acceptance policy

DroidNux uses a cloud/GitHub-based milestone delivery workflow:

1. Implement one milestone or explicitly scoped increment at a time.
2. Build the Android artifact in GitHub Actions/CI; local builds are not required.
3. Publish the exact APK with source commit, workflow/run reference, build metadata and SHA-256 digest.
4. The owner downloads, installs and tests the exact artifact on the target device.
5. The APK provides an explicit, user-initiated diagnostic export containing relevant app/build/device/capability/error evidence.
6. The owner reviews and shares the diagnostic bundle plus test report.
7. Engineering triages findings and iterates. A milestone closes only after its documented acceptance criteria pass and the owner report is reviewed.

A successful CI build proves buildability only. It does not prove runtime correctness, hardware acceleration, permission behavior, performance or milestone acceptance. Local build/test may be introduced later if a concrete need arises.

Diagnostic export must be privacy-preserving: no secrets, tokens, credentials, private message/content data, unrelated files or unrestricted storage scans. The owner explicitly initiates export and reviews the report before sharing it.

## Scope constraints

- No core dependency on Termux, PRoot, root or Ternux.
- Android remains the host operating system.
- Local AI, model lifecycle, inference engines and hardware backends are DroidNux-owned capabilities.
- CPU, GPU and NPU require separate capability and execution qualification.
- Android background execution is subject to platform and OEM policy.
- Network hosting is opt-in, authenticated and secure by default.
- Shared storage and SD-card access require explicit user selection and authorization.

## Documentation and governance baseline

- Owner accepted 13 active architecture decision baselines on 2026-12-24; this does not claim implementation or device qualification.
- Owner approved SKB membership outcome `SYNC_NOT_REQUIRED` on 2026-12-24. No SKB bootstrap, generated `.repo/` state, participation approval or registry registration will be performed at this stage. Reassess now that M1 establishes an authoritative GitHub Actions build/test signal.
- Product feature catalogue: 132 planned feature IDs — **23 `VERIFIED`** (11 M1 + 6 M2 + **6 M3: `HW-01`, `CPU-01`, `GPU-01`, `HW-02`, `HW-03`, `NPU-03`**, scoped to Xiaomi `25053RT47C` / Android 16 API 36 debug APK), **3 `IN_PROGRESS`** (`AND-06`, `QUAL-01`, `TERM-01`), **2 `IMPLEMENTED_UNVERIFIED`** (`GPU-02`, `NPU-01`), and **104 `NOT_STARTED`** (`NPU-02` unbundled/deferred to M4 + 103 M4–M8 entries).
- Roadmap: 9 milestone gates (M0–M8); M0–M2 COMPLETE, M2.x merged (`046a50d`), M3 merged (`15fdfd2`, **partially device-qualified** on Xiaomi `25053RT47C`).
- M3 qualification & final report: [docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md), [docs/research/M3_FINAL_HANDOFF_REPORT.md](docs/research/M3_FINAL_HANDOFF_REPORT.md).
- M1 API compatibility decision (see [docs/architecture/M1_API_COMPATIBILITY_MATRIX.md](docs/architecture/M1_API_COMPATIBILITY_MATRIX.md)): `minSdk = 29` (Android 10, selected with rationale from the API-feature matrix rather than assumed), `targetSdk = 36` (Android 16, Google Play 2026-08-31+ requirement), `compileSdk = 37.2` (required by Compose BOM `2026.11.01`).
- AccessibilityService is excluded from autonomous AI-agent tools under the documented Google Play policy boundary.
- Shizuku provider selection remains deferred; no provider is required for core operation.
- Build, release and diagnostic contract: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md).

## Research findings and limitations

The exact Shizuku fork documented in the historical device audit is thedjchi/Shizuku; its maintenance is reported paused, so it is optional and not a core dependency.

Linux execution-engine research compares Android-native Bionic tools, PRoot, zproot and AVF. No engine has been implemented or qualified. The choice belongs to the applicable implementation milestone and owner APK acceptance.

The Snapdragon 8s Gen 4 product page advertises a Hexagon NPU, but no NPU access or model execution on the reference device is claimed. NNAPI is deprecated from Android 15; QNN/LiteRT support requires exact provider/model/device qualification.

## Evidence boundary

M1 is merged on `main` (`d8a17d1`, PR #2) and owner-accepted on Xiaomi `25053RT47C` (Android 16 / API 36). M2 (`0.2.0-m2`, `7deef2c`, run `51527469971`, PR #3 `e19cf6a`) is **owner-accepted on `2026-12-24`** on Xiaomi `25053RT47C` (Android 16 / API 36) with real `libdroidnux_pty.so` execution. M2.x (`0.2.1-m2x`, PR #4 `046a50d`, run `51538923515`) is merged. **M3 (`0.3.0-m3`, `versionCode = 4`, PR #5 `15fdfd28c9ded6bace02f96155b39635b7f75612`, post-merge CI `51550642406` `SUCCESS`)** now has cryptographic owner physical-device evidence on **Xiaomi `25053RT47C`** (`2026-12-24T09:20:56.435Z`, all 4 files verified 64/64 against `droidnux-checksums.txt`): CPU native `libdroidnux_runtime.so` (`ARM64 NEON + DotProd + I8MM`, `vec_dot_f32_4096=181.62 MFLOP/s`, `gemm_f32_32x32=473.76 MFLOP/s`), Vulkan `1.3.284` compute on `Adreno (TM) 825` (`vec_transform_i32_4096=0.68 MOps/s`, bit-exact `CORRECT_EXECUTION`, `stability=true`, `cancel=true`, `errors=0`), and `NPU=UNAVAILABLE (hint=true, nnapiExcluded=true)`. Accordingly **`HW-01`, `CPU-01`, `GPU-01`, `NPU-03` are `VERIFIED`** (scoped to `25053RT47C` / API 36 / `15fdfd2`), while **`GPU-02`, `NPU-01`, `HW-02`, `HW-03` remain `IMPLEMENTED_UNVERIFIED`**, **`NPU-02` + M4–M8 remain `NOT_STARTED`**, and **`TERM-01`, `QUAL-01`, `AND-06` remain `IN_PROGRESS`**. The 4 `TERMINATED_BY_LIFECYCLE` (`sig=9`) entries at `09:19:09Z` were traced to explicit user-confirmed **Stop All** (not an involuntary crash); minor observability/reaping/stale-capability fixes ship on `arena/4168f481-droidnux`.
