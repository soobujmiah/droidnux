# ADR-0014: Multi-Domain Agent Tools and Extension Architecture

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** ai-ml / android / security

## Context

DroidNux is a standalone Android-native workstation with its own local AI, Android capability adapters, Linux-compatible userspace and full developer environment. A local agent must be able to use both Android-native capabilities and workstation tools without treating either domain as implicitly privileged.

Users also need a safe way to add agent profiles and tool capabilities without loading arbitrary third-party code into the main Android process.

## Decision

Adopt one shared local agent orchestrator with two first-class, independently permissioned tool domains:

1. Android Native Domain: public Android SDK, user-granted SAF/share URIs, user-approved package flows, notifications and optional narrow Shizuku operations. AccessibilityService is excluded from autonomous agent tools; any separate non-assistive use requires a narrow policy-approved purpose, Play Console declaration, prominent disclosure and affirmative consent.
2. DroidNux Workstation Domain: Linux PTY/shell, app-owned files, package manager, Git, developer toolchain, build/test runner, services, hosting and qualified compute tools.

Use a central tool registry and permission broker with versioned schemas, per-agent/per-tool scopes, risk classes, just-in-time approval, quotas, deadlines, cancellation and redacted audit. Cross-domain workflows require explicit data handoff and preserve the source domain's permission boundaries.

Support built-in agents, user-defined profiles and signed/versioned Tool Packs. Agent profiles are declarative and are not executable code. Third-party executable extensions must use a qualified isolated runtime; arbitrary APK/Dex/native code must not be loaded into the host process. External app/API/MCP adapters are optional and disabled until configured.

The developer environment will expose a distribution-aware package and toolchain inventory, including common native libraries and compilers/runtimes. Compatibility is qualified per distribution, architecture and execution engine. Termux package compatibility is not assumed to imply GNU/Linux compatibility.

CPU/GPU/NPU selection remains a separate inference/compute decision. NPU inference does not grant tool authority.

## Policy evidence

- https://support.google.com/googleplay/android-developer/answer/10964491
- https://support.google.com/googleplay/android-developer/answer/18977446

## Alternatives considered

- Give the model unrestricted shell and Android access: rejected due to destructive action, privacy and privilege-escalation risk.
- Keep Android automation and Linux automation in separate agent systems: rejected because it prevents coherent cross-domain workflows and duplicates orchestration.
- Load arbitrary APK/Dex/native plugin code in the main app: rejected due to host-process compromise and permission confusion.
- Treat all Linux package names as universally compatible: rejected because Bionic/glibc/musl, ABI and execution-engine differences matter.

## Consequences

- DroidNux needs distinct Android and Workstation tool adapters and independent grants.
- Agent orchestration and policy tests must cover cross-domain handoff and prompt injection.
- Tool Packs need manifests, schemas, signing/integrity, compatibility, licence and revocation rules.
- Package support requires per-distribution/architecture evidence.
- NPU remains optional until actual model/operator placement and device stability are proven.

## Acceptance criteria

- One local agent can call approved tools from both domains.
- Grants do not transfer between Android and Workstation.
- AccessibilityService is never used by an AI agent to autonomously initiate, plan or execute actions.
- Cross-domain file transfer is explicit, scoped, cancellable and audited.
- Untrusted extensions cannot gain undeclared permissions or load arbitrary host code.
- Prompt injection cannot expand tool authority.
- Package/runtime compatibility is tested per supported environment.
- CPU/GPU/NPU reports the backend actually used and tool execution remains separately permissioned.



## Owner acceptance

- Accepted by repository owner on 2026-12-24.
- The documented architecture baseline and constraints are approved for implementation planning.
- Physical-device qualification, security testing, licensing review and release acceptance criteria remain mandatory.
