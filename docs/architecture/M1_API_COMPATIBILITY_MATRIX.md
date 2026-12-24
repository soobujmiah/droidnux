# DroidNux M1 API-Feature Compatibility Matrix & SDK Decision

- Date: 2026-12-23
- Status: Adopted for M1 Gradle configuration (subject to owner review during M1 acceptance)
- Scope: Native Platform Foundation (`:core` + `:app`)

## 1. Selected SDK Configuration

| Setting | Selected value | Rationale |
|---|---|---|
| `minSdk` | **29** (Android 10) | First API level where Scoped Storage enforcement, `PowerManager.getCurrentThermalStatus()`, TLS 1.3 platform defaults, system dark mode (`MODE_NIGHT_FOLLOW_SYSTEM`), and modern Android Keystore defaults all exist without legacy pre-Q branching. |
| `targetSdk` | **36** (Android 16) | Meets Google Play's target API requirement effective 2026-08-31 for phone/tablet apps and matches the reference validation device (Redmi Turbo 4 Pro / Android 16). |
| `compileSdk` | **37.2** (`release(37) { minorApiLevel = 2 }`) | Strictly required by Jetpack Compose BOM `2026.11.01` (Compose core `1.13.0`, Material 3 `1.5.0`) AAR metadata (`minCompileSdk = 37.1`). Does not alter runtime targeting, which stays `targetSdk = 36`. |
| Build JDK | **21** (Temurin in CI) | Required by AGP 9.5+ / Robolectric 4.18.1 runtime tooling; compiled bytecode targets **JVM 17**. |

## 2. API-Feature Compatibility Matrix

| M1 Feature / API | Introduced / changed | Behavior on minSdk 29 (API 29–30) | Behavior on API 31–32 | Behavior on API 33–35 | Behavior on targetSdk 36 (Android 16) | Guard in code |
|---|---|---|---|---|---|---|
| `java.nio.file.Path` / `Files.move` / `Files.readAllBytes` | API 26 | Native | Native | Native | Native | Avoided `Files.readString` (API 34+) and used `String(Files.readAllBytes(...), UTF_8)`; Lint `NewApi` set to `error` |
| `java.time.Instant` | API 26 | Native | Native | Native | Native | Direct use |
| `PowerManager.currentThermalStatus` | API 29 | Native | Native | Native | Native | `minSdk = 29` removes fallback |
| `PowerManager.isIgnoringBatteryOptimizations` / `isPowerSaveMode` | API 23 / 21 | Native read-only | Native read-only | Native read-only | Native read-only | Read-only inspection only |
| Storage Access Framework (`OpenDocument` / `CreateDocument`) | API 19 | Native | Native | Native | Native | No broad storage permissions |
| `fullBackupContent` vs `dataExtractionRules` | API 23 / API 31 | `backup_rules.xml` | `data_extraction_rules.xml` | `data_extraction_rules.xml` | `data_extraction_rules.xml` | Both XML files declared |
| `Material 3 Dynamic Color` | API 31 | Disabled (uses DroidNux palette) | Optional toggle | Optional toggle | Optional toggle | `Build.VERSION.SDK_INT >= S` |
| `AlarmManager.canScheduleExactAlarms` (read-only status) | API 31 | Reports not declared | Read-only check | Read-only check | Read-only check | `Build.VERSION.SDK_INT >= S`; never requested |
| `POST_NOTIFICATIONS` runtime permission | API 33 | Managed by OS settings (`areNotificationsEnabled`) | Managed by OS settings | Runtime prompt with rationale | Runtime prompt with rationale | `Build.VERSION.SDK_INT >= TIRAMISU` |
| Per-app language (`AppCompatDelegate.setApplicationLocales` + `locales_config.xml`) | Backport API 14+ / OS API 33+ | AppCompat storage | AppCompat storage | System per-app language sync | System per-app language sync | `AppCompatActivity` + `locales_config.xml` |
| Edge-to-edge system bars | Enforced targetSdk 35–36 | Enabled via `enableEdgeToEdge()` | Enabled | Enabled | Enforced without opt-out | `Scaffold` innerPadding insets |
| Predictive back (`enableOnBackInvokedCallback`) | API 33 / default API 36 | Standard back | Standard back | Opt-in enabled | Default on | `android:enableOnBackInvokedCallback="true"` |
| Adaptive Navigation (`NavigationBar` / `NavigationRail`) | Compose M3 | Width >= 600dp uses Rail | Width >= 600dp uses Rail | Width >= 600dp uses Rail | Ignores portrait lock on >=600dp | `BoxWithConstraints` |
| WorkManager quotas | API 23+ / tightened API 36 | Deferrable jobs | Deferrable jobs | Deferrable jobs | Subject to Android 16 job quotas | Short maintenance work only; no long-running worker |

## 3. Pinned Toolchain & Dependency Versions

| Component | Version | Notes |
|---|---|---|
| Gradle Wrapper | `9.6.0` | SHA-256 verified in `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | `9.5.3` | Built-in Kotlin enabled (`android.builtInKotlin=true`, `android.newDsl=true`) |
| Kotlin | `2.5.0` | `kotlin.jvm`, `kotlin.plugin.compose`, `kotlin.plugin.serialization` |
| Compose BOM | `2026.11.01` | Compose core `1.13.0`, Material 3 `1.5.0`; `material-icons-core` declared explicitly |
| AndroidX Core KTX | `1.19.1` | API 37.x compatible |
| AndroidX AppCompat | `1.8.0` | Per-app Bangla/English locale switching |
| AndroidX Activity Compose | `1.13.0` | `enableEdgeToEdge()` + Compose host |
| AndroidX Lifecycle | `2.11.1` | `runtime-ktx`, `runtime-compose`, `viewmodel-compose` |
| AndroidX Navigation Compose | `2.10.2` | Top-level navigation + state preservation |
| AndroidX DataStore Preferences | `1.3.0` | Durable app settings |
| AndroidX WorkManager | `2.12.0` | Deferrable maintenance tasks |
| kotlinx.coroutines | `1.11.0` | Structured concurrency |
| kotlinx.serialization-json | `1.13.0` | Manifests, audit logs, workspace metadata |
| JUnit / Turbine / Robolectric | `4.13.2` / `1.2.1` / `4.18.1` | Unit and Compose/WorkManager JVM tests |
| AndroidX Test (`core` / `ext:junit` / `runner`) | `1.7.0` / `1.3.0` / `1.7.0` | Test harness + instrumentation smoke test |

## 4. Compatibility Maintenance Implications

- Because `compileSdk = 37.2` exposes APIs newer than `minSdk = 29`, `app/lint.xml` enforces `NewApi` as an **error** so CI blocks any unguarded post-API-29 call.
- Raising `minSdk` below 29 is not recommended (would re-introduce legacy storage, dark-theme, and missing thermal API branches).
- Moving `targetSdk` to 37 will be evaluated separately once Android 17 behavior changes are reviewed and qualified on target hardware.

## 5. Observed Physical-Device Evidence (Partial — 2026-12-24)

| Device | Android / API | ABIs | Artifact / Run | Observed M1 Results | Not Yet Verified |
|---|---|---|---|---|---|
| Xiaomi `25053RT47C` (Redmi Turbo 4 Pro) | Android 16 / API 36 | `arm64-v8a` only | PR #2 run [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) (`5a7bcd2`, merge of `ce95aca` onto `ad56a9c`) | Install/launch, schema `v1` workspace `READY` (`2048 MiB` quota, `61,544 MB` free), `WORKSPACE_INTEGRITY_CHECK` `SUCCEEDED (100%)`, `errors: []`, `post_notifications` granted, `thermal_status: NONE`, `battery_doze_inspection` read-only, `Keystore` available, `exact_alarm`/`overlay`/`shizuku` `NOT_CONFIGURED`, `accessibility` `UNAVAILABLE`, all 5 `WORKSTATION` probes `NOT_IMPLEMENTED`, `local_hosting: DISABLED`, privacy-clean `manifest.json` + `capabilities.json` | Offline launch, `NavigationRail`/landscape, TalkBack/large fonts, Bangla locale copy, theme persistence, note CRUD/`../` rejection/`runtime/` guard/SAF import & revoke/cache clear, `POST_NOTIFICATIONS` denial path, `logs.jsonl` & `checksums.sha256`, APK SHA-256 confirmation, explicit `ACCEPT M1`, API 29–35 devices |
