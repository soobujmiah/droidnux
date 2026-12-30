# DroidNux Master Engineering Audit — 2026-12-29

- **Audit type:** Phase-0 read-only repository audit (no source, doc, Git, CI, or device
  changes during the audit), followed by owner-authorised implementation slices.
- **Audited baseline:** `main` @ `c935c5f2b402f1fe46f67473d5d971c4495f647f` (PR #43 merged,
  `0.6.12-m5`, versionCode 31). Implementation branch: `arena/2f0ca539-droidnux`.
- **Design PR audited separately:** #44 (`arena/17035b9a-droidnux` @ `f07232d`) — **OPEN,
  not merged**; its evidence is never inherited by `main`.
- **Feature inventory (unchanged by this audit):** 211 unique IDs —
  **39 VERIFIED (historical, scoped) / 4 IN_PROGRESS / 18 IMPLEMENTED_UNVERIFIED / 150 NOT_STARTED**.
  No feature was promoted by the audit or by the first implementation slice.
- **Evidence tiers:** SRC source inspection · STATIC host/static checks · CI GitHub
  Gradle/Robolectric/lint/APK · INSTR-COMPILE instrumentation compiled only ·
  DEVICE-HIST historical Xiaomi `25053RT47C` (SM8735/Adreno 825, API 36) ·
  DEVICE-CURR physical device on current code (**none exists**). Tiers are never merged.

## 1. Bottom line

`main` is a real offline-first Android workstation core (Compose shell, Bionic PTY,
process supervisor, workspace/SAF, capability + agent-policy brokers, C11 CPU/Vulkan
runtime, pinned llama.cpp CPU inference + embeddings, opt-in remote chat/model store,
redacted diagnostics). It is **not yet qualified** as a secure workstation: M1 secret
storage is source-fixed but runtime-unproven (`M1-SEC-06`), GPU numerics/parity/speed
remain open (`GPU-07`), no signed release exists (AUD-09), and API 29–35 hardware is
unqualified (`QUAL-01`/`AND-06`).

## 2. Finding disposition (repo IDs; audit severity in brackets)

| Finding | Sev | Source fix? | Regression test? | CI verifies? | Device (current)? | Closed? |
|---|---|---|---|---|---|---|
| `SEC-01` prompt/token diagnostics [P0] | P0 | Yes (native fields removed; log sanitiser) + **this slice: capability/checklist/audit free-text redaction** | Yes (270-core suite + new canary test) | Unit/Robolectric tasks | No | **No** — canary device export pending |
| `SEC-02` DataStore backup [P0] | P0 | Yes (allowlist-only backup XML) | Yes (backup-rule Robolectric) | Yes (PR #42/#43) | No | No — device backup/transfer canary pending |
| `REL-01` native handle lifetime [P1] | P1 | Yes (lock held across JNI) | Host stub harness (historical) | Build only | No | No — real JNI stress pending |
| `SEC-03` key-ring reuse [P1] | P1 | Yes (fail-closed ring policy) | Yes (core 270) | Yes | No | No — device 401/429 drills pending |
| `SEC-04` model-store integrity [P1] | P1 | Yes (20 SHA-256 pins; corrupt-registry refusal) | Yes | Yes | No | No — independent pin revalidation pending |
| `REL-02` Vulkan cleanup [P1] | P1 | Yes (retain on uncertain completion) | Host fault-injection (historical) | Build + `spirv-val` | No | No — physical-GPU fault injection pending |
| `REL-03` malformed remote [P1] | P1 | Yes (strict codecs, OkHttp cancellation) | Yes (11/11 host) | Yes | No | Provider/device pending |
| `REL-04` Bionic wait/output [P1] | P1 | Yes (replay tail; honest FAILED) | Yes (1/1 host) | Yes | No | Real JNI/device pending |
| `REL-05` supervisor race [P1] | P1 | Yes (reservation + epoch) | Yes (core 270) | Yes | No | Device stress pending |
| `SEC-05` workspace metadata [P1] | P1/P2 | Yes (`isProtectedPath` manager+UI) | Yes | Yes | No | UI/SAF device pending |
| `M1-SEC-06` plaintext credentials [P0] | P0 | Yes (Keystore AES/GCM envelope; fail-closed legacy) | Yes (fake-cipher + Robolectric) | Yes; androidTest compiled | **No — emulator job added this slice, execution pending CI** | **No** (`AI-16` IN_PROGRESS) |
| `PTY-01` JNI spawn leak [P1] | P1 | Yes (kill+reap cleanup) | Host C tests | NDK build | No | Fault injection/device pending |
| `CI-01` weak validation [P1] | P1 | Yes (`spirv-val` required) + **this slice: merged-permission denylist assertion** | Hygiene + CI steps | Yes | n/a | Emulator **execution** pending this slice's CI run |
| `GPU-07` numerics/parity/speed [P1] | P1 | Mitigations only (probe, latch, per-quant/per-model marks, thermal guard) | Unit policy/guard tests | GPU APK linkage | Historical E5–E28 only | **No** |
| `DOC-01` stale claims [P2] | P2 | **This slice** (195→211, Schema v5/INTERNET/`0.6.12-m5` header, 20-step Self-Test) | Static counts/parity checks | Hygiene | n/a | Docs repeat-check per slice |
| F-SEC-05 merged permissions [P1] | P1 | **This slice: CI denylist hard-fail** (transitive WorkManager set documented, not silently removed) | CI permission audit | **This slice** | No | Removal decision still open (see §4) |
| F-REL-05 god ViewModel [P2] | P2 | No (incremental UDF extraction queued) | n/a | n/a | n/a | Open tech debt |

### New code defect found and fixed by this audit

**Unredacted `capabilities.json` in diagnostic exports.** `DiagnosticBundleBuilder.buildBundle`
and `buildFullAgentReport` encoded `CapabilityDescriptor`s raw while redacting logs,
checklist notes, and audit events. A sentinel credential in a capability
`title`/`detail`/`limitations` field would ship in the ZIP and the full agent report;
the schema validator only blocks PEM/GitHub/AKIA substrings, so an `sk-…` key passed.
Checklist `autoEvidence` was likewise rendered raw in the full report.

- **Fix:** `sanitizedCapabilities()` redacts title/detail/limitations/evidenceLevel in both
  builders; `autoEvidence` is redacted; `computeAppliedRules()` now accounts for those fields
  plus log tags and audit actor/action. (`core/diagnostics/DiagnosticModels.kt`)
- **Regression test:** `canaryCredentialsNeverReachAnyExportSurface`
  (`core/diagnostics/DiagnosticBundleBuilderTest.kt`) plants `sk-…`, `ghp_…`, and Bearer
  canaries in every free-text export surface and asserts absence from every ZIP entry, the
  summary, and the full report.

## 3. Architecture & hardware summary (audited, unchanged by this slice)

Two modules (`:core` pure Kotlin/JVM, `:app` Android/Compose/NDK), manual-constructor DI
(no Hilt), single-Activity Compose with one `StateFlow<MainUiState>` in a 5,282-line
`DroidNuxViewModel` (confirmed coupling risk; extraction queued, no big-bang refactor).
GPU LLM offload is build-real (CI proves ggml-vulkan linkage) but numerics-unproven:
last device evidence (E27/E28) shows probe-guarded safe mode coherent yet slower than
CPU, fast mode per-quant unproven on current code, and zero `gpu_parity=MATCH` runs.
NPU execution does not exist (honest `UNAVAILABLE`, NNAPI excluded); Linux distros,
packages, desktop, Shizuku, and accessibility agents are NOT_STARTED (L0 Bionic +
rootfs-store contract only). PR #44's Xeno components bind to real `MainUiState` and
never fabricate voice/tool/sensor states (patch-audited), but have no device,
TalkBack, reduced-motion, or performance qualification; X7 acceptance is not claimed.

## 4. Roadmap adopted after the audit (owner-authorised 2026-12-29)

- **P0 — M1 device/runtime validation (in progress, this slice starts it):** execute
  `RemoteCredentialAndroidTest` on emulator (new CI job) then physical device; Keystore/
  DataStore upgrade & corruption drills; canary log/export/backup; native/JNI stress and
  fault injection; merged-manifest permission decision (trim via `tools:node="remove"`
  only with WorkManager reschedule/expedited-work analysis — not done blindly).
- **P1 — GPU-07 acceptance:** one fresh-process device run proving fast-first tok/s > CPU
  with `gpu_parity=MATCH` + coherence PASS across ≥2 quant classes and a thermal soak.
  Then GPU-03 persistent Vulkan pool. Xeno: PR #44 device pass → X7 owner acceptance.
- **P2 — Workstation/agents:** ADR-0002 L1 engine device spike → distros/rootfs lifecycle →
  SQLite (CPU-04) → broker-routed tool registry. Incremental ViewModel UDF extraction.
- **P3 — Advanced/release:** NPU licence/SoC audit → QNN probe; vision/speech/diffusion
  runtimes; release signing + upgrade/rollback rehearsal (OPS-03/QUAL-03).

## 5. First implementation slice (this branch)

1. Diagnostic capability/checklist redaction + canary regression test (above).
2. CI: merged-permission denylist hard-fail assertion; emulator job executing
   `:app:connectedDebugAndroidTest` on API 36 `google_apis` x86_64 (E2 evidence only).
3. Documentation lockstep: this report, `AI_ASSISTANT.md` (211), `BUILD_RELEASE_DIAGNOSTICS.md`
   (current header, Schema v5, INTERNET opt-in, 20-step Self-Test), `CURRENT_STATE.md`,
   `README.md`, `PROGRESS.md`, `DOCUMENTATION_MAP.md`, device-evidence digest.

Feature counts and `VERIFIED` labels are unchanged. No device, signing, or GPU claim is
made by this slice; CI/emulator results are recorded in the evidence digest once executed.

## Addendum — same day, later (2026-12-29): PR #44 brought into scope and merged

Owner direction after slice 1 was committed: *"PR 44 o kajer scope e nio"* (include PR #44
in the work scope). PR #44 (`arena/17035b9a-droidnux` @ `f07232d`) was verified
`MERGEABLE`/`CLEAN` against `main` with both CI jobs green (main run `52355248159`,
11m15s; GPU run `52355240579`, 5m34s) and no manifest/CI/diagnostics/gradle files touched,
then **merged as `6df6e8c`** on 2026-12-29. This is a source merge only: **no** emulator/
physical-device evidence, TalkBack/reduced-motion/font-scale/performance qualification, or
X7 owner acceptance is claimed; X3–X6 remain `IN_PROGRESS` with device gates pending.
PR #45 (this branch) integrated the merged `main`; conflicts were docs-only
(`CURRENT_STATE.md`, `README.md`, `docs/PROGRESS.md`, `docs/DOCUMENTATION_MAP.md`) and were
resolved as a union (feature counts unchanged: 39/4/18/150 of 211; EN/BN 537/537 verified).

## Addendum 2 — CI execution results (2026-12-29, PR #45)

Executed on head `f26035a`, PR run `52632684384`: main job **PASS** (14m36s — core/app
tests incl. `canaryCredentialsNeverReachAnyExportSurface`, lint, APK, merged-permission
denylist) and instrumentation-emulator job **PASS** (6m14s). `RemoteCredentialAndroidTest`
passed 3/3 on the API 36 emulator (E2 evidence for the M1-SEC-06 Keystore/DataStore path);
the smoke test needed a scroll-aware Quick Actions assertion (`f26035a`), identified via
JUnit-annotation diagnostics after the KVM boot fix (`51e9e0c`). This closes the
compile-only instrumentation gap (CI-01) at E2 tier. Physical-device execution remains
pending; `AI-16` stays `IN_PROGRESS` and no feature was promoted.

## Addendum 3 — F-SEC-05 permission trim (2026-12-29, PR #46)

Slice 2 on `arena/dc057800-droidnux`: WorkManager 2.12's library-merged
`RECEIVE_BOOT_COMPLETED` and bare `FOREGROUND_SERVICE` permissions are removed from the
merged manifest with `tools:node="remove"`. Recon basis: the app schedules exactly one
unique `OneTimeWork` (workspace integrity, on demand via `ExistingWorkPolicy.REPLACE`) —
no periodic, expedited, foreground, or boot-reschedule usage; `WAKE_LOCK` /
`ACCESS_NETWORK_STATE` stay for constraint handling. Verified at: CI merged-permission
denylist (now asserts both absent), Self-Test step 13 hard-fail, repo-hygiene
remove-form exception, and new `WorkManagerTrimAndroidTest` (installed-package absence +
enqueue-to-SUCCEEDED on API 36 emulator, E2). Physical-device execution remains pending;
no feature status changed (counts remain 39/4/18/150 of 211).

## Addendum 4 — Self-Test expansion to 25 steps (2026-12-30, branch arena/b8b6a127-droidnux)

Owner asked whether every required test had been auto-added to the in-app Self-Test.
Answer at the time: no — the P0 security proofs existed as unit/emulator CI tests but not
as runtime Self-Test steps, and two existing steps were shallow (`workmanager_state` read
a snapshot without enqueueing; `log_redaction` tested three literal strings only). Five
steps were added to `DroidNuxViewModel.runFullSelfTest` (renumbering the coverage
meta-step to 25, with `SelfTestCoverage.selfTestStepIds` extended so it enforces them):
`credential_envelope` (production Keystore cipher in-memory canary: round-trip, tamper
and plaintext rejection, at-rest DataStore canary scan), `diagnostic_export_canary`
(bundle-level sentinel scan over ZIP/summary/full report), `workmanager_enqueue` (real
unique integrity work awaited to a terminal state, bounded 120 s, constraint-blocked =
WARN), `model_pin_verify` (installed file SHA-256 vs catalog pins, honest SKIPPED when
none installed), `backup_exclusion` (DataStore path outside the allowlisted
`workspace/metadata/` tree). All remain non-destructive. Intentionally still excluded:
network/provider drills (offline-first invariant), destructive corruption drills
(non-destructive Self-Test contract), and device/owner-gated items (TalkBack, thermal
soak, GPU parity run). On-device execution of the new steps awaits the owner run;
counts unchanged (39/4/18/150 of 211), no promotion.


## Addendum 5 — Self-Test completeness expansion 25 → 38 steps (2026-12-30)

Owner workflow requirement: the owner must never manually test feature-by-feature. The
in-app Self-Test is the single manual test; the owner copies its plain-text report to the
assistant, who verifies pass/warn/skip/fail per step from the text alone (header carries
app version, source commit, device, API, duration and counts) before the next slice starts.

Re-audit of the 25 steps against all 61 implemented catalog IDs (39 VERIFIED + 4
IN_PROGRESS + 18 IMPLEMENTED_UNVERIFIED) found the original steps honest but incomplete:
capability registry state, audit-trail write/readback, log-store bounds, settings/locale
persistence, the remote key-ring fail-closed snapshot, the network opt-in gate state,
provider codecs, prompt policy, rootfs provenance manifests, diagnostics-persist parsing,
Model Store catalog integrity, and the BENCH-01..12 extended suite had no step. Thirteen
steps were added (25–37; meta step renumbered to 38), all non-destructive and offline:
`capability_registry`, `audit_trail`, `logstore_bounds`, `settings_persist`,
`locale_theme`, `remote_keyring`, `network_gate`, `remote_codecs`, `prompt_policy`,
`rootfs_provenance`, `diagnostics_persist`, `model_store_catalog`,
`extended_bench_quick` (bounded quick preset, 5-minute budget, incorrect-failure ⇒ FAIL,
honest fallback ⇒ WARN). `SelfTestCoverage` mappings extended for HW-03 and AI-01.

Deliberately still not steps (cannot be honestly machine-verified in-app): TalkBack and
gesture passes, thermal soak (BENCH-03 sustained 1/5/10-min is a manual preset), GPU
numerics parity/fast-path acceptance (GPU-07), crash/power-loss drills, multi-API matrix
(QUAL-01), and any live provider/network drill (offline-first invariant). On-device
execution of the new steps awaits the owner run; counts unchanged (39/4/18/150 of 211),
no promotion.


## Addendum 6 — Local LLM evaluation battery + bench probes (2026-12-30, same PR)

Owner refinement: pre-loading a model and pressing Self-Test once must execute the whole
local-AI evaluation automatically — Bangla answer, English answer, correct answer, token
speed. Step 37 `llm_eval_battery` now runs eight cases on the exact chat path
(`AssistantPrompt.composeFor` + `generateChat`): EN/BN capital, EN/BN arithmetic,
EN colour mixing, BN water formula, and BN/EN open-language adherence with
`AnswerQualityGuard`; per-case decode tok/s is measured (TTFT split). It auto-loads the
first loadable GGUF when nothing is loaded, leaves the model loaded for step 38, and a
restore block unloads only what the battery itself loaded. Step 38's extended suite now
receives read-only `LlmTimingProbe`/`LlmLanguageProbe`/`LlmCoherenceProbe` constructions
mirroring the Runtime benchmark screen; the coherence probe's CPU-reload/offload-latch
behaviour is deliberately excluded (destructive; stays GPU-07/manual territory), and no
CPU-reference parity is claimed without a reference run. Meta step renumbered to 39.
Still genuinely manual: TalkBack/gesture passes, thermal-soak presets, GPU parity
acceptance runs, crash/power-loss drills, QUAL-01 multi-API matrix. Counts unchanged.


## Addendum 7 — Device verification of 39-step Self-Test + verdict calibration (2026-12-30)

Owner-copied Self-Test plain text (run `st-5f3aa4ef`, build `76d4251`, Xiaomi
25053RT47C, model pre-loaded on GPU): pass=33 warn=2 fail=1 skip=3, 159s total
(battery 111.7s + extended bench 43.3s dominate). The single FAIL was
`llm_eval_battery` at 4/8 under the old `<5 ⇒ FAIL` threshold: en-capital/en-math/
en-language/bn-language PASS; en-colour, bn-capital, bn-math, bn-water missed on
expected content while generation health, script adherence and quality guard all
passed — i.e. Qwen2.5-0.5B BN factual weakness, not an app defect (avg decode
4.75 tok/s GPU). WARNs: capability_registry (planned-optional local_hosting
NOT_IMPLEMENTED) and locale_theme (targetFps=0, the valid auto sentinel —
DEFAULT_TARGET_FPS=0, MainActivity treats ≤0 as auto). SKIPs honest: terminal
tabs drill refused over owner's open shell, user-imported model not in catalog
pins, no rootfs installed. Calibration (this slice): battery FAILs only on health
failures (generation error/empty/cancelled or BN/EN language script+quality),
factual misses WARN with per-case detail preserved; fps accepts 0; registry
warns only on required NOT_IMPLEMENTED. Expected same-device result after fix:
pass=36 warn=1 (battery factual) fail=0 skip=3, Overall WARN — app-healthy,
model-limited, said plainly. Extended bench in-run: PASS (verified=30,
failed=0; unsupported GPU FP32 GEMM and unavailable NPU honest). Persisting the
last report (diagnostics/selftest_report.json, restored at VM init) makes the
Command tile survive restarts. Counts unchanged pending re-run.


## Addendum 8 — Calibration device-verified; UI slice 2 reactive backdrop (2026-12-30)

Owner-copied Self-Test plain text (run `st-9cf67b93`, build `7c54b5f`): **pass=36
warn=1 fail=0 skip=2, Overall WARN, 131.9s** — exactly the calibrated expectation.
Battery 5/8 (en-colour flipped to PASS vs previous run; BN factuals still missed:
bn-capital/bn-math/bn-water wrong-answer, Qwen2.5-0.5B capability limit),
`factualMisses=3 healthFail=false`, avg 5.65 tok/s GPU(vulkan). locale_theme PASS
with `targetFps=0 (0=auto)`; capability_registry PASS with `plannedOptional=1`;
terminal tabs drill PASSED this run (363ms, no owner shell open); skips honest
(23 unpinned user model, 34 no rootfs). Bench quick PASS in-run (40s, verified=30,
failed=0). Verdict semantics now separate app health (FAIL) from model capability
(WARN) with per-case evidence preserved. UI slice 2 (same PR): backdrop breathes
only while `isGeneratingText` and warms with real ThermalPolicyLevel; AssistantCore
label/detail crossfade-slide; entity pulse only while GENERATING; all
reduced-motion gated. NavHost screen transitions already existed (fade+slide) —
remaining UI program: staggered intra-screen entrances, shimmer/skeleton states.
Counts unchanged (39/4/18/150); on-device feel of slice 2 awaits owner APK.
