# Cross-Project Ownership: LAI and DroidNux

**Status:** Proposed cross-project architecture baseline; requires owner acceptance and a matching LAI roadmap reconciliation.

## 1. Decision intent

LAI and DroidNux are separate products with complementary responsibilities. They must not independently implement the same inference engine, model store, backend qualification, or general workstation stack.

- **LAI** is the specialized local-AI and consent-driven Android automation runtime.
- **DroidNux** is the Android-native personal computing/workstation platform that owns Linux userspace, terminal, processes, workspace, packages, services, hosting and developer workflows.
- DroidNux consumes LAI's reusable AI runtime through a versioned integration boundary. It does not copy LAI implementation files or require the LAI application to be installed for its embedded-runtime path.

## 2. Canonical responsibility matrix

| Capability | Canonical owner | DroidNux responsibility |
|---|---|---|
| Model catalogue, provenance and licence metadata | LAI | Consume compatible model metadata; no second catalogue authority |
| GGUF acquisition, integrity verification and model registry | LAI | Reuse LAI model lifecycle or a versioned shared contract |
| InferenceEngine, native llama.cpp/JNI and session lifecycle | LAI | Call through stable API; do not fork/copy runtime |
| CPU/GPU/NPU AI backend adapters and qualification evidence | LAI | Request qualified capabilities; never relabel LAI evidence |
| AI inference scheduling, memory/thermal-aware backend choice | LAI | Supply workload constraints and receive routing provenance |
| AI Gateway and provider routing | LAI | Consume local inference; remote routing remains explicit and consent-gated |
| AI model evaluation and generation metrics | LAI | Display/aggregate results through API, without inventing metrics |
| AI-specific chat and local assistant UX | LAI | Optional entry point or embedded assistant surface |
| General workstation task graph and job lifecycle | DroidNux | Own task state, dependencies, retries, cancellation and verification |
| Linux rootfs, terminal, PTY and process supervision | DroidNux | Full ownership |
| Git, editor, build/test and developer workspace | DroidNux | Full ownership; LAI may act as an AI provider |
| Package manager and software centre | DroidNux | Full ownership |
| Hosting, local API, SSH/SFTP and service exposure | DroidNux | Full ownership |
| Android lifecycle, notification and service supervision for DroidNux jobs | DroidNux | Full ownership under Android policy |
| Shizuku and Accessibility low-level adapters | Existing LAI implementation is the reuse candidate | Audit shared SDK reuse or define a neutral adapter; no source copying |
| User-facing permissions for DroidNux-specific operations | DroidNux | Own DroidNux capability policy, consent, audit and stop controls |
| Ternux interoperability | Ternux optional adapter | Must not become a core dependency |

## 3. Product boundary

LAI remains independently useful as a local AI and Android automation application. DroidNux remains independently installable and provides its own terminal, Linux environment, workspace and services.

DroidNux's AI functions are powered by a LAI runtime component, not by a duplicate inference engine. LAI may also use DroidNux's workstation capabilities through an explicitly versioned integration in the future; neither product may silently depend on the other app's private storage or process.

## 4. Avoiding duplicate implementations

The following are not to be reimplemented in DroidNux unless a documented compatibility gap and owner-approved ADR justify it:

- llama.cpp native integration and JNI bridge;
- InferenceEngine / Backend / BackendSession contracts;
- GGUF model catalogue, downloader, SHA-256 validation and private model registry;
- inference scheduler and backend capability/evidence model;
- CPU affinity, memory admission and thermal inference policy;
- AI generation metrics and benchmark evidence;
- AI-specific provider/model routing.

The following are not to be reimplemented in LAI as a competing workstation product:

- DroidNux-owned Linux rootfs lifecycle and terminal;
- general process/PTY supervisor;
- workstation project manager and build/test task queue;
- package/software centre;
- general local hosting and service manager.

If LAI keeps historical Linux/Developer AI roadmap entries, they must be reconciled as optional LAI-powered workflows or superseded by DroidNux ownership. This document alone does not silently alter LAI's roadmap.

## 5. Integration modes

### Preferred: embedded runtime artifact

DroidNux packages a versioned LAI runtime artifact (for example an Android library/AAR or signed Maven artifact) containing only required runtime APIs and implementation. The user does not need to install LAI separately.

Requirements:
- stable, versioned public interfaces;
- exact source commit and artifact digest;
- dependency and licence notices preserved;
- compatible Android min/target SDK and ABI declaration;
- native library loading and packaging tested;
- model data shared only through an explicit documented store/API; no direct access to LAI private app data;
- runtime lifecycle, cancellation, memory ownership and crash isolation documented;
- no vendor SDK or secret leaks into provider-neutral contracts;
- CPU fallback remains truthful.

### Optional: companion service

If LAI exposes a bound service or authenticated local IPC, DroidNux may discover and use it only after user approval. The API must be versioned, caller identity checked, request scope limited and service death handled. This is an optional enhancement, never the only AI path.

### Temporary development option: source-level reuse

A Gradle composite build, source dependency or Git submodule may be used only as a short-lived engineering experiment after dependency/licence and reproducibility review. It is not the final product distribution contract and must not create two independently patched copies of LAI runtime source.

## 6. Shared automation capabilities

LAI already contains Shizuku and Accessibility integration. DroidNux should first audit whether these can be consumed as a versioned Android library. If not, define a neutral capability contract and implement a DroidNux adapter against the same Shizuku API rather than copying LAI code.

The two applications retain separate user consent, package identity, audit records and capability grants. Permission granted to LAI does not automatically grant DroidNux authority. A Shizuku server session may be shared by Android, but each app must request and verify its own permission.

## 7. Failure and fallback

- LAI runtime absent or incompatible: DroidNux remains usable without AI.
- Runtime initialization fails: report a truthful unavailable state; do not fabricate inference or silently switch to cloud.
- Accelerator unavailable: use only an explicitly qualified CPU path.
- Model absent: ask the user to import/download through the approved model lifecycle.
- LAI companion app absent: embedded path remains available.
- LAI app updated independently: version compatibility is checked before optional IPC.
- LAI private storage inaccessible: fail safely; no cross-app filesystem probing.

## 8. Evidence and release gates

Before the first embedded integration release:
1. Audit LAI current source and accepted ADRs.
2. Confirm current LAI CPU correctness on the reference device; historical benchmarks are not sufficient.
3. Select the runtime API and artifact extraction strategy.
4. Verify Apache-2.0 and every transitive/native/vendor licence, NOTICE and SBOM obligations.
5. Build a minimal DroidNux integration spike without changing LAI behavior.
6. Verify model load, streaming, cancellation, memory release, app upgrade and offline behavior.
7. Test LAI absent, present, upgraded and incompatible.
8. Test CPU fallback and ensure Vulkan/NPU are not advertised unless qualified.
9. Record physical-device evidence and artifact provenance.

## 9. Open decisions

- Whether to publish a dedicated LAI runtime AAR or first extract a stable runtime-api module.
- Whether Shizuku/Accessibility modules are independently reusable or need a neutral shared adapter.
- Whether LAI's future Linux/Developer AI roadmap is formally narrowed to AI-centric capabilities after owner review.
- Whether the optional companion IPC service is needed after embedded runtime is working.

No source code is copied, no LAI repository is modified by this document, and no integration is claimed implemented.
