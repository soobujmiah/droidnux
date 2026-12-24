# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m1-partial-device-evidence-awaiting-acceptance
strategic_priority: null
maturity: M0 baseline complete; M1 native foundation implemented with green CI build/tests/lint; partial Android 16 diagnostic export received, awaiting remaining checklist confirmation and explicit owner acceptance
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: M0 docs + 13 accepted ADRs + M1 :core/:app source + CI run 51451434249 (PR #2) + owner-supplied manifest.json & capabilities.json from Xiaomi 25053RT47C (Android 16 / API 36, arm64-v8a) exported 2026-12-24T05:30:10.499Z; remaining checklist items & explicit owner ACCEPT M1 decision still pending
active_blockers:
  - Remaining M1 physical-device checklist confirmations (UI/accessibility/Bangla/theme restart/SAF import & revoke/invalid-path rejection/offline startup/notification denial path) and explicit ACCEPT M1 decision
  - Exported logs.jsonl and checksums.sha256 were not included with the owner upload (only manifest.json and capabilities.json)
  - Production release signing secrets not yet configured in GitHub Actions (release APK built unsigned for R8 verification only)
next_gate: Owner finishes remaining checklist items (confirming SHA-256 and logs/checksums review) and gives ACCEPT M1 or CHANGES REQUESTED before merging PR #2 and starting M2
```

DroidNux is an independent Android-native personal computing and automation platform. M0 product definition, architecture research, threat model, active ADR baselines and applicable owner decisions are complete. **M1 — Native Platform Foundation** is implemented in `:core` and `:app` with a passing GitHub Actions CI pipeline, and awaits owner physical-device acceptance.

## Current milestone

M0 — Product and architecture baseline: **COMPLETE**.

M1 — Native platform foundation: **IMPLEMENTED_UNVERIFIED / CI_PASS / APK_READY — AWAITING OWNER PHYSICAL-DEVICE ACCEPTANCE**.
- Working branch: `arena/1205c954-droidnux` (branched from `main` at `ad56a9cdf92be33abc8baec089e4b85e18690be3`).
- Verified M1 CI run: `Android M1 CI` run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) on commit `a1c0b7e` (`5m25s`).
  - `:core:test`: `18` tests, `0` failures, `0` errors, `0` skipped.
  - `:app:testDebugUnitTest` (Robolectric API 35 + WorkManager + DataStore + Compose UI): `8` tests, `0` failures, `0` errors, `0` skipped.
  - `:app:lintDebug`: `0` errors, `17` warnings.
  - `:app:compileDebugAndroidTestKotlin`: passed (not executed on device/emulator in CI).
  - Debug APK: `droidnux-m1-debug.apk` (`io.droidnux.app.debug`, `0.1.0-m1-debug`, code `1`, `41,832,011` bytes, SHA-256 `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`).
  - Release APK (R8 shrunk, unsigned): `app-release-unsigned.apk` (`3,900,934` bytes, SHA-256 `89c46612d8726121e6039874cb441a022aa1b6783bbff722782f85bb61d3bd3e`, status `unsigned-release-not-installable`).
- Physical-device acceptance: **PARTIAL EVIDENCE RECEIVED — AWAITING REMAINING CHECKLIST ITEMS & EXPLICIT OWNER ACCEPTANCE.**
  - Owner supplied `manifest.json` and `capabilities.json` exported `2026-12-24T05:30:10.499Z` from **Xiaomi `25053RT47C`** (Redmi Turbo 4 Pro), **Android 16 (API 36)**, `arm64-v8a` (`11,233 MB` RAM, `61,544 MB` workspace partition free).
  - Matched PR #2 CI run [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) (synthetic PR merge commit `5a7bcd228c823bd02b02dc6bed01867cf218ca77` = `ce95aca` merged onto `ad56a9c`, built `2026-12-23T22:18:13Z`).
  - Proven on hardware from those two JSON files: app install/launch, schema `v1` workspace `READY` (`files=2`, `usedBytes=581`, quota changed from `512 MiB` default to `2048 MiB` / `2,147,483,648` B), WorkManager `WORKSPACE_INTEGRITY_CHECK` `SUCCEEDED (100%)`, `errors: []`, 10 `ANDROID_NATIVE` probes (`6 AVAILABLE` incl. `post_notifications` granted, `3 NOT_CONFIGURED`, `1 UNAVAILABLE` policy-excluded Accessibility), 5 `WORKSTATION` probes `NOT_IMPLEMENTED`, `local_hosting: DISABLED`, and clean privacy fields (no serial/`ANDROID_ID`/IMEI/location/secrets).
  - Still pending before closing M1: `logs.jsonl` / `checksums.sha256` review, APK SHA-256 verification confirmation, written PASS/FAIL for offline launch, `APP-03` layout/TalkBack/font scaling, `APP-04` Bangla copy/switch, `APP-06` theme restart, `CORE-01` notes/`../` rejection/`runtime/` guard/SAF import & revoke (`safGrants=0` in snapshot)/cache clear, `POST_NOTIFICATIONS` denial path, and explicit `ACCEPT M1` decision.
- Note: Docs-only commits pushed after `ce95aca` re-run CI automatically; the owner's tested artifact remains run `51451434249`.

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
- Product feature catalogue: 132 planned feature IDs — 11 `IMPLEMENTED_UNVERIFIED` (`APP-01`–`APP-06`, `CORE-01`, `OPS-01`, `SEC-01`, `AND-01`, `AND-07`), 2 `IN_PROGRESS` (`AND-06`, `QUAL-01`), and 119 `NOT_STARTED` (all M2–M8 untouched).
- Roadmap: 9 milestone gates (M0–M8); M0 complete, M1 implemented & CI-passing (awaiting owner physical-device acceptance).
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
