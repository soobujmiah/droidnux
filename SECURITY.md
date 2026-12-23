# Security and Privacy Policy

## Security posture

DroidNux is an Android-native, local-first computing and automation platform. It executes native processes, Linux userspace workloads, models, agents, package scripts and optional privileged integrations. These are high-risk execution surfaces and are untrusted by default.

## Reporting

Report suspected vulnerabilities privately to the repository owner through GitHub private vulnerability reporting where enabled. Do not publish exploit details or personal data in public issues. Include affected version/commit, reproduction steps and impact.

## Trust boundaries

- Android app sandbox and SELinux are the default host boundary.
- Linux userspace is not assumed to provide isolation stronger than the Android app sandbox.
- Shizuku shell/root identity is an optional, separate privilege boundary.
- Accessibility, notification listener, overlay, VPN, media projection and usage access are sensitive user-granted capabilities.
- Models, prompts, repository files, package metadata, extensions and network responses are untrusted inputs.
- Localhost services are security-sensitive and require caller authentication for management operations.

## Mandatory controls

1. Least privilege and just-in-time permission requests.
2. Typed allow-listed tools; no unrestricted agent shell by default.
3. Explicit confirmation for destructive, privileged, external or public-network actions.
4. Authenticated local management API; loopback binding by default.
5. Secrets protected with Android Keystore where appropriate; never committed or logged.
6. Model, rootfs, package and extension provenance plus digest verification.
7. Atomic updates, rollback and recovery.
8. Log redaction and configurable retention.
9. Resource quotas and denial-of-service controls for processes and agents.
10. User-visible pause, stop, revoke and uninstall controls.
11. Dependency and licence review for vendored/forked components.
12. No silent privilege escalation, hidden data collection or security-boundary bypass.

## Sensitive capabilities

Shizuku, Accessibility, notification access, overlay, VPN, media projection, exact alarms and battery-optimization exemptions are optional and individually explained. The app remains useful when denied. Accessibility is limited to legitimate assistive/user-directed workflows and applicable distribution policy.

## Data handling

Local processing is default. Network transfer, remote inference, remote hosting and telemetry require disclosure and user control. Do not store raw screen contents, credentials, OTPs, private keys or full prompts in routine logs. SD-card and shared-storage access is deny-by-default and user-selected through Android document APIs.

## Agent safety

Agents cannot grant themselves capabilities, change their risk class, bypass confirmation or use one integration to gain authority over another. Tool calls are scoped, validated, logged and cancellable.

## Release security gate

Review exported components, deep links, WebView use, backup behavior, signing, update provenance, native code, package scripts, rootfs extraction, local server authentication, Shizuku operation surface and Accessibility data flows before release.
