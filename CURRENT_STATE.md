# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-0.5.7-m4-llm-coherence
strategic_priority: GPU-05 answer quality — one Standard run on 0.5.7-m4 to let the coherence A/B decide whether the garbled answers come from the checkpoint or from ggml-vulkan on Adreno 825 (17.79 tok/s already measured)
main_head: 41c06ed9 # PR #19 merged 2026-12-25T13:30:08Z (0.5.5-m4 GPU-04 ggml-vulkan build, code 14)
active_branch: arena/c2858532-droidnux
candidate_version: 0.5.7-m4 (versionCode 16) — E6 fixes: GPU-vs-CPU LLM coherence A/B, honest stability_ok, capability-aware prompt, µs latency formatting
maturity: M0–M3 + M4 CPU LLM (0.5.4-m4, Schema v5 benchmark export device-confirmed by owner export E4) + M4 GPU LLM offload build/runtime (0.5.5-m4: `-DDROIDNUX_GPU_OFFLOAD=ON` ggml-vulkan + shaderc cross-build, `n_gpu_layers` JNI plumbing, `GpuOffloadPolicy` + crash latch + opt-in, CI `gpu-offload-apk` job; device GPU tok/s still pending)
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: 0.5.4-m4 CI 51767333873 PASS + post-merge 51773658739 PASS; owner export E4 (2026-12-25T11:54:39.350Z, code 13) proves Schema v5 `benchmarks` section (35 cases, omitted_case_count=0) — archived under docs/testing/evidence/0.5.3-m4-device-2026-12-25/; 0.5.5-m4 CI 51791009610 green on both jobs including the new GPU-offload-apk (backend verified inside the .so)
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (AUD-09, unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS; AUD-10)
  - 0.4.3-m4 mid-stream Stop cancel log (Cancelled tokens=...) not yet exercised on device (AUD-04; automated in 0.5.0-m4 Self-Test step 10)
  - GPU LLM offload build + runtime plumbing landed in 0.5.5-m4; on-device GPU tok/s/thermal acceptance (backend=GPU(...) row + latch drill) still pending — Adreno CreateQGLCProgram crash risk (leehack#2) mitigated by the crash latch only
  - GPU-enabled APK is a separate CI artifact (droidnux-gpu-debug-apk); the default debug/release APKs stay CPU-only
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

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **207 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 38** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01..03` offline SAF scope, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05` hash + `dim=896` neural, `AGT-01..03`, `AGT-05..07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 3** (`AND-06`, `QUAL-01`, `GPU-04` — build/runtime landed `0.5.5-m4`, device speed/thermal pending)
- **`IMPLEMENTED_UNVERIFIED`: 16** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, `BENCH-01..12`)
- **`NOT_STARTED`: 150** (planned across `M4.x` – `M8`, incl. `M6.5`)

## Authoritative Entry Points

- Documentation graph & update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Step-by-step blueprint: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Consolidated device evidence & test reports: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · Raw archives: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
