# M0 Remaining Gates and Execution Plan

- Date: 2026-12-24
- Status: architecture baselines accepted; M0 is still IN_PROGRESS.
- Purpose: separate work that can be completed from repository research from evidence and owner actions that cannot be fabricated.

## 1. Decisions already accepted

The owner accepted the 13 active architecture decision baselines (ADR-0001–ADR-0005 and ADR-0007–ADR-0014) on 2026-12-24. This authorizes implementation planning against those constraints; it does not qualify implementations or waive test gates.

## 2. Remaining owner decisions

### SKB membership

The canonical SKB membership standard requires explicit owner confirmation. The current repository is planning/documentation-only, with no application source, build/test signal or generated state. The proposed outcome remains `SYNC_NOT_REQUIRED`. Do not bootstrap `.repo/`, add a participation approval, or register DroidNux until the owner explicitly confirms this outcome.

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

## 4. Device validation boundary

The reference-device spike is prepared but not executed. This ChatGPT session has no authorized live ADB/device execution channel. The owner-controlled Android workflow remains authoritative:
1. Android APK/AAB builds are produced by GitHub Actions/CI, not locally on the phone.
2. The owner manually downloads the intended CI artifact into `/sdcard/Download` and explicitly reports that it is ready.
3. Only then may the authorized workflow inspect that exact artifact; do not download CI artifacts autonomously or scan unrelated storage.
4. The owner performs application interaction. The agent may collect scoped diagnostics/evidence under the applicable authorization, but must not autonomously interact with the app.
5. No APK installation, permission grant, ADB-mode change, reboot, service restart, security-control change or data deletion is authorized by this document.

Read-only inventory commands and the execution-engine/inference test matrix are in `docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md`.

## 5. Accessibility and device evidence are release blockers, not paperwork

Do not mark Accessibility as implemented or available until a specific use case passes policy review. Do not mark Linux execution, GPU compute or NPU inference as verified based on source research, hardware specifications, library presence or successful delegate initialization.

## 6. M0 exit checklist

- [x] Product scope, non-goals and 132-entry feature catalogue documented.
- [x] 13 active ADR baselines accepted by owner.
- [x] Android lifecycle, Linux-engine, CPU/GPU/NPU and Shizuku source research recorded.
- [x] Threat model and R0–R4 authority baseline documented.
- [x] Device spike runbook prepared.
- [x] Google Play Accessibility policy constraints recorded.
- [ ] Owner confirms or revises SKB `SYNC_NOT_REQUIRED` outcome.
- [ ] Owner confirms or revises provisional Android `minSdk` recommendation before M1 freezes SDK configuration.
- [ ] Any concrete Accessibility use case passes policy review, or Accessibility remains excluded from the agent tool surface.
- [ ] Redmi Turbo 4 Pro read-only baseline captured under the owner-controlled workflow.
- [ ] At least one Linux execution candidate completes rootfs, dynamic loader, PTY, process/signal and bounded build tests on the physical device.
- [ ] CPU baseline correctness and resource measurements captured.
- [ ] GPU compute independently proves actual compute placement and correctness, or is explicitly recorded unsupported.
- [ ] NPU independently proves exact SM8735 model/operator placement, correctness and sustained stability, or is explicitly recorded unsupported.
- [ ] Security adversarial tests are completed when their corresponding implementation exists.

M0 remains `IN_PROGRESS` until the applicable exit gates are satisfied. If hardware paths are unsupported, M0 may close only after the unsupported status, fallback behavior and product-scope consequence are explicitly accepted and documented by the owner.
