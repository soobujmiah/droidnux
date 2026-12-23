# M0 Research Register

## Purpose and evidence policy

This register tracks research required before architecture choices are accepted. Source research, historical device observations, owner decisions and new physical-device measurements are separate evidence classes. A source-based finding is not device qualification.

## Research tracks

| ID | Topic | Current evidence | Remaining work | Gate |
|---|---|---|---|---|
| R-01 | Android lifecycle and boot | Official WorkManager, foreground-service, alarm and AVF documentation reviewed | Select min/target SDK; test Android 16/OEM behavior on device | M0 |
| R-02 | Shizuku integration | Exact historical fork identified as thedjchi/Shizuku; Apache-2.0; latest repo notice says maintenance paused | Owner confirms intended provider or supplies another exact fork; adapter compatibility tests | M0 |
| R-03 | Accessibility | API and sensitive-capability boundaries documented | Choose actual user-directed use cases; complete distribution-policy review | M0 |
| R-04 | Linux userspace | PRoot, zproot and AVF options compared from public sources | Build and test a pinned engine prototype on Redmi Turbo 4 Pro | M0 |
| R-05 | CPU/GPU/NPU | Snapdragon 8s Gen 4 product capability, QNN, LiteRT and NNAPI lifecycle reviewed | Verify SM8735 provider/model/operator access and actual placement on device | M0/M3 |
| R-06 | Local AI | Model provenance and runtime broker requirements defined | Select first models/runtime after device memory and thermal tests | M0/M4 |
| R-07 | Agent safety | Threat model, trust boundaries and R0–R4 risk tiers documented | Prompt-injection, tool-abuse, cancellation and authorization tests | M0/M4 |
| R-08 | Hosting/network | Loopback-only default and opt-in exposure policy documented | Prototype authenticated API; validate LAN/TLS and Android lifecycle | M0/M7 |
| R-09 | Storage and backup | App-private storage and user-selected SAF access specified | Define quotas, backup exclusions, atomic migrations and restore drill | M0/M1 |
| R-10 | Build and supply chain | Kotlin/Compose direction and native toolchain concerns recorded | Choose SDK/toolchains; configure authoritative build/test in M1 | M0/M1 |
| R-11 | Multi-domain agent tools | Android and Workstation domains and explicit handoff specified | Prove non-inheriting grants, cancellation and audit | M0/M4/M5 |
| R-12 | Agent extensions and Tool Packs | Signed/versioned Tool Pack model and fail-closed sandbox policy documented | Select and adversarially test an isolated extension runtime | M0/M6 |
| R-13 | Linux package and developer toolchain | Bionic/glibc/musl, ABI, linker and package-family concerns inventoried | Qualify packages per engine, distribution and architecture | M0/M2/M6 |
| R-14 | NPU local inference | NNAPI deprecation and Qualcomm QNN/LiteRT routes reviewed | Confirm SM8735 support and test real model placement/correctness | M0/M3/M4 |

## Key research conclusions

1. Shizuku is an optional Binder-based provider. ADB shell identity (normally UID 2000) is not root (UID 0); provider permission and identity must be checked for every operation.
2. The historical device setup used thedjchi/Shizuku v13.6.0.r1318-thedjchi. Its repository later published v13.7.0-thedjchi and then explicitly paused maintenance. Do not treat this fork as a currently maintained dependency.
3. WorkManager is the default for most persistent deferrable work. Foreground services are restricted and user-visible; exact alarms require a justified use case and special access.
4. AVF is not a general third-party app VM API: the public Java framework surface is a restricted System API requiring MANAGE_VIRTUAL_MACHINE.
5. A PRoot-style tracer can provide a Linux-compatible userspace but does not create a stronger kernel isolation boundary than the Android app sandbox.
6. zproot is a recent MIT-licensed clean-room candidate, but its own project status still marks end-to-end dynamic guest execution/device verification pending.
7. Snapdragon 8s Gen 4 advertises a Hexagon NPU, but silicon presence is not proof that a public app can execute a given model on it. NNAPI is deprecated from Android 15.
8. GPU graphics, GPU compute and NPU inference are separate qualification paths.
9. Model output never grants tool authority. Android and Workstation grants remain separate.
10. No app source/build/test pipeline exists yet; build/test status is unknown, not passed.

## Source and device evidence

### Android platform
- https://developer.android.com/develop/background-work/background-tasks
- https://developer.android.com/develop/background-work/services/alarms
- https://source.android.com/docs/core/virtualization/architecture
- https://android.googlesource.com/platform/packages/modules/Virtualization/

### Shizuku
- https://github.com/RikkaApps/Shizuku
- https://github.com/RikkaApps/Shizuku-API
- https://github.com/thedjchi/Shizuku
- https://github.com/thedjchi/Shizuku/releases/tag/v13.7.0-thedjchi
- Historical device evidence: soobujmiah/adt/docs/ON_DEVICE_ADB_SHIZUKU_OPERATIONAL_DEPENDENCY.md (2026-09-13; not revalidated on the current device)

### Linux execution
- https://github.com/proot-me/proot
- https://github.com/zproot/zproot
- https://github.com/zproot/zproot-android
- https://source.android.com/docs/core/virtualization/usecases

### Compute and AI
- https://www.qualcomm.com/smartphones/products/8-series/snapdragon-8s-gen-4-mobile-platform
- https://www.qualcomm.com/developer/software/qualcomm-ai-engine-direct-sdk
- https://developer.android.com/ndk/guides/neuralnetworks/migration-guide
- https://developers.google.com/edge/litert/android/npu/qualcomm
- https://developers.googleblog.com/en/smaller-apps-and-faster-gpu-inference-with-litert-in-google-play-services/

## M0 research disposition

Source-based research for R-01, R-02, R-04 and R-05 has been synthesized in docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md. The remaining experiments and owner decisions are listed there. Research is not considered fully closed until the required device evidence and owner review exist.

## Multi-domain agent validation

- Validate Android Native and Workstation tool registries as separate trust domains.
- Test one agent task that combines an explicitly granted Android URI with a workspace-scoped Linux processing tool.
- Verify Tool Pack signature, manifest, schema, licence, sandbox, revocation and rollback behavior.
- Test AI-assisted build/test workflows with workspace, resource and external-effect boundaries.
- Qualify package/library/runtime compatibility per distribution and ABI; do not infer GNU/Linux compatibility from Termux package names.
- Qualify NPU inference separately from tool execution and report actual backend placement.
