# ADR-0010: Extension Sandbox and Permission Model

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** security / android-app

## Context

DroidNux may support agent profiles, Tool Packs, workflow definitions and third-party extensions. Declarative profiles and tool schemas have different risk from executable extension code. Arbitrary APK, DEX or native code loaded into the host process could inherit host permissions and compromise the application.

## Decision

Separate declarative agent profiles and tool manifests from executable extensions. Profiles declare model preferences, roles, schemas and requested capabilities but cannot grant themselves authority. Tool Packs must be versioned, signed, integrity-checked and reviewed for licence and compatibility.

Executable extensions must run in a qualified isolated runtime with explicit capability handles, resource quotas, timeouts, cancellation and no ambient filesystem/network/Android access. If an isolation runtime cannot demonstrate the required boundary on a supported device, executable third-party extensions remain disabled; declarative profiles and built-in tools may still operate.

## Alternatives considered

- Load arbitrary APK/DEX/native libraries in the host process: rejected due to host compromise risk.
- Trust extension code because it is locally installed: rejected because local origin is not a security guarantee.
- Give extensions unrestricted shell access: rejected due to data-loss and exfiltration risk.

## Rationale

A capability-oriented extension boundary limits blast radius and keeps model planning separate from executable authority.

## Trade-offs

Sandboxing restricts API availability and introduces runtime overhead. Some extensions will not be supported.

## Consequences

Research WebAssembly or another isolated runtime; define manifests, signing, trust roots, revocation, compatibility, quotas, filesystem/network capabilities, update and rollback policy. Run adversarial tests before enabling third-party executable packs.

## Acceptance criteria

- Extensions receive only explicitly declared capabilities.
- Signature, integrity, compatibility and licence checks occur before activation.
- Host process APIs and secrets are not ambiently available.
- CPU, memory, storage, network and execution time are bounded.
- Revocation and rollback prevent further execution.
- Unsupported isolation results in a fail-closed disabled state.

## Evidence

- https://webassembly.org/
- https://developer.android.com/privacy-and-security/security-best-practices



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
