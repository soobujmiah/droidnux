# Build, Release and Diagnostic Export Contract

- Project: DroidNux
- Delivery model: cloud/GitHub Actions-based builds with owner-run APK acceptance.
- Status: normative workflow specification. **Current baseline:** `main` @ `c935c5f` (PR #43 merged), `0.6.12-m5` (`versionCode = 31`); the 2026-12-29 master-audit implementation slice runs on `arena/2f0ca539-droidnux` (see [`research/MASTER_ENGINEERING_AUDIT_2026-12-29.md`](research/MASTER_ENGINEERING_AUDIT_2026-12-29.md)). Historical merged milestones (M1 PR #2 … PR #43) are recorded in [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md). `DroidNux CI` (`.github/workflows/android-ci.yml`) uploads `droidnux-debug-apk` (30d), `droidnux-release-apk` (30d, signed only when protected secrets are configured; otherwise unsigned R8 check), `droidnux-reports` (14d), and `droidnux-instrumentation-reports` (14d, emulator job), and verifies: host C11 PTY/CPU/SPIR-V/`vk_dispatch` tests; required Khronos `spirv-val` (GPU job); `:core`/`:app` unit + Robolectric tests (with Maven-429 retry hardening); Android Lint; instrumentation **execution** on an API 36 emulator (`instrumentation-emulator` job, added 2026-12-29, executed PASS run 52632684384 — emulator evidence only, never device qualification); a merged-APK permission denylist assertion (forbidden privileged permissions hard-fail; `INTERNET` exactly once, behind the in-app opt-in); pinned `ggml-org/llama.cpp` `v1.2.0+qcom` (`6530e17a`) offline build (`libdroidnux_llama.so`); `0x4000` (16 KiB) ELF `LOAD` alignment across ALL `.so` libs; Diagnostic **Schema v5** ZIP (`hardware_runtime` + `ai_platform` + `benchmarks`); and the One-Click **25-step** Self-Test report (§10, `schema_version = 1`, Plain Text `.txt` + JSON `.json`). See [`testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) for the consolidated build/device ledger.

## 1. Milestone delivery

Each milestone is delivered independently. The implementation scope, feature IDs, acceptance criteria and known limitations must be documented before its candidate build.

The canonical artifact is produced by GitHub Actions/CI from a recorded source commit. A release candidate must identify:
- repository and source commit SHA;
- workflow name, run ID and run URL;
- build variant and Android application ID;
- versionName and versionCode;
- artifact filename, byte size and SHA-256;
- build timestamp and toolchain versions.

Do not label a candidate as milestone-complete merely because CI succeeds. CI establishes reproducible build evidence; the owner’s runtime test report establishes the acceptance evidence.

## 2. Owner acceptance loop

1. Engineering implements the scoped milestone.
2. CI runs static checks, unit tests and build tasks applicable to the source state.
3. CI publishes the APK and a machine-readable build manifest with the metadata above.
4. Owner downloads the exact APK, verifies its identity/digest where practical, and installs/tests it.
5. Owner exports diagnostics from the APK and provides a test report with PASS/FAIL/BLOCKED/NOT RUN outcomes.
6. Engineering reproduces and triages failures, updates code/docs/tests, and generates a new CI artifact.
7. The milestone is closed only after all required acceptance cases pass or explicitly accepted limitations are recorded.

The owner controls installation, permissions and device interaction. No autonomous download, install, UI interaction, permission grant, reboot, service restart, data deletion or unrelated storage scan is implied by this contract.

## 3. In-app diagnostic export

Every APK must include a diagnostic export facility appropriate to the features implemented in that milestone. It should be reachable from a clear Diagnostics/Support area and initiated explicitly by the owner.

### Required baseline fields

- diagnostic schema version and export timestamp;
- app versionName/versionCode, build variant and application ID;
- source commit SHA and CI workflow/run identifier;
- Android API level, device model and ABI summary;
- feature/capability state relevant to the tested functionality;
- subsystem, provider, driver or runtime versions when applicable;
- structured error code, severity, operation state and safe reproduction context;
- bounded, sanitized app-owned logs relevant to the selected diagnostic window.

### Conditional fields

Include only when relevant and available:
- CPU/GPU/NPU backend selection and actual execution placement;
- model identifier and digest (never model content or user prompts by default);
- inference latency/throughput and measurement methodology;
- resource usage, thermal state and battery-impact measurements;
- terminal/PTY operation status, process exit code and workspace health;
- service/job lifecycle transitions and reason codes;
- network endpoint category and connection outcome, excluding credentials and sensitive payloads.

### Privacy and security requirements

- Export is opt-in and user-initiated; explain what will be included before generation.
- Provide a preview/summary and allow the owner to inspect the bundle before sharing.
- Never include passwords, API keys, OAuth tokens, cookies, private keys, session credentials or signing material.
- Do not include private messages, user prompts, document contents, model input/output, screenshots or clipboard contents by default.
- Do not scan or package unrelated files, shared storage, SD-card contents or arbitrary directories.
- Keep logs app-owned, bounded by size/time, and apply redaction before export.
- Prefer pseudonymous or coarse device details; omit serial numbers, Android IDs, phone numbers, account identifiers and precise location unless a future narrowly scoped feature has a separately approved need.
- Use a documented archive format and manifest; include per-file hashes for integrity.
- Do not silently upload diagnostics. Sharing or upload must be a separate explicit owner action.

## 4. Diagnostic manifest example

A future implementation may emit a JSON manifest with this shape (values are illustrative placeholders, not actual build evidence):

```json
{
  "schema_version": 1,
  "exported_at": "2026-01-01T00:00:00Z",
  "app": {
    "application_id": "replace.with.actual.application.id",
    "version_name": "0.1.0",
    "version_code": 1,
    "build_variant": "debug"
  },
  "build": {
    "source_commit": "<commit-sha>",
    "workflow": "<workflow-name>",
    "run_id": "<run-id>",
    "artifact_sha256": "<sha256>"
  },
  "device": {
    "android_api": 36,
    "model": "<coarse-model-name>",
    "abi": "arm64-v8a"
  },
  "diagnostics": {
    "feature_states": {},
    "subsystems": {},
    "errors": [],
    "log_files": []
  },
  "redactions_applied": []
}
```

The example is a schema sketch only. Production code must use actual values, validate the schema, and ensure the archive cannot contain secrets or out-of-scope user data.

## 5. Milestone acceptance report

The owner report should identify:
- milestone and test candidate;
- APK version, CI run, source commit and SHA-256;
- device model and Android API;
- test case, preconditions and steps;
- expected and observed behavior;
- PASS / FAIL / BLOCKED / NOT RUN;
- diagnostic export reference;
- relevant screenshots or reproduction notes, with sensitive content redacted;
- limitations and owner acceptance decision.

## 6. Build security and provenance

- Pin and record build toolchain versions.
- Use least-privilege GitHub Actions permissions and protected secrets.
- Never put signing keys, credentials or tokens in the APK, logs or diagnostic export.
- Separate debug/test signing from production signing; production signing material must remain in protected CI secrets or a dedicated signing service.
- Generate artifact checksums and retain source-to-artifact provenance.
- Avoid untrusted pull-request code paths receiving privileged secrets.
- Keep dependency and licence checks in CI as the project adds dependencies.

## 7. Completion semantics

- CI_PASS: build and configured CI checks passed.
- APK_READY: artifact and manifest are available to the owner.
- OWNER_TESTED: owner supplied a report for the exact artifact.
- ACCEPTED: all milestone acceptance criteria passed or explicitly accepted exceptions are recorded.
- MILESTONE_COMPLETE: ACCEPTED state has been reviewed and recorded in the progress ledger.

These states must not be conflated. Hardware/backend claims require evidence from the owner-tested APK and must name the exact device, Android version, runtime/provider and tested workload.

## 8. M1 Operational Implementation & Evidence Record (2026-12-23)

- **Workflow:** `.github/workflows/android-ci.yml` (`Android M1 CI`, pinned action SHAs, `contents: read`).
- **Verified code build:** Run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015), job `158988911534`, commit `a1c0b7e` (`arena/1205c954-droidnux`).
- **Status under Section 7:** `MILESTONE_COMPLETE` (scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK; accepted by owner `2026-12-24`).
  - Owner diagnostic export (`2026-12-24T05:30:10.499Z`, PR #2 run [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249)):
    - `manifest.json` SHA-256 `e02050c7f1006435191219afb4daea57602015b839e62f92248b3fe3ddb6cf28` (exact 64/64 match vs. `checksums.sha256` screenshot).
    - `capabilities.json` SHA-256 `aecb7bbbf0cb8614de5e309149ce166c9ee74c0d0de35f5e451e6d7880185443` (exact 64/64 match vs. `checksums.sha256` screenshot).
    - `logs.jsonl` screenshot: 8 clean entries (`bootstrap`, `WORKSPACE_INTEGRITY_CHECK` `~18 ms` & `~12 ms`, `Notification permission result granted=true`), zero errors/secrets.
  - Follow-up export UX item for M2+: offer optional `.txt` copies or a copyable summary alongside `.jsonl`/`.sha256` for uploaders that reject those extensions.
- **Application ID & Version:** `io.droidnux.app` (debug suffix `.debug`), `versionName = 0.1.0-m1` (`0.1.0-m1-debug`), `versionCode = 1`, `minSdk = 29`, `targetSdk = 36`, `compileSdk = 37.2`.
- **Artifacts produced:**
  - `droidnux-m1-debug.apk` (artifact `droidnux-m1-debug-apk`, debug-signed, installable for owner testing): `41,832,011` bytes, SHA-256 `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`.
  - `app-release-unsigned.apk` (artifact `droidnux-m1-release-apk`, R8 shrunk, unsigned — **not installable**, release signing secrets absent from CI by design): `3,900,934` bytes, SHA-256 `89c46612d8726121e6039874cb441a022aa1b6783bbff722782f85bb61d3bd3e`.
- **Merged permissions inspected via `aapt2` (debug APK):**
  - Declared directly by DroidNux: `android.permission.POST_NOTIFICATIONS` (optional API 33+ runtime permission).
  - Merged transitively by AndroidX `work-runtime:2.12.0`: `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` (M1 schedules no boot/periodic jobs and starts no foreground service).
  - Merged transitively by `androidx.core`: `io.droidnux.app.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature-level internal isolation).
- **Implemented diagnostic export:** `io.droidnux.core.diagnostics.DiagnosticBundleBuilder` + `io.droidnux.app.data.AndroidDiagnosticExporter` emit Schema v1 ZIP (`manifest.json`, `capabilities.json`, `logs.jsonl`, `checksums.sha256`) with `LogRedactor`, `DiagnosticSchemaValidator`, preview modal, SAF save, and scoped `FileProvider` share.
- **Note on docs-only commits:** Pushes to `arena/**` trigger fresh CI runs whose `BuildConfig` metadata matches that commit; always verify the SHA-256 and `build-manifest.json` bundled with the exact downloaded artifact.

## 9. M3 CI & Physical-Device Evidence Record (2026-12-24)

- **PR #5 merge (`main`):** `15fdfd28c9ded6bace02f96155b39635b7f75612` (`2026-12-24T08:58:46Z`), post-merge `Android M3 CI` [`51550642406`](https://github.com/soobujmiah/droidnux/actions/runs/51550642406) (`SUCCESS`: `:core` `42/42`, `:app` `22/22`, lint `0E/18W`, `8/8` `.so` `0x4000`, Khronos `spirv-val` PASS).
- **Post-merge `main` artifacts (`51550642406`, `0.3.0-m3-debug`, code `4`):**
  - `droidnux-m3-debug.apk`: artifact `17754805070`, `42,809,334` B, SHA-256 `a644453819613345d3c744519c1171a62928deb45efaefdeb89d0969dab14555`.
  - `app-release-unsigned.apk`: artifact `17753518700`, `4,300,650` B, SHA-256 `bb87a08a9ad1275a5c588b05b0c40b6d2a528cea6ba6afb19c37c3cafd7fbe52` (`unsigned-release-not-installable`).
- **Owner physical-device Schema v3 export (`2026-12-24T09:20:56.435Z`, Xiaomi `25053RT47C`, Android 16 / API 36, `arm64-v8a`):**
  - `manifest-4.json` == `fcd4089d50d1e613fd608ea6e122ad183e09156182278accba2a8afce95511c6` (64/64 match vs `droidnux-checksums.txt`)
  - `capabilities-4.json` == `2cf5863b43983ab3d55ab860a007adda1e655d1fe50ae0d17463bf4e7d5e4a3b` (64/64 match)
  - `droidnux-logs.txt` (`logs.jsonl`) == `853e8fc1e49c16a375f2d64da7d13754c18cc53acf816e5a98c86d3a167b9c8c` (64/64 match)
  - `summary-3.txt` == `656bf834da93f150d64fec9d3cc85c8d6e44fb8c8ff88a70ce9f934cc03904f0` (64/64 match)
- **Runtime OS page size vs ELF alignment:** Runtime `sysconf(_SC_PAGESIZE)` on `25053RT47C` is **`4096 B`** (labeled `osPageSize=4096B` in `summary.txt`); ELF `LOAD` segment alignment in CI `readelf -lW` is **`0x4000` (16 KiB)** across all `.so` libs (`libdroidnux_pty.so`, `libdroidnux_runtime.so`, `libdroidnux_llama.so` + transitive). These are distinct properties — a 4 KiB-page OS happily executes 16 KiB-aligned ELFs.

## 9.1 Diagnostic Schema v5 — `benchmarks` section (`0.5.4-m4`)

The export was Schema v4 from `0.4.x-m4` to `0.5.3-m4`. It carried only aggregate benchmark counts
(`verified=24 failed=4 ...`), so a failing or missing row could not be identified from the export: the
`0.5.3-m4` device run left a reader unable to tell which GPU size verified, whether the Bangla answer
case ran, or which case was `notTested`.

Schema v5 adds one top-level section. Nothing else changes; v4 files keep their meaning.

```json
"benchmarks": {
  "suite": "ExtendedBenchmarkSuite",
  "suite_schema_version": 1,
  "preset": "Standard (60 s sustained)",
  "ran_at": "2026-12-25T09:56:19Z",
  "duration_ms": 69195,
  "cases_total": 39,
  "verified_count": 29, "passed_count": 7, "failed_count": 0,
  "unsupported_count": 1, "unavailable_count": 1, "not_tested_count": 1,
  "cancelled": false,
  "thermal_before": "NONE", "thermal_after": "NONE",
  "stability_ok": true,
  "scoring_policy": "...no composite score...",
  "limitations": ["..."],
  "cases": [
    { "case_id": "gpu_int_vector_1048576_ops", "category": "GPU_COMPUTE", "status": "VERIFIED",
      "backend_id": "gpu-vulkan-spirv", "metric": "OPERATIONS_PER_SECOND", "value": 1234.5,
      "formatted_value": "1234.50 MOps/s", "median_ms": 1.7, "p95_ms": 1.9, "sample_count": 5,
      "correct": true, "verified_execution": true, "limitation": "..." }
  ],
  "omitted_case_count": 0
}
```

- Bound: at most 80 rows are exported (`DiagnosticBenchmarkMapping.MAX_EXPORTED_CASES`); the rest are
  counted in `omitted_case_count`.
- `summary.txt` renders `--- Benchmarks (extended suite) ---`, one `Suite:` line, then one line per
  case: `[STATUS] case_id (CATEGORY) backend=... metric=... value=... med=... p95=... n=...` plus
  `reason=...` for anything not `VERIFIED`/`PASSED` and `excerpt=...` for the Bangla answer case.
- `ai_platform` also carries four **optional** GPU-04 keys (absent in older `0.5.x` files, which stay
  valid): `llm_backend` (`CPU` / `GPU(vulkan,gpuLayers=99,warmupMs=…)` / `IDLE` / `UNBUNDLED`),
  `gpu_offload_bundled`, `gpu_latch_state` and `gpu_latch_reason`. `summary.txt` renders them as a
  `LlmBackend:` line, and `text_gen_backend_status` reports `READY_GPU_LOADED` when the loaded handle
  is running on ggml-vulkan (previously it said `READY_CPU_LOADED` even for a GPU-offloaded model).
- `ai_platform.llm_coherence` records the LLM output verdict: `OK`, `GPU_NUMERICS_SUSPECTED`
  (device backend produced non-word text while the CPU reference was coherent) or `MODEL_NONWORD`.
  The matching benchmark row is `ai_llm_backend_coherence`.
- `benchmarks.stability_ok` describes the **stability probes only** (`thermal_sustained_burst_ratio`
  and the three reliability cases). Before `0.5.7-m4` any `FAILED` row flipped it, so a Bangla answer
  quality failure was published as device instability; per-case failures stay in `failed_count` and
  in the `[FAILED]` rows.
- Latency rows print sub-millisecond values in µs (`0.4 µs`, not `0.000 ms`), and a latency row whose
  case loops N times states both the per-operation value and the total median.
- `hardware_runtime.benchmark_summary` names its source: `broker: …` for the micro-benchmark and
  `extended[<preset>]: …` for the active suite (with the LLM tok/s, coherence and Bangla verdicts
  when present).
- Checklist statuses now have two provenance classes: owner-recorded, and **machine-verified**
  (`Auto: …` suffix on the summary line, counted as `pass=N (auto=M)`). Manual-only checks
  (`TERM-01a..e`, keyboard/IME judgement) can never auto-pass, and a persisted owner status wins.
- `DiagnosticSchemaValidator` rejects a section whose status counts do not sum to `cases_total`, whose
  rows plus omitted count do not equal `cases_total`, that carries negative counts, or that has a blank
  preset/timestamp.

## 9.2 GPU LLM offload build & artifact (`0.5.5-m4`, `GPU-04`)

The default `droidnux-debug-apk` / `droidnux-release-apk` artifacts stay **CPU-only**. A second,
opt-in build compiles the `ggml-vulkan` backend into `libdroidnux_llama.so`:

```bash
./gradlew :app:assembleDebug -PdroidnuxGpuOffload=true   # or DROIDNUX_GPU_OFFLOAD=true
```

- Gradle passes `-DDROIDNUX_GPU_OFFLOAD=ON` to CMake (default `OFF`, so no existing artifact changes).
- CMake enables `GGML_VULKAN`, resolves the NDK sysroot via `app/src/main/cpp/cmake/FindVulkan.cmake`
  (`vulkan/vulkan.h` + `libvulkan.so` stub) and links `Vulkan::Vulkan` into `droidnux_llama`.
- ggml cross-compiles sha256-pinned `shaderc`/`glslang`/`SPIRV-Tools` and statically links them; shaders
  stay embedded as GLSL and are compiled to SPIR-V on first use (no host `glslc`, no extra `.so`).
- CI job **`gpu-offload-apk`** (push events only, `timeout-minutes: 90`) uploads
  `droidnux-gpu-debug-apk` = APK + `vulkan-backend.txt`, and fails unless the `.so` shows a
  `libvulkan.so` `DT_NEEDED` entry, at least two of the `ggml_vk_` / `ggml_vulkan` / `glslang` build
  markers, 16 KiB LOAD alignment, and **no** packaged `libvulkan.so`.
- Runtime remains opt-in: `AppSettings.aiGpuOffloadEnabled` (default false) + `GpuOffloadGuard` crash
  latch + `GpuOffloadPolicy` layer budget. Diagnostics report the truth in `ai_platform.llm_runtime`
  (`CPU-only build` / `ggml-vulkan built, no Vulkan device registered` / `ggml-vulkan available,
  offload=opt-in|off`) and every model load logs `backend=CPU` or `backend=GPU(vulkan,gpuLayers=N)`.
- Acceptance contract: [`architecture/GPU_LLM_VULKAN_OFFLOAD.md`](architecture/GPU_LLM_VULKAN_OFFLOAD.md) §4.

## 10. One-Click 39-Step Self-Test Report Contract (`schema_version = 1`; steps 1–13 added in `0.5.0-m4`, 20–24 added 2026-12-30 (PR #47), 25–38 added 2026-12-30 completeness expansion)

Report types live in `core/src/main/kotlin/io/droidnux/core/diagnostics/SelfTestSuite.kt`; the 39 steps run from `DroidNuxViewModel.runFullSelfTest()` (`Settings → Run Full Self-Test`). Non-destructive checks (never wipes user data, settings, or imported models). Step IDs below are the ids passed to `runStep(...)` in the ViewModel:

1. `workspace_rw` — Workspace & separate `models/` quota check (`AUD-02`)
2. `workmanager_state` — `WorkManager` integrity/scheduler state check
3. `pty_smoke` — L0 Bionic PTY shell smoke (`echo`/`exit`)
4. `cpu_kernels` — CPU native kernel verification
5. `gpu_vulkan` — Vulkan SPIR-V GPU compute dispatch
6. `broker_fallback` — Synthetic GPU→CPU fallback drill
7. `hw_benchmarks` — Compute benchmark & cancellation latency
8. `npu_safe_refusal` — NPU safe refusal (`nnapiExcluded=true`)
9. `gguf_parser` — GGUF v2/v3 KV parser self-check (`LLM` vs `DIFFUSION_SD` + bounds safety, `AUD-03`/`AI-09`)
10. `llm_gen_cancel` — Local LLM generation + mid-stream `Stop` cancel (skips honestly if no loadable LLM imported, `AUD-04`)
11. `embeddings_rerank` — Lexical + neural embedding check (skips neural if no LLM loaded)
12. `agent_policy_suite` — `AgentPolicyBroker` 5-case security suite (`R0`–`R4`, offline lock, prompt injection)
13. `manifest_audit` — Live merged-manifest permission audit: `SYSTEM_ALERT_WINDOW` / `BIND_ACCESSIBILITY_SERVICE` / `RECEIVE_BOOT_COMPLETED` / bare `FOREGROUND_SERVICE` are hard failures (the latter two are library-merged by WorkManager and trimmed at source via `tools:node="remove"`, F-SEC-05); `INTERNET` is declared exactly once in the manifest but every network path sits behind the in-app master opt-in (default OFF), and the step reports the current opt-in state. (The pre-E17 "zero INTERNET" wording is superseded.)
14. `terminal_keys_order` — Shortcut key-bar order/custom-button contract
15. `terminal_zoom` — Terminal pinch-zoom contract
16. `terminal_tabs_lock` — Terminal tab rename/reorder/lock/close-all contract
17. `gpu_backend_status` — GPU offload backend status (build-aware: CPU-only vs ggml-vulkan bundled)
18. `chat_answer_guard` — Chat answer-quality guard (language/coherence checks)
19. `log_redaction` — Log redaction rules (sentinel credentials must not survive retention/export)
20. `credential_envelope` — Production Keystore AES/GCM cipher, in-memory canary only: envelope round-trip, tamper rejection, plaintext-input rejection, and canary absent from the DataStore file at rest (`M1-SEC-06`/`SEC-01`; never writes the user's real credentials)
21. `diagnostic_export_canary` — Builds a synthetic diagnostic bundle + full agent report with sentinel credentials in log tag/message, capability title/detail/limitations, checklist note/hint/auto-evidence and audit fields; asserts no sentinel survives in any ZIP entry, the plain-text summary, or the report (`SEC-01`)
22. `workmanager_enqueue` — Enqueues the production unique workspace-integrity `OneTimeWork` and awaits this run's terminal state (120 s bound; constraint-blocked runs report `WARN`, never a silent pass)
23. `model_pin_verify` — Recomputes SHA-256 for installed files matching catalog `fileName` pins and compares with upstream `expectedSha256` (`SEC-04`); `SKIPPED` honestly when no pinned model is installed
24. `backup_exclusion` — Asserts the DataStore file (`datastore/droidnux_settings.preferences_pb`, settings + credential envelopes) lives outside the backup-allowlisted `workspace/metadata/` tree (`SEC-02`)
25. `capability_registry` — Capability registry non-empty and honestly labelled (required `NOT_IMPLEMENTED` descriptors warn; planned optional ones counted, never silent)
26. `audit_trail` — Synthetic probe event recorded via the production audit store and read back (`AGT-06`/`AND-07` surface)
27. `logstore_bounds` — Throwaway in-memory `BoundedLogStore`: entry cap, level filtering, fired redaction-rule tracking (nothing persisted)
28. `settings_persist` — Settings repository loads with sane quotas (values only; no key material)
29. `locale_theme` — Language/theme/dynamic-color/target-FPS settings in valid ranges (`targetFps=0` is the auto sentinel)
30. `remote_keyring` — Provider key-ring snapshot is fail-closed (`corrupt`/legacy-plaintext states warn; only entry counts and key lengths reported, never material) (`AI-16` surface)
31. `network_gate` — Master network opt-in state reported; OFF passes, owner-enabled ON warns for visibility (`NET-05` surface)
32. `remote_codecs` — Synthetic request-build/response-extract/stream-delta/model-list parse for all three provider shapes; pure parsing, no sockets (`AI-17` surface)
33. `prompt_policy` — Assistant prompt policy reported; `OPEN` passes, owner-chosen `GUARDED` warns
34. `rootfs_provenance` — Installed rootfs manifests carry well-formed SHA-256 + non-zero size metadata; `SKIPPED` when none installed (`SEC-07` surface)
35. `diagnostics_persist` — Persisted `app_logs.jsonl`/`qualification_checklist.json` parse cleanly when present; absent on fresh install warns
36. `model_store_catalog` — Model Store catalog non-empty, file names unique, at least one SHA-256 pin present (`AI-18` surface)
37. `llm_eval_battery` — Local LLM evaluation battery on the real chat path: English + Bangla factual/arithmetic/general cases with expected-answer checks, language-script adherence, `AnswerQualityGuard` on open-ended cases, and per-case decode tok/s; auto-loads the first loadable model when none is loaded (left loaded for step 38, unloaded by the restore block if the battery loaded it) (`AI-04`/`AI-17` surface; `SKIPPED` honestly with no loadable model; factual misses are model capability ⇒ `WARN`, generation/language-health failures ⇒ `FAIL`)
38. `extended_bench_quick` — Full extended benchmark suite (`BENCH-01..12`) in bounded quick preset (5-minute budget): incorrect failures `FAIL`, honest fallbacks `WARN`
39. `checklist_coverage` — Self-test coverage vs qualification checklist (`SelfTestCoverage`: every checklist definition mapped, every declared step run, no dangling ids)

Exports in **Plain Text (`.txt`)** and **JSON (`.json`, `schema_version = 1`)** via Copy, SAF Save, or `FileProvider` Share. All CI APK artifact names uploaded by `.github/workflows/android-ci.yml`:
- `droidnux-debug-apk` (retention: 30 days, installable debug-signed APK)
- `droidnux-release-apk` (retention: 30 days, R8-checked; **unsigned — not installable** unless protected signing secrets are configured)
- `droidnux-reports` (retention: 14 days, Lint/unit/readelf/manifest reports)
- `droidnux-instrumentation-reports` (retention: 14 days, emulator `connectedDebugAndroidTest` reports; added 2026-12-29)
- `droidnux-gpu-debug-apk` (retention: 30 days, push runs only, ggml-vulkan build)

Diagnostic exports redact every free-text surface before serialization — logs, capability
title/detail/limitations/evidence-level, checklist note/hint/auto-evidence, and audit
actor/action/detail (`DiagnosticBundleBuilder.sanitizedCapabilities`, 2026-12-29; canary
regression `canaryCredentialsNeverReachAnyExportSurface`).
