# ADR-0007: Workspace Filesystem, Storage and Backup

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / security

## Context

DroidNux must manage workspaces, Linux rootfs instances, source trees, models, caches, credentials and generated artifacts on Android devices with limited and variable storage. Shared storage and SD-card content must not be scanned implicitly. SAF grants may be temporary or revoked.

## Decision

Use app-private storage as the default authority for runtime state, rootfs metadata, databases, secrets and workspace data. Separate data classes into durable user data, reproducible environments, large model assets, caches and ephemeral build artifacts. Expose user-selected documents and directories only through explicit SAF grants or share intents. Record grant scope and handle revocation.

Define quota, free-space preflight, atomic-write, integrity-check, backup-exclusion and restore policies. Secrets remain in Android Keystore-backed storage where appropriate; large reproducible assets may be excluded from standard backup and re-imported with provenance checks.

## Alternatives considered

- Broad shared-storage scanning: rejected because it violates least privilege and exposes unrelated user data.
- Store all data in external/shared storage: rejected due to permission, availability and integrity variability.
- Back up every file indiscriminately: rejected because models, caches and build outputs can be large and reproducible.

## Rationale

Private-by-default storage provides predictable access control and supports offline operation. Explicit SAF handoff preserves user agency.

## Trade-offs

App-private storage is constrained by app lifecycle and device capacity. Backup and restore require clear handling of large assets, URI grants and secrets.

## Consequences

Implement storage-class inventory, quota manager, low-space handling, integrity manifests, atomic migration, backup policy and restore drills. Never imply that a SAF URI grant authorizes unrelated paths.

## Acceptance criteria

- No broad shared-storage or SD-card scan occurs without explicit authorization.
- User-selected URI access is scoped and revocation-safe.
- Low-storage conditions fail safely without corrupting workspace state.
- Backup/restore preserves required metadata and excludes configured reproducible or sensitive assets.
- Secret material is not written to ordinary logs or model context.

## Evidence

- https://developer.android.com/training/data-storage
- https://developer.android.com/training/data-storage/shared/documents-files
- https://developer.android.com/privacy-and-security/keystore



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
