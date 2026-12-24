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

## Current membership decision

The owner explicitly approved `SYNC_NOT_REQUIRED` on `2026-12-24` (M0 baseline). Live Android source, `DroidNux CI`, and physical-device test signals now exist (`0.1.0-m1` – `0.5.0-m4`); see [`operations/membership/droidnux.md`](operations/membership/droidnux.md) for the reassessment note. Do not auto-enrol or hand-edit `.repo/` state without explicit owner approval.
## Knowledge return

Durable, non-sensitive architecture findings and decisions may be returned to SKB only after checking the authenticated identity, actual write permission and the canonical Knowledge Return Protocol. Repository instructions do not grant credentials or authorization.
