# ADR-0006: Reuse LAI as DroidNux Local AI Runtime

- **Date:** 2026-12-24
- **Status:** proposed
- **Decision owner:** repository owner
- **Scope:** cross-project architecture

## Context

DroidNux initially planned a local model catalogue, inference engine, CPU/GPU/NPU backend broker and local AI agent layer. LAI already has a native Android llama.cpp runtime, model lifecycle, inference contracts, CPU scheduling, Shizuku/Accessibility modules and a permissioned tool foundation. Rebuilding these systems would duplicate maintenance, tests, security work and hardware qualification.

## Decision proposal

LAI is the canonical owner of AI model execution, model lifecycle, inference contracts, AI backend qualification and AI provider routing. DroidNux consumes LAI through a versioned embedded Android library/API. DroidNux does not require the LAI application to be installed and does not copy LAI runtime source.

DroidNux owns the Linux workstation, terminal, process supervisor, developer workspace, package management, hosting, background service orchestration and workstation task graph. It invokes LAI inference for model reasoning and consumes model/runtime capability metadata.

## Options

### A. Rebuild AI runtime inside DroidNux
Rejected: duplicates the existing LAI code and hardware qualification.

### B. Require LAI app and call it as a companion
Not selected as the primary route: creates an install/runtime dependency and cross-app lifecycle/data boundaries. It remains optional.

### C. Embed a versioned LAI runtime library
Preferred: reuses implementation without requiring the LAI app, preserves one source of truth and supports standalone DroidNux operation.

### D. Create a third shared runtime repository immediately
Deferred: premature until LAI's public API is stable and the smallest extraction boundary is proven.

## Consequences

- DroidNux AI features depend on a versioned LAI runtime artifact, not copied source.
- LAI current CPU correctness must pass physical-device validation before product integration.
- GPU/NPU remain unavailable to DroidNux until LAI qualifies them.
- Model storage ownership and migration must be explicit; no private app data sharing.
- Shizuku/Accessibility reuse requires a separate source/licence/API audit. Permission grants remain per application.
- DroidNux owns its workstation task and system-action permissions; LAI inference does not confer authority to execute tools.

## Security and privacy

No prompt or project file leaves the device by default. Local model output is untrusted. DroidNux tool execution remains behind DroidNux's own permission broker. The LAI runtime receives only the context required for the requested inference. Logs omit prompts and secrets by default.

## Licensing

LAI repository is Apache-2.0. The embedded runtime's transitive dependencies, llama.cpp pin, native artifacts, Shizuku and any Qualcomm SDK must be separately reviewed. Preserve Apache-2.0 notices and all applicable third-party notices. This ADR is not legal advice or a final vendor licence clearance.

## Migration and rollback

Start with a minimal embedded-runtime proof. Pin version and digest. Keep the DroidNux AI adapter behind an interface so it can be disabled or rolled back without affecting terminal/Linux services. Do not copy LAI source as a fallback.

## Acceptance

Owner accepts cross-project ownership; LAI current CPU correctness passes physical-device tests; AAR/library build and integration tests pass; model load/stream/cancel/unload works; app can run without LAI installed; no duplicate model catalogue/backend scheduler is introduced.
