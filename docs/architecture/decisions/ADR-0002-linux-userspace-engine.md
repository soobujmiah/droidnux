# ADR-0002: Independent Linux Userspace Engine

- Date: 2026-12-24
- Status: accepted
- Type: android-app

## Context

DroidNux requires an app-owned Linux-compatible environment without requiring the Termux application or its filesystem. Android uses Bionic, app UIDs, SELinux and syscall restrictions; a conventional GNU/Linux rootfs does not become a native Android container. Android Virtualization Framework APIs are restricted system APIs and cannot be assumed available to ordinary third-party apps.

## Decision

Adopt a DroidNux-owned, replaceable ExecutionEngine interface and app-owned rootfs lifecycle. Do not select or vendor a concrete engine in M0. The first controlled device spike should compare a pinned zproot revision with an upstream PRoot reference and retain Android-native Bionic tools as the L0 baseline.

zproot is MIT-licensed and actively developed, but its own documentation still marks end-to-end dynamic guest execution/device verification pending. It is a prototype candidate, not a production-ready dependency. A PRoot reference offers a mature comparison point but has licensing and Android compatibility costs that must be reviewed before distribution.

## Alternatives considered

- Android-native Bionic tools only: lowest complexity, but does not alone satisfy broad GNU/Linux distribution compatibility.
- Embedded PRoot-compatible execution: potentially enables glibc rootfs without root; ptrace, seccomp, SELinux, W^X and kernel-feature limitations require testing.
- zproot clean-room tracer: MIT candidate and recent development; device qualification and terminal/service maturity remain incomplete.
- Full VM / AVF: stronger isolation potential, but public AVF VM APIs require restricted MANAGE_VIRTUAL_MACHINE access unavailable to ordinary apps by default.
- Direct chroot/container: not assumed available to ordinary app UID without privileged kernel capabilities.

## Rationale

A replaceable engine avoids premature lock-in and preserves independence from Termux-specific packaging. A real device spike is required before selecting a backend.

## Trade-offs

M0 research can narrow candidates but cannot prove performance, compatibility or security. A PRoot-style runtime is not a security boundary stronger than the Android app sandbox.

## Consequences

Build rootfs integrity, PTY, process, package manager, signal, storage and workload tests. Record engine commit, licence, ABI, rootfs digest, memory, battery, thermals and failure modes on the Redmi Turbo 4 Pro. Keep unsupported kernel-dependent behavior explicit.

## Evidence

- https://github.com/zproot/zproot
- https://github.com/zproot/zproot-android
- https://github.com/proot-me/proot
- https://source.android.com/docs/core/virtualization/architecture
- https://android.googlesource.com/platform/packages/modules/Virtualization/



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
