# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: architecture-baseline-complete
strategic_priority: null
maturity: product definition and architecture baseline accepted; implementation not started
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: documentation baseline complete; 13 active ADRs accepted; M0 source research and threat model recorded; no application implementation or operational CI APK pipeline verified
active_blockers: []
next_gate: M1 Native Platform Foundation — implement Kotlin/Compose application shell, app-owned workspace, lifecycle/permission foundation, diagnostics and GitHub Actions APK pipeline
```

DroidNux is an independent Android-native personal computing and automation platform. M0 product definition, architecture research, threat model, active ADR baselines and applicable owner decisions are complete. No application source or runtime capability is claimed as implemented or device-qualified.

## Current milestone

M0 — Product and architecture baseline: **COMPLETE**.

M1 — Native platform foundation: **NOT_STARTED**. The next implementation gate is the native application shell and its cloud build/release foundation.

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
- Owner approved SKB membership outcome `SYNC_NOT_REQUIRED` on 2026-12-24. No SKB bootstrap, generated `.repo/` state, participation approval or registry registration will be performed at this stage. Reassess after M1 establishes a real authoritative build/test signal.
- Product feature catalogue: 132 planned feature IDs; all remain NOT_STARTED.
- Roadmap: 9 milestone gates (M0–M8); M0 complete, M1 next.
- Provisional M1 `minSdk = 29` remains a candidate only; final choice is deferred to the M1 API-feature and supported-device review.
- Google Play target API policy requires targetSdk 36+ for relevant submissions from 2026-08-31; this does not dictate minSdk.
- AccessibilityService is excluded from autonomous AI-agent tools under the documented Google Play policy boundary.
- Shizuku provider selection remains deferred; no provider is required for core operation.
- Build, release and diagnostic contract: [docs/BUILD_RELEASE_DIAGNOSTICS.md](docs/BUILD_RELEASE_DIAGNOSTICS.md).

## Research findings and limitations

The exact Shizuku fork documented in the historical device audit is thedjchi/Shizuku; its maintenance is reported paused, so it is optional and not a core dependency.

Linux execution-engine research compares Android-native Bionic tools, PRoot, zproot and AVF. No engine has been implemented or qualified. The choice belongs to the applicable implementation milestone and owner APK acceptance.

The Snapdragon 8s Gen 4 product page advertises a Hexagon NPU, but no NPU access or model execution on the reference device is claimed. NNAPI is deprecated from Android 15; QNN/LiteRT support requires exact provider/model/device qualification.

## Evidence boundary

No application source, Android build files, operational GitHub Actions APK pipeline, runtime, terminal, CPU/GPU/NPU backend, scheduler, boot restoration or hosting feature is claimed as implemented. The 132 catalogue entries remain NOT_STARTED. All device/runtime claims require evidence from the exact owner-tested CI APK for the milestone that implements them.
