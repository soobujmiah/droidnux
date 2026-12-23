# LAI ↔ DroidNux Reuse Audit

**Audit date:** 2026-12-24  
**Scope:** public LAI repository documentation and current main snapshot, compared with DroidNux planning branch.  
**Limit:** this is a repository/documentation audit, not a local source build or physical-device retest.

## 1. Findings

### Existing LAI foundations to reuse

- runtime:llama JNI/C++ integration with llama.cpp.
- Provider-neutral inference contracts and backend descriptors.
- CPU inference scheduler with device/memory/thermal awareness.
- Reviewed GGUF model catalogue, integrity verification and model lifecycle.
- Generation streaming, cancellation, metrics and native session lifecycle.
- Shizuku and Accessibility platform modules with typed/policy-gated operations.
- Local audit and permission controls.

### LAI capability state that must remain honest

- Current README (2026-12-23) says CPU is the only supported backend.
- Historical CPU device evidence exists, but the current CPU-pinning fix after reported incoherent responses is build-verified and awaiting device validation.
- Vulkan loader/model-load evidence is not successful GPU generation evidence; a Qualcomm driver crash is documented.
- OpenCL availability and KGSL device-node access do not prove app-side GPU compute inference.
- QNN/HTP app inference is not qualified.
- AI Gateway, multi-step agent, Linux workstation, RAG, full OCR, cloud/remote providers and plugin host are planned, missing or partial in LAI documents.

## 2. Duplication map

| Concern | LAI status | DroidNux current plan | Action |
|---|---|---|---|
| llama.cpp/JNI runtime | Exists; CPU supported, current build retest pending | AI inference session and backend | Replace new implementation with LAI integration |
| GGUF model catalogue/store | Exists | Model catalogue/import/download | Consume LAI contract; do not create a second source of truth |
| CPU/GPU/NPU inference router | LAI CPU path exists; accelerator paths unqualified/planned | Unified AI runtime broker | Keep AI backend evidence/router in LAI; DroidNux supplies workload request and consumes result |
| AI Gateway/providers | Planned in LAI | Local AI and provider routing | LAI owns AI provider routing; DroidNux consumes the runtime API |
| One-shot tool approval/audit | Exists in LAI | DroidNux agent permission broker | Reuse design principles; DroidNux keeps its own system-operation grants and audit |
| Multi-step agent | Planned in LAI | Planned in DroidNux | DroidNux owns workstation task graph; LAI supplies inference only unless later shared agent API is accepted |
| Shizuku/Accessibility | Existing LAI modules | DroidNux platform adapter | Audit library reuse; no copying; each app retains separate consent |
| Linux/Terminal | Future in LAI | Core DroidNux feature | DroidNux owns independent implementation; LAI roadmap should be reconciled |
| Developer workstation | Future in LAI | Core DroidNux feature | DroidNux owns general workspace/build/terminal; LAI can provide AI assistance |
| Hosting/services | Not core LAI focus | DroidNux core | DroidNux owns |

## 3. Critical current-build qualification

Before DroidNux embeds LAI runtime, the owner must run the approved LAI physical-device CPU correctness test on the current main-derived build and record:
- exact LAI commit and APK digest;
- device model, Android build/API and package identity;
- model ID/digest and generation configuration;
- coherent response result for fixed prompts;
- TTFT, prefill/decode metrics, memory and thermal state;
- cancellation and repeated load/unload behavior.

The historical 0.1.139 benchmark cannot substitute for this test. No agent may perform autonomous app UI interaction; follow LAI's owner-operated device-testing policy.

## 4. Open inconsistencies and stale documentation risk

LAI contains multiple documentation snapshots with different dates and status vocabularies. Current README and PROJECT_STATE.md should be reconciled with docs/README.md, docs/AI_RUNTIME.md, docs/MASTER_ROADMAP.md, docs/ROADMAP.md and docs/implementation/current-state.md before treating all status statements as one synchronized baseline.

LAI's roadmap still describes Linux/Terminal and Developer AI as future LAI work, while DroidNux now claims these as core product areas. A cross-repository owner decision must resolve this overlap. This audit proposes DroidNux as the canonical owner of the general workstation and Linux environment, with LAI as its AI runtime provider. The LAI roadmap itself has not been changed here.

## 5. Recommended order

1. Confirm this ownership boundary across both products.
2. Finish LAI current CPU correctness/device validation.
3. Audit actual LAI source/API and isolate the smallest reusable runtime module.
4. Choose versioned AAR/library packaging; do not begin with a duplicated source fork.
5. Integrate LAI runtime in a minimal DroidNux host and verify lifecycle/licensing.
6. Implement DroidNux terminal/Linux/workspace independently.
7. Add workstation task orchestration that calls LAI inference through the stable API.
8. Add optional LAI companion IPC only if it provides value beyond embedded runtime.

## 6. Conclusion

DroidNux should not restart local AI runtime development from zero. It should reuse LAI's runtime through a stable, versioned integration artifact. However, the current LAI CPU regression gate must be resolved first. DroidNux's unique value is the native workstation/Linux/services layer, not a second local-LLM engine.
