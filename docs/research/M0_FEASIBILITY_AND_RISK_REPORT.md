# M0 Feasibility, Research and Risk Report

- Assessment date: 2026-12-24
- Scope: DroidNux standalone Android-native workstation, Linux-compatible userspace, local AI, hardware backends, automation and dual-domain agents.
- Evidence class: public-source research plus historical owner-supplied device audit documentation. No new physical-device tests were performed in this assessment.
- Disposition: M0 research and architecture baseline COMPLETE at documentation level. Owner decisions are recorded; device/runtime evidence is assigned to the milestones implementing each capability. No new physical-device tests were performed in this assessment.

## 1. Executive assessment

The product concept is technically plausible as an Android application with an app-owned userspace, native toolchain, local inference and permissioned automation. It is not plausible to promise unrestricted Linux kernel/container behavior, permanent background execution, universal NPU access or AVF-backed VMs on ordinary third-party app installations.

The safest architecture is a normal Android application using public SDK capabilities first, a replaceable userspace execution engine, separate CPU/GPU/NPU providers, and a local agent policy broker. Shizuku, root, OEM APIs, external execution engines and network exposure remain optional adapters.

The source-based research has narrowed several options. The owner accepted all 13 active ADR baselines and approved SKB membership as SYNC_NOT_REQUIRED on 2026-12-24. minSdk selection is deferred to M1. These decisions do not replace runtime/device evidence, which is collected against milestone APKs.

## 2. Android platform and lifecycle

### Findings

- WorkManager is the recommended default for most persistent deferrable work. JobScheduler remains system-controlled.
- Foreground services are restricted, must be user-noticeable and require an appropriate service type and notification. They do not guarantee survival.
- Exact alarms require a justified exact-time use case and applicable special access. Inexact scheduling should be preferred where possible.
- Android 16 (API 36) applies runtime quotas to jobs started from Foreground Services as well as direct JobScheduler jobs and WorkManager jobs. Long-running WorkManager workers can exhaust the app's job quota; user-initiated data transfer jobs are the preferred candidate for network transfers explicitly initiated by the user. Battery restrictions and OEM policy remain relevant.
- AVF provides a VM framework in Android, but the public framework API is a restricted System API requiring MANAGE_VIRTUAL_MACHINE; it is not a general third-party app API. DroidNux must not assume it can create AVF VMs on ordinary retail devices.

### Architecture recommendation

Use WorkManager/JobScheduler for deferrable tasks, AlarmManager only for justified exact-time user workflows, and typed Foreground Services only for user-visible ongoing tasks. Persist job intent and recovery state, not a promise that a process remains alive. Keep VM support as an optional future provider only if a supported public API or OEM agreement is demonstrated.

## 3. Shizuku source and maintenance audit

### Exact source identified from prior device audit

The ADT forensic record identifies the fork used in the September 2026 device setup as:

- Repository: https://github.com/thedjchi/Shizuku
- Historical device version: v13.6.0.r1318-thedjchi
- Historical audit date: 2026-09-13
- License stated by repository: Apache-2.0
- Latest stable release found: v13.7.0-thedjchi, published 2026-07-02
- Latest repository commit found: 15ade0e40042dc72f0e502d50b4cb16e3a19095e, dated 2026-07-15; commit message updates README to state maintenance is paused.
- Repository README explicitly says maintenance is paused for the time being.

The historical ADT audit documented custom boot delegation, WatchdogService, authenticated broadcast receivers and a shizuku_server bridge. It also corrected earlier assumptions: several strings and worker components thought to be fork-specific were already upstream. That prior report records a source comparison; this M0 pass rechecked repository metadata, README, stated licence, release history and maintenance status, but did not repeat a complete source diff. The historical audit is not proof that the same APK is currently installed or running.

### Findings and recommendation

This exact fork is not currently a maintained dependency according to its own latest repository notice. It can remain a compatibility candidate for research, but DroidNux must not design around its watchdog or boot behavior. Use the upstream Shizuku API contract where possible, isolate fork-specific differences behind an adapter, and validate provider identity, server version, Binder death, permission and UID at every operation.

The prior device audit points to thedjchi/Shizuku; if a different fork is intended, its exact repository must be supplied before that fork can be audited. No Shizuku dependency is required for core DroidNux operation.

## 4. Linux userspace execution-engine comparison

| Candidate | Source evidence | Strength | Main risk / gap | M0 disposition |
|---|---|---|---|---|
| Android-native Bionic tools | Android app process model | Lowest integration complexity; strong fit for native Android tooling | Does not provide broad glibc distribution compatibility by itself | Keep as L0 baseline |
| Upstream PRoot / PRoot-compatible tracer | Mature userspace syscall/path translation model | Broad existing Linux userspace use and package-manager ecosystem | GPL-2.0; embedding/combining and distribution obligations require a separate licence review; ptrace overhead and Android seccomp/SELinux compatibility must be measured | Benchmark/reference baseline |
| zproot clean-room tracer | MIT; Zig; current source repo and Android frontend are public | License-friendly candidate, no Termux dependency, active recent source updates | Work in progress; current project documentation says M9/M10 device verification remains pending and Android app is not yet a usable full Linux environment | First prototype candidate, not an adopted dependency |
| Android Virtualization Framework | AOSP AVF documentation | VM isolation potential and Linux guest path on selected system-supported devices | Public VM APIs are restricted system APIs; ordinary third-party app access is not available by default | Do not use as baseline |

### zproot evidence snapshot

- Core repository: https://github.com/zproot/zproot
- Android frontend: https://github.com/zproot/zproot-android
- Core license: MIT (as stated by its README and LICENSE).
- Core HEAD inspected: 12de5d196953dfd1bb7918db49dc6da999af6fb8, dated 2026-12-22.
- Its own README reports the tracer and loader implementation through M10, but end-to-end Android device/emulator validation of Alpine installation and dynamically linked guest execution remains pending.
- The Android frontend README says terminal UI and foreground service are not started and explicitly warns not to expect a usable Linux container yet.

### Architecture recommendation

Keep the ExecutionEngine interface and rootfs lifecycle owned by DroidNux. Run a time-boxed device spike against (a) zproot at a pinned commit and (b) a PRoot reference implementation. Do not vendor either source until license review, source audit, ABI/security review and Redmi Turbo 4 Pro test results exist. Do not claim PRoot-style execution is a security boundary stronger than Android's app sandbox.

## 5. CPU, GPU and NPU feasibility

### Findings

- Qualcomm's Snapdragon 8s Gen 4 product page advertises a Hexagon NPU and INT4/INT8 support. This establishes hardware presence only.
- Qualcomm AI Engine Direct (QNN) is a vendor SDK with CPU, Adreno GPU and Hexagon NPU backends. Its product page is subject to a product license agreement.
- Google's public Qualcomm LiteRT NPU guide lists several supported Snapdragon families and shows a QNN delegate path, but the listed examples do not establish qualification for SM8735 / Snapdragon 8s Gen 4.
- NNAPI is deprecated from Android 15. Android's migration guidance points developers toward LiteRT and GPU/CPU paths; NNAPI must not be the only future inference backend.
- LiteRT's newer CompiledModel path supports CPU/GPU; its October 2026 update says NPU support through Play services is still being worked on.

### Architecture recommendation

Keep CPU as the required fallback. Treat GPU compute and NPU as independent providers. For the reference device, investigate QNN/AI Engine Direct and LiteRT only after confirming SDK support, distribution/licensing terms, library availability and actual model/operator compatibility. An NPU is not qualified until backend placement, numerical correctness, latency, memory, thermal stability, cancellation and sustained behavior are measured on the device.

No claim is made that DroidNux can currently access the Redmi Turbo 4 Pro NPU.

## 6. Local AI and dual-domain agent safety

The proposed single local agent orchestrator with separate Android Native and Workstation tool domains is viable as an application architecture. It must preserve separate grants and identities. Android URI grants do not become Linux filesystem grants; Linux workspace access does not confer Android system privileges.

Google Play Accessibility policy is a hard product constraint: AccessibilityService cannot be used by a general-purpose assistant/agent to autonomously initiate, plan and execute actions. DroidNux must not expose AccessibilityService as an agent tool. Prefer public Android APIs and narrower scopes. Any future non-assistive AccessibilityService use requires a narrow purpose, Play Console declaration, prominent in-app disclosure and affirmative consent. DroidNux must not claim `isAccessibilityTool=true` unless disability support is its primary purpose and it meets the policy definition.

Mandatory controls:

- typed, versioned tool schemas and allow-lists;
- per-agent, per-tool, per-resource and per-domain scopes;
- read-only defaults and workspace-scoped writes;
- R0–R4 risk classification with explicit confirmation for destructive, privileged, external or public-network actions;
- input validation and treating files, model output, package metadata and tool results as untrusted;
- cancellation, deadlines, CPU/memory/storage/network quotas and redacted audit;
- secrets injected only into the smallest required tool operation;
- cross-domain file transfer is explicit, scoped, revocable and logged;
- no arbitrary APK/DEX/native extension code in the host process;
- executable third-party extensions remain disabled until a real sandbox is qualified.

The threat model is recorded in docs/security/THREAT_MODEL.md.

## 7. Build, SDK and release decisions

The repository is documentation-only and has no Android application source, Gradle build, deterministic test suite or authoritative build/test workflows. Therefore no build or test result can honestly be reported as passed.

The reference device runs Android 16 / API 36, but this alone does not determine the minimum supported Android version. Provisional M1 recommendation is minSdk 29 (Android 10), subject to owner acceptance and the API-feature matrix. For Google Play submissions from 2026-08-31, targetSdk 36 (Android 16) or higher is required for new apps and updates; this does not impose a minSdk value. Google's public Android distribution dashboard snapshot surfaced in this review ends 2025-11-24, so it is not sufficient for exact late-2026 coverage claims. Reassess using Play Console Reach and devices once the app has audience data. At M1, configure one authoritative APK/AAB build signal and one deterministic test signal; until then the status is unknown, not passed.

## 8. SKB onboarding assessment

The canonical SKB new-repository standard requires an owner membership decision before bootstrap or registry registration. Its membership standard says a repository with no mechanical build/test signal may be SYNC_NOT_REQUIRED rather than being enrolled merely for symmetry.

Current DroidNux state:
- no application source;
- no configured build or test signal;
- no .repo deterministic state;
- no generated state or CI evidence to synchronize.

Proposed membership disposition: SYNC_NOT_REQUIRED for the current planning-only stage, with reassessment once M1 has a real build/test signal. Owner confirmation is pending. Consequently, do not install .repo, copy generated state by hand, or register DroidNux in the SKB registry yet. A membership record draft is stored under operations/membership/droidnux.md.

## 9. M0 acceptance matrix

| Gate | Evidence / condition | State |
|---|---|---|
| Product intent, scope and non-goals | Product blueprint and feature catalogue | DOCUMENTED |
| Stable feature inventory | 132 unique IDs; all NOT_STARTED | VERIFIED (catalogue structure only) |
| Milestone roadmap | M0–M8 and exit gates | DOCUMENTED |
| Android capability/lifecycle research | Official Android references synthesized | RESEARCHED; device/API matrix pending |
| Shizuku source/licence/maintenance audit | Exact historical fork identified; maintenance pause found | RESEARCHED; intended provider confirmation pending |
| Linux engine feasibility | PRoot, zproot and AVF compared from source documentation | RESEARCHED; physical-device prototype pending |
| CPU/GPU/NPU feasibility | Qualcomm, LiteRT and NNAPI sources reviewed | RESEARCHED; SM8735 execution qualification pending |
| Agent/security threat model | Threat model and policy controls documented | DOCUMENTED; adversarial tests pending |
| Critical ADRs | 13 active ADR baselines owner-accepted on 2026-12-24 | ACCEPTED; implementation/evidence gates remain |
| SKB membership | SYNC_NOT_REQUIRED proposal and rationale documented | OWNER CONFIRMATION PENDING |
| Real-device validation | Redmi Turbo 4 Pro / Android 16 qualification plan | NOT RUN |
| Build/test evidence | No source/build/test workflow exists | UNKNOWN / NOT APPLICABLE AT M0 |

## 10. Required owner decisions and remaining experiments

1. Confirm the proposed SYNC_NOT_REQUIRED membership disposition for the current planning-only repository.
2. Accept or revise the provisional minSdk 29 recommendation before M1 freezes SDK configuration; use targetSdk 36+ for Google Play submissions under current policy.
3. Run the Linux engine spike on the Redmi Turbo 4 Pro, recording build fingerprint, Android API, engine commit, rootfs digest, PTY/process/package/build results, memory, battery and thermals.
4. Run CPU/GPU/NPU inference tests with a fixed model, digest, test set and backend-placement evidence.
5. Keep AccessibilityService excluded from autonomous agent tools; review any separate concrete use case before implementation.

## 11. Sources

### Android platform and virtualization
- https://developer.android.com/develop/background-work/background-tasks
- https://support.google.com/googleplay/android-developer/answer/11926878
- https://developer.android.com/about/dashboards/
- https://support.google.com/googleplay/android-developer/answer/10964491
- https://support.google.com/googleplay/android-developer/answer/18977446
- https://developer.android.com/develop/background-work/services/alarms
- https://source.android.com/docs/core/virtualization/architecture
- https://android.googlesource.com/platform/packages/modules/Virtualization/

### Shizuku
- https://github.com/RikkaApps/Shizuku
- https://github.com/RikkaApps/Shizuku-API
- https://github.com/thedjchi/Shizuku
- https://github.com/thedjchi/Shizuku/releases/tag/v13.7.0-thedjchi
- Prior device audit: soobujmiah/adt/docs/ON_DEVICE_ADB_SHIZUKU_OPERATIONAL_DEPENDENCY.md (historical evidence, 2026-09-13)

### Linux userspace
- https://github.com/proot-me/proot
- https://github.com/zproot/zproot
- https://github.com/zproot/zproot-android
- https://source.android.com/docs/core/virtualization/usecases

### Compute and local inference
- https://www.qualcomm.com/smartphones/products/8-series/snapdragon-8s-gen-4-mobile-platform
- https://www.qualcomm.com/developer/software/qualcomm-ai-engine-direct-sdk
- https://developer.android.com/ndk/guides/neuralnetworks/migration-guide
- https://developers.google.com/edge/litert/android/npu/qualcomm
- https://developers.googleblog.com/en/smaller-apps-and-faster-gpu-inference-with-litert-in-google-play-services/

---
This report is a research and architecture baseline artifact. The 13 active ADR baselines and SKB membership outcome are owner-approved, but this report is not a security certification, a device test report or a release qualification. Runtime and hardware evidence remains assigned to M1–M8 as applicable.
