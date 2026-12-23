# ADR-0012: Update, Migration, Signing and Rollback

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / security

## Context

DroidNux will eventually update its Android application, runtime components, rootfs images, packages, models and extension packs. These artifacts have different compatibility, signing, size and rollback properties. Interrupted updates must not corrupt user workspaces.

## Decision

Define separate update channels and manifests for the Android app and managed userspace assets. Verify artifact signatures or trusted digests, version compatibility and licence metadata before activation. Use staged download, integrity verification and atomic activation where feasible. Preserve the previous known-good version until health checks pass.

Database and workspace migrations must be versioned, backed up where appropriate and either reversible or explicitly marked irreversible with a preflight and user confirmation. Rollback must not silently downgrade user data or weaken trust metadata.

## Alternatives considered

- Replace active runtime files in place: rejected because interruption can corrupt the environment.
- Trust unverified update URLs: rejected due to supply-chain risk.
- Automatically downgrade data formats: rejected because rollback can lose or corrupt user data.

## Rationale

Staged activation and explicit migration policy improve recovery from interrupted or defective updates.

## Trade-offs

Keeping previous versions consumes storage. Some migrations may not support automatic rollback.

## Consequences

Define signing identity, update manifest, channel policy, compatibility matrix, atomic activation, health checks, migration snapshots, rollback restrictions and recovery UX.

## Acceptance criteria

- Update artifacts are verified before activation.
- Interrupted updates leave a recoverable known-good state.
- Database and workspace migrations have explicit version and recovery rules.
- Rollback behavior is tested for each supported artifact class.
- Signing-key rotation and revocation are documented.

## Evidence

- https://developer.android.com/studio/publish/app-signing
- https://theupdateframework.io/
- https://reproducible-builds.org/docs/



## Owner acceptance

- Accepted by repository owner on 2026-12-24.
- The documented architecture baseline and constraints are approved for implementation planning.
- Physical-device qualification, security testing, licensing review and release acceptance criteria remain mandatory.
