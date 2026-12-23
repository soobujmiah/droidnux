# M0 Remaining Gates and Execution Plan

- Date: 2026-12-24
- Status: architecture baselines accepted; M0 is still IN_PROGRESS.
- Delivery decision: cloud/GitHub-based builds and owner-tested milestone APKs. Local builds and local agent-run device tests are not required in the current phase.
- Purpose: separate documentation/owner decisions from runtime evidence that will be collected against the relevant milestone APK.

## 1. Decisions already accepted

The owner accepted the 13 active architecture decision baselines (ADR-0001–ADR-0005 and ADR-0007–ADR-0014) on 2026-12-24. This authorizes implementation planning against those constraints; it does not qualify implementations or waive test gates.

## 2. Remaining owner decisions

### SKB membership

The canonical SKB membership standard requires explicit owner confirmation. The current repository is planning/documentation-only, with no application source, build/test signal or generated state. The proposed outcome remains `SYNC_NOT_REQUIRED`. The owner's latest cloud-build direction does not itself approve or reject this separate SKB membership proposal.

Do not bootstrap `.repo/`, add a participation approval, or register DroidNux until the owner explicitly confirms this outcome. This is a separate governance item, not a blocker for the product milestone delivery workflow.

### Android support range

Working engineering recommendation for M1 planning:
- `minSdk = 29` (Android 10) as a provisional compatibility floor.
- `targetSdk = 36` (Android 16) for a Google Play release submitted under the policy effective 2026-08-31.
- Reassess minSdk against actual target-user/device data and the M1 API-feature matrix before freezing Gradle configuration.

The minSdk recommendation is not owner-approved and must not be treated as a final product commitment. Google Play target API policy does not dictate minSdk. Google's public distribution dashboard snapshot currently surfaced in research ends 2025-11-24; it is not sufficient to claim precise late-2026 market coverage. Use Play Console Reach and devices once the app has audience data.

### Shizuku

No Shizuku provider is required for M0 or core operation. Keep the provider adapter deferred and optional. The historical `thedjchi/Shizuku` fork is reported as maintenance-paused; do not make it the default or rely on its watchdog/boot behavior. Reopen provider selection only when a concrete feature requires a privileged operation and an exact maintained provider is audited.

## 3. Accessibility policy boundary

The Google Play Accessibility API policy is a material constraint for DroidNux:
- A general-purpose workstation/AI assistant must not claim `isAccessibilityTool=true` unless its primary purpose is disability support and it meets the policy definition.
- AccessibilityService must not be exposed as a tool that lets an AI agent autonomously initiate, plan and execute actions or decisions.
- Prefer public Android APIs, explicit Intents, SAF, notification APIs and narrow supported integrations.
- Any future non-assistive AccessibilityService use requires a narrow human-understood purpose, Play Console declaration, prominent in-app disclosure and affirmative consent; it must not bypass platform security/privacy controls.
- Accessibility is not a persistence workaround and cannot be used to circumvent owner-operated device testing.

These constraints refine ADR-0001 and ADR-0014; they do not grant any new runtime capability.

## 4. Cloud milestone delivery and owner acceptance

The current development workflow is:
1. Implement one milestone (or a clearly scoped increment) at a time.
2. Build APK in GitHub Actions/CI; no local build is required.
3. Publish APK with source commit, CI run, version/build metadata and SHA-256.
4. Owner downloads, installs and tests the exact artifact.
5. APK provides user-initiated, privacy-preserving diagnostic export.
6. Owner reviews and shares the diagnostic bundle plus test report.
7. Engineering triages findings and iterates; milestone closes only after acceptance criteria pass.

A CI green check is not device/runtime acceptance. Device testing is milestone-scoped and performed by the owner against CI-generated APKs. Local build/test is deferred unless a later concrete need justifies it.

## 5. Diagnostic export contract

Every milestone APK must include diagnostic export for the features implemented in that milestone. Minimum baseline:
- app version, versionCode, build variant, source commit and CI run/build identifier;
- Android API, device model/ABI summary and relevant runtime capability state;
- subsystem/provider/runtime versions where applicable;
- structured error codes, operation state and bounded app-owned logs;
- test/diagnostic schema version and export timestamp.

The export must be explicit and user-initiated, bounded, app-private by default and reviewable before sharing. Never include secrets, tokens, credentials, private message/content data, unrelated files or unrestricted storage contents. Redact unnecessary device/user identifiers. Feature-specific measurements (latency, memory, thermal state, backend placement) are added only when relevant and available with clear provenance.

## 6. M0 exit checklist

- [x] Product scope, non-goals and 132-entry feature catalogue documented.
- [x] 13 active ADR baselines accepted by owner.
- [x] Android lifecycle, Linux-engine, CPU/GPU/NPU and Shizuku source research recorded.
- [x] Threat model and R0–R4 authority baseline documented.
- [x] Device/release validation runbook prepared for future milestone APKs.
- [x] Google Play Accessibility policy constraints recorded.
- [ ] Owner confirms or revises provisional Android `minSdk` recommendation before M1 freezes SDK configuration.
- [ ] Final M0 documentation consistency review.
- [ ] Any concrete Accessibility use case passes policy review, or Accessibility remains excluded from the agent tool surface.

Physical-device execution, Linux engine qualification, CPU/GPU/NPU tests, lifecycle tests and security adversarial tests are not required to close documentation-only M0. They remain acceptance gates for the milestones that implement those capabilities. No runtime capability may be marked VERIFIED before the owner tests the relevant CI-generated APK and supplies evidence.

M0 remains `IN_PROGRESS` until its documentation and applicable owner decisions are complete. Hardware limitations, fallback behavior and backend support must be documented and accepted in their respective milestones.
