# M2.4 Research Report — `zproot` vs `PRoot` Comparative Feasibility Spike

```yaml
status: RESEARCH_COMPLETE_DEVICE_SPIKE_PENDING
date: 2026-12-24
adr_reference: docs/architecture/decisions/ADR-0002-linux-userspace-engine.md
target_device: Xiaomi 25053RT47C (Redmi Turbo 4 Pro, Snapdragon 8s Gen 4, ARM64, Android 16 / API 36)
evidence_level: E0 (live upstream GitHub metadata & README audit; zero physical-device benchmark claims)
```

> **Honesty notice:** This report compares live upstream repositories fetched on `2026-12-24` via GitHub REST API. **Neither `zproot` nor `PRoot` has been compiled into DroidNux or executed on the Xiaomi `25053RT47C` Android 16 device.** All runtime/device performance fields are marked `PENDING_DEVICE_SPIKE` — zero numbers are fabricated or estimated.

## 1. Upstream Snapshot (`2026-12-24`)

| Attribute | `zproot` (`zproot/zproot` + `zproot-android`) | `PRoot` (`proot-me/proot`) |
|---|---|---|
| Repository | `https://github.com/zproot/zproot` | `https://github.com/proot-me/proot` |
| Companion Android repo | `https://github.com/zproot/zproot-android` | None official from `proot-me` |
| Head commit / tag | `12de5d196953` (`pushed_at: 2026-12-22T11:31:28Z`) | `25dc6a313489` / `v5.5.0` (`pushed_at: 2026-10-02T19:45:08Z`) |
| Companion Android push | `2026-12-11T19:36:46Z` | N/A |
| Implementation language | Zig (`0.16.0`) clean-room ptrace tracer | C (mature GNU/Linux tracer) |
| License | **MIT** | **GPL-2.0 (copyleft)** |
| GitHub stars / open issues | `6` stars / `0` open issues (app `3` stars / `0` open issues; re-audited `2026-12-24` M2.x) | `2,688` stars / `109` open issues |
| Upstream maturity warning | `zproot-android` explicitly states it is **not yet a usable Linux container**; M9 (Alpine) & M10 (`PT_INTERP` loader) await device verification | Widely used externally (Termux `proot-distro`), known ptrace overhead and Android seccomp/W^X edge cases |
| Core dependency decision | **NOT bundled** in DroidNux M2 | **NOT bundled** in DroidNux M2 |

## 2. Ten-Criterion `ADR-0002` Evaluation Matrix

| # | Criterion | `zproot` (MIT, `12de5d196953`) | `PRoot` v5.5.0 (GPL-2.0, `25dc6a313489`) |
|---|---|---|---|
| 1 | Install / Initialization | `zproot-android` packages `libzproot.so` + `libzproot-loader.so` inside `jniLibs/arm64-v8a/` to satisfy Android W^X (`nativeLibraryDir`). M9/M10 Alpine init pending device verification. | Requires cross-compiled `libproot.so` + loader + `libtalloc` + rootfs tar extraction; GPL-2.0 bundling review required first. |
| 2 | Android 16 (API 36) & ARM64 16 KiB Compatibility | Targets `arm64-v8a`; must verify `readelf -lW` `LOAD` `Align >= 0x4000` across `libzproot.so` + loader and Zig `0.16.0` linker flags. `PENDING_DEVICE_SPIKE`. | Upstream C builds vary by downstream packager; must verify `0x4000` alignment, `execve` loader behavior, and Android 16 seccomp profile. `PENDING_DEVICE_SPIKE`. |
| 3 | Execution Correctness | Upstream reports M1–M8 complete, M9 (Alpine userspace) & M10 (`PT_INTERP` loader) **not yet device-verified**. Includes `CLONE_VM`/`CLONE_VFORK` stripping and SIGSYS handling. | Broad real-world Linux compatibility across Alpine/Debian/Ubuntu under Termux, though syscalls such as `io_uring`, `pidfd_*`, and certain seccomp traps require workarounds. |
| 4 | Filesystem Mapping / Isolation | ptrace path translation + fake root inside app-private directory. `PENDING_DEVICE_SPIKE`. | Mature bind-mount/symlink/fake-id translation; `PENDING_DEVICE_SPIKE`. |
| 5 | PTY / Interactive Shell | Must be validated behind DroidNux's `libdroidnux_pty.so` (`TIOCSWINSZ`, `TIOCGPGRP`, job control). `PENDING_DEVICE_SPIKE`. | Known interactive PTY compatibility in Termux; DroidNux-independent test `PENDING_DEVICE_SPIKE`. |
| 6 | Performance / Syscall Overhead | Clean-room Zig tracer claims simpler path, **unmeasured** on Snapdragon 8s Gen 4. `PENDING_DEVICE_SPIKE`. | Historically high syscall-trap overhead for I/O-heavy builds (git/npm/pip/apt); **unmeasured** in DroidNux harness. `PENDING_DEVICE_SPIKE`. |
| 7 | Stability / Recovery | Early alpha (`5` stars, M9/M10 open). Higher crash/incomplete-edge-case risk right now. `PENDING_DEVICE_SPIKE`. | Mature core (`2,688` stars), `109` open issues reflecting complex corner cases. `PENDING_DEVICE_SPIKE`. |
| 8 | Maintenance Health | Very active (`2026-12-22`), tiny bus factor, pre-1.0, depends on Zig `0.16.0` toolchain. | Established community (`2026-10-02` `v5.5.0`), slower cadence, C toolchain. |
| 9 | Licence & Distribution | **MIT** — compatible with DroidNux Apache-2.0 / proprietary distribution options without copyleft source disclosure. | **GPL-2.0** — copyleft obligations if linked/bundled; acceptable only via clean separate-process licensing review or external optional adapter (reference-only in M2). |
| 10 | Security Boundaries | Runs inside app UID + SELinux + Zygote seccomp; ptrace **is NOT a VM or security boundary** stronger than Android's app sandbox. `SIGSYS` handler design needs dedicated audit. | Same app UID / SELinux / seccomp boundary; ptrace **is NOT a security boundary**. Known history of subtle path-escape CVEs in older forks; requires tight `CommandPolicy` + rootfs confinement. |

## 3. Architectural Decision for M2

1. **Ship real, standalone `L0` Android-native Bionic PTY execution** (`libdroidnux_pty.so`, C11, Apache-2.0, `-Wl,-z,max-page-size=16384`, zero `zproot`/`PRoot`/`Termux`/root/`INTERNET` dependency).
2. **Expose pluggable contracts** in `:core` (`ExecutionEngine`, `RootfsStore`, `PackageManagerBridge`) and register honest non-bundled `L1` spike descriptors (`l1-zproot-spike` as `PENDING_DEVICE_SPIKE` / MIT `12de5d196953`, `l1-proot-reference` as `REFERENCE_ONLY_LICENCE_GATED` / GPL-2.0 `25dc6a313489`).
3. **Do NOT vendor `zproot` or `PRoot` yet.** Revisit `ADR-0002` after an isolated, Termux-free device spike harness runs on the owner's Xiaomi `25053RT47C` (Android 16, API 36, Snapdragon 8s Gen 4) measuring:
   - Alpine minimal rootfs extraction, SHA-256 verification, and `/bin/sh` boot latency (`ms`),
   - 16 KiB ELF segment compliance (`readelf -lW`),
   - `syscall` microbenchmark (stat/open/close/fork-exec loops) vs `L0` Bionic baseline,
   - `SIGSYS` / seccomp rejections and crash recovery,
   - Interactive PTY resize, `Ctrl+C` (`TIOCGPGRP`), `vim`/`top` alt-screen behavior.

## 4. Device-Spike Run Protocol (Termux-Free)

Prerequisites (future M2.4-device branch or M3 kickoff):
1. Do **not** depend on Termux or any preinstalled PRoot binary.
2. Build candidate `lib*.so` + loader binaries with explicit `-Wl,-z,max-page-size=16384` and verify `readelf -lW` in CI.
3. Supply an owner-verified Alpine `aarch64` minirootfs ZIP + pinned SHA-256 into `LocalRootfsStore` (`files/workspace/runtime/rootfs/`).
4. Record raw results (`engine_commit`, `rootfs_sha256`, `seccomp_failures`, `last_elapsed_ms`, `last_exit_code`) in DroidNux Diagnostic Schema v2 and append the owner-verified JSON/TXT evidence to this report before promoting any `L1` engine out of `PENDING_DEVICE_SPIKE`.
