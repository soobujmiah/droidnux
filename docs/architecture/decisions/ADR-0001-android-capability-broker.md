# ADR-0001: Android Capability Broker

- **Date:** 2026-12-24
- **Status:** proposed
- **Type:** android-app

## Context

DroidNux combines public Android APIs, special app access, optional Shizuku and possibly OEM providers. It must remain useful when privileged access is unavailable.

## Decision

Propose a typed capability broker with provider adapters, per-operation permission checks, explicit consent, audit metadata, cancellation and safe fallback. Shizuku remains an optional adapter, not a core dependency.

## Alternatives considered

- Direct Shizuku calls from features: rejected because privilege logic and failure handling become inconsistent.
- Unrestricted shell execution: rejected because it creates an overly broad agent and extension authority surface.
- Root-only design: rejected because root is not a core requirement and excludes ordinary devices.

## Rationale

Centralized policy supports capability discovery, identity checks, version-specific handling and fail-closed behavior.

## Trade-offs

More interfaces and testing are required. Some operations remain unavailable without Shizuku or root.

## Consequences

Define capability IDs, schemas, risk classes, permission states, provider health and device/API support metadata. Audit the maintained Shizuku fork before selecting its API.

## Evidence

- https://github.com/RikkaApps/Shizuku
- https://github.com/RikkaApps/Shizuku-API
- https://developer.android.com/reference/android/accessibilityservice/AccessibilityService

Owner acceptance is required before implementation baselines are frozen.
