# Android Capability and Privileged Integration Architecture

**Status:** Research-backed design baseline. No implementation or device qualification is claimed.

## Objective

DroidNux uses the broadest useful set of Android-native capabilities while remaining a normal installable app. All capabilities are discovered, permissioned and supervised through one policy-aware broker. Root, Shizuku, Accessibility and unrestricted background execution are never assumed.

## Capability layers

1. Public Android SDK: preferred for lifecycle, storage, notifications, jobs, networking, package visibility and UI.
2. Special app access: Accessibility, notification listener, usage access, overlay, VPN, media projection, exact alarms or battery-optimization exemption only for a justified feature.
3. Shizuku adapter: optional IPC bridge for supported system APIs with ADB or root identity.
4. Root backend: optional and separately detected; never a core requirement.
5. OEM adapters: optional, versioned and capability-probed.
6. Fallback: public SDK, reduced function or explicit unsupported state.

Each capability reports availability, permission, provider, identity, Android API, OEM build, supported operations, restrictions and evidence level.

## Shizuku integration

Shizuku is an optional privileged integration provider. DroidNux may use the owner's maintained Shizuku fork/API after source, licence, API and maintenance audit. It is not part of the core runtime.

A dedicated adapter owns binder connection, permission request, provider version, UID detection, service death and reconnection. It checks permission and provider health at execution time. It distinguishes ADB shell identity (normally UID 2000) from root (UID 0). ADB permissions vary by Android version and OEM; shell is not root and cannot access other apps' private data merely by being shell.

Use typed, narrow operation interfaces. Never expose unrestricted shell strings or raw Binder handles to agents and extensions. Shizuku UserService may host Java/native code in a separate process, but that process is not a normal Android application context; many Context APIs do not work normally. A stopped/restarted Shizuku server invalidates dependent work. Normal DroidNux features must continue without Shizuku.

Each privileged operation declares capability ID, required identity, supported API range, rationale, risk, confirmation and rollback. No silent privilege escalation or assumption that hidden APIs are stable.

## Accessibility Service

Accessibility is an optional assistive and user-directed UI automation capability, not a generic privilege or persistence workaround.

Permitted scope: user-requested UI assistance, DroidNux's own accessible interaction and clearly disclosed user-configured workflows. It is disabled by default, purpose-explained before enabling, visibly active, scoped to approved packages/actions, immediately stoppable and revocable. Raw accessibility trees and screen content are not retained by default. It must not automate consent, permission dialogs, security challenges, payment approvals, credential/OTP extraction or unrelated app scraping. Distribution policy must be reviewed before shipping any use case.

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

Cron-like scheduling is an app abstraction over Android APIs, not a promise of a permanent Unix cron daemon.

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
- AccessibilityService: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- Foreground services: https://developer.android.com/develop/background-work/services/fgs
- Foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types
- Background optimization: https://developer.android.com/topic/performance/background-optimization
- Doze: https://developer.android.com/training/monitoring-device-state/doze-standby
- Android 15 changes: https://developer.android.com/about/versions/15/behavior-changes-15
- Persistent work: https://developer.android.com/develop/background-work/background-tasks/persistent

Recheck against the target SDK and Android release selected for each release.

## Existing LAI and Ternux integration precedent

The owner's LAI repository already documents a useful separation of authority:
- platform-level Shizuku module with ShizukuController, PrivilegedUserService and ElevatedShell;
- typed argv-only elevated operations rather than raw shell strings;
- AgentRuntime dispatch through policy;
- approval-before-authority, replay guard and hash-chained ToolAuditRepository;
- separate AccessibilityGateway/AccessibilityAutomationService.

DroidNux should reuse these architectural lessons through its own contracts, not copy LAI modules blindly. LAI's current third-party register records Shizuku API/provider 13.1.5 under Apache-2.0; that is evidence of the LAI integration, not proof of a separate owner-maintained Shizuku fork. Ternux documentation references Shizuku rish for shell operations. The exact fork repository, commit, patch set and licence remain to be identified and audited before DroidNux pins or embeds it.

References:
- https://github.com/soobujmiah/lai/blob/main/docs/ARCHITECTURE.md
- https://github.com/soobujmiah/lai/blob/main/THIRD_PARTY_NOTICES.md
- https://github.com/soobujmiah/lai/blob/main/docs/DEVICE_TESTING.md
- https://github.com/soobujmiah/ternux/blob/main/CHANGELOG.md
