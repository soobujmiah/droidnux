# ADR-0002: Independent Linux Userspace Engine

- **Date:** 2026-12-24
- **Status:** proposed
- **Type:** android-app

## Context

DroidNux requires an app-owned Linux-compatible environment without requiring the Termux application or its filesystem. Android uses Bionic, app UIDs, SELinux and syscall restrictions; a conventional GNU/Linux rootfs does not become a native Android container.

## Decision

Propose a pluggable execution-engine interface and app-owned rootfs lifecycle. The concrete engine remains undecided pending a reference-device spike comparing Android-native binaries, embedded PRoot-compatible execution, alternative syscall translation and VM approaches.

## Alternatives considered

- Android-native Bionic tools only: lowest complexity, but does not alone satisfy broad GNU/Linux distribution compatibility.
- Embedded PRoot-compatible engine: potentially enables glibc rootfs without root; ptrace, seccomp, SELinux, W^X and kernel-feature limitations require testing.
- Full VM: stronger kernel separation and compatibility potential, but substantial memory, performance and hardware integration costs.
- Direct chroot/container: not assumed available to ordinary app UID without privileged kernel capabilities.

## Rationale

A replaceable engine avoids premature lock-in and preserves independence from Termux-specific packaging.

## Trade-offs

M0 requires a real prototype and compatibility matrix before M2. Simulated root inside userspace is not Android root and is not a security boundary.

## Consequences

Build rootfs integrity, PTY, process, package manager, signal, storage, GUI and workload tests. Record engine provenance and licence.

## Evidence

- https://github.com/termux/termux-packages/wiki/Termux-execution-environment
- https://localdesktop.github.io/docs/developer/understanding-the-architecture/
- https://github.com/oonid/pr

Owner acceptance is required before choosing the execution engine.
