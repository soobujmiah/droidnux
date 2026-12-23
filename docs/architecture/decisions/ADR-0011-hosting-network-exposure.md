# ADR-0011: Hosting, Network Exposure and Remote Access

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / security

## Context

DroidNux may host local development previews, APIs, SSH/SFTP and user-managed services. Android background limits, changing network interfaces, carrier NAT, Wi-Fi isolation and OEM battery policy affect availability. Public exposure creates material security risk.

## Decision

Keep all network services disabled until explicitly enabled. Default listeners to loopback. LAN or public exposure requires a separate user action, clear bind-address/port/peer visibility, authentication, TLS where applicable, resource limits and a visible stop control. Public exposure adapters such as tunnels or reverse proxies are optional and must be independently configured and revocable.

Hosting lifecycle must be supervised by Android-compliant service mechanisms and report when the OS suspends or terminates work. Never promise always-on hosting.

## Alternatives considered

- Bind all services to 0.0.0.0 by default: rejected due to unintended network exposure.
- Start public tunnels automatically: rejected because it creates external reachability without explicit consent.
- Promise permanent background availability: rejected because Android/OEM policies can stop processes.

## Rationale

Explicit exposure and lifecycle status minimize accidental attack surface while preserving developer utility.

## Trade-offs

Users must configure network access and may experience interruptions from Android or network conditions.

## Consequences

Implement service inventory, authentication, TLS, firewall/bind controls, port conflict handling, exposure confirmation, lifecycle diagnostics, abuse limits and remote-access revocation.

## Acceptance criteria

- Services are off by default and loopback-bound when enabled locally.
- LAN/public exposure requires explicit approval and authenticated access.
- The UI displays active listeners, bind address, port and service owner.
- Users can stop and revoke access.
- Lifecycle interruptions are reported honestly.

## Evidence

- https://developer.android.com/develop/background-work/services/fgs
- https://developer.android.com/privacy-and-security/security-best-practices
- https://owasp.org/www-project-api-security/



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
