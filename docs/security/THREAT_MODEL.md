# DroidNux Threat Model

- Status: M0 design baseline; implementation and adversarial validation pending.
- Scope: Android Native domain, Workstation/Linux userspace domain, local AI agents, packages, extensions, hardware backends and optional network services.
- Method: asset and trust-boundary inventory, attacker capability analysis, misuse cases and required controls.

## 1. Security objectives

1. Protect user files, secrets, models, rootfs images and device data from unauthorized access or disclosure.
2. Prevent model output, prompt injection or untrusted tool output from granting capabilities.
3. Prevent cross-domain permission inheritance between Android and Workstation.
4. Contain package scripts, extensions and Linux workloads within the strongest available boundary.
5. Keep network listeners off by default and authenticate all management operations.
6. Preserve user control through approval, cancellation, pause, stop and revocation.
7. Make failure and unsupported capability visible rather than silently escalating privileges.

## 2. Assets

| Asset | Security requirement |
|---|---|
| User workspace and imported documents | App-private by default; explicit SAF grant for external content |
| SSH keys, API tokens and signing material | Keystore-backed or protected secret storage; never model context/logs |
| Linux rootfs and installed packages | Digest/provenance validation; per-instance storage boundary |
| Model files and runtime artifacts | Source, licence, digest and compatibility provenance |
| Android capability grants | Narrow, revocable, operation-scoped and identity-checked |
| Agent task plans and audit trail | Durable enough for recovery; redact sensitive content |
| Tool Packs and extensions | Signature/integrity checks; no ambient host authority |
| Local services and APIs | Loopback by default; authenticated caller and explicit exposure |
| Hardware runtime providers | Correctness and actual placement verified; no implicit privilege |

## 3. Trust boundaries

1. Android host boundary: app UID, SELinux, Android permissions and public SDK. This is the default security boundary.
2. Linux userspace boundary: rootfs and process execution under the same app identity. A PRoot-style engine is not a stronger kernel security boundary and must not be called a secure container.
3. Android privileged-provider boundary: Shizuku/root/OEM adapters. Provider identity and per-operation permission must be checked; ADB shell UID is not root.
4. Agent/model boundary: model prompts, plans and generated tool arguments are untrusted proposals, never authorization.
5. Tool boundary: typed registry and policy broker validate schemas, scope, risk, quotas and approval before execution.
6. Cross-domain boundary: Android URI grants and Workstation filesystem permissions are independent. Data handoff is an explicit copy/stream operation.
7. Supply-chain boundary: rootfs images, packages, model artifacts, Tool Packs and updates are untrusted until provenance and integrity checks pass.
8. Network boundary: localhost and LAN are not automatically trusted; services require authentication and explicit bind scope.

## 4. Threat actors and misuse cases

| Actor / input | Misuse case | Required mitigation |
|---|---|---|
| Malicious document or repository | Prompt injection asks agent to exfiltrate files or run destructive commands | Treat content as data; tool allow-list; scoped reads; approval for writes/external effects |
| Malicious package or install script | Rootfs package attempts to read app secrets or modify host files | App-private rootfs; no secret mounts; least privilege; resource quotas; digest/signature verification |
| Malicious Tool Pack | Extension requests hidden permissions or executes arbitrary host code | Signed manifest; declared capability review; isolated runtime; fail closed when isolation unavailable |
| Local app on same device | Connects to localhost management API | Per-install authentication, request authorization, loopback-only default, rate limits |
| Compromised Shizuku provider | Uses stale Binder/identity or overbroad shell operation | Provider version/UID/permission checks; narrow typed operations; disconnect on Binder death |
| Agent/model error | Tool call uses wrong path or destructive parameters | Schema validation, workspace root enforcement, dry-run, risk tier and confirmation |
| Cross-domain workflow | Android read grant is assumed to permit arbitrary Linux access | Explicit handoff, scoped URI stream/copy, audit and revocation |
| Resource exhaustion | Build/model/agent job consumes all RAM, CPU, storage or battery | Per-task quotas, deadlines, concurrency limits, thermal governor and cancellation |
| Update/source compromise | Malicious rootfs/model/runtime replaces trusted artifact | Signed metadata, digest pinning, staged activation and rollback |

## 5. Risk tiers

| Tier | Meaning | Default policy |
|---|---|---|
| R0 | Read-only access to explicitly selected workspace data or public metadata | May run within declared scope; audit metadata |
| R1 | Reversible writes inside a designated workspace | User-configurable approval; snapshot/diff where possible |
| R2 | Package install, rootfs mutation, broad build execution or service configuration | Explicit confirmation and bounded execution |
| R3 | Sensitive Android capability, credential/key use, package installation, privileged provider operation | Just-in-time confirmation, exact typed operation and audit |
| R4 | Destructive data removal, public network exposure, external publication, irreversible migration or high-impact external side effect | Explicit per-action confirmation; no autonomous execution |

Risk classification is assigned by the policy broker, not by the model or extension.

## 6. Mandatory controls

- Default-deny capability registry; every tool declares domain, schema, resources and side effects.
- Android and Workstation identities/scopes remain separate; no grant transfer.
- Read-only by default; writes confined to approved workspace paths.
- No unrestricted shell tool exposed to agents by default.
- No raw Binder handles, Shizuku shell strings or root shell handed to models.
- AccessibilityService is not an autonomous agent tool. Do not use it to let an AI agent initiate, plan or execute UI actions; prefer narrower public Android APIs. Any future non-assistive use requires policy review, prominent in-app disclosure and affirmative consent.
- User-selected SAF access only; no background shared-storage or SD-card scan.
- No secrets in prompts, command arguments, environment dumps, shell history, notifications or routine logs.
- Model/tool output is untrusted and must be escaped/validated before reuse.
- Tool calls have deadlines, cancellation, rate limits, output-size caps and CPU/memory/storage/network quotas.
- Local management endpoints authenticate callers even on loopback.
- Network listeners default off/loopback; LAN/public exposure requires separate approval.
- Rootfs, package, model, extension and update artifacts carry source, version, digest and licence.
- Third-party executable extensions stay disabled until sandbox isolation, capability handles, revocation and adversarial tests pass.
- Logs are structured and redacted; raw document/screen contents are not retained by default.
- Security-sensitive actions are auditable and the user can stop or revoke access.

## 7. Residual risks and limitations

- PRoot/ptrace userspace shares the Android app's host security identity and is not equivalent to a VM.
- Android/OEM lifecycle controls can terminate work; no persistence guarantee exists.
- Shizuku or root availability varies by device, OS version, user setup and provider health.
- GPU/NPU drivers and model operators may be unavailable or partially supported.
- Package scripts and compilers are inherently powerful within their execution scope.
- A compromised app process can access data already available to that app; sandbox design cannot replace secure coding and review.

## 8. M0 security exit checks

- [x] Trust boundaries and assets identified.
- [x] Agent/tool authority separation documented.
- [x] Cross-domain permission isolation documented.
- [x] R0–R4 policy baseline documented.
- [x] Package, model, rootfs and extension supply-chain controls documented.
- [ ] Android manifest/exported-component and permission review against an actual application.
- [ ] Prompt-injection and tool-abuse adversarial test suite.
- [ ] Local API authentication prototype and tests.
- [ ] Extension sandbox prototype and escape tests.
- [ ] Physical-device Shizuku/Accessibility/lifecycle qualification.

The checked items are documentation-only. They do not represent implementation or security certification.

## M2 security controls implemented (`2026-12-24`, awaiting CI & device review)

- Centralized `CommandPolicy` enforces absolute executable allow-list, workspace `cwd` confinement with symlink resolution, blocked privilege-escalation/external-bridge launchers (`su`, `sudo`, `shizuku`, `rish`, `termux-*`), and strict environment allow-list (strips `LD_PRELOAD` / `LD_LIBRARY_PATH` overrides).
- `LocalRootfsStore` enforces SHA-256 verification before extraction, zip-slip path rejection, entry-count & uncompressed-size zip-bomb caps, quota/free-space checks, staging in `files/workspace/ephemeral/`, and atomic rename.
- Native `libdroidnux_pty.so` uses `O_CLOEXEC` + `pipe2(O_CLOEXEC)` errno propagation, `TIOCGPGRP` foreground group signal routing, `-fvisibility=hidden`, `-Wall -Wextra -Werror`, and `-Wl,-z,max-page-size=16384` (no suid, no `INTERNET`, no ptrace bundled).
- Honest isolation reporting: `L0` processes run strictly as `APP_SANDBOX_ONLY`; future `L1` ptrace engines are explicitly documented as `PTRACE_USERSPACE_MEDIATED` (**not** a security boundary stronger than the Android app sandbox).
