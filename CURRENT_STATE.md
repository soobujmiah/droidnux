# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-0.5.0-m4-pr11-ready
strategic_priority: null
main_head: bff76e20f44a51c23f9f2f2e062094935860d0bf # PR #10 merged 2026-12-24T21:26:15Z (0.4.3-m4 code 8 + docs/evidence)
active_branch: arena/af9c6d40-droidnux
candidate_version: 0.5.0-m4 (versionCode 9, PR #11 pending CI & device test)
maturity: M0–M3 + M4 CPU LLM (0.4.2-m4, 30.24–63.38 tok/s) + M4 neural embeddings (0.4.3-m4, dim=896, 52.13 tok/s) merged on main; 0.5.0-m4 adds 5-tab UI polish, 13-step One-Click Self-Test (.txt/.json), AI-09 (AUD-02/03), AUD-01, AUD-06, and full docs overhaul (single 195-row catalog, consolidated evidence report, doc map)
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: PR #10 CI 51662160979 PASS + owner Xiaomi 25053RT47C Schema v4 exports archived under docs/testing/evidence/0.4.2-m4-2026-12-24/ & 0.4.3-m4-2026-12-24/ (manifest/capabilities/logs SHA-256 64/64 exact match); 0.5.0-m4 pending CI & device test
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (AUD-09, unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS; AUD-10)
  - 0.4.3-m4 mid-stream Stop cancel log (Cancelled tokens=...) not yet exercised on device (AUD-04; automated in 0.5.0-m4 Self-Test step 10)
  - GPU LLM/SD offload (ggml-vulkan / OpenCL) deferred pending shaderc build + Adreno CreateQGLCProgram crash guard (leehack#2)
  - SM8735 missing from published Google LiteRT Qualcomm supported SoC list (verify QAIRT QnnTypes.h enum before NPU-02)
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; M6.5 GUI/Floating & M7 Online Mode INTERNET ADR flavor split remain NOT_STARTED
resolved_in_0_5_0_m4_pending_ci_device:
  - AUD-01 AppContainer.kt dynamic embeddings mode (stops hardcoding bare LOCAL_HASH_128)
  - AUD-02 Separate model_storage_quota_mb (4096 MiB default / Auto) persisted in DataStore + UI picker
  - AUD-03 / AI-09 Bounded 1 MiB GGUF v2/v3 KV parser classifying LLM/Embedding/VLM_MMPROJ/DIFFUSION_SD + load guard
  - AUD-05 FEATURE_CATALOG.md deduplicated into 1 single canonical master table (195 unique IDs, 0 duplicates)
  - AUD-06 CapabilityModels.kt comment cleaned + progress counts reconciled (37/2/5/151)
  - AUD-07 SKB_KNOWLEDGE_SYNC.md NaN typo, PROJECT_CLASSIFICATION.yaml API pins & membership doc updated
  - AUD-08 DEVICE_EVIDENCE_AND_TEST_REPORTS.md & DOCUMENTATION_MAP.md created and cross-linked
next_gate: Push/CI/merge PR #11 (0.5.0-m4) -> owner runs One-Click 13-step Self-Test (.txt/.json) & verifies AI-09 + Stop cancel on Xiaomi 25053RT47C -> archive under docs/testing/evidence/0.5.0-m4-<date>/ -> proceed to M4.x (GPU-03, whisper.cpp v1.9.6, sd.cpp CPU) or M5
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **195 unique IDs, 1 master table**)

- **`VERIFIED`: 37** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01..03` offline SAF scope, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05` hash + `dim=896` neural, `AGT-01..03`, `AGT-05..07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 2** (`AND-06`, `QUAL-01`)
- **`IMPLEMENTED_UNVERIFIED`: 5** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, **`AI-09`** `0.5.0-m4` pending CI+device)
- **`NOT_STARTED`: 151** (planned across `M4.x` – `M8`, incl. `M6.5`)

## Authoritative Entry Points

- Documentation graph & update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Step-by-step blueprint: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Consolidated device evidence & test reports: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · Raw archives: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
