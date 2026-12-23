# M0 Physical-Device Feasibility Spike Runbook

- Target: Redmi Turbo 4 Pro / Snapdragon 8s Gen 4 (SM8735) / Android 16 (API 36)
- Purpose: collect evidence for execution-engine, lifecycle and hardware feasibility before M0 can close.
- Status: prepared; not executed in this session.
- Safety: all inventory commands below are read-only. Do not install an APK, grant a special permission, change ADB mode, disable security controls, reboot or restart a service as part of this runbook without explicit owner approval.

## 1. Capture the device baseline

Run from an authorized ADB host:

```bash
adb devices -l
adb shell getprop ro.product.model
adb shell getprop ro.product.device
adb shell getprop ro.product.cpu.abilist
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.fingerprint
adb shell uname -a
adb shell getenforce
adb shell getconf PAGE_SIZE
```

Record the output with date/time and the DroidNux research commit. Redact serial numbers and personal identifiers before committing evidence.

## 2. Source/build reproducibility for zproot

Candidate core revision inspected during M0 research: 12de5d196953dfd1bb7918db49dc6da999af6fb8 (2026-12-22). Confirm the revision before testing; do not silently test the moving default branch.

On a separate development host with Zig 0.16.0:

```bash
git clone https://github.com/zproot/zproot.git
cd zproot
git checkout 12de5d196953dfd1bb7918db49dc6da999af6fb8
zig version
zig build test
zig build -Dtarget=aarch64-linux-android -Doptimize=ReleaseSafe
```

Record the exact Zig version, commit, test output, artifact digest and build environment. A successful host build is not Android device execution evidence.

The upstream zproot-android project currently documents M9/M10 implementation but pending end-to-end device verification and an incomplete app UX. Do not treat it as a production-ready terminal or as a DroidNux dependency.

## 3. Controlled Android execution test

Only after a reviewable test APK has been produced by GitHub Actions/CI, the owner manually downloads that exact artifact into `/sdcard/Download`, explicitly reports `I downloaded it`, and the required event-scoped authorization is present:

1. Follow the canonical owner-controlled Android workflow: the owner performs application interaction; the agent does not autonomously control the app UI. Do not retrieve CI artifacts autonomously or scan unrelated storage.
2. Install the candidate only through the authorized artifact-handoff workflow in a disposable test state; do not overwrite any existing environment.
3. Verify package UID, app-private filesDir, SELinux context and native ABI.
4. Test only a small, known rootfs fixture with a recorded digest.
5. Run static and dynamically linked smoke binaries; record loader errors and exit codes.
6. Test path rewrite, file permissions, symlink, stat/statx, openat/openat2, signal delivery and process cleanup.
7. Test PTY allocation, input/output, resize, Ctrl-C, process-group cleanup and cancellation.
8. Install a small package set; record repository, package version, architecture and digest.
9. Run a bounded C or Rust hello-world build; record elapsed time, peak memory, CPU use and thermal state.
10. Repeat under screen-off/background conditions only after foreground-service policy is implemented and reviewed.
11. Stop the test app normally and verify the test workspace is preserved; do not clear data or uninstall without approval.

## 4. PRoot reference comparison

Use an independently built and license-reviewed PRoot reference. Do not copy GPL source into DroidNux before a separate licence decision. Compare the same rootfs digest and workload set:

- startup and process-spawn latency;
- syscall/path compatibility;
- package install and dynamic loader behavior;
- PTY and signal correctness;
- build workload elapsed time and peak memory;
- cancellation, crash recovery and data integrity;
- CPU/battery/thermal behavior.

A PRoot-style runtime is not treated as a security boundary stronger than the Android app sandbox.

## 5. CPU/GPU/NPU inference test

Use one fixed model and a fixed correctness dataset. Record model digest, quantisation, tokenizer/runtime version, SDK/backend, driver and all options.

For each backend independently:
- CPU baseline;
- GPU compute path (not graphics rendering);
- QNN/Hexagon NPU path only if exact SM8735 support and licensing are confirmed.

Measure output correctness/tolerance, actual backend placement, time-to-first-token or inference latency, throughput, peak memory, cancellation, thermal behavior and sustained stability. A created delegate or detected NPU is not a pass.

NNAPI must not be the only planned path because it is deprecated from Android 15.

## 6. Android lifecycle and permission test

Use a test build with explicit test controls. Record outcomes for:
- normal background and screen-off;
- WorkManager constraints and delayed execution;
- Android 16 job quota behavior, including long-running WorkManager workers and jobs launched from a Foreground Service;
- user-initiated data transfer job behavior for explicitly user-started network transfers;
- foreground service type and notification controls;
- notification permission denied;
- app process killed;
- force-stop boundary;
- reboot restoration of only previously enabled eligible work;
- Shizuku absent, denied, shell identity, service death and reconnect;
- Accessibility disabled and revoked.

Do not attempt to bypass force-stop, permission prompts, security dialogs or OEM restrictions.

## 7. Evidence record template

| Field | Value |
|---|---|
| Date/time | |
| Device model / SoC | |
| Android API / build fingerprint | |
| App/test artifact SHA-256 | |
| Source commit | |
| Rootfs/model digest | |
| Runtime / provider / driver version | |
| Test case and exact command | |
| Expected result | |
| Actual result | |
| Logs/measurement reference | |
| Outcome: PASS / FAIL / BLOCKED / NOT RUN | |
| Limitations | |

## 8. M0 gate

The Linux execution-engine decision remains open until at least one candidate completes the minimum rootfs, dynamic-loader, PTY, process/signal and bounded build tests on the reference device, with failure modes and resource measurements recorded. CPU/GPU/NPU claims remain unqualified until each backend independently passes its correctness and placement tests.
