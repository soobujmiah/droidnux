# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-cpu-llm-verified-neural-embeddings-in-progress
strategic_priority: null
maturity: M0–M3 + M4 CPU LLM (0.4.2-m4 / versionCode 7) merged on main (PR #9, dde7d8f4feb79d08818268c399b15410d772ff66); physical-device Schema v4 export archived at docs/testing/evidence/0.4.2-m4-2026-12-24/ (AI-04 CPU verified: 30.24–63.38 tok/s on qwen2.5-0.5b-instruct-q4_0.gguf, thermal NONE->NONE); 0.4.3-m4 (versionCode 8) in progress on arena/2e876a36-droidnux
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-24
evidence_level: PR #9 CI 51647112097 & 51648584630 PASS (core 59/59, app 24/24, lint 0E/26W, 10/10 .so 0x4000, zero INTERNET) + owner Xiaomi 25053RT47C Schema v4 export (manifest/capabilities/logs SHA-256 64/64 exact match)
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS)
  - GPU LLM offload (ggml-vulkan) deferred pending cached shaderc build decision (~25-35 MB/ABI + heavy compile)
  - AI-06 (OCR/VLM), AI-07 (Speech/whisper.cpp), AI-08 (Image/Multimodal), NPU-01/NPU-02 (QNN/LiteRT SDK) remain unbundled/open
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; L3 Linux GUI (LNX-07) NOT_STARTED under M6.5
next_gate: Verify 0.4.3-m4 (llama.cpp neural embeddings + Stop cancel telemetry + Max Tokens 512) CI APK & owner device test; then decide next track (whisper.cpp AI-07, M5 automation, or M6 ADR-0002 Linux distro spike)
```

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, 132 IDs)

- **`VERIFIED`: 37** (11 M1 + 7 M2 + 7 M3 + 12 M4: `AI-01`–`03`, `AI-04` [CPU `llama.cpp v1.2.0`], `AI-05` [lexical hash baseline], `AGT-01`–`03`, `AGT-05`–`07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 2** (`AND-06`, `QUAL-01`)
- **`IMPLEMENTED_UNVERIFIED`: 4** (`NPU-01`, `AI-06`, `AI-07`, `AI-08` — honest unbundled adapters)
- **`NOT_STARTED`: 89** (`NPU-02`, `AGT-04`, `LNX-03`–`09`, M5–M8)

## Archived Physical-Device Evidence

- [`docs/testing/evidence/0.4.2-m4-2026-12-24/`](docs/testing/evidence/0.4.2-m4-2026-12-24/) — exact verbatim `manifest.json`, `capabilities.json`, `logs.jsonl` (64/64 SHA-256 matched) + pasted `summary.txt` + `checksums.sha256`
- Index: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Reports: [M4 AI Platform](docs/testing/M4_AI_PLATFORM_QUALIFICATION_REPORT.md) · [M3 Hardware](docs/testing/M3_HARDWARE_QUALIFICATION_REPORT.md) · [M2 Checklist](docs/testing/M2_OWNER_ACCEPTANCE_CHECKLIST.md) · [M1 Checklist](docs/testing/M1_OWNER_ACCEPTANCE_CHECKLIST.md)
