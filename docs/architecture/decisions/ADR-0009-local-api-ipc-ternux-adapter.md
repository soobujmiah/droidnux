# ADR-0009: Local API, IPC Authentication and Optional Ternux Adapter

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / security

## Context

DroidNux components need authenticated communication between the Android UI, runtime supervisor, Linux userspace tools, agent broker and optional external integrations. Localhost is not automatically a trusted boundary: other apps may attempt to connect to local sockets or exposed ports.

## Decision

Use narrow, versioned IPC contracts for in-app components and authenticated local management APIs for any network-reachable endpoint. Prefer OS-mediated IPC and app-private Unix-domain sockets where supported. Bind network listeners to loopback by default. Require per-install credentials or cryptographic session authentication for management operations, with rotation and revocation.

Treat optional Ternux interoperability as a separately versioned adapter with explicit configuration, least-privilege scopes and independent failure handling. Core functionality must continue when the adapter is absent or disconnected.

## Alternatives considered

- Unauthenticated localhost HTTP: rejected because local apps can access reachable ports.
- One unrestricted shell/API endpoint: rejected because it collapses capability boundaries.
- Mandatory external-system integration: rejected because it violates standalone operation.

## Rationale

Narrow contracts and authentication prevent accidental privilege sharing and preserve replaceability.

## Trade-offs

Authentication and compatibility versioning add setup and maintenance overhead. Some older integrations may not be supported.

## Consequences

Define IPC identity, session lifecycle, API version negotiation, replay protection, request limits, audit events, loopback/LAN exposure controls and adapter conformance tests.

## Acceptance criteria

- Management APIs reject unauthenticated and unauthorized callers.
- Loopback is the default network bind scope.
- Each operation has a typed schema and declared authority.
- Adapter absence or failure does not impair core operation.
- Credentials are stored securely, rotated and excluded from logs.

## Evidence

- https://developer.android.com/develop/background-work/services/bound-services
- https://developer.android.com/privacy-and-security/security-best-practices
- https://owasp.org/www-project-api-security/



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
