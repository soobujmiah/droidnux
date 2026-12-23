# ADR-0008: Package Registry, Signing and Installation Trust

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app / security

## Context

DroidNux may install packages into its app-owned Linux userspace and manage native tools, libraries, language runtimes and optional extensions. Package metadata, repository mirrors, scripts and archives are untrusted supply-chain inputs. Android APK installation is a separate user-mediated platform operation.

## Decision

Define a package-source abstraction with explicit repository identity, transport security, signing-key policy, metadata freshness, package digest, version, architecture, ABI, dependency graph, licence and provenance. Verify repository metadata and package integrity before installation. Pin or rotate trust roots through an explicit policy and record the origin of installed artifacts.

Keep Linux userspace package installation distinct from Android APK installation. Never silently convert a package request into an APK install or bypass Android's user/installer consent model. Support rollback only where package and filesystem semantics make it reliable.

## Alternatives considered

- Trust any HTTPS repository: rejected because transport security alone does not establish package authenticity.
- Download and execute package scripts without verification: rejected due to arbitrary code execution risk.
- Treat Linux packages and Android APKs as one package class: rejected because installation authorities and lifecycle differ.

## Rationale

Provenance and signature checks reduce tampering risk and make compatibility decisions inspectable.

## Trade-offs

Repository key management, metadata verification and dependency resolution increase implementation complexity. Some upstream repositories may not provide adequate signing metadata and must be unsupported or explicitly marked weaker.

## Consequences

Define repository onboarding, signing-key bootstrap/rotation/revocation, package manifest, dependency solver, install transaction, rollback, licence inventory and reproducible verification tests.

## Acceptance criteria

- Every installed artifact has source, version, architecture, digest and licence metadata.
- Signature and trust failures stop installation by default.
- Repository key changes and revocations are auditable.
- Package installation cannot escape its intended userspace/workspace boundary.
- Android APK operations remain user-mediated and use supported Android APIs.

## Evidence

- https://reproducible-builds.org/docs/
- https://theupdateframework.io/
- https://developer.android.com/reference/android/content/pm/PackageInstaller



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
