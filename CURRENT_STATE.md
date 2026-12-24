# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m1-complete-ready-for-m2
strategic_priority: null
maturity: M0 baseline complete; M1 native platform foundation accepted on Xiaomi 25053RT47C (Android 16 / API 36, arm64-v8a); M2 planning ready
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: M0 docs + 13 accepted ADRs + M1 :core/:app source + green CI (runs 51450040015, 51451434249, 51518643036) + owner-verified Xiaomi 25053RT47C (Android 16 / API 36) diagnostic export (manifest.json + capabilities.json SHA-256 exact match, logs.jsonl + checksums.sha256 screenshots) + owner acceptance 2026-12-24
active_blockers:
  - Production release signing secrets not yet configured in GitHub Actions (release APK built unsigned for R8 verification only)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS)
next_gate: M2 Independent Execution and Terminal — implement ExecutionEngine/ProcessSupervisor/PtyBroker/RootfsStore, native JNI PTY, Compose terminal UI, and L0 Bionic + zproot vs PRoot device-spike harness per ADR-0002 and docs/architecture/M2_EXECUTION_PLAN.md
```

DroidNux is an independent Android-native personal computing and automation platform. M0 product definition, architecture research, threat model, active ADR baselines and applicable owner decisions are complete. **M1 — Native Platform Foundation** is implemented in `:core` and `:app` with a passing GitHub Actions CI pipeline, and awaits owner physical-device acceptance.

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

M2 — Independent execution and terminal: **NOT_STARTED** (kickoff plan in [docs/architecture/M2_EXECUTION_PLAN.md](docs/architecture/M2_EXECUTION_PLAN.md)).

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
- Product feature catalogue: 132 planned feature IDs — 11 `VERIFIED` for M1 scope (`APP-01`–`APP-06`, `CORE-01`, `OPS-01`, `SEC-01`, `AND-01`, `AND-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 debug APK), 2 `IN_PROGRESS` (`AND-06`, `QUAL-01`), and 119 `NOT_STARTED` (all M2–M8 untouched).
- Roadmap: 9 milestone gates (M0–M8); M0 complete, M1 complete (owner-accepted 2026-12-24), M2 next.
- M1 API compatibility decision (see [docs/architecture/M1_API_COMPATIBILITY_MATRIX.md](docs/architecture/M1_API_COMPATIBILITY_MATRIX.md)): `minSdk = 29` (Android 10, selected with rationale from the API-feature matrix rather than assumed), `targetSdk = 36` (Android 16, Google Play 2026-08-31+ requirement), `compileSdk = 37.2` (required by Compose BOM `2026.11.01`).
- AccessibilityService is excluded from autonomous AI-agent tools under the documented Google Play policy boundary.
- Shizuku provider selection remains deferred; no provider is required for core operation.
- Build, release and diagnostic contract: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md).

## Research findings and limitations

The exact Shizuku fork documented in the historical device audit is thedjchi/Shizuku; its maintenance is reported paused, so it is optional and not a core dependency.

Linux execution-engine research compares Android-native Bionic tools, PRoot, zproot and AVF. No engine has been implemented or qualified. The choice belongs to the applicable implementation milestone and owner APK acceptance.

The Snapdragon 8s Gen 4 product page advertises a Hexagon NPU, but no NPU access or model execution on the reference device is claimed. NNAPI is deprecated from Android 15; QNN/LiteRT support requires exact provider/model/device qualification.

## Evidence boundary

M1 implements the native Android shell (`:core` + `:app`), workspace/SAF layer, WorkManager lifecycle task, capability broker, privacy-preserving schema v1 diagnostic export, EN/BN resources, and GitHub Actions CI APK pipeline. No terminal, Linux userspace, CPU/GPU/NPU backend, local AI model/agent, cron scheduler, boot restoration, developer package ecosystem, or hosting feature (M2–M8) is implemented. **No physical-device validation is claimed yet** — M1 remains awaiting owner testing of the exact CI-generated `droidnux-m1-debug.apk` and returned diagnostic bundle.
