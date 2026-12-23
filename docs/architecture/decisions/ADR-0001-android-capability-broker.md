# ADR-0001: Android Capability Broker

- Date: 2026-12-24
- Status: accepted
- Type: android-app

## Context

DroidNux combines public Android APIs, special app access, optional Shizuku and possibly OEM providers. It must remain useful when privileged access is unavailable. A historical device audit identifies thedjchi/Shizuku as the fork used in September 2026, but the fork repository now states that maintenance is paused.

## Decision

Adopt a typed capability broker with provider adapters, per-operation permission checks, explicit consent, audit metadata, cancellation and safe fallback. Shizuku remains an optional adapter, not a core dependency. Public Android SDK APIs take precedence. Provider-specific behavior is isolated behind a versioned adapter and must be replaceable.

For Shizuku, validate Binder lifecycle, package/provider identity, server/API version, permission, UID (shell versus root), operation-specific authority, service death and reconnection. Do not rely on fork-specific watchdog or boot behavior.

AccessibilityService is not a general-purpose AI-agent control channel. DroidNux must not expose it as a tool through which an AI agent autonomously initiates, plans or executes actions. Prefer public Android APIs and narrower capabilities. Any future non-assistive AccessibilityService use requires a narrow documented purpose, Play Console declaration, prominent in-app disclosure and affirmative consent; the app must not misrepresent itself as an accessibility tool. The provider remains disabled unless a concrete use case passes policy review.

## Alternatives considered

- Direct Shizuku calls from features: rejected because privilege logic and failure handling become inconsistent.
- Unrestricted shell execution: rejected because it creates an overly broad agent and extension authority surface.
- Root-only design: rejected because root is not a core requirement and excludes ordinary devices.
- Mandatory fork dependency: rejected because the exact historical fork has paused maintenance and can be absent or incompatible.

## Rationale

Centralized policy supports capability discovery, identity checks, version-specific handling and fail-closed behavior while preserving ordinary-device operation.

## Trade-offs

More interfaces and testing are required. Some operations remain unavailable without Shizuku or root. A third-party fork may change, become unmaintained or diverge from upstream.

## Consequences

Define capability IDs, schemas, risk classes, permission states, provider health and device/API support metadata. Keep the provider adapter optional. Audit any alternate fork before adopting it.

## Evidence

- https://github.com/RikkaApps/Shizuku
- https://github.com/RikkaApps/Shizuku-API
- https://github.com/thedjchi/Shizuku
- https://github.com/thedjchi/Shizuku/releases/tag/v13.7.0-thedjchi
- Historical device audit: soobujmiah/adt/docs/ON_DEVICE_ADB_SHIZUKU_OPERATIONAL_DEPENDENCY.md
- https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- https://support.google.com/googleplay/android-developer/answer/10964491



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
