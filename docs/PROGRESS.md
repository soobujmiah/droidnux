# DroidNux Progress Tracker

Human-maintained live ledger of milestone, feature, audit, and build progress. Canonical IDs live in [`FEATURE_CATALOG.md`](FEATURE_CATALOG.md), step-by-step plans in [`ROADMAP.md`](ROADMAP.md), and build/device proof in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md).

## Overall State (`2026-12-25`)

- **`main` HEAD (merged baseline):** `9f9e6c0821be418cf6884d160a0aef01f883636f` (**PR #11 merged `2026-12-24T22:11:15Z`** — `0.5.0-m4`, `versionCode = 9`, CI `51676058302` `SUCCESS`; real-device Self-Test `st-d4809349`: `12 PASS / 1 WARN / 0 FAIL`).
- **Active branch:** `arena/134ed647-droidnux` (**`0.5.1-m4`, `versionCode = 10`**, preparing **PR #12** — multi-turn chat, `2K..1M` context/output caps clamped to `n_ctx_train`/RAM, Markdown code block cards + copy/selection, non-blocking top status pill, bottom-nav `Home` fix, clean composer + settings sheet, honest runtime matrix, Self-Test Step 3 PTY race fix, and archived `0.5.0-m4` evidence).
- **Canonical feature counts ([`FEATURE_CATALOG.md`](FEATURE_CATALOG.md), 195 unique IDs, single table, 0 duplicates):**
  - **`VERIFIED`: `38`** (11 M1 + 7 M2 + 7 M3 + **13 M4**, promoting **`AI-09`** on `0.5.0-m4` `9f9e6c0821be` / `st-d4809349`; optional real SD 1.5 GGUF import re-test pending; scope: CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
  - **`IN_PROGRESS`: `2`** (`AND-06`, `QUAL-01` — API 36 covered; API 29–35 hardware matrix still open)
  - **`IMPLEMENTED_UNVERIFIED`: `4`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`)
  - **`NOT_STARTED`: `151`** (planned across `M4.x` – `M8`, incl. `M6.5`)
- **Reference device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`) · Android 16 (API 36), `arm64-v8a` only · Adreno 825 (Vulkan `1.3.284`).

## Milestone Tracker

| Milestone | Status | Latest Evidence | Exit Gate |
|---|---|---|---|
| **M0 — Product & architecture baseline** | **COMPLETE** | 13 accepted ADRs, threat model, research register, `SYNC_NOT_REQUIRED` decision | Closed `2026-12-24` |
| **M1 — Native platform foundation** | **COMPLETE** (API 36) | PR #2 `d8a17d1` / CI `51451434249`; `11/11 VERIFIED` on `25053RT47C` | Owner accepted `2026-12-24`; API 29–35 open under `QUAL-01` |
| **M2 — Independent execution & terminal** | **COMPLETE** (L0 Bionic) | PR #3 `e19cf6a` + `0.4.1-m4` CI `51640774732` (`TERM-01a..e` 5/5 PASS); `7/7 VERIFIED` (`LNX-01` = store/contract scope) | L1 distro spike (`ADR-0002`) scheduled in M6 |
| **M3 — Hardware runtime platform** | **7/8 `VERIFIED`** | PR #5 `15fdfd2` / CI `51550642406` + `0.4.1-m4` CI `51640774732` (`GPU-02` synthetic fallback drill PASS) | `NPU-01`/`02` require QNN/LiteRT SDK decision |
| **M4 — Local AI, hygiene & self-test** | **IN_PROGRESS** | PR #9 `dde7d8f` (`0.4.2-m4` `AI-04` CPU `30.24–63.38 tok/s`) + PR #10 `bff76e2` (`0.4.3-m4` `AI-05` `dim=896` neural embeddings, `52.13 tok/s`) + **`0.5.0-m4` (PR #11)** | Owner runs `0.5.0-m4` 13-step Self-Test + verifies `AI-09` & `Stop` cancel; disposition `AI-06..08` |
| **M4.x — Media & GPU compute runtimes** | `NOT_STARTED` | Design in [`HARDWARE_INTELLIGENCE_MATRIX.md`](hardware/HARDWARE_INTELLIGENCE_MATRIX.md) & [`AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md) | `GPU-03/04`, `whisper.cpp v1.9.6`, `sd.cpp` CPU |
| **M5 — Automation, services & sensor rules** | `NOT_STARTED` | — | SQLite+FTS5, typed FGS, cron scheduler, sensors |
| **M6 — Linux distros, dev workspace & packages** | `NOT_STARTED` | [`M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md`](research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md) | `ADR-0002` device spike → multi-distro L1 |
| **M6.5 — Graphical desktop, floating UI & GUI automation** | `NOT_STARTED` | [`LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md) | Requires M6 L1 + ADR for `SYSTEM_ALERT_WINDOW` |
| **M7 — Online mode, hub, providers & hosting** | `NOT_STARTED` | — | Requires `NET-01` ADR flavor split |
| **M8 — Production hardening & release** | `NOT_STARTED` | — | API 29–36 matrix, thermal soak, signed RC |

## Audit Findings Status (`AUD-01` – `AUD-10`)

Source: [`research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](research/FULL_REPOSITORY_AUDIT_2026-12-24.md).

| Audit ID | Severity | Finding | Status (`0.5.0-m4`, PR #11) |
|---|---|---|---|
| `AUD-01` | Medium | `AppContainer.kt` hardcoded `embeddings=LOCAL_HASH_128` | **FIXED IN CODE (pending CI + device)** — emits dynamic `LOCAL_HASH_128+LLAMA_CPP_NEURAL_{READY,AVAILABLE}` |
| `AUD-02` | Medium | Default `512 MiB` quota shared between `workspace/` and `models/` | **FIXED IN CODE (pending CI + device)** — separate `model_storage_quota_mb` (default `4096 MiB` / Auto) persisted in DataStore + UI picker |
| `AUD-03` | Medium | `GgufHeaderParser` only read 24-byte header (SD 1.5 GGUF hit `llama.cpp`) | **FIXED IN CODE (`AI-09`, pending CI + device)** — bounded 1 MiB GGUF v2/v3 KV parser (`general.architecture`, `general.name`, `GgufModelCategory`) + load guard |
| `AUD-04` | Low | `0.4.3-m4` mid-stream `Stop` cancel log not yet captured | **OPEN (device test)** — included in `0.5.0-m4` Self-Test step 10 |
| `AUD-05` | Low | `FEATURE_CATALOG.md` split across 6 tables + umbrella overlaps | **FIXED** — consolidated into **1 single canonical master table** (`195` unique IDs) with overlap map |
| `AUD-06` | Low | Stale `CapabilityModels.kt:247` `"placeholder"` comment & stale progress counts | **FIXED** — `CapabilityModels.kt` updated + all docs reconciled to `37/2/5/151` |
| `AUD-07` | Low | `SKB_KNOWLEDGE_SYNC.md` `NaN` typo, stale `PROJECT_CLASSIFICATION.yaml` & `operations/membership/droidnux.md` | **FIXED** — typo removed, API pins updated (`29`/`36`/`37.2`), membership doc reflects live CI pending owner reassessment |
| `AUD-08` | Medium | Missing `DEVICE_EVIDENCE_AND_TEST_REPORTS.md` & `DOCUMENTATION_MAP.md` | **FIXED** — both created and cross-linked across `README.md`, `AI_ASSISTANT.md`, `evidence/README.md` |
| `AUD-09` | High (open) | No production release signing secrets in CI | **OPEN (M8 / owner decision)** — CI uploads debug APK + unsigned R8 release APK |
| `AUD-10` | Medium (open) | API 29–35 physical-device coverage & `SM8735` QNN/LiteRT gap | **OPEN (`QUAL-01` / M4.x / M8)** |

## Ordered Next-Step Queue

1. **PR #11 (`0.5.0-m4`, code `9`)** — Push `arena/af9c6d40-droidnux`, verify `DroidNux CI` green, merge into `main`, deliver `main` `droidnux-debug-apk` link.
2. **Owner physical-device acceptance of `0.5.0-m4`** — Run Settings → **One-Click Full Self-Test** (export `.txt` + `.json`), verify `AI-09` (`qwen2.5` loads, `SD 1.5 Q8_0` blocked safely), verify mid-stream `Stop` cancel telemetry; archive verbatim under `docs/testing/evidence/0.5.0-m4-<date>/`.
3. **Close M4 hygiene (`AI-09` → `VERIFIED`)** and decide `AI-06` (OCR/VLM) disposition.
4. **Start M4.x vertical slices** (`GPU-03` persistent Vulkan pool → `whisper.cpp v1.9.6` isolated CMake → `stable-diffusion.cpp` CPU baseline → `GPU-04` opt-in `ggml-vulkan` + `GpuGuard`).
5. **Then M5** (`SQLite`+`FTS5`, service supervisor, cron scheduler, typed FGS, sensors) → **M6** (`ADR-0002` `zproot` vs `PRoot` spike + multi-distro L1).

## Status Vocabulary & Update Rules

- `NOT_STARTED` · `IN_PROGRESS` · `IMPLEMENTED_UNVERIFIED` · `VERIFIED` · `BLOCKED` · `DEFERRED` · `OUT_OF_SCOPE`.
- CI pass proves **buildability only** — never device acceptance.
- Always update docs in lockstep via [`DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md).
- Never hand-edit generated `.repo/` state while SKB membership remains `SYNC_NOT_REQUIRED`.
