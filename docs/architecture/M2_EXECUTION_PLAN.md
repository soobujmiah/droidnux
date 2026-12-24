# DroidNux M2 — Independent Execution & Terminal Kickoff Plan

- **Date:** 2026-12-24
- **Status:** `PLANNED` (`NOT_STARTED` — ready to start on a fresh branch from updated `main` after PR #2 merges)
- **Authority:** `ADR-0002` (Independent Linux Userspace Engine), `ADR-0003` (Background Lifecycle), `ADR-0007` (Workspace/Backup), `docs/architecture/LINUX_ENVIRONMENT.md`, `docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md`, `docs/security/THREAT_MODEL.md`.
- **Target reference device (verified in M1):** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro), Android 16 (API 36), `arm64-v8a` **only** (64-bit), `11,233 MB` RAM, `61,544 MB` free internal storage.

## 1. M2 Scope & Feature IDs

Primary catalogue IDs:
- `CORE-02` — Process/runtime supervisor (start, stop, signals, exit codes, process-group cleanup, bounded resource tracking)
- `TERM-01` — Native terminal UI (Compose terminal view, ANSI/VT100 subset, scrollback, keyboard bar with `Ctrl`/`Esc`/`Tab`/arrows, accessibility semantics)
- `TERM-02` — PTY/process I/O (native JNI/NDK `openpty`/`forkpty`/resize/`TIOCSWINSZ`/non-blocking read/write/EOF/SIGHUP cleanup)
- `TERM-03` — Sessions and tabs (multiple independent sessions, explicit session close & non-false restore semantics)
- `TERM-04` — Independent command environment (no Termux, PRoot app, or root dependency; `L0` Android-native Bionic shell baseline)
- `LNX-01` — App-owned rootfs manager (digest-verified archive import, atomic extraction into `files/workspace/runtime/`, quota enforcement, rollback/removal)
- `LNX-02` — Pluggable `ExecutionEngine` interface (`L0` Bionic native + controlled spike adapter for pinned `zproot` vs upstream `PRoot` reference)

Carry-over M1 polish items (small, low risk):
- Diagnostic export optional `.txt` copies / copyable summary (for uploaders blocking `.jsonl`/`.sha256`).
- Singular/plural message formatting (`"1 files"` -> `"1 file"`).
- Clean up the 17 benign M1 Android Lint warnings where practical.
- Optionally add JaCoCo/Kover coverage reporting in CI.

## 2. Recommended Architecture & Phased Increments

Keep the DroidNux-owned abstraction independent of any external engine:

1. **Increment M2.1 — `:core` Contracts & `ProcessSupervisor` / `RootfsStore`**
   - Pure JVM interfaces & state machines: `ExecutionEngine`, `EngineTier` (`L0_BIONIC`, `L1_PTRACE_COMPAT`), `ProcessSpec`, `ProcessHandle`, `ProcessExitState`, `PtySession`, `PtyDimensions`, `RootfsManifest` (source, SHA-256, ABI, licence, extracted size, compatibility tier), `RootfsStore`.
   - Security enforcement: explicit environment allow-list (never leak Android tokens/secrets), working-directory confinement to app workspace, no arbitrary host mounts, SHA-256 check before rootfs extraction, tar/zip-slip protection during extraction, honest isolation labeling (app sandbox only; ptrace is **not** a security boundary).
   - Pure JVM unit tests with fake/echo `ExecutionEngine` covering spawn, kill/signal, timeout, exit codes, concurrent sessions, zip-slip rejection, digest mismatch, and quota overflow.

2. **Increment M2.2 — Native JNI PTY Bridge (`:terminal-native` / CMake + Android NDK)**
   - Minimal C/C++ JNI wrapper compiled for `arm64-v8a` (and `x86_64` for emulator tests): `posix_openpt` / `grantpt` / `unlockpt` / `ptsname`, `setsid`, `TIOCSCTTY`, `TIOCSWINSZ`, `execve` with clean env, `kill(-pgid, sig)`, `waitpid`.
   - Pin Android NDK & CMake versions in `gradle/libs.versions.toml` and `.github/workflows/android-ci.yml`.
   - **Never** require `INTERNET` or elevated Android permissions for local `L0` PTY sessions.
   - Respect Android 16 / W^X / SELinux (`exec` restrictions under `app_data_file` vs `nativeLibraryDir`; document exact observed behavior on Android 16!).

3. **Increment M2.3 — Compose Terminal UI & Multi-Session UX**
   - Clean Compose terminal screen replacing the reserved M2 entry point while preserving M1 navigation/theme/EN+BN strings.
   - VT100/ANSI screen buffer in `:core` (pure Kotlin, unit-tested independently: cursor moves, SGR colors, scrollback ring buffer cap, carriage return, backspace, resize reflow).
   - Extra-keys bar (`Esc`, `Ctrl`, `Alt`, `Tab`, arrows, `Ctrl+C`, `Ctrl+D`, copy/paste), multiple tabs/sessions, honest exit banner & stop-all button.

4. **Increment M2.4 — Controlled `zproot` vs `PRoot` Device Spike (`ADR-0002`)**
   - Implement behind `ExecutionEngine` **only after** licence & source-pin review (MIT `zproot` pinned commit vs upstream `PRoot` GPLv2 licence obligations).
   - Do **not** vendor either engine as a mandatory dependency in M2.4; keep `L0` Bionic shell functional standalone.
   - Package spike metrics into Diagnostic Schema v2 (optional conditional fields: `engine_id`, `engine_commit`, `rootfs_sha256`, `page_size`, `seccomp_failures`, `exit_status`, `elapsed_ms`).
   - Run owner device spike on Xiaomi `25053RT47C` (Android 16) covering `M0_DEVICE_SPIKE_RUNBOOK.md` Section 4: dynamic loader, path rewrite, symlinks, `statx`/`openat2`, PTY resize/`Ctrl+C`, package install, bounded build, RAM/thermal observations, and recovery.

## 3. Hard Guardrails for M2

- Zero Termux app, Termux repo/bootstrap, or separately installed PRoot app dependency.
- No root, Shizuku privilege inheritance into guest processes, or `AccessibilityService` automation.
- No `MANAGE_EXTERNAL_STORAGE` or implicit shared-storage mounts; host file sharing goes only through explicit user-selected SAF grants.
- Do not promise background process survival or phantom-process-killer bypass; report process death/signal kills honestly and tie any future persistent service to `ADR-0003` (M5).
- Verify exact `arm64-v8a` native binary compatibility and Android 16 page-size (`4 KB` vs `16 KB` ELF alignment — `-Wl,-z,max-page-size=16384`!).
- Record real CI evidence and owner-tested Xiaomi `25053RT47C` diagnostic reports before promoting any M2 feature to `VERIFIED`.

## Implementation status (`2026-12-24`)

- **M2.1 (`:core`):** Implemented (`ExecutionModels.kt`, `ProcessSupervisor.kt`, `RootfsModels.kt`, `AnsiTerminalBuffer.kt`, Schema v2 `DiagnosticModels.kt`, `CoreModels.kt`, `WorkspaceModels.kt`, `CapabilityModels.kt` + JVM unit tests).
- **M2.2 (Native PTY & L0 engine):** Implemented (`app/src/main/cpp/{pty_core.h,pty_core.c,pty_jni.c,CMakeLists.txt,test_pty_core.c}`, `NativePtyBridge.kt`, `BionicExecutionEngine.kt`, `EngineRegistry.kt`, NDK `29.0.14206865`, CMake `3.31.6`, `-Wl,-z,max-page-size=16384`, `TIOCGPGRP` foreground signal routing). Host `gcc` test passed locally (`0.59s`).
- **M2.3 (Compose Terminal UI & M1 polish):** Implemented (`TerminalScreen.kt`, 5-tab navigation + top-bar `Settings`, Schema v2 `.txt` export + copy summary, `"1 file"` pluralization fix, EN/BN strings, Compose/Robolectric & smoke tests).
- **M2.4 (`zproot` vs `PRoot` feasibility spike):** Live upstream comparison documented in [docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md](../research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md); neither engine is bundled (`PENDING_DEVICE_SPIKE` / `REFERENCE_ONLY_LICENCE_GATED`).
- **Overall M2 status:** **COMPLETE (owner-accepted `2026-12-24` on Xiaomi `25053RT47C` / Android 16 API 36, run [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971), `7deef2c`).** `TERM-01` remains `IN_PROGRESS` for the owner-reported live-typing visibility follow-up (typed text shown inside viewport only after Enter). Four stale `"in M1"` capability strings in `AndroidCapabilityProbes.kt` are logged as minor polish. See [M2_IMPLEMENTATION.md](M2_IMPLEMENTATION.md).
