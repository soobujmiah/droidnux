# SKB Knowledge Synchronization

DroidNux follows the owner's SKB repository standards for classification, architecture decisions, security/privacy and knowledge boundaries.

Expected classification: primary android-app; secondary ai-ml.

## Canonical SKB references

- standards/new-repository-standard.md
- standards/repository-membership.md
- standards/repository-types/android-app.md
- standards/repository-types/ai-ml.md
- standards/repository-documentation-model.md
- standards/repository-research-and-adr.md
- standards/repository-security-baseline.md
- governance/DETERMINISTIC_STATE_SYNC_POLICY.md
- governance/REPO_STATE_PROTOCOL.md
- governance/KNOWLEDGE_RETURN_PROTOCOL.md

Generated commit/build/test/version/sync state is tool-owned and must never be manually edited. Human-authored scope, rationale, roadmap and evidence interpretation remain maintained in this repository.

## Current membership assessment

The canonical SKB membership standard requires an explicit owner decision before any bootstrap or registry registration. DroidNux currently contains planning and architecture documentation only; it has no application source, configured build/test signal or generated repository state.

The proposed membership outcome is SYNC_NOT_REQUIRED for this planning-only stage. This is not an exclusion or separation boundary. Reassess when M1 provides a real authoritative build and deterministic test signal. Owner confirmation is pending in operations/membership/droidnux.md.

Until the owner confirms the membership outcome:
- do not bootstrap SKB tooling;
- do not create or hand-edit generated .repo state;
- do not add a participation approval or register DroidNux in the SKB registry;
- do not claim formal SKB membership or deterministic synchronization.

## Knowledge return

Durable, non-sensitive architecture findings and decisions may be returned to SKB only after checking the authenticated identity, actual write permission and the canonical Knowledge Return Protocol. Repository instructions do not grant credentials or authorization.
