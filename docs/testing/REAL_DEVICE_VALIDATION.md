# Android Physical-Device Validation Plan

> **Consolidated digest:** See [`DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](DEVICE_EVIDENCE_AND_TEST_REPORTS.md) for all builds (`0.1.0-m1` → `0.5.0-m4`).

## Evidence standard

An Android CI build is not proof of device behavior. Every platform, lifecycle, hardware, GUI, performance or thermal claim identifies device model and SoC; Android version/API/security patch/OEM build; app version, commit and artifact digest; provider/driver/runtime versions; date, procedure, expected/actual result; sanitized logs/measurements; pass/fail/blocked outcome and limitations.

First reference target: Redmi Turbo 4 Pro (Snapdragon 8s Gen 4 / SM8735, Adreno 825, Android 16). This is one qualification target, not a universal compatibility claim.

## M0 feasibility runbook

The source-based M0 feasibility assessment is in ../research/M0_FEASIBILITY_AND_RISK_REPORT.md. The controlled physical-device experiment procedure is in M0_DEVICE_SPIKE_RUNBOOK.md. The runbook is prepared but has not been executed. It explicitly separates read-only device inventory from tests requiring an APK installation or permission changes.

## Test environments

Clean install, upgrade, app data retained/cleared, network on/off, battery saver, Doze/App Standby, screen on/off, locked/unlocked, backgrounded, process-killed, force-stopped, rebooted, OEM autostart allowed/denied, notification permission granted/denied, Shizuku absent/shell/root-if-available/revoked/restarted, Accessibility disabled/enabled/revoked.

## Functional groups

### Native app
Cold/warm startup, navigation, localization, screen readers, keyboard, touch targets, rotation/resizing and low-memory recovery.

### Linux runtime
Rootfs integrity, shell, PTY, signals, child processes, package manager, compiler/interpreter smoke tests, storage isolation, cancellation, process death and recovery.

### Shizuku
Binder availability, identity detection, permission denial, service death, operation allow-list, unsupported operation, cancellation and reconnection.

### Accessibility
Disclosure, explicit enable/disable, scoped workflow, stop control, sensitive-screen exclusion, no hidden capture, revocation and distribution-policy review.

### Background and automation
WorkManager persistence, JobScheduler constraints, exact alarm access, foreground-service types, notification controls, boot restoration, force-stop, restricted battery state and OEM battery management.

### CPU/GPU/NPU
Provider discovery, backend initialization, real execution confirmation, correctness comparison, memory, latency, throughput, concurrency, cancellation, fallback, thermally safe soak, throttling and recovery.

### Local AI
Model digest, tokenizer, fixed-input smoke tests, time-to-first-token, throughput, memory ceiling, output tolerance, context overflow, cancellation, offline behavior and tool permission boundaries.

### Hosting
Loopback default, LAN opt-in, authentication, TLS, bind behavior, app stop, network change, IPv4/IPv6, port collision and no unintended public exposure.

## Lifecycle expectations

| Scenario | Expected behavior |
|---|---|
| Normal background | eligible jobs execute according to system scheduler |
| Process killed | durable job state remains; in-process work is not falsely marked alive |
| Reboot | only previously enabled eligible work is restored within platform rules |
| Force-stop | do not bypass; resume only after user/system allowed relaunch |
| Battery restricted | status explains likely blocked work; no false success |
| Shizuku stopped | privileged tasks pause/fail closed; ordinary app remains usable |
| Notification denied | explain visibility/control degradation |
| Permission revoked | next operation is denied before side effect |

## Evidence levels

E0 design only; E1 static/unit tests; E2 emulator/instrumented; E3 physical-device functional test; E4 sustained/thermal and failure-recovery qualification; E5 release qualification across a declared device/API matrix. VERIFIED is limited to the evidence level and device/API scope required by acceptance criteria.

## Release gate

A successful compile is insufficient. Release requires security/privacy review, physical-device smoke tests, lifecycle and recovery tests, supported-device matrix, signed artifact provenance and rollback rehearsal.
