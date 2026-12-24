# Membership decision — droidnux

- Repository: `soobujmiah/droidnux`
- Original M0 evaluation: `2026-12-24` (`SYNC_NOT_REQUIRED` — owner-approved while documentation-only)
- Status update: `2026-12-24` (post-PR #10 `bff76e2` / `0.5.0-m4` audit) — **live Android source & CI signal now exist; owner reassessment pending (do NOT auto-enrol)**
- Separation statement required: no
- Public projection permitted: not applicable

## Current Evidence (updated `2026-12-24`)

- Primary type: `android-app`; secondary type: `ai-ml`.
- Product manifest and classification are present (`PROJECT_CLASSIFICATION.yaml`: `minSdk = 29`, `targetSdk = 36`, `compileSdk = 37.2`).
- Native Android/Kotlin/Compose/C++/CMake application source IS now present (`:core`, `:app`, `libdroidnux_pty.so`, `libdroidnux_runtime.so`, `libdroidnux_llama.so`).
- Authoritative GitHub Actions CI (`DroidNux CI`, `.github/workflows/android-ci.yml`) IS live and passing through PR #10 (`bff76e2`, CI `51662160979`), publishing `droidnux-debug-apk`, `droidnux-release-apk`, and `droidnux-reports`.
- Physical-device Schema v4 evidence exists for Xiaomi `25053RT47C` (API 36) under `docs/testing/evidence/`.
- No `.repo/project.yaml` exists yet. Generated state must never be fabricated or hand-written.

## Required handling (until owner explicitly changes decision)

- Keep `SYNC_NOT_REQUIRED` recorded as the active owner-approved baseline until the owner explicitly requests SKB enrolment/bootstrap.
- Do not bootstrap SKB tooling or hand-edit generated `.repo/` state.
- Do not register DroidNux in any external SKB registry without explicit owner approval.
- Keep human-authored documentation and evidence synchronized using [`docs/DOCUMENTATION_MAP.md`](../../docs/DOCUMENTATION_MAP.md).
