# M2 Implementation Architecture — Independent Execution & Terminal

```yaml
status: COMPLETE_OWNER_ACCEPTED_2026_12_24_WITH_TERM01_FOLLOWUP
version: 0.2.0-m2 (versionCode 2)
branch: arena/9a9c3832-droidnux
base_commit: d8a17d14e8b9b4966f15b2d05207448dc3c92b41
verified_ci_run: 51527469971 (7deef2c75b89f78b6a73a47b26c1dacb217f7f0f)
```

## 1. Module Boundaries

DroidNux preserves the two-module architecture (`:core` pure JVM Kotlin + `:app` Android/Compose/NDK) with **zero new Gradle dependencies** and **zero new Android permissions** (`POST_NOTIFICATIONS` only; no `INTERNET`, storage, or `FOREGROUND_SERVICE`).

### `:core` (Pure JVM — zero Android imports)
- `model/CoreModels.kt`: adds 9 execution/rootfs `ErrorCode` values (`EXECUTION_*`, `ROOTFS_*`, `COMMAND_POLICY_DENIED`).
- `workspace/WorkspaceModels.kt`: preserves `WorkspaceStorageClass.RUNTIME_RESERVED` enum name for M1 JSON deserialization compatibility; updates description to reflect `files/workspace/runtime/rootfs/`.
- `execution/ExecutionModels.kt`: `EngineTier` (`L0_BIONIC`, `L1_PTRACE_COMPAT`), `IsolationLevel` (`APP_SANDBOX_ONLY`, `PTRACE_USERSPACE_MEDIATED`), `EngineAvailability`, `ExecutionEngineDescriptor`, `ProcessSignal`, `ProcessState`, `PtyDimensions`, `ProcessSpec`, `ExecutionResult`, `RunningProcessHandle`, `ExecutionEngine`, and centralized **`CommandPolicy`** (executable allow-list, absolute-path enforcement, workspace `cwd` confinement with symlink resolution, blocked launchers `su`/`sudo`/`shizuku`/`rish`/`termux-*`, environment allow-list stripping `LD_PRELOAD`/`LD_LIBRARY_PATH` overrides).
- `execution/ProcessSupervisor.kt`: bounded concurrent session table (`maxConcurrentSessions = 8`), `CommandPolicy` gate on every spawn, per-session `AnsiTerminalBuffer` streaming (`maxScrollbackLines = 1000`), command history (`maxHistoryEntries = 100`), timeout enforcement, `SIGINT`/`SIGTERM`/`SIGKILL`, `closeSession`, `stopAll(TERMINATED_BY_LIFECYCLE)`, structured log & audit callbacks.
- `execution/RootfsModels.kt`: `RootfsStore`, `LocalRootfsStore` (SHA-256 verification before extraction, zip-slip defense, entry-count & uncompressed-size zip-bomb caps, quota & free-space check, staging inside `files/workspace/ephemeral/` + atomic rename, cleanup on failure, manifest `verify`/`remove`), and `PackageManagerBridge` (`UnconfiguredPackageManagerBridge` for L0 baseline).
- `terminal/AnsiTerminalBuffer.kt`: pure-Kotlin VT100/ANSI parser supporting incremental multi-byte UTF-8, CSI cursor movement/erase, SGR 16-color + bright + 256-color + bold/underline/reverse, alternate screen buffer (`?1049h`/`l`), bounded scrollback, clear, resize, and plain-text export.
- `capability/CapabilityModels.kt`: removes `WORKSTATION_TERMINAL_PTY` and `WORKSTATION_LINUX_USERSPACE` from `buildFutureWorkstationProbes` so `:app` provides live M2 probes while M3–M8 probes stay `NOT_IMPLEMENTED`.
- `diagnostics/DiagnosticModels.kt`: upgrades export archive to **Schema v2** adding optional `execution: DiagnosticExecutionSection` (`engine_id`, `engine_tier`, `isolation_level`, `engine_available`, `page_size_bytes`, `active_sessions`, `total_sessions_tracked`, `installed_rootfs_count`, `last_exit_code`, `last_elapsed_ms`, `engine_commit`, `rootfs_sha256`, `seccomp_failures`, `spike_status`) and uploader-friendly plain-text `summary.txt` (4 SHA-256 entries in `checksums.sha256`).

### `:app` Native Layer (`app/src/main/cpp/`, C11, NDK `29.0.14206865`, CMake `3.31.6`)
- `pty_core.h` / `pty_core.c`: pure POSIX PTY helper library compiled with `-std=c11 -Wall -Wextra -Werror -fvisibility=hidden` and linked with **`-Wl,-z,max-page-size=16384`** (`arm64-v8a`, `x86_64`) for Android 15/16+ 16 KiB flexible page sizes (`useLegacyPackaging = false` in `app/build.gradle.kts`).
  - Uses `posix_openpt(O_RDWR | O_NOCTTY | O_CLOEXEC)` + `grantpt` + `unlockpt` + `ptsname_r` + `pipe2(O_CLOEXEC)` errno propagation + `setsid()` + `TIOCSCTTY` + `TIOCSWINSZ` + `execve` with sanitized envp.
  - **`droidnux_pty_signal_fg`** queries `TIOCGPGRP` on `master_fd` so `SIGINT`/`SIGQUIT` interrupt foreground commands (e.g. `sleep 30`) inside interactive job-control shells (`mksh`/`dash`/`bash`), and `SIGTERM`/`SIGKILL`/`SIGHUP` signal both foreground and shell process groups. Caught and verified via host `gcc` test before CI!
- `pty_jni.c`: thin JNI wrapper (`NativePtyBridge` kept in `app/proguard-rules.pro` for R8 release builds).
- `test_pty_core.c`: host-runnable POSIX PTY test verifying `sysconf(_SC_PAGESIZE)`, missing-binary `-ENOENT`, PTY echo, `TIOCSWINSZ` resize via `stty size`, foreground `SIGINT` against `sleep 30`, and exit code `42`.

### `:app` Kotlin & Compose UI
- `platform/pty/NativePtyBridge.kt`: `PtyBridge` interface + JNI implementation gracefully handling `UnsatisfiedLinkError` in JVM/Robolectric tests.
- `platform/execution/BionicExecutionEngine.kt`: L0 `/system/bin/sh -i` engine backed by `FileInputStream`/`FileOutputStream` wrapping a single `ParcelFileDescriptor` (avoiding double-close of `AutoClose*Stream` on the shared fd), streaming output, exit polling, `signalForeground`, and clean teardown.
- `platform/execution/EngineRegistry.kt`: honest unbundled `L1` spike descriptors (`l1-zproot-spike`, `l1-proot-reference`).
- `di/AppContainer.kt`: wires `rootfsStore`, `packageManagerBridge`, `ptyBridge`, `executionEngines`, `processSupervisor`, live M2 capability probes (`WORKSTATION_TERMINAL_PTY` and `WORKSTATION_LINUX_USERSPACE`).
- `ui/navigation/DroidNuxDestination.kt` + `ui/DroidNuxApp.kt`: 5 bottom-bar/rail tabs (`Home`, `Terminal`, `Workspace`, `Capabilities`, `Diagnostics`) + `TopAppBar` `Settings` icon (`testTag("nav_settings")`) with back arrow on `Settings`.
- `ui/screens/TerminalScreen.kt`: multi-session tabs, live ANSI-colored monospace viewport (`SelectionContainer` + `onSizeChanged` resize), extra-keys bar (`Esc`, sticky `Ctrl`/`Alt`, `Tab`, arrows, `^C`/`^D`/`^L`, `Copy`, `Paste`, `Clear`), hardware-keyboard shortcuts (`onPreviewKeyEvent` + Up/Down history), exit/error banners, `Stop All` confirmation, and `Environments & Rootfs` inspector dialog.
- `data/AndroidDiagnosticExporter.kt` + `ui/screens/DiagnosticsScreen.kt`: adds `Copy Summary`, `Save Summary (.txt)`, `Save Logs (.txt)`, and `Save Checksums (.txt)` alongside `.zip` export to fix the M1 uploader friction.
- `platform/WorkManagerTaskScheduler.kt`: fixes `"1 dir"` / `"1 file"` / `"1 issue"` singular/plural formatting carried over from M1.
- `res/values/strings.xml` + `res/values-bn/strings.xml`: English and Bangla localization for all M2 terminal and diagnostic text controls.

## 2. Explicit Scope Boundaries

- No root, Termux, PRoot, zproot, Shizuku, or `INTERNET` dependency is bundled or required.
- No indefinite background survival of shells is promised across OEM process kill or reboot.
- M3–M8 features (CPU/GPU/NPU compute, local AI models/agents, cron scheduler, boot restoration, Git/package centre, hosting, Ternux adapter) remain strictly `NOT_STARTED`.

## 3. M2.x Stabilization Delta (`0.2.1-m2x`, `versionCode = 3`)

- Added pure-Kotlin `core/terminal/TerminalInputController.kt` + `TerminalInputControllerTest.kt`:
  - `LINE_IME_SAFE` (default): live draft overlay drawn right after the shell cursor inside the dark ANSI viewport (with `cursorSpacer`), cleared atomically on Enter (zero double echo, full Bangla/IME composing & Backspace safety).
  - `LIVE_PTY` (toolbar toggle): streams committed UTF-8 deltas directly to the PTY (`0x7F` DEL per deleted Unicode code point, sticky Ctrl/Alt consumption, composing-text deferral for Bangla/Indic IMEs, single `0x0D` CR on Enter).
  - `SubmitDedupeGuard` (120 ms duplicate/empty follow-up guard) and mode-aware `Paste` chip handling.
- Added `Modifier.imePadding()` on `Scaffold` + `Modifier.consumeWindowInsets(innerPadding)` on inner `Row` in `DroidNuxApp.kt` for Android 15/16 edge-to-edge soft-keyboard visibility.
- Fixed 4 stale `"in M1"` strings in `AndroidCapabilityProbes.kt` (verified by `DroidNuxPlatformTest` + `DroidNuxApiCompatTest`).
- Added `DroidNuxApiCompatTest` (Robolectric API 29, 31, 33, 35) and `DroidNuxTerminalInputTest` (Compose UI verification of both `LINE_IME_SAFE` live overlay and `LIVE_PTY` direct streaming).
