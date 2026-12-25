# Consolidated Device Evidence & Test Reports

**Single consolidated report** summarizing CI builds, artifact provenance, SHA-256 verification, and physical-device test outcomes across every DroidNux release — from `0.1.0-m1` through the pending `0.5.0-m4` candidate. Raw redacted exports live verbatim under [`evidence/`](evidence/README.md).

## Evidence Levels & Integrity Protocol

- **E0** Design/docs only · **E1** Static checks & host/unit tests · **E2** Emulator / Robolectric / Compose tests · **E3** Physical-device functional verification · **E4** Sustained stability / thermal soak & recovery · **E5** Release matrix across multiple APIs/SoCs.
- **CI artifact upload contract** (`.github/workflows/android-ci.yml`, `actions/upload-artifact@cf430e030ddbb5b0abf93d22962f4752f3646cd9 # v7.0.2`): `droidnux-debug-apk` (30 days), `droidnux-release-apk` (30 days, R8-checked **unsigned — not installable**), `droidnux-reports` (14 days).
- **Golden rule:** CI pass (`E1`/`E2`) proves buildability only. Physical-device claims (`E3`/`E4`) always cite exact build, commit, CI run, device, Android API, and SHA-256 digest.

## Master Build & Physical-Device Matrix

Primary reference device: **Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`)**, Snapdragon 8s Gen 4 / Adreno 825 (Vulkan `1.3.284`), Android 16 (API 36), `arm64-v8a` only, `11,233 MB` total RAM, OS page size `4096 B` (all native `.so` ELF `LOAD` segments verified `0x4000` / 16 KiB aligned in CI).

| Build (`versionCode`) | PR / Commit | CI Run | Debug APK Size / SHA-256 | Device Status | Key Evidence & Archive |
|---|---|---|---|---|---|
| `0.1.0-m1-debug` (`1`) | PR #2 `d8a17d1` (tested `5a7bcd2`) | [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) / [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) | `41,832,011 B` · `0e7e8d55…42e27` (`a1c0b7e`) | **M1 Owner-Accepted** (E3, API 36) | `manifest`/`capabilities` SHA-256 64/64 match vs screenshots; 8 clean logs, `18 ms`/`12 ms` integrity checks — [M1 checklist](M1_OWNER_ACCEPTANCE_CHECKLIST.md) |
| `0.2.0-m2-debug` (`2`) | PR #3 `e19cf6a` (tested `7deef2c`) | [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) | See CI run artifact | **M2 Owner-Accepted (L0)** (E3, API 36) | Native `libdroidnux_pty.so` L0 Bionic PTY + `RootfsStore` contracts — [M2 checklist](M2_OWNER_ACCEPTANCE_CHECKLIST.md) |
| `0.2.x` (`3`) | PR #4 `046a50d` | See PR #4 CI | — | **M2.x Stabilization** | Compatibility, diagnostics & signing readiness — [M2.x report](M2X_COMPATIBILITY_AND_SIGNING_REPORT.md) |
| `0.3.0-m3-debug` (`4`) | PR #5 `15fdfd2` | [`51550642406`](https://github.com/soobujmiah/droidnux/actions/runs/51550642406) | `42,809,334 B` · `a6444538…14555` | **6/8 M3 Verified** (E3, API 36) | Vulkan `1.3.284` SPIR-V bit-exact, `CPU-01`, `HW-01..03`, `NPU-03` — [M3 report](M3_HARDWARE_QUALIFICATION_REPORT.md) |
| `0.4.1-m4-debug` (`6`) | PR #8 `7444b28` | [`51640774732`](https://github.com/soobujmiah/droidnux/actions/runs/51640774732) | See CI run artifact | **15/15 Checklist PASS** (E3, API 36) | `TERM-01a..e` 5/5 PASS + `exit` auto-close (`17 ms`), `GPU-02` 3× synthetic fallback drill — [M4 report](M4_AI_PLATFORM_QUALIFICATION_REPORT.md) |
| **`0.4.2-m4-debug` (`7`)** | PR #9 `dde7d8f` (tested `852398a`) | [`51648584630`](https://github.com/soobujmiah/droidnux/actions/runs/51648584630) | See CI run artifact | **`AI-04` CPU `VERIFIED`** (E3, API 36) | **`30.24–63.38 tok/s`** across 15 runs (`qwen2.5-0.5b-instruct-q4_0.gguf`), thermal `NONE→NONE` — [**`evidence/0.4.2-m4-2026-12-24/`**](evidence/0.4.2-m4-2026-12-24/) |
| **`0.4.3-m4-debug` (`8`)** | PR #10 **`bff76e2`** (tested `a7ca117`) | [`51662160979`](https://github.com/soobujmiah/droidnux/actions/runs/51662160979) | See CI run artifact | **`AI-05` `dim=896` `VERIFIED`** (E3, API 36) | **`dim=896` neural embeddings** (`851–882 ms`), `52.13 tok/s`, `MODEL_QUOTA_EXCEEDED` (`AUD-02`), `SD 1.5 Q8_0` rejected (`AUD-03`) — [**`evidence/0.4.3-m4-2026-12-24/`**](evidence/0.4.3-m4-2026-12-24/) |
| **`0.5.0-m4-debug` (`9`)** | `9f9e6c0821be` (PR #11) | `51676058302` (`12m5s`) | `ecb723aa…` | **PASS (12/1/0 Self-Test)** | `st-d4809349` (`5629ms`): `AUD-01/02/03/04/06` verified; `qwen2.5-1.5b` (`778ms` load, `7.96–22.54 tok/s`, `dim=1536`); Step 3 PTY `WARN` fixed in `0.5.1-m4` — [archive](evidence/0.5.0-m4-2026-12-25/README.md) |
| **`0.5.1-m4-debug` (`10`)** | PR #12 → `main` `833b09f` (tested `516acd6`) | [`51683132965`](https://github.com/soobujmiah/droidnux/actions/runs/51683132965) | `58,617,411 B` · `2f3583f9…ecfab` | **Owner-tested: no blocking issues** (E3, API 36) | `Errors=0`, `Logs=70`; Self-Test `st-c1ca782f` **`13/13 PASS`** (`1350 ms`); `93.51 MOps/s` / `167.15 MFLOP/s` / `401.50 MFLOP/s`; **defect found:** Bangla answers wrong → fixed in `0.5.2-m4` — [**`evidence/0.5.1-m4-2026-12-26/`**](evidence/0.5.1-m4-2026-12-26/README.md) |
| **`0.5.2-m4-debug` (`11`)** | PR #13 → `main` `55def55` (`870ecf3` docs) | [`51729481900`](https://github.com/soobujmiah/droidnux/actions/runs/51729481900) | artifact zip `21,331,324 B` · unsigned release `8,104,457 B` | **Owner-tested: `13/13 PASS`** (E3, API 36) | Self-Test `st-9af48da8` (`2200 ms`): GPU `CORRECT_EXECUTION` (`15611 µs`), NPU `UNAVAILABLE`, `internet/overlay/accessibility=false`; M3 step 7 now routes `vec_transform_i32_4096` to `gpu-vulkan-spirv` (`0.75 MOps/s`, `10.97 ms` med — dispatch-bound) vs `cpu-baseline` `177.92 MFLOP/s` / `465.34 MFLOP/s` — [**`evidence/0.5.2-m4-2026-12-26/`**](evidence/0.5.2-m4-2026-12-26/README.md) |
| **`0.5.2-m4` diagnostic export** (build `4d4e962`, run `51742743771`) | PR #14 → `main` `4d4e962` | [`51742743771`](https://github.com/soobujmiah/droidnux/actions/runs/51742743771) | — | **Owner export analysed (E3, API 36)** | Export `2026-12-25T08:25:07.862Z`: extended suite **24 verified / 4 failed / 1 unsupported / 1 unavailable / 1 not tested** (Standard `66,428 ms`, Quick `5,875 ms`); 5 real generations `1.04–2.80 tok/s` (`language=ENGLISH` only → Bangla unverified); checklist `pass=0 pending=16`; **root cause of the 4 failures = element count used as workgroup count (`LocalSize = 1`), so every size above 65535 elements was rejected as "limits insufficient" and fell back to the CPU** → fixed in `0.5.3-m4` — [**`evidence/0.5.3-m4-2026-12-23/`**](evidence/0.5.3-m4-2026-12-23/README.md) |
| **`0.5.3-m4-debug` (`12`)** | PR #15 → `main` `088cc2e` | [`51756441388`](https://github.com/soobujmiah/droidnux/actions/runs/51756441388) (post-merge [`51758382598`](https://github.com/soobujmiah/droidnux/actions/runs/51758382598)) | debug APK `21,341,185 B` (artifact `17839265021`) · unsigned release `8,108,109 B` | **CI green (device test pending)** | Khronos `spirv-val` PASS, host C11 incl. new `test_vk_dispatch`, unit tests `core 117 / app 24` 0 failures, Lint errors 0; fixes the GPU dispatch grid (`LocalSize 64`, `ceil(n/64)`) and adds `gpu_supported_vector_cap` + `ai_answer_language_bangla` rows — [**`evidence/0.5.3-m4-2026-12-23/`**](evidence/0.5.3-m4-2026-12-23/README.md) |
| **`0.5.3-m4-debug` (`12`) — owner device test** | PR #15 → `main` `088cc2e` (tested build `da7b73f`, run `51762893985`) | [`51762893985`](https://github.com/soobujmiah/droidnux/actions/runs/51762893985) | debug APK `21,341,185 B` | **Owner-tested: GPU rows no longer fail** (E3, API 36) | Export `2026-12-25T10:00:04.916Z`: extended suite **29 verified / 0 failed / 1 unsupported / 1 unavailable / 1 not tested** (`39` cases, `69,195 ms`, Standard) vs `24/4/1/1/1` on `4d4e962`; Self-Test `st-d130a7fa` 13/13 (`1707 ms`); 20 `VERIFY_COMPUTE` GPU events, zero fallbacks; `gpu_gemm_fp32_unsupported` now logs its reason; **export still lacked per-case rows → fixed in `0.5.4-m4`** — [**`evidence/0.5.3-m4-device-2026-12-25/`**](evidence/0.5.3-m4-device-2026-12-25/README.md) |
| **`0.5.4-m4-debug` (`13`)** | PR #17 → `main` `20f5eb6` | [`51767333873`](https://github.com/soobujmiah/droidnux/actions/runs/51767333873) (post-merge [`51769263098`](https://github.com/soobujmiah/droidnux/actions/runs/51769263098)) | debug APK `21,356,014 B` (artifact `17843000847`) · unsigned release `8,114,651 B` | **CI green (device test pending)** | Schema **v5** export with per-case benchmark rows + reasons; unit tests `core 123 / app 24` 0 failures, `spirv-val` PASS, Lint errors 0 — [**`evidence/0.5.3-m4-device-2026-12-25/`**](evidence/0.5.3-m4-device-2026-12-25/README.md) |
| **`0.5.4-m4-debug` (`13`) — owner device test (E4)** | build `cf10a81`, run `51773658739` | [`51773658739`](https://github.com/soobujmiah/droidnux/actions/runs/51773658739) | debug APK `21,356,014 B` | **Owner-tested: Schema v5 export works (API 36)** | Export `2026-12-25T11:54:39.350Z`: `benchmarks` section present with **35 per-case rows**, `omitted_case_count=0`, reasons on every non-verified row, `gpu_supported_vector_cap = 1048576 ints` PASSED, `gpu_dispatch_overhead_ms` ≈ 19.2 ms/dispatch (host-side instance/pipeline creation dominates), `errors=0`. Suite **cancelled** after 43,025 iterations at 26,349 ms of a 60 s preset, so `ai_llm_tokens_per_second` + `ai_answer_language_bangla` are `NOT_TESTED` — the GGUF was imported 38 s *after* the suite (load `elapsed=921 ms`, 9 tok @ 2.45 tok/s CPU, embeddings `dim=128`/`dim=896` OK). GPU-04 gap confirmed: Models tab reports `ggml-vulkan NOT BUNDLED` (CPU-only `.so`) → **`0.5.5-m4` builds the backend** — [**`evidence/0.5.3-m4-device-2026-12-25/`**](evidence/0.5.3-m4-device-2026-12-25/README.md) |
| **`0.5.5-m4-debug` (`14`) — owner GPU run (E5)** | build `47a45f8`, run `51793901756` | [`51793901756`](https://github.com/soobujmiah/droidnux/actions/runs/51793901756) | GPU debug APK `23,271,918 B` (artifact `17851027647`) | **Owner-tested: llama.cpp ran on the GPU for the first time (API 36)** | Export `2026-12-25T14:16:59.011Z` (34 logs, `errors=[]`, `benchmarks=null`): `backend=GPU(vulkan,gpuLayers=99)` for `qwen2.5-0.5b` (685 ms) **and** `llama-3.2-3b` (2908 ms); process restarted 23 s after the 3B load and the crash latch then blocked offload until the owner reset it; first GPU embedding call `14,353 ms` vs `1,524 ms` CPU. Root causes → `0.5.6-m4`: RAM gate (`2 × GGUF + 1024 MB`), load-time Vulkan smoke decode + `gpuWarmupMs`, `READY_GPU_LOADED` + `llm_backend`/`gpu_latch_state` fields, checklist machine-evidence auto-pass. No GPU tok/s yet (suite not run) — [**`evidence/0.5.5-m4-device-2026-12-25/`**](evidence/0.5.5-m4-device-2026-12-25/README.md) |
| **`0.5.6-m4-debug` (`15`) — owner Standard suite (E6)** | build `6b17958`, run `51800579806` | [`51800579806`](https://github.com/soobujmiah/droidnux/actions/runs/51800579806) | GPU debug APK (arm64) | **GPU LLM rows measured: 17.79 tok/s, 724 ms TTFT** | Export `2026-12-25T15:29:15.775Z` (`cases=39`, `durationMs=86591`, `errors=0`): `ai_llm_tokens_per_second` **17.79 tok/s** `backend=llama.cpp-vulkan` vs CPU baseline **2.45 tok/s** (7.3×), `ai_llm_ttft_ms` 724 ms, `gpuWarmupMs=11344`, `READY_GPU_LOADED`, checklist `pass=7 (auto=7)`. `ai_answer_language_bangla` **FAILED** (garbled 96 tokens at greedy) and `stability_ok=false` was mis-derived → `0.5.7-m4` adds the GPU-vs-CPU coherence A/B, honest stability flag, capability-aware prompt, µs latency formatting and a two-source benchmark summary — [**`evidence/0.5.6-m4-device-2026-12-25/`**](evidence/0.5.6-m4-device-2026-12-25/README.md) |

> **Historical note:** Earlier `0.1.0-m1`–`0.4.1-m4` owner submissions were shared as screenshots/uploads and recorded as SHA-256 digests in the linked milestone reports. From **`0.4.2-m4` onward**, every redacted export is archived verbatim under `docs/testing/evidence/<version>-<date>/`.

## Verbatim Archive Checksum Verification

### `0.4.2-m4-debug` — [`evidence/0.4.2-m4-2026-12-24/`](evidence/0.4.2-m4-2026-12-24/) (`2026-12-24T20:11:21.501Z`, Schema v4)

| File | Original Export SHA-256 | Archived Match |
|---|---|---|
| `manifest.json` | `888fe5288a850d2e5a488afd5ca7208b8869c42cc553064c216d8e47c4c027b9` | Exact 64/64 match |
| `capabilities.json` | `5dfe475aa59135d75c2b7369294a39fdf17b35648b2fef708cda85aa12bd21a2` | Exact 64/64 match |
| `logs.jsonl` | `bdc00474bb8ac56004fbffaf6152ac5c998e94ffa447fc6663c6d8867e9a50ea` | Exact 64/64 match |
| `summary.txt` | `552b30cf89c6ab1f07a038bb81bc433cce8bedb8c94992f6a0b92ce6a00391c2` | Pasted summary + checklist (`be63b6f6…138c`; differs from standalone ZIP bytes) |

### `0.4.3-m4-debug` — [`evidence/0.4.3-m4-2026-12-24/`](evidence/0.4.3-m4-2026-12-24/) (`2026-12-24T20:50:55.852Z`, Schema v4)

| File | Original Export SHA-256 | Archived Match |
|---|---|---|
| `manifest.json` | `6e89130cdeadf86a44ac60cc022dce14d8a532fb1148ef746e129896727713b9` | Exact 64/64 match |
| `capabilities.json` | `54427a707c7ecbc697cccc91f0c3c0e4916059d0718eed918de131b78e5df354` | Exact 64/64 match |
| `logs.jsonl` | `53a8507272a42ab87b31bf5c6573f4957757e60d3a2bdcf121996fff467c534d` | Exact 64/64 match (48 entries, 31 audit events) |
| `summary.txt` | `05c3c8f3341b971cbe559a5c1430d3b0f251db38403fad63209bcd49a8b2a826` | Pasted summary + checklist (`ba35e260…346d`; differs from standalone ZIP bytes) |

### `0.3.0-m3-debug` (`2026-12-24T09:20:56.435Z`, Schema v3 — digests only, see [M3 report](M3_HARDWARE_QUALIFICATION_REPORT.md))

- `manifest-4.json`: `fcd4089d50d1e613fd608ea6e122ad183e09156182278accba2a8afce95511c6` (64/64 match)
- `capabilities-4.json`: `2cf5863b43983ab3d55ab860a007adda1e655d1fe50ae0d17463bf4e7d5e4a3b` (64/64 match)
- `logs.jsonl`: `853e8fc1e49c16a375f2d64da7d13754c18cc53acf816e5a98c86d3a167b9c8c` (64/64 match)
- `summary-3.txt`: `656bf834da93f150d64fec9d3cc85c8d6e44fb8c8ff88a70ce9f934cc03904f0` (64/64 match)

## Key Verified Capabilities vs Honest Open Gaps

### Verified (Xiaomi `25053RT47C`, Android 16 / API 36, debug APK)
- **Native Shell & Security:** Zero `INTERNET`, zero `AccessibilityService`, zero `SYSTEM_ALERT_WINDOW`, zero broad storage permissions; EN/BN localization; DataStore persistence; WorkManager integrity checks (`6 dirs, 5 files`).
- **Terminal PTY (L0):** `libdroidnux_pty.so` `/system/bin/sh`, multi-tab, live IME + Bangla, `Ctrl+C`/Tab/Arrows, `exit` auto-close (`17 ms`), bounded `waitpid` reap.
- **Hardware Runtime:** `libdroidnux_runtime.so` CPU kernels (`112–181 MFLOP/s` dot, `402–473 MFLOP/s` GEMM), Vulkan `1.3.284` SPIR-V `vec_transform_i32` bit-exact (`0.68 MOps/s`), `AUTO` routing, benchmarks (`stability=true, cancel=true, thermal=NONE->NONE`), 3× synthetic GPU→CPU fallback drill, safe NPU refusal (`nnapiExcluded=true`).
- **Local AI (CPU `llama.cpp v1.2.0`):** `qwen2.5-0.5b-instruct-q4_0.gguf` (`630M`, `403 MiB`) loads in `419–491 ms`, generates `30.24–63.38 tok/s` (16 total verified runs across `0.4.2`/`0.4.3`), thermal `NONE→NONE`; **`dim=896` L2-normalized neural embeddings** (`851–882 ms`, `topScore=0.452`) + 128-dim lexical hash rerank; 5/5 `AgentPolicyBroker` security evaluations (`ALLOWED`, `2× REQUIRES_CONFIRMATION`, `BLOCKED_OFFLINE_POLICY`, `BLOCKED_PROMPT_INJECTION`).

### Honest Open Gaps (Not Yet Verified)
- **Mid-stream `Stop` cancel telemetry (`AUD-04`)** — `Cancelled tokens=...` not yet captured on device (automated in `0.5.0-m4` Self-Test step 10).
- **Separate model quota & GGUF KV parser (`AUD-02`/`AUD-03`/`AI-09`)** — implemented in `0.5.0-m4`, awaiting CI + device proof.
- **GPU LLM/SD offload (`ggml-vulkan`/OpenCL)** — requires `shaderc` + `GpuGuard` (`leehack#2`).
- **Stable Diffusion (`AI-13`/`AI-08`), Speech (`AI-07`), OCR/VLM (`AI-06`), NPU (`NPU-01`/`02`/`04`)** — unbundled / not started.
- **API 29–35 physical devices (`QUAL-01`, `AND-06`)** — zero physical runs below API 36 yet.
- **Production release signing (`AUD-09`)** — secrets intentionally absent from CI.

## Pending Checklist — `0.5.0-m4-debug` (`versionCode = 9`, PR #11)

Once CI finishes and `droidnux-debug-apk` is installed on `25053RT47C`, record results here and archive the exported bundle under `docs/testing/evidence/0.5.0-m4-<date>/`:

- [ ] **UI / 5-Tab Navigation:** `Home`, `Terminal`, `AI` (`Chat`/`Models`/`Search`), `Files`, `Settings` (EN + BN toggle).
- [ ] **One-Click 13-Step Self-Test (`Settings → Run Full Self-Test`):** Progress bar advances `1/13`→`13/13`; check `PASS`/`WARN`/`FAIL`/`SKIP` counts; inspect step breakdown; export **Plain Text (`.txt`)** AND **JSON (`.json`, `schema_version = 1`)** via Copy / Save / Share.
- [ ] **Separate Model Storage Quota (`AUD-02`):** Confirm default is `4096 MiB` (separate from `512 MiB` workspace quota) and picker updates + persists across app restart.
- [ ] **GGUF KV Arch Guard (`AUD-03` / `AI-09`):** Import `qwen2.5-0.5b-instruct-q4_0.gguf` (tagged `LLM`, loads cleanly) AND `stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf` (tagged `DIFFUSION`, load button disabled safely without crashing `llama.cpp`).
- [ ] **Dynamic Telemetry (`AUD-01`):** Export `capabilities.json` and confirm `workstation.local_ai_runtime.detail` shows `LOCAL_HASH_128+LLAMA_CPP_NEURAL_{READY,AVAILABLE}` (no stale bare `LOCAL_HASH_128` when `llama.cpp` is present).
- [ ] **Streaming Chat + Mid-Stream `Stop` Cancel (`AUD-04`):** Generate `Max Tokens 512` and tap `Stop` mid-stream; confirm `Cancelled` badge and `Cancelled tokens=...` log entry.
- [ ] **Zero Regression:** `manifest` permissions check remains strictly zero `INTERNET`, zero `SYSTEM_ALERT_WINDOW`, zero `AccessibilityService`.

## Related Detail Documents

- [`evidence/README.md`](evidence/README.md) · [`M1_OWNER_ACCEPTANCE_CHECKLIST.md`](M1_OWNER_ACCEPTANCE_CHECKLIST.md) · [`M2_OWNER_ACCEPTANCE_CHECKLIST.md`](M2_OWNER_ACCEPTANCE_CHECKLIST.md) · [`M2X_COMPATIBILITY_AND_SIGNING_REPORT.md`](M2X_COMPATIBILITY_AND_SIGNING_REPORT.md) · [`M3_HARDWARE_QUALIFICATION_REPORT.md`](M3_HARDWARE_QUALIFICATION_REPORT.md) · [`M4_AI_PLATFORM_QUALIFICATION_REPORT.md`](M4_AI_PLATFORM_QUALIFICATION_REPORT.md) · [`REAL_DEVICE_VALIDATION.md`](REAL_DEVICE_VALIDATION.md)
