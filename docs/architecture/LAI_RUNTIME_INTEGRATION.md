# LAI Runtime Reuse and Integration Contract

**Status:** Integration design proposal; no runtime artifact or API integration exists yet.

## 1. Purpose

DroidNux must reuse the existing LAI inference/runtime foundation rather than build a parallel local-LLM stack. LAI is the canonical source for model execution and accelerator evidence. DroidNux is the consumer and workstation host.

## 2. Current LAI evidence snapshot

Source reviewed: public soobujmiah/lai main branch, README and current documentation surfaced on 2026-12-24.

| Capability | LAI repository evidence | DroidNux treatment |
|---|---|---|
| Native llama.cpp CPU inference | Existing runtime:llama, JNI/C++, InferenceEngine; CPU is the only supported backend in current README | Reuse candidate; verify current device correctness before integration |
| Historical CPU performance | Older named-device run recorded around 16–22 tok/s prefill and 8–12 tok/s decode for Qwen 1.5B Q4_K_M | Historical only; not a current-build acceptance result |
| Current CPU correctness | 2026-12-23 README says the CPU-pinning fix is build-verified but not yet device-validated after incoherent replies in builds 0.1.409–0.1.411 | Blocking qualification item |
| Vulkan | Build and loader scaffolding exist; device generation failure/crash is documented in current state | Do not advertise or rely on it |
| OpenCL | Vendor libraries/device facts exist, but the normal app inference route has linker namespace issues | Experimental research only |
| NPU / QNN / HTP | Planned/qualification later; external helper experiments do not establish LAI app inference | Not an available backend |
| Model lifecycle | Reviewed GGUF catalogue, digest verification, download/import and private registry documented | Reuse; avoid second catalogue/store |
| Inference contracts | InferenceEngine, Backend, BackendSession, BackendDescriptor, runtime capabilities and generation metrics documented | Candidate public API after compatibility audit |
| Scheduler | Memory/thermal/evidence-aware CPU selection exists | Reuse inference-specific scheduler |
| Shizuku / Accessibility | Existing Android modules, permission checks, typed operations and one-shot user approval documented | Reuse only through audited library/contract; keep DroidNux consent separate |
| Multi-step agent | One-shot tool proposals exist; bounded multi-step agent is planned | DroidNux owns workstation task graph; LAI remains inference provider |
| Linux/Terminal | LAI roadmap documents this as future work, not current runtime | DroidNux is canonical owner of independent workstation Linux runtime |
| RAG/OCR/Cloud | Several are planned, partial or placeholders; not complete general-purpose capabilities | Integrate only after LAI publishes stable API and evidence |

The latest LAI README is authoritative over older snapshots where they conflict. The older 0.1.139 CPU metrics and v0.9.7 historical release statements must not be used to claim current main is device-validated.

## 3. Required consumer API

The first stable API should be small and provider-neutral. Candidate shape:

- RuntimeProviderInfo: provider ID, semantic version, source commit, ABI, Android API compatibility, licence metadata.
- RuntimeCapabilities: compiled and actually available backend IDs with evidence states.
- ModelDescriptor: model ID, digest, format, quantization, context and memory requirements, licence.
- InferenceRequest: messages/input, generation config, privacy mode and workload class.
- InferenceEvent: token, progress, completed, failed and cancelled.
- InferenceMetrics: TTFT, prefill/decode, token counts, memory and backend actually used.
- InferenceSession: load, generate, cancel, close and inspect state.
- RuntimeHealth: native library status, backend availability, memory/thermal admission and last failure.
- RuntimeProvenance: artifact digest, source commit, native dependency pins and build metadata.

These names are interface proposals, not existing LAI API declarations. Map them to current LAI contracts rather than creating duplicate types if equivalents already exist.

## 4. Distribution and embedding

Preferred path: LAI publishes a versioned Android library/AAR containing the reusable inference modules. DroidNux consumes an immutable version and verifies source commit, artifact digest, ABI and licence notices.

Do not package the full LAI application inside DroidNux. Do not require the LAI application ID to be installed. Do not read LAI private app storage. Model storage ownership must be explicit: either the runtime owns an app-private model store within DroidNux or a documented export/import/URI grant is used. Avoid implicit cross-app shared paths.

A companion LAI service may be added later for optional inter-app reuse, but must not be required for standalone DroidNux operation.

## 5. Runtime lifecycle contract

- One owner controls each native session; no double-open of the same model/session.
- Session close releases native memory and file descriptors deterministically.
- Cancellation reaches Kotlin, JNI and native generation loops.
- Runtime reports the backend actually used, never only the requested backend.
- Backend failure is explicit; CPU fallback is only used when policy allows and is visible in provenance.
- Resource admission uses current memory and thermal state.
- App process death is expected; session state is not falsely marked alive.
- Model digest and licence are verified before load.
- Logs/metrics exclude prompts, source text, model absolute paths and secrets by default.

## 6. Acceptance sequence

### Gate A — Source/API audit
Map actual LAI source interfaces and tests; identify what can be published without UI/app-only dependencies.

### Gate B — Build artifact
Build a minimal AAR or library artifact in LAI CI; inspect ABI, native .so, dependencies, NOTICE, SBOM and reproducibility.

### Gate C — DroidNux integration spike
Consume the immutable artifact in a minimal Android host; no source copy and no LAI app install.

### Gate D — Functional and device qualification
Run fixed-input CPU tests, streaming, cancellation, repeated load/unload, low-memory, thermal, offline and process-death tests on Redmi Turbo 4 Pro. Confirm coherent replies on current LAI runtime before enabling normal product chat.

### Gate E — Release
Pin artifact digest/version and source commit; publish support matrix and rollback route. GPU/NPU remain hidden or experimental until LAI supplies valid evidence.

## 7. No duplication rule

DroidNux may implement UI, workspace, task orchestration and system-level tool execution, but must not independently implement a second:
- llama.cpp engine/JNI binding;
- GGUF catalogue/download/verification pipeline;
- inference scheduler/backend selector;
- CPU/GPU/NPU evidence ledger;
- inference metrics pipeline.

A fork is allowed only after a written incompatibility finding, an ADR, a migration plan and owner approval.
