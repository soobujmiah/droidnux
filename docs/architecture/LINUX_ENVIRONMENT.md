# DroidNux Linux Environment

**Status:** Product requirement; execution-engine decision remains open.

## Product meaning

DroidNux provides an app-owned Linux-compatible userspace inside Android. It is not a second booted operating system and does not replace the Android kernel. Linux applications share the Android Linux kernel while running within the DroidNux app sandbox and execution constraints.

Expected user experience: installable ARM64 distributions/root filesystems, isolated workspaces, shell, package manager, common development tools and language runtimes, multiple PTY sessions, supervised tasks, optional GUI rendering and explicit access to DroidNux-owned workspace files.

## Independence contract

Core operation must not require the Termux app, Termux repositories/bootstrap/home paths, Termux:Boot, Termux:X11 or a separately installed PRoot app. Reusable open-source components may be evaluated or embedded if licence-reviewed, version-pinned, tested and replaceable behind an internal interface. Whether DroidNux embeds/forks PRoot, develops a compatible engine, uses another userspace execution layer or offers a VM remains an ADR question.

## Android runtime reality

Android uses the Linux kernel but differs from a conventional GNU/Linux distribution:
- Android native C library is Bionic, not glibc.
- App processes run under application UIDs and SELinux policy.
- Seccomp and SELinux restrict syscall and filesystem behavior.
- Normal apps do not receive unrestricted mount namespaces, cgroups, device nodes, chroot or kernel administration.
- A distribution rootfs does not make the Android app root.
- A simulated root user inside a userspace compatibility layer is not Android UID 0.

The runtime must publish compatibility levels instead of claiming every Linux program works.

## Proposed subsystems

1. LinuxRuntimeManager: create, inspect, start, stop, update and remove app-owned rootfs instances.
2. RootfsStore: verified archive import, extraction, quota, atomic install and recovery.
3. ExecutionEngine: pluggable userspace execution provider; no Termux-specific assumptions.
4. ProcessSupervisor: process groups, signals, exit status, resource limits and cleanup.
5. PtyBroker: terminal sessions, resize, I/O, scrollback and cancellation.
6. EnvironmentBridge: PATH, locale, HOME, environment and filesystem mapping.
7. PackageManagerBridge: distribution package manager and repository trust.
8. ServiceAdapter: map user services to Android-compatible lifecycle primitives.
9. GraphicsBridge: optional GUI/display backend.
10. DeviceBridge: narrow file, sensor, GPU/NPU and network adapters where public APIs permit.

## Isolation and security

Rootfs instances live in app-private storage. No arbitrary host mount or SD-card scan. User selects imported/exported folders through Android document APIs. Processes inherit only explicitly defined environment and file descriptors. Rootfs archives are digest/provenance checked. Package scripts are untrusted code and run within the strongest available isolation. Secrets are not injected into shell history, process arguments or logs. The runtime reports whether isolation is app sandbox only, ptrace-mediated or VM-backed; a PRoot-style environment is not described as a container security boundary. Linux processes do not inherit Shizuku privileges; privileged Android operations go through the separate capability broker.

## Compatibility tiers

| Tier | Meaning |
|---|---|
| L0 | Android-native Bionic-compatible tools |
| L1 | ARM64 GNU/Linux userland and common CLI packages through selected compatibility engine |
| L2 | Compilers, interpreters, Git and build tools pass repeatable tests |
| L3 | Selected GUI apps render through qualified graphics bridge |
| L4 | Kernel-dependent features requiring unavailable namespaces, device nodes, modules or privileged operations; unsupported unless a VM/backend proves otherwise |

Per-package compatibility is recorded. L3/L4 cannot be inferred from L1 success.

## Graphics and compute

Linux GUI rendering and GPU compute are distinct paths. A compositor may render through Android graphics surfaces or a virtualized bridge; this does not prove Linux workloads can directly access phone GPU compute. CPU, Android GPU compute and NPU execution remain brokered through native Android/provider adapters unless a validated guest bridge exists.

## Resource and lifecycle policy

Rootfs install/update is resumable and atomic. Multiple distributions have separate quotas. Process state is not assumed to survive process death. Persistent workloads are represented as durable jobs and supervised Android services. CPU, memory, storage, battery and thermal budgets are enforced. Stop-all, pause, per-session stop and cleanup are available. Uninstall/data-clear and backup exclusions are explicit.

## Required engine spike

Compare Android-native Bionic tools, embedded PRoot-compatible execution, alternative ptrace/syscall translation and VM. Measure ptrace, seccomp, SELinux, W^X, rootfs compatibility, package installation, process spawning, signals, PTY, builds, GUI, GPU/NPU access, battery, thermal, memory, licensing and maintenance. Record failures and physical-device evidence.

## Acceptance criteria

No Termux app or Termux filesystem is needed. Rootfs integrity, shell, PTY, process lifecycle, signals and session isolation pass on named devices. Common ARM64 packages have an explicit compatibility report. Host file access is explicit and scoped. Android UID/SELinux boundaries remain intact. Unsupported kernel-dependent behavior fails clearly.
