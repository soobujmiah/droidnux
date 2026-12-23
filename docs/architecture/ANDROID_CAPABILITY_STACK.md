# Android Capability and Privileged Integration Architecture

**Status:** Research-backed design baseline. No implementation or device qualification is claimed.

## Objective

DroidNux uses the broadest useful set of Android-native capabilities while remaining a normal installable app. All capabilities are discovered, permissioned and supervised through one policy-aware broker. Root, Shizuku, Accessibility and unrestricted background execution are never assumed.

## Capability layers

1. Public Android SDK: preferred for lifecycle, storage, notifications, jobs, networking, package visibility and UI.
2. Special app access: notification listener, usage access, overlay, VPN, media projection, exact alarms or battery-optimization exemption only for a justified feature. AccessibilityService is excluded from agent tools and requires a separate policy-approved use case.
3. Shizuku adapter: optional IPC bridge for supported system APIs with ADB or root identity.
4. Root backend: optional and separately detected; never a core requirement.
5. OEM adapters: optional, versioned and capability-probed.
6. Fallback: public SDK, reduced function or explicit unsupported state.

Each capability reports availability, permission, provider, identity, Android API, OEM build, supported operations, restrictions and evidence level.

## Shizuku integration

Shizuku is an optional privileged integration provider. It is not part of the core runtime and no feature may require it to be installed or running.

### Historical fork audit

The prior ADT on-device forensic record identifies the fork used in the September 2026 setup as thedjchi/Shizuku, version v13.6.0.r1318-thedjchi. The public repository is Apache-2.0. Its latest stable release found during M0 research is v13.7.0-thedjchi (2026-07-02). Its latest repository commit found is 15ade0e40042dc72f0e502d50b4cb16e3a19095e (2026-07-15), which explicitly records that maintenance is paused.

This historical identification is not proof of the currently installed device version. The fork must not be described as currently maintained. If the owner intends a different fork, its exact repository must be supplied for audit. DroidNux must remain functional with the provider absent.

### Adapter requirements

A dedicated adapter owns Binder connection, permission request, provider version, UID detection, service death and reconnection. It checks permission and provider health at execution time. It distinguishes ADB shell identity (normally UID 2000) from root (UID 0). ADB permissions vary by Android version and OEM; shell is not root.

Use typed, narrow operation interfaces. Never expose unrestricted shell strings or raw Binder handles to agents and extensions. Shizuku UserService may host Java/native code in a separate process, but that process is not a normal Android application context; many Context APIs do not work normally. A stopped/restarted Shizuku server invalidates dependent work.

Each privileged operation declares capability ID, required identity, supported API range, rationale, risk, confirmation and rollback. No silent privilege escalation or assumption that hidden APIs are stable.

## Accessibility Service

AccessibilityService is not a general-purpose automation capability. Google Play prohibits using it for an app that autonomously initiates, plans and executes actions or decisions. DroidNux must not expose AccessibilityService as an AI-agent tool, including through a proxy or Tool Pack.

Any future non-assistive use must have a narrow, clearly understood, human-defined purpose; be disabled by default; explain the purpose before enabling; remain visibly active, scoped to approved packages/actions, immediately stoppable and revocable; and satisfy Play Console declaration, prominent in-app disclosure and affirmative consent requirements. Do not claim `isAccessibilityTool=true` unless disability support is the app's primary purpose and it meets the policy definition. Prefer public Android APIs and narrower capabilities. Never automate consent, permission dialogs, security challenges, payment approvals, credential/OTP extraction or unrelated app scraping. Raw accessibility trees and screen content are not retained by default.

Accessibility must never be used merely to keep DroidNux alive.

## Notifications and persistent status

A low-noise notification channel exposes service state, active job, resource status and pause/stop actions. A Foreground Service displays its required ongoing notification while doing a qualifying user-noticeable task. A notification is not a process lock, wake lock or immunity from process death. Notification permission denial is handled honestly. Notification-listener access is separate and sensitive; it is not required for DroidNux's own notifications. Prompts, terminal output, secrets and private paths are excluded from notification text by default.

## Lifecycle and scheduling

| Need | Preferred mechanism | Constraint |
|---|---|---|
| Deferrable persistent work | WorkManager | Constraints, quotas and battery policy apply |
| Platform jobs | JobScheduler | System controls execution window and quota |
| Exact user-requested time | AlarmManager | Special access and policy-sensitive |
| User-visible ongoing work | Foreground Service | Correct service type, permission and notification required |
| Short in-process work | Coroutine/executor | Process death ends it |
| Reboot recovery | Boot receiver + durable state | Eligible work only; API/target-SDK restrictions apply |
| Daemon-like local task | Foreground service + bounded supervisor | User-visible, resource-bounded and stoppable |

Cron-like scheduling is an app abstraction over Android APIs, not a promise of a permanent Unix cron daemon. WorkManager is the default for most persistent deferrable tasks; exact alarms are reserved for genuinely exact-time user workflows.

## AVF limitation

Android Virtualization Framework has strong isolation potential, but the public framework VM APIs are restricted System APIs requiring MANAGE_VIRTUAL_MACHINE. DroidNux must not rely on AVF for ordinary third-party app installations unless a supported public API or explicit OEM/system integration is established.

## Other Android capabilities to evaluate

- Storage Access Framework and document providers for explicit file selection.
- MediaStore for user-visible media.
- PackageManager with package-visibility rules.
- PackageInstaller for user-approved installation; no silent install promise.
- VPNService for user-enabled VPN features; Android consent and one-VPN constraints apply.
- MediaProjection for user-approved screen capture with system consent.
- NotificationListenerService only for an explicitly justified workflow.
- UsageStatsManager only with user-granted access and data minimization.
- SYSTEM_ALERT_WINDOW only for a genuine overlay feature, never as a background-start loophole.
- Companion Device Manager where pairing semantics fit.
- Bluetooth, USB, Wi-Fi, camera, microphone, location and sensors through public APIs and runtime permissions.
- Android Keystore and BiometricPrompt for protected secrets and user-presence confirmation.
- Widgets, shortcuts, share intents, app links and deep links as user-controlled entry points.
- Device-protected storage only for minimal boot-critical metadata.
- Backup/restore and uninstall behavior documented explicitly.

No capability is enabled merely because an API exists. It needs a use case, permission rationale, privacy review, API matrix and test.

## Capability broker contract

Each provider supports discovery, availability, consent, typed execution, cancellation, health and disconnect. The broker enforces allow-lists, typed schemas, user confirmation, rate limits, audit records, timeout and safe fallback. Agents never receive raw Binder handles or unrestricted privileged execution.

## Qualification matrix

Test provider absent/stopped/revoked/upgraded/restarted; shell versus root; partial permissions; Android API/target SDK; OEM background restrictions; process death/reboot/force-stop; notification denial; Accessibility revocation; binder death; cancellation/timeout/rollback; low battery and offline mode.

## Primary references

- Shizuku: https://github.com/RikkaApps/Shizuku
- Shizuku API: https://github.com/RikkaApps/Shizuku-API
- Historical fork: https://github.com/thedjchi/Shizuku
- AccessibilityService: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- Google Play Accessibility API policy: https://support.google.com/googleplay/android-developer/answer/10964491
- Google Play Developer Program Policy: https://support.google.com/googleplay/android-developer/answer/18977446
- Foreground services: https://developer.android.com/develop/background-work/services/fgs
- Foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types
- Background optimization: https://developer.android.com/topic/performance/background-optimization
- Doze: https://developer.android.com/training/monitoring-device-state/doze-standby
- Persistent work: https://developer.android.com/develop/background-work/background-tasks/persistent
- AVF architecture: https://source.android.com/docs/core/virtualization/architecture

Recheck against the target SDK and Android release selected for each release.
