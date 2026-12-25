# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-0.5.9-m4-answer-quality
strategic_priority: GPU-07 + answer quality — E8 proved the failure was not GPU-only: the 0.5B checkpoint looped on both backends because sampling had no repetition penalty and the prompt (1636 tokens) was far beyond what a 630M model can follow. 0.5.9-m4 fixes sampling, prompt size, history depth and the throughput measurement, and moves typing into the terminal itself (Termux model).
main_head: 1e81d99 # PR #23 merged 2026-12-25 (0.5.8-m4 terminal/chat/GPU-parity, code 17)
active_branch: arena/a0347fe2-droidnux
candidate_version: 0.5.9-m4 (versionCode 18) — answer quality (repetition penalty, compact prompt + 512-token budget + short history for <1.5B models), decode-only tok/s, Termux-style inline typing (no composer), 1/2/3-line key rows, animated Ctx/Out header
maturity: M0–M3 + M4 CPU LLM (0.5.4-m4, Schema v5 benchmark export device-confirmed by owner export E4) + M4 GPU LLM offload build/runtime (0.5.5-m4 ggml-vulkan + shaderc) — GPU numerics on Adreno 825 still incorrect, tracked as GPU-07 and gated so it can no longer produce a garbage answer without a label
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-26
evidence_level: 0.5.8-m4 CI 51822616202 PASS + owner export E8 (code 17) archived under docs/testing/evidence/0.5.8-m4-device-2026-12-25/ — GPU and CPU both produced token salad on long prompts while the 27-token coherence probe stayed coherent; 0.5.9-m4 device evidence pending
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (AUD-09, unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS; AUD-10)
  - GPU numerics on Adreno 825 are wrong (GPU-07): 0.5.8-m4 ships the precision-safe experiment, but "GPU works" stays unproven until a run reports gpu_parity=MATCH and ai_llm_backend_coherence PASSED
  - GPU offload is limited to <1 GiB checkpoints at 3x GGUF + 1024 MB free RAM until that parity run passes; 1.5B-and-up on the GPU stays impossible by policy
  - GPU load still pays gpuWarmupMs≈11.2 s of shader compilation (GPU-07 / GPU-03)
  - SM8735 missing from published Google LiteRT Qualcomm supported SoC list (verify QAIRT QnnTypes.h enum before NPU-02)
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; M6.5 GUI/Floating & M7 Online Mode INTERNET ADR flavor split remain NOT_STARTED
  - A 16x throughput cliff was observed inside one E7 session (1.66 tok/s vs 26.40 tok/s); 0.5.8-m4 attributes failures through gpu_latch_history instead of guessing — re-measure with the new fields
next_gate: Push/CI/merge PR (0.5.8-m4) -> owner installs the GPU debug APK, runs ONE Standard suite on qwen2.5-0.5b with GPU offload on, and reports the single row ai_platform.gpu_parity plus ai_llm_backend_coherence -> if MATCH/PASSED, GPU offload is real and the <1 GiB limit can be raised; if DIVERGE, bisect the disabled knobs one per run
``````

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **207 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 38** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01..03` offline SAF scope, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05` hash + `dim=896` neural, `AGT-01..03`, `AGT-05..07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 4** (`AND-06`, `QUAL-01`, `GPU-04` — build/runtime + 17.27 tok/s landed `0.5.6-m4`/`0.5.7-m4`, `GPU-07` — Vulkan numerics parity; 0.5.8-m4 ships the precision-safe mode and `gpu_parity` verdict)
- **`IMPLEMENTED_UNVERIFIED`: 16** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, `BENCH-01..12`)
- **`NOT_STARTED`: 150** (planned across `M4.x` – `M8`, incl. `M6.5`)

## Authoritative Entry Points

- Documentation graph & update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Step-by-step blueprint: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Consolidated device evidence & test reports: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · Raw archives: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
