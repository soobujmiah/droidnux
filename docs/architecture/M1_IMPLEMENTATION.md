# DroidNux M1 Architecture & Implementation Notes

- Date: 2026-12-23
- Scope: Implemented M1 Native Platform Foundation (`:core` + `:app`)
- Authority: Accepted ADRs (`ADR-0001`–`ADR-0005`, `ADR-0007`–`ADR-0014`), Product Blueprint, Threat Model, `docs/BUILD_RELEASE_DIAGNOSTICS.md`.

## 1. Module Structure

Two Gradle modules enforce compile-time layer boundaries without premature microservice sprawl:

- **`:core`** (pure Kotlin/JVM library, zero Android framework imports):
  - `model/`: `ErrorCode`, `ErrorSeverity`, `DroidNuxError`, `AppResult`, `Clock`, `Sha256`, `BuildInfo`, `DeviceProfile`, `AppSettings`, `ThemeMode`, `AppLanguage`.
  - `workspace/`: `WorkspaceStorageClass`, `WorkspaceLayout`, `SafePathValidator`, `AtomicFileOps`, `WorkspaceQuotaPolicy`, `WorkspaceRepository`, `LocalWorkspaceManager`.
  - `capability/`: `CapabilityDomain` (`ANDROID_NATIVE` / `WORKSTATION`), `RiskTier`, `CapabilityStatus`, `CapabilityDescriptor`, `CapabilityBroker`, `DefaultCapabilityBroker`, `buildFutureWorkstationProbes`.
  - `settings/`: `SettingsRepository`, `DefaultSettingsValidator`.
  - `lifecycle/`: `TaskKind`, `TaskStatus`, `TaskConstraintsSpec`, `TaskSnapshot`, `TaskScheduler`, `ForegroundServicePolicy`.
  - `logging/`: `LogLevel`, `LogEntry`, `LogRedactor`, `LogStore`, `BoundedLogStore`.
  - `audit/`: `AuditOutcome`, `AuditEvent`, `AuditLogRepository`, `BoundedAuditLogStore`.
  - `diagnostics/`: `DiagnosticSchema`, `DiagnosticManifest`, `DiagnosticSchemaValidator`, `DiagnosticBundleBuilder`.
- **`:app`** (Android application, `io.droidnux.app`; debug suffix `.debug`):
  - `di/`: `AppContainer` / `DefaultAppContainer` — explicit manual constructor DI. Chosen over Hilt/KSP to keep M1 builds fast, reflection-free, deterministic across AGP 9.5 / Kotlin 2.5, and straightforward to substitute in tests.
  - `data/`: `DataStoreSettingsRepository`, `AppDiagnosticsPersistence`, `SafDocumentAdapter`, `AndroidDiagnosticExporter`.
  - `platform/`: `AndroidBuildInfoProvider`, `AndroidDeviceInfoProvider`, `AndroidCapabilityProbes`, `AndroidNotificationHelper`, `WorkspaceIntegrityWorker`, `WorkManagerTaskScheduler`.
  - `ui/`: `DroidNuxTheme` (Material 3 Light/Dark/System + optional API 31+ Dynamic Color), `DroidNuxDestination`, `DroidNuxViewModel`, `DroidNuxApp` (`NavigationBar` < 600dp / `NavigationRail` >= 600dp), `HomeScreen`, `WorkspaceScreen`, `CapabilitiesScreen`, `DiagnosticsScreen`, `SettingsScreen`, `AboutScreen`.

## 2. App-Owned Workspace Layout (`files/workspace/`)

| Directory | Purpose | Backup policy |
|---|---|---|
| `projects/` | User-created notes and future local project files | Excluded |
| `imports/` | Explicit user-selected copies imported via SAF (`16 MiB` M1 cap) | Excluded |
| `metadata/` | `workspace_schema.json`, `integrity_report.json`, `saf_grants.json` | Included |
| `cache/` | Reproducible temporary cache data | Excluded |
| `ephemeral/` | Transient scratch/staging files | Excluded |
| `runtime/` | Reserved read-only boundary for future M2 execution engines | Excluded |

Safeguards implemented:
- `SafePathValidator`: rejects empty paths, null characters, absolute paths, `.`/`..` traversal segments, and symbolic links resolving outside `files/workspace/`.
- `AtomicFileOps`: writes sibling `.droidnux-tmp-<uuid>`, calls `fd.sync()`, then moves atomically (`ATOMIC_MOVE` with safe fallback to `REPLACE_EXISTING`), cleaning up temp files on failure.
- `WorkspaceQuotaPolicy`: enforces user-configured quota (`64`–`8192 MiB`, default `512 MiB`) and a `50 MiB` minimum device free-space safety floor.
- Schema migration: initializes `workspace_schema.json` at `v1` and **fails closed** on unknown future schema versions rather than downgrading user data (`ADR-0012`).

## 3. Lifecycle & Background Work

- Implemented strictly via AndroidX `WorkManager` (`WorkspaceIntegrityWorker`, `WorkManagerTaskScheduler`).
- Uses deferrable constraints (`requiresStorageNotLow`, optional charging/battery flags), progress updates, cancellation, unique work policy (`REPLACE`), and process-recreation-safe `Flow<TaskSnapshot>`.
- No foreground service is declared or started in M1 (`ForegroundServicePolicy.M1_FOREGROUND_SERVICE_REQUIRED = false`).
- No boot restoration receiver or exact alarm is declared by DroidNux in M1.
- Note: AndroidX WorkManager (`2.12.0`) merges library entries (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`) and `androidx.core` merges `io.droidnux.app.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` into the final APK. WorkManager's `RECEIVE_BOOT_COMPLETED` and bare `FOREGROUND_SERVICE` permissions are removed at source via `tools:node="remove"` (F-SEC-05 trim, 2026-12-29 — DroidNux schedules only one unique OneTimeWork, on demand; no periodic/expedited/foreground/boot-reschedule reliance). Historically verified via `aapt2` in CI run `51450040015` (`a1c0b7e`); since the trim, verified by the CI merged-permission denylist assertion, Self-Test step 13 hard-fail, and `WorkManagerTrimAndroidTest` (enqueue-to-SUCCEEDED proof on emulator, E2). DroidNux M1 itself schedules no periodic/boot tasks, declares no `foregroundServiceType`, and never calls `setForeground()`.

## 4. Permission & Capability Separation

- Direct manifest declaration: only `android.permission.POST_NOTIFICATIONS` (optional runtime permission on Android 13+ requested **only** when the user opens the rationale dialog in the Capability Center to enable task-completion notices).
- Zero storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`).
- Zero `INTERNET` permission and zero listening network sockets in M1.
- Zero `AccessibilityService` declaration (`android.accessibility_agent_excluded` documents the Google Play policy prohibition).
- Zero Shizuku/root dependency (`android.shizuku_optional_adapter` reports `NOT_CONFIGURED`).
- `DefaultCapabilityBroker.verifyExecutionAllowed(id, expectedDomain)` fails closed on cross-domain lookups, separating `ANDROID_NATIVE` from `WORKSTATION`.

## 5. Diagnostic Export Specification (Schema v1)

Export ZIP (`droidnux-diagnostics-v<versionCode>-<timestamp>.zip`) generated strictly inside `files/diagnostics/exports/` (exposed solely via scoped `FileProvider` for explicit user sharing, or copied out via SAF `CreateDocument`):

- `manifest.json`: `schema_version` (`1`), `exported_at`, `app` metadata, `build` provenance (commit SHA, CI workflow/run ID/URL, toolchain pins), coarse `device` profile (no serial/ANDROID_ID/IMEI/MAC/location), `diagnostics` (`feature_states`, `subsystems`, `errors`, `log_files`, `log_entry_count`), `redactions_applied`.
- `capabilities.json`: full capability descriptor snapshot across both domains.
- `logs.jsonl`: bounded, redacted app-owned log entries.
- `checksums.sha256`: SHA-256 digest of each internal file.

Privacy controls:
- `LogRedactor` strips PEM private keys, Bearer tokens, JWTs, GitHub tokens, API-key prefixes, sensitive `key=value` pairs, `content://` query strings, email addresses, non-loopback IPv4 addresses, and 12+ digit numeric IDs; caps message length to 1024 chars.
- `DiagnosticSchemaValidator` blocks export on invalid schema version, missing identity/commit/API/ABI fields, or prohibited secret markers.
- No automatic upload. Owner previews included/excluded items and chooses Save (SAF) or Share explicitly.

## 6. Known M1 Limitations

- M1 implements the platform foundation only. Linux userspace, PTY terminal, CPU/GPU/NPU compute execution, local AI models/agents, cron scheduling UI, package registry, Git workspace, and local hosting remain **NOT_STARTED** (M2–M7).
- Production release signing credentials are not configured in CI; the release APK is compiled with R8 shrinking as `app-release-unsigned.apk` to verify ProGuard rules, while `droidnux-m1-debug.apk` is the installable artifact for owner testing.
- Bangla (`values-bn/strings.xml`) translations are implemented for all M1 UI strings and should be reviewed by a native speaker during owner acceptance.
- Robolectric JVM tests run at API 35 (Robolectric 4.18.1 runtime support); physical-device behavior on Android 16 (API 36) requires owner testing of the CI APK.
- Minor non-blocking Android Lint warnings (`17` total in run `51450040015`, `0` errors) remain for follow-up cleanup: API 33+ manifest attributes (`localeConfig`, `enableOnBackInvokedCallback`), `targetSdk 36` < `compileSdk 37`, unused `R.string.action_confirm`, `mipmap-anydpi-v26` folder qualifier, and `%d` plurals suggestions.
- Verified CI run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) (`a1c0b7e`): `droidnux-m1-debug.apk` (`41,832,011` B, SHA-256 `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`), `app-release-unsigned.apk` (`3,900,934` B, SHA-256 `89c46612d8726121e6039874cb441a022aa1b6783bbff722782f85bb61d3bd3e`).
