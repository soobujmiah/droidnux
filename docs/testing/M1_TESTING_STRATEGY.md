# DroidNux M1 Testing Strategy

- Date: 2026-12-23
- Scope: Automated tests, static checks, and CI validation for M1.

## 1. Test Pyramid & Actual Suites

| Layer | Suite | Execution | What it verifies |
|---|---|---|---|
| Repository hygiene & manifest invariants | `scripts/verify_repo_hygiene.sh` | CI + local | No tracked keystores/secrets, executable `gradlew`, no trailing whitespace, no forbidden permissions in `app/src/main/AndroidManifest.xml` |
| Pure JVM unit tests (`:core`) | `LocalWorkspaceManagerTest` | CI `./gradlew :core:test` | Workspace initialization, atomic write/overwrite/read/delete, path-traversal/null-byte/absolute/reserved/symlink rejection, quota exceeded & low-space preflight, future schema fail-closed guard, protected marker/dir deletion guard, cache cleanup, integrity check with SHA-256 & orphan temp cleanup, SAF grant record/reconcile/revoke |
| Pure JVM unit tests (`:core`) | `DefaultCapabilityBrokerTest` | CI `./gradlew :core:test` | Domain separation (cross-domain lookup denied), `AVAILABLE`/`DENIED`/`REVOKED`/`PERMISSION_REQUIRED`/`NOT_IMPLEMENTED`/`UNAVAILABLE` gating, honest `E0` workstation probes |
| Pure JVM unit tests (`:core`) | `LogRedactorAndStoreTest` | CI `./gradlew :core:test` | Secret/token/JWT/key/email/IP/IMEI/URI-query redaction, loopback preservation, length truncation, bounded ring buffer cap & level filter & clear |
| Pure JVM unit tests (`:core`) | `AuditLogAndSettingsTest` | CI `./gradlew :core:test` | Audit redaction/cap/ordering, quota & log-cap validation bounds |
| Pure JVM unit tests (`:core`) | `DiagnosticBundleBuilderTest` | CI `./gradlew :core:test` | Schema v1 ZIP structure, internal SHA-256 checksum verification, manifest deserialization, log redaction inside ZIP, preview accuracy, validator rejection of bad version/blank commit/PEM key |
| Android JVM / Robolectric (`:app`) | `DroidNuxPlatformTest` | CI `./gradlew :app:testDebugUnitTest` | `BuildInfo` metadata & SDK pins, coarse `DeviceProfile`, Android capability probes (including excluded Accessibility & optional Shizuku), SAF filename sanitization, DataStore settings persistence & validation failure, `WorkspaceIntegrityWorker` execution, `WorkManagerTaskScheduler` enqueue/cancel state mapping |
| Android Compose UI (`:app`) | `DroidNuxComposeNavigationTest` | CI `./gradlew :app:testDebugUnitTest` | Full `DroidNuxApp` navigation across Home, Workspace, Capabilities (Android Native vs Workstation), Diagnostics (Export Preview modal with excluded-items list), and Settings |
| Android Lint (`:app`) | `lintDebug` | CI `./gradlew :app:lintDebug` | `NewApi` enforced as **error** (guards API 29 floor against `compileSdk 37.2`), exported component checks, Android security & resource checks |
| Instrumentation compile check (`:app`) | `compileDebugAndroidTestKotlin` | CI | Compiles `DroidNuxInstrumentationSmokeTest` for future device/emulator execution |
| Release shrink check (`:app`) | `assembleRelease` | CI | Validates R8/ProGuard shrinking and resource shrinking (unsigned unless signing secrets configured) |

## 2. Failure-Path Coverage

Tests explicitly assert failure paths rather than only happy paths:
- Path traversal (`../`), absolute paths, null bytes, symlink escapes, writes to `runtime/`, deleting schema marker or top-level storage class directories.
- Quota exceeded and low partition free space (`< 50 MiB`).
- Future workspace schema versions refuse downgrade.
- Cross-domain capability lookup denied.
- Out-of-range settings quota/log retention rejected.
- Diagnostic validator rejects invalid schema version, blank commit SHA, and leaked private-key headers.
- WorkManager task cancellation transitions cleanly to `CANCELLED`.

## 3. Honesty Policy & Verified CI Results

- **Latest verified code CI run:** [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) (`Android M1 CI`, commit `a1c0b7e`, `5m25s`):
  - `:core:test`: **`18` tests, `0` failures, `0` errors, `0` skipped**
  - `:app:testDebugUnitTest`: **`8` tests, `0` failures, `0` errors, `0` skipped**
  - `:app:lintDebug`: **`0` errors, `17` warnings**
  - `:app:compileDebugAndroidTestKotlin`: **passed** (compiled only; not executed on emulator/device in CI)
  - `:app:assembleDebug` + `:app:assembleRelease` (R8 shrunk, unsigned): **passed**
- Code coverage percentages are **not** claimed because no JaCoCo/Kover coverage tool is configured in M1.
- Robolectric JVM tests run at API 35; they do **not** replace physical-device testing on Android 16 (API 36).
- `DroidNuxInstrumentationSmokeTest` is compiled in CI (`compileDebugAndroidTestKotlin`) and is **not** executed on an emulator/device in CI at M1.
