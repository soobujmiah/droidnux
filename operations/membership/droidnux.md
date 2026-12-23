# Membership decision — droidnux

- Repository: soobujmiah/droidnux
- Evaluated: 2026-12-24
- Evaluated by: agent on the owner's behalf
- Outcome: SYNC_NOT_REQUIRED
- Separation statement required: no
- Public projection permitted: not applicable
- Rationale: DroidNux is a legitimate engineering product repository, but its current repository state is a human-maintained product/architecture documentation baseline. It has no application source, authoritative build/test signal or generated repository state. Under the canonical SKB repository-membership standard, a repository with no mechanical build/test signal is recorded as SYNC_NOT_REQUIRED rather than registered merely for symmetry. This is not an exclusion or separation boundary. Reassess after M1 establishes an authoritative cloud build and deterministic test signal.
- Owner confirmation: explicitly approved by the repository owner on 2026-12-24 — SYNC_NOT_REQUIRED.

## Evidence

- Primary type: android-app; secondary type: ai-ml.
- Product manifest and classification are present.
- Android application source and build configuration are not present.
- GitHub Actions APK/build/test workflow is not yet implemented; no authoritative CI build/test signal exists.
- No .repo/project.yaml exists. Generated state must not be fabricated or hand-written.
- The owner has selected GitHub Actions/CI as the future build and APK delivery path. That planned workflow does not constitute a current build/test signal.

## Required handling

- Do not bootstrap SKB tooling in this repository.
- Do not create or hand-edit generated .repo state.
- Do not add a participation approval or register DroidNux in the SKB registry.
- Keep human-authored project documentation and evidence in this repository.
- Reassess membership after M1 introduces an actual build/test signal; do not auto-enrol.
