# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-docs-audit-and-expansion-complete
strategic_priority: null
maturity: M0–M3 + M4 CPU LLM (0.4.2-m4, PR #9 dde7d8f) merged on main; 0.4.3-m4 (versionCode 8, PR #10 1f77bdf) verified on CI (51660440962 & 51662160979) and device-tested (dim=896 neural embeddings, 52.13 tok/s, SD 1.5 GGUF rejection, 512 MiB quota finding); 2026-12-24 full documentation-only repository audit & 63-feature roadmap expansion completed (ZERO source/CI edits)
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: PR #10 CI 51660440962 & 51662160979 PASS + owner Xiaomi 25053RT47C Schema v4 exports archived under docs/testing/evidence/0.4.2-m4-2026-12-24/ & 0.4.3-m4-2026-12-24/ (manifest/capabilities/logs SHA-256 64/64 exact match)
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS)
  - AUD-01 stale embeddings=LOCAL_HASH_128 string in AppContainer.kt:345 (queued for next code PR)
  - AUD-02 shared 512 MiB workspace/model default quota caused MODEL_QUOTA_EXCEEDED on 0.4.3-m4 (queued for next code PR)
  - AUD-03 GGUF KV architecture parser missing (AI-09) — SD 1.5 Q8_0 GGUF (kv=0) tried llama.cpp before safe failure
  - 0.4.3-m4 mid-stream Stop cancel log (Cancelled tokens=...) not yet exercised on device
  - GPU LLM/SD offload (ggml-vulkan / OpenCL) deferred pending shaderc build + Adreno CreateQGLCProgram crash guard (leehack#2)
  - SM8735 missing from published Google LiteRT Qualcomm supported SoC list (verify QAIRT QnnTypes.h enum before NPU-02)
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; L3 GUI/Floating/Automation (M6.5) & Online Mode INTERNET ADR flavor split (M7) remain NOT_STARTED
next_gate: Merge PR #10 when owner approves -> capture 0.4.3-m4 Stop cancel log -> implement focused M4 hygiene PR (AUD-01 + AUD-02 + AI-09) -> choose next track (stable-diffusion.cpp CPU AI-13, whisper.cpp v1.9.6 AI-07, M5 automation/SQLite/sensors, or M6 ADR-0002 Linux distro spike)
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **195 unique IDs**)

- **`VERIFIED`: 37** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01`–`03` [offline SAF scope], `AI-04` [CPU `llama.cpp v1.2.0`], `AI-05` [lexical 128-dim + `dim=896` neural embeddings on `0.4.3-m4`], `AGT-01`–`03`, `AGT-05`–`07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 2** (`AND-06`, `QUAL-01`)
- **`IMPLEMENTED_UNVERIFIED`: 4** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`)
- **`NOT_STARTED`: 152** (89 original + 63 expanded Hardware/SD/Linux/Desktop/Floating/Automation/Agent/Model/Network IDs added `2026-12-24` — **documentation completed, implementation NOT started**)

## Key Audit & Architecture Documents (`2026-12-24`)

- [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md) — traceable repository audit (`AUD-01`–`AUD-10`)
- [`docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md`](docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md) — `SM8735` CPU/GPU/NPU/DSP/ISP/Sensor catalogs, 16-column master matrix & unified architecture
- [`docs/architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](docs/architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md) — PRoot/`zproot`/chroot/AVF, desktop DE/transport/render split, Modes A/B/C, floating bubble & guest GUI automation
- [`docs/architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](docs/architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) — **Stable Diffusion CPU/GPU/NPU**, agent ecosystem, Hugging Face/ModelScope/Ollama hub, external providers & Offline/Online Mode

## Archived Physical-Device Evidence

- [`docs/testing/evidence/0.4.2-m4-2026-12-24/`](docs/testing/evidence/0.4.2-m4-2026-12-24/) (`AI-04` CPU `30.24–63.38 tok/s`)
- [`docs/testing/evidence/0.4.3-m4-2026-12-24/`](docs/testing/evidence/0.4.3-m4-2026-12-24/) (`AI-05` `dim=896` neural embeddings, `52.13 tok/s`, `MODEL_QUOTA_EXCEEDED`, `SD 1.5 Q8_0 GGUF` rejection)
- Index: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md) · [M4 Report](docs/testing/M4_AI_PLATFORM_QUALIFICATION_REPORT.md) · [M3 Report](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md)
