# M0 Research Register

## Purpose

Record evidence required before architecture choices are accepted. This is a research register, not a claim that every question has been experimentally resolved.

## Research tracks

| ID | Topic | Current evidence | Open question / required experiment | Gate |
|---|---|---|---|---|
| R-01 | Android lifecycle and boot | Official Android background/FGS documentation reviewed | Validate target SDK and OEM behavior on reference device | M0 |
| R-02 | Shizuku integration | Upstream Shizuku and API docs reviewed | Audit maintained fork, API compatibility, licence, UID behavior and service lifecycle | M0 |
| R-03 | Accessibility | Android API reference reviewed | Define allowed use cases and distribution-policy review | M0 |
| R-04 | Linux userspace | Android/Bionic and PRoot architecture research reviewed | Compare embedded engine options with device experiments | M0 |
| R-05 | CPU/GPU/NPU | Distinct backend architecture specified | Determine accessible compute APIs/providers and actual execution on SM8735 | M0/M3 |
| R-06 | Local AI | AI-ML profile requirements reviewed | Benchmark model/runtime candidates with provenance and fixed test set | M0/M4 |
| R-07 | Agent safety | Permission-broker design documented | Threat model, prompt-injection tests and tool allow-list proof | M0/M4 |
| R-08 | Hosting/network | Local-first and loopback default defined | Validate Android network lifecycle, TLS, LAN exposure and carrier constraints | M0/M7 |
| R-09 | Storage and backup | App-private storage and user-selected SAF access specified | Rootfs/model quota, backup exclusion and restore design | M0/M1 |
| R-10 | Build and supply chain | Kotlin/Rust direction proposed | Pin toolchains, dependency licences, native artifact provenance | M0/M1 |\n| R-11 | Multi-domain agent tools | Android and Workstation tool domains specified | Prove independent grants, cross-domain data handoff, cancellation, prompt-injection resistance and audit | M0/M4/M5 |\n| R-12 | Agent extensions and Tool Packs | Signed/versioned Tool Pack model proposed | Compare sandbox runtimes, manifest/signature format, revocation and host isolation | M0/M6 |\n| R-13 | Linux package and developer toolchain | Common package/library/runtime families inventoried | Qualify Bionic vs glibc/musl, ELF ABI, dynamic linker, rootfs and package compatibility per engine | M0/M2/M6 |\n| R-14 | NPU local inference | NPU treated as optional qualified backend | Verify provider access, operator/model support, actual placement, correctness, thermal and sustained behavior | M0/M3/M4 |

## Key research conclusions

1. Shizuku exposes selected system APIs through an ADB/root-started server, but ADB shell privileges are not root and vary by OS/OEM.
2. Shizuku UserService has a distinct process identity and does not behave as a normal Android application context.
3. Accessibility is a sensitive assistive API; it must not be used as a generic persistence or privilege workaround.
4. A persistent notification is not a process lock. Foreground services and scheduled work remain subject to Android policy.
5. Android's Linux kernel does not make an app a conventional GNU/Linux host. Bionic, SELinux, seccomp and app UID boundaries matter.
6. GPU graphics support is not GPU compute qualification; NPU detection is not NPU execution evidence.
7. Local AI agents require a separate permission broker. Model output never grants tool authority.

## Primary sources

- https://github.com/RikkaApps/Shizuku
- https://github.com/RikkaApps/Shizuku-API
- https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- https://developer.android.com/develop/background-work/services/fgs
- https://developer.android.com/topic/performance/background-optimization
- https://developer.android.com/training/monitoring-device-state/doze-standby
- https://github.com/termux/termux-packages/wiki/Termux-execution-environment
- https://localdesktop.github.io/docs/developer/understanding-the-architecture/

## Exit condition

Each consequential choice has an ADR with alternatives, evidence, trade-offs and explicit owner acceptance. Unknowns remain open rather than being presented as solved.

## Multi-domain agent validation

- Validate Android Native and Workstation tool registries as separate trust domains.
- Test one agent task that combines an explicitly granted Android URI with a workspace-scoped Linux processing tool.
- Verify Tool Pack signature, manifest, schema, licence, sandbox, revocation and rollback behavior.
- Test AI-assisted build/test workflows with workspace, resource and external-effect boundaries.
- Qualify package/library/runtime compatibility per distribution and ABI; do not infer GNU/Linux compatibility from Termux package names.
- Qualify NPU inference separately from tool execution and report actual backend placement.
