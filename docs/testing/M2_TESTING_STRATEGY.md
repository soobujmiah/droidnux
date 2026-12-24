# M2 Testing Strategy

```yaml
milestone: M2 — Independent Execution and Terminal
status: CI_VERIFIED_AND_OWNER_ACCEPTED_2026_12_24
date: 2026-12-24
ci_run: 51527469971 (7deef2c75b89f78b6a73a47b26c1dacb217f7f0f)
```

## 1. Automated Verification Layers (CI & Host)

| Layer | Command / Step | Scope & What It Proves |
|---|---|---|
| Repo hygiene & secret scan | `bash scripts/verify_repo_hygiene.sh` | Forbids `INTERNET`/broad storage permissions, credential patterns, trailing whitespace |
| Host POSIX PTY C11 core test | `gcc -std=c11 -Wall -Wextra -Werror -O2 app/src/main/cpp/pty_core.c app/src/main/cpp/test_pty_core.c` | Compiles cleanly with strict warnings; proves `sysconf(_SC_PAGESIZE)`, missing-binary `-ENOENT`, PTY echo, `TIOCSWINSZ` resize, foreground `SIGINT` (`TIOCGPGRP`) against `sleep 30`, and exit code `42` |
| `:core` JVM unit tests | `./gradlew :core:test` | M1 tests + `ProcessSupervisorTest`, `LocalRootfsStoreTest` (SHA-256, zip-slip, zip-bomb, quota, corrupt manifest, remove), `AnsiTerminalBufferTest` (UTF-8, SGR colors, alt screen, scrollback cap, resize), Schema v2 `DiagnosticBundleBuilderTest` |
| `:app` Robolectric & Compose UI tests | `./gradlew :app:testDebugUnitTest` | `DroidNuxPlatformTest` (incl. M2 capability separation & L0/L1 descriptors) + `DroidNuxComposeNavigationTest` (`Home` -> `Terminal` + `Environments` dialog -> `Workspace` -> `Capabilities` -> `Diagnostics` -> `Settings`) |
| Android Lint (debug) | `./gradlew :app:lintDebug` | `abortOnError = true` (0 errors/fatal permitted) |
| Instrumentation compile check | `./gradlew :app:compileDebugAndroidTestKotlin` | Verifies `DroidNuxInstrumentationSmokeTest` compiles (not executed on device/emulator in CI) |
| Native ABI & 16 KiB ELF check | `readelf -lW` across all `lib/*/*.so` in `app-debug.apk` | Proves `libdroidnux_pty.so` exists for `arm64-v8a` & `x86_64` and every `LOAD` segment has `Align >= 0x4000` (16 KiB) |
| Debug & unsigned R8 Release APKs | `:app:assembleDebug`, `:app:assembleRelease` | Proves buildability, R8 keep rules for `NativePtyBridge` + `kotlinx.serialization`, `aapt2` permissions (`POST_NOTIFICATIONS` only), SHA-256 provenance |

## 2. Known Gaps (Never Hidden)

- **Physical-device tests** (real Android 16 Bionic `mksh`, SELinux/seccomp, Xiaomi HyperOS lifecycle, IME soft keyboard, external hardware keyboard, TalkBack, 16 KiB / 4 KiB runtime behavior) are **NOT** executed in CI.
- **`androidTest` instrumentation** is compiled only; not run on an emulator or device in CI.
- **API 29–35 hardware matrix** (`QUAL-01`) remains untested on physical devices.
- **`zproot` vs `PRoot` runtime benchmark** (`M2.4`) is `PENDING_DEVICE_SPIKE`.
- **Code coverage** (JaCoCo/Kover) is not configured yet.
- **Release signing secrets** are not configured; release APK is unsigned for R8 verification only.

## 3. Acceptance Gate

M2 moves from `IMPLEMENTED_UNVERIFIED` to `VERIFIED` **only** after:
1. GitHub Actions CI passes with zero errors, zero failed/skipped tests, and verified `0x4000` ELF alignment.
2. The owner installs the exact CI-generated `droidnux-m2-debug.apk` on Xiaomi `25053RT47C` (Android 16 / API 36), runs `docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md`, and shares diagnostic evidence confirming L0 PTY shell behavior and Schema v2 output.
