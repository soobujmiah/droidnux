# M2.x Compatibility (`QUAL-01`), `zproot`/`PRoot` Follow-Up & Release Signing Readiness

```yaml
milestone: M2.x — Stabilization & Polish (0.2.1-m2x, versionCode 3)
date: 2026-12-24
branch: arena/37f95a8b-droidnux
base_commit: e19cf6aeece2a444c184220374122c730474f4a5
```

## 1. `QUAL-01` — API 29–35 Compatibility Audit

| Layer | Status | Scope & Evidence |
|---|---|---|
| Physical device — Android 16 (`API 36`) | **VERIFIED** (M1 + M2) | Xiaomi `25053RT47C` (`arm64-v8a`), `0.2.0-m2-debug` run `51527469971` |
| Automated JVM multi-API matrix (`API 29, 31, 33, 35`) | **CI-automated (`DroidNuxApiCompatTest`)** | Robolectric `@Config(sdk = [29, 31, 33, 35])` validates `AndroidBuildInfoProvider`, `AndroidDeviceInfoProvider`, `AndroidCapabilityProbes`, and `WorkManager` init across all 4 API tiers |
| Static API-level guard (`app/lint.xml`) | **ENFORCED** | `NewApi` is configured as `error` (`abortOnError = true`) against `compileSdk 37.2` / `minSdk 29` |
| Physical devices — Android 10–15 (`API 29–35`) | **NOT_TESTED (honest gap)** | Zero physical hardware evidence yet; `QUAL-01` remains **`IN_PROGRESS`** |

### API-Specific Code Path Audit (M2/M2.x Additions)
- `java.nio.file.Path` / `Files.readAllBytes` / `Files.move`: API 26+ (safe on `minSdk 29`; zero `Files.readString`/`writeString` API 34+ calls).
- `kotlin.collections.ArrayDeque.removeFirst()`: Kotlin stdlib (safe on `minSdk 29`; zero `java.util.List.removeFirst` API 35+ calls).
- `android.os.SystemClock.elapsedRealtime()`: API 1+ (safe).
- `Modifier.imePadding()` + `Modifier.consumeWindowInsets()`: Compose Foundation stable APIs backed by `androidx.core` WindowInsetsCompat (handles API 29–36 edge-to-edge + `adjustResize`).
- `TextFieldValue.composition` / `codePointCount` / `codePointAt`: API 1+ / Compose stable.
- `libdroidnux_pty.so`: POSIX APIs (`posix_openpt`, `grantpt`, `unlockpt`, `ptsname_r`, `pipe2`, `setsid`, `TIOCSCTTY`, `TIOCSWINSZ`, `TIOCGPGRP`, `waitpid`, `sysconf(_SC_PAGESIZE)`), all available in Bionic API 29+ with explicit **`-Wl,-z,max-page-size=16384`** (`0x4000` verified on `arm64-v8a` & `x86_64`).
- `POST_NOTIFICATIONS` guarded with `Build.VERSION.SDK_INT >= TIRAMISU`; `AlarmManager.canScheduleExactAlarms` and Material 3 Dynamic Color guarded with `Build.VERSION.SDK_INT >= S`.

## 2. `zproot` vs `PRoot` Follow-Up (`ADR-0002`, `2026-12-24`)

Live GitHub REST API re-audit performed on `2026-12-24` (same commit heads as M2.4; zero unverified claims):

| Engine | Commit / Push | Stars / Open Issues | License | Engine Migration Decision |
|---|---|---|---|---|
| `zproot` (`zproot/zproot` + `zproot-android`) | `12de5d196953` (`2026-12-22`; app `2026-12-11`) | `6` / `0` (app `3` / `0`) | **MIT** | **No migration in M2.x** (`PENDING_DEVICE_SPIKE`; upstream still warns not yet usable container) |
| `PRoot` (`proot-me/proot`) | `25dc6a313489` / `v5.5.0` (`2026-10-02`) | `2,688` / `109` | **GPL-2.0** | **No migration in M2.x** (`REFERENCE_ONLY_LICENCE_GATED`; copyleft distribution review required) |

**M2.x decision:** Preserve M2's standalone Apache-2.0 `L0` Bionic PTY architecture untouched. Full 10-criterion comparison and Termux-free device-spike protocol remain in [docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md](../research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md).

## 3. Release Signing Readiness (`M2.x.5`)

- **GitHub API `/actions/secrets` check:** Returns HTTP `403` (`Resource not accessible by integration`) to the sandbox integration token — expected least-privilege boundary (never exposes secret metadata or values).
- **Observed CI runtime evidence:** Every push/PR CI run (`51527469971`, `51534566070`) executed `Prepare optional release signing keystore` safely without leaking credentials and logged `Release signing secrets not configured; release APK will be built unsigned for R8 verification only`, outputting **`app-release-unsigned.apk` (`unsigned-release-not-installable`)**.
- **Debug APK continuity:** `droidnux-m2x-debug.apk` continues to build and sign via the standard Android debug keystore for owner testing.
- **Required owner action to enable signed release APKs (optional for M2.x/M3, required before M8):**
  Configure the 4 repository Actions secrets in GitHub Settings → Secrets and variables → Actions (never paste values into chat or Git):
  1. `RELEASE_KEYSTORE_BASE64`
  2. `RELEASE_KEYSTORE_PASSWORD`
  3. `RELEASE_KEY_ALIAS`
  4. `RELEASE_KEY_PASSWORD`
  Note: CI guards signing strictly to non-`pull_request` events (`if: github.event_name != 'pull_request'`) and deletes the temp keystore in an `if: always()` cleanup step.
