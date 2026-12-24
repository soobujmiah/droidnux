# DroidNux Progress Tracker

Human-maintained product progress ledger. It does not replace deterministic Git/build/test state in .repo.

## Overall state

- Product stage: M0–M3 + PR #9 (`0.4.2-m4` -> `dde7d8f`) merged on `main`; **M4 Local AI & Model Platform (`0.4.3-m4`, `versionCode = 8`) IN_PROGRESS** on `arena/2e876a36-droidnux`
- Current milestone: M4 — Local AI & Model Platform (**`AI-04` CPU `VERIFIED`** at `30.24–63.38 tok/s` on `qwen2.5-0.5b-instruct-q4_0.gguf`, raw evidence archived under `docs/testing/evidence/0.4.2-m4-2026-12-24/`; `0.4.3-m4` adds real `llama.cpp` neural embeddings + `Stop` cancel telemetry + `Max Tokens 512`; NOT closed yet — GPU `ggml-vulkan`, `AI-06..08`, `NPU-01/02`, `AGT-04` remain open)
- Completed milestones: M0 — Product and architecture baseline; M1 — Native platform foundation (PR #2 `d8a17d1`); M2 — Independent execution and terminal (PR #3 `e19cf6a`, `TERM-01` verified on `0.4.1-m4`); M2.x — Stabilization & Polish (PR #4 `046a50d`); M3 + Post-M3 (PR #5 `15fdfd2`, PR #6 `7b39afd`, `GPU-02` synthetic drill verified on `0.4.1-m4`)
- Verified product features: **37 `VERIFIED`** (11 M1 + 7 M2 + 7 M3 + 12 M4: `AI-01..03`, `AI-04` [CPU `llama.cpp v1.2.0`], `AI-05` [lexical 128-dim + `dim=896` neural embeddings verified on `0.4.3-m4`], `AGT-01..03`, `AGT-05..07`, `SEC-07`, scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK), **2 `IN_PROGRESS`** (`AND-06`, `QUAL-01`), **4 `IMPLEMENTED_UNVERIFIED`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`), **152 `NOT_STARTED`** (89 original + 63 expanded roadmap IDs added `2026-12-24`, **TOTAL: 195 unique IDs**).
- Reference device: Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, `SM8735`, `onyx`) / Android 16 (API 36), `arm64-v8a` only, Adreno 825 (Vulkan `1.3.284`)
- Documentation-only audit status (`2026-12-24`): **Audit completed · Documentation completed · Link/ID validation pending final check · Implementation of 63 new expansion IDs NOT started · Existing PR #10 / M4 workflow preserved.**
- Next gate (normal development sequence): Merge PR #10 when owner approves → capture `0.4.3-m4` mid-stream `Stop` cancel log → execute small M4 hygiene/foundation PR (`AUD-01` `AppContainer.kt:345`, `AUD-02` separate `models/` quota, `AUD-03` GGUF KV arch parser `AI-09`) → proceed to `whisper.cpp v1.9.6` (`AI-07`), `stable-diffusion.cpp` CPU (`AI-13`), or M5/M6 per owner priority.

## Milestone tracker

| Milestone | Status | Evidence | Exit review |
|---|---|---|---|
| M0 — Product and architecture baseline | COMPLETE | Product/architecture baseline, 13 accepted ADRs, research register, threat model, cloud delivery/diagnostic contract and owner-approved SYNC_NOT_REQUIRED decision | Documentation exit criteria and applicable owner decisions recorded; runtime/device evidence deferred to implementing milestones |
| M1 — Native platform foundation | COMPLETE (owner-accepted 2026-12-24; Android 16 scope) | `:core` + `:app` source, CI runs [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015), [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249), [`51518643036`](https://github.com/soobujmiah/droidnux/actions/runs/51518643036); Xiaomi `25053RT47C` (API 36) `manifest.json` + `capabilities.json` (SHA-256 64/64 match), `logs.jsonl` + `checksums.sha256` screenshots (8 clean entries, `18 ms`/`12 ms` integrity checks) | Owner accepted on `2026-12-24` (`"সব ঠিক আছে..."`). API 29–35 hardware stays tracked under `QUAL-01` (`IN_PROGRESS`). |
| M2 — Independent execution and terminal | COMPLETE (L0 Bionic scope; `TERM-01` verified on `0.4.1-m4`) | `DroidNux CI` run [`51640774732`](https://github.com/soobujmiah/droidnux/actions/runs/51640774732) (`7444b28`, `TERM-01a..e` 5/5 PASS & `exit` auto-close verified on Xiaomi `25053RT47C` / Android 16 API 36); earlier baseline [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) (`7deef2c`) | 7/7 M2 IDs `VERIFIED` (L0 Bionic shell + `RootfsStore`/`ExecutionEngine` contracts). L1 Linux distro spike (`ADR-0002` `zproot` vs `PRoot`) remains `PENDING_DEVICE_SPIKE` (scheduled under M6). |
| M3 — Hardware runtime platform | 7/8 `VERIFIED` (`NPU-01` unbundled, `NPU-02` `NOT_STARTED`) | Post-merge CI [`51550642406`](https://github.com/soobujmiah/droidnux/actions/runs/51550642406) (`15fdfd2`) + `0.4.1-m4` CI [`51640774732`](https://github.com/soobujmiah/droidnux/actions/runs/51640774732) (`7444b28`) Schema v4 (`GPU-01`, `GPU-02` 3× synthetic fallback drill, `HW-02`, `HW-03`, `NPU-03` PASS on Xiaomi `25053RT47C`) | `NPU-01`/`NPU-02` require Qualcomm QNN / LiteRT vendor SDK decision; see [M3_HARDWARE_QUALIFICATION_REPORT.md](testing/M3_HARDWARE_QUALIFICATION_REPORT.md) |
| M4 — Local AI and model platform | IN_PROGRESS (`0.4.3-m4`, `versionCode = 8`, NOT closed yet) | `0.4.2-m4` (PR #9 `dde7d8f`, CI [`51648584630`](https://github.com/soobujmiah/droidnux/actions/runs/51648584630)) verified **`AI-04` CPU `30.24–63.38 tok/s`** on Xiaomi `25053RT47C` ([evidence](testing/evidence/0.4.2-m4-2026-12-24/)). `0.4.3-m4` adds real `llama.cpp` neural embeddings + `Stop` cancel telemetry + `Max Tokens 512` | Owner verification of `0.4.3-m4-debug`; honest disposition of GPU `ggml-vulkan` (`shaderc` dep), `AI-06..08`, `NPU-01/02`, `AGT-04` before M4 close |
| M5 — Automation and persistent services | NOT_STARTED | — | CI APK + owner acceptance report |
| M6 — Developer workspace and software ecosystem | NOT_STARTED | — | CI APK + owner acceptance report |
| M7 — Hosting, networking and integrations | NOT_STARTED | — | CI APK + owner acceptance report |
| M8 — Production hardening and release | NOT_STARTED | — | Release candidate + owner acceptance report |

## Feature status vocabulary

- NOT_STARTED: no implementation claim.
- IN_PROGRESS: work started; issue/branch/PR reference required.
- IMPLEMENTED_UNVERIFIED: code exists but acceptance is incomplete.
- VERIFIED: acceptance passed for a stated scope; test/device evidence required.
- BLOCKED: named dependency prevents progress.
- DEFERRED: explicitly postponed with decision and revisit condition.
- OUT_OF_SCOPE: owner-approved exclusion.

The canonical feature-level inventory is FEATURE_CATALOG.md (**195 unique IDs**): **37 `VERIFIED`** (11 M1 + 7 M2 + 7 M3 + 12 M4, scope: CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK), **2 `IN_PROGRESS`** (`AND-06`, `QUAL-01`), **4 `IMPLEMENTED_UNVERIFIED`** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`), and **152 `NOT_STARTED`** (89 original + 63 expanded Hardware/SD/Linux/Desktop/Floating/Automation/Agent/Model/Network IDs added `2026-12-24`).

## M3 physical-device qualification & stabilization snapshot — 2026-12-24

| Gate | State | Evidence / remaining work |
|---|---|---|
| Capability discovery (`HW-01`) | `VERIFIED` (API 36 `25053RT47C`) | `manifest-4.json` reports ARM64 NEON+DotProd+I8MM, GLES `3.2`, Adreno 825, Vulkan `1.3.284`, `vkGfx=true`, `vkCompute=true`, `npu=UNAVAILABLE (hint=true)`. Stale `capabilities-4.json` startup-snapshot bug fixed on `arena/4168f481-droidnux`. |
| CPU runtime baseline (`CPU-01`) | `VERIFIED` (synthetic kernels, API 36) | `libdroidnux_runtime.so` loaded (`native=true`), 2 bit-exact verifications + 3 benchmark runs (`181.62 MFLOP/s` dot, `473.76 MFLOP/s` GEMM, `stability=true`, `cancel=true`, `errors=0`). Not LLM inference or sustained thermal soak (`QUAL-02`). |
| GPU compute dispatch (`GPU-01`) | `VERIFIED` (`VEC_TRANSFORM_I32`, Adreno 825) | Vulkan `1.3.284` (`driver=2150760496`), 848 B SPIR-V 1.0 bit-exact (`09:19:53Z`, `fallback=none`, `0.68 MOps/s` per-dispatch micro-benchmark including instance/pipeline teardown & `local_size_x=1`). |
| GPU memory/sync & fallback (`GPU-02`) | `IMPLEMENTED_UNVERIFIED` | Repeated dispatch clean, **but** live GPU-failure→CPU fallback was not exercised on-device (`last_fallback_reason=null`). |
| NPU discovery / fallback / exec (`NPU-01`, `NPU-03`, `NPU-02`) | `NPU-03 VERIFIED`; `NPU-01 IMPLEMENTED_UNVERIFIED`; `NPU-02 NOT_STARTED` | `UNAVAILABLE`, `hint=true`, `nnapiExcluded=true`, `errors=0`. No vendor SDK bundled. |
| Broker & benchmarks (`HW-02`, `HW-03`) | `VERIFIED` (API 36 `25053RT47C`, `3c7b6a5`) | Live **`AUTO`** routing selected qualified `gpu-vulkan-spirv` (`CORRECT_EXECUTION`) matching `capabilities.json` (`E2`); repeatable benchmarks captured (`med`/`p95`, `iters=5`, `warmup=2`, `thermal=NONE->NONE`, `fallback=none`, `stability=true`, `cancel=true`). Sustained thermal soak = `QUAL-02`. |
| Session lifecycle audit (`4 × SIGKILL`) | `EXPLAINED` (+ minor observability fixes) | User-confirmed **Stop All** (`stopAllTerminalSessions()` → `TERMINATED_BY_LIFECYCLE`, `sig=9`), NOT crash; fixed `elapsedMillis`, `closeSession()` log, `trigger=user_stop_all`, `buffersMap`, bounded `waitpid` reap retry. |

## M1 execution snapshot — 2026-12-24 (CLOSED — owner-accepted)

| Gate | State | Evidence / remaining work |
|---|---|---|
| API compatibility matrix & toolchain pins | COMPLETE (design) | `docs/architecture/M1_API_COMPATIBILITY_MATRIX.md`: `minSdk = 29`, `targetSdk = 36`, `compileSdk = 37.2`, Gradle `9.6.0`, AGP `9.5.3` (built-in Kotlin), Kotlin `2.5.0`, Compose BOM `2026.11.01`, JDK 21 CI |
| Native shell & modules (`:core`, `:app`) | IMPLEMENTED_UNVERIFIED | `APP-01`–`APP-06`, manual `AppContainer` DI, Material 3 adaptive nav (`NavigationBar`/`NavigationRail`), EN/BN strings, DataStore settings |
| App-owned workspace & SAF (`CORE-01`) | IMPLEMENTED_UNVERIFIED | `LocalWorkspaceManager`, `SafePathValidator`, `AtomicFileOps`, `WorkspaceQuotaPolicy`, allowlist backup rules, `SafDocumentAdapter` (`sanitizeFileName` hardened after CI run `51448678837`) |
| Lifecycle & background work | IMPLEMENTED_UNVERIFIED | `WorkspaceIntegrityWorker` + `WorkManagerTaskScheduler`; no foreground service or exact alarm in M1 |
| Permissions & capability broker (`AND-01`, `AND-07`, `SEC-01`) | IMPLEMENTED_UNVERIFIED | Separated `ANDROID_NATIVE` / `WORKSTATION` domains; only `POST_NOTIFICATIONS` declared directly; WorkManager transitive permissions documented from `aapt2` output |
| Diagnostics & privacy-preserving export (`OPS-01`) | IMPLEMENTED_UNVERIFIED | Schema v1 ZIP, `LogRedactor`, `DiagnosticSchemaValidator`, preview-before-share, SAF save & scoped `FileProvider` share |
| Automated unit, Robolectric & Compose UI tests | CI_PASS | Run [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) (`a1c0b7e`): `:core:test` `18/18`, `:app:testDebugUnitTest` `8/8`, `:app:compileDebugAndroidTestKotlin` passed; no coverage tool configured so no % reported |
| Android Lint & repository hygiene | CI_PASS | `:app:lintDebug` `0` errors / `17` warnings; `scripts/verify_repo_hygiene.sh` passed |
| APK artifacts & SHA-256 provenance | APK_READY | `droidnux-m1-debug.apk` (`41,832,011` B, SHA-256 `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`); `app-release-unsigned.apk` (`3,900,934` B, SHA-256 `89c46612d8726121e6039874cb441a022aa1b6783bbff722782f85bb61d3bd3e`, unsigned — R8 check only) |
| Release signing secrets | NOT_CONFIGURED | Production signing keys absent from CI by design; owner testing uses `droidnux-m1-debug.apk` |
| Physical-device validation (`QUAL-01`) | OWNER_ACCEPTED (`Xiaomi 25053RT47C` / API 36); API 29–35 open | PR #2 run `51451434249`: `manifest.json` (`e02050c7...`) & `capabilities.json` (`aecb7bbb...`) SHA-256 verified 64/64 against `checksums.sha256` screenshot; `logs.jsonl` screenshot (8 clean entries, `18 ms`/`12 ms` integrity checks, notification grant `true`, zero errors); owner accepted `2026-12-24`. Follow-up UX items: uploader-friendly `.txt` export option, `"1 files"` pluralization, API 29–35 hardware matrix. |

Note: Run `51447710887` (`d98180f`), `51448267088` (`151da22`), `51448678837` (`509cfce`), and `51449307836` (`a7151a0`) caught and resolved a temp-folder collision in `LocalWorkspaceManagerTest`, a traversal-dot-run bug in `SafDocumentAdapter.sanitizeFileName`, allowlist-only backup XML Lint errors, non-existent Lint IDs, and Compose `Modifier` parameter ordering before run `51450040015` (`a1c0b7e`) passed cleanly.

## Milestone delivery and acceptance protocol

1. Scope implementation to one milestone or a clearly identified increment; link all work to feature IDs.
2. Build through GitHub Actions/CI. Do not make local builds a prerequisite.
3. Attach the exact APK, SHA-256 digest, source commit, workflow/run URL, build variant and version metadata.
4. Owner downloads and tests the APK on the intended device.
5. Owner exports the in-app diagnostic bundle and provides a concise test report.
6. Triage each finding as fixed, known limitation, blocked or deferred; preserve reproduction steps and artifact identity.
7. Rebuild and return a candidate for retest when required.
8. Mark a milestone complete only when all milestone acceptance criteria pass, required evidence is attached, and the owner report is reviewed.

CI success is not runtime acceptance. A milestone may require real device evidence for platform lifecycle, terminal behavior, GPU/NPU placement, model correctness, networking or security. That evidence is collected by owner testing of CI-generated APKs, not by requiring local builds or autonomous agent interaction.

## Diagnostic evidence requirements

Each APK must provide an explicit, user-initiated diagnostic export suitable for the features present in that milestone. At minimum, include app/build version, source commit, build/run identifier, Android API level, device/ABI summary, feature capability state, relevant subsystem/provider versions, structured error codes, operation state and sanitized app-owned logs. Add performance/resource measurements only where the milestone requires them.

Never export secrets, access tokens, credentials, private message/content data, unrelated files, or unrestricted storage contents. Redact identifiers where not necessary. Show the export scope and allow the owner to review it before sharing. Diagnostic collection must be bounded, app-private by default and governed by explicit consent.

## Update protocol

For each meaningful implementation change:
1. Link the change to feature IDs in FEATURE_CATALOG.md.
2. Update feature status only to the level supported by evidence.
3. Record evidence, supported scope, date and remaining gaps.
4. Update milestone status only after its full exit criteria pass and owner test evidence is reviewed.
5. Update CURRENT_STATE.md for strategic state, blockers and next gate.
6. Never hand-edit generated commit/build/test fields in `.repo/`; do not create generated state while membership is `SYNC_NOT_REQUIRED`. If membership is later re-evaluated as eligible and explicitly approved, verify deterministic sync through the canonical SKB process.
7. Add or supersede ADRs when architecture decisions change.

## M0 execution snapshot — 2026-12-24 (closed)

| Gate | State | Evidence / remaining work |
|---|---|---|
| Product intent, scope and non-goals | DOCUMENTED | Product blueprint and catalogue |
| Feature catalogue structure | VERIFIED (catalogue only) | 132 unique IDs; all NOT_STARTED |
| Roadmap | DOCUMENTED | M0–M8 and exit gates |
| Android lifecycle research | RESEARCHED | Official docs synthesized; Android 16 job quotas and long-running Worker caveats recorded; final minSdk deferred to M1; runtime behavior tested by owner against applicable milestone APK |
| Shizuku fork research | RESEARCHED / DEFERRED | Historical fork identified; maintenance pause found; no provider required for core/M0 |
| Linux engine research | RESEARCHED | PRoot, zproot and AVF compared; implementation/owner APK validation deferred to execution milestone |
| CPU/GPU/NPU research | RESEARCHED | Qualcomm, QNN, LiteRT and NNAPI sources reviewed; implementation/owner APK validation deferred to hardware milestones |
| Threat model | DOCUMENTED | Assets, trust boundaries, R0–R4 and mandatory controls |
| ADR decisions | ACCEPTED | All 13 active ADR baselines owner-accepted on 2026-12-24; evidence gates remain open |
| Google Play Accessibility policy | RESEARCHED | AI-agent autonomous AccessibilityService control prohibited; no Accessibility tool surface planned |
| SKB membership | DECIDED | Owner approved SYNC_NOT_REQUIRED; no bootstrap, generated state or registry registration; reassess after M1 CI/build-test signal |
| Physical-device validation | DEFERRED TO MILESTONE APKs | Owner tests each applicable CI-generated APK and returns diagnostic reports; no local build requirement |
| Build/test evidence | SUPERSEDED BY M1–M4 CI | Historical M0 note; active CI runs are green through PR #10 (`51662160979`) |

## M0 closure and M1 entry

M0 has no remaining documentation or owner-decision blocker. The owner-approved SKB outcome is SYNC_NOT_REQUIRED and is not a product delivery blocker. Final minSdk selection is deliberately deferred to M1 until the API-feature matrix and supported-device strategy are reviewed; minSdk 29 is a candidate, not an accepted commitment. Physical-device validation is performed by the owner using milestone APKs, not by requiring local builds.

M0 is COMPLETE as a documentation/research/architecture baseline. No runtime capability is marked implemented or verified. M1 remains NOT_STARTED until implementation work begins.

## Documentation baseline snapshot (updated `2026-12-24`)

- Stable feature catalogue entries: **195 unique IDs** (**37 `VERIFIED`** for M1–M4 Android 16 scope, **`2 IN_PROGRESS`**, **`4 IMPLEMENTED_UNVERIFIED`**, **`152 NOT_STARTED`**).
- Long-term milestone gates: 9 (`M0–M8` + optional `M6.5`; `M0–M2` COMPLETE, `M3` 7/8 verified, `M4` `IN_PROGRESS`).
- Architecture decisions: 13 active ADRs (`ADR-0001`–`0005` and `ADR-0007`–`0014`; all owner-accepted on `2026-12-24`).
- Full repository audit report: [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](research/FULL_REPOSITORY_AUDIT_2026-12-24.md).
- Hardware intelligence & unified acceleration architecture: [`docs/hardware/HARDWARE_INTELLIGENCE_MATRIX.md`](hardware/HARDWARE_INTELLIGENCE_MATRIX.md).
- Linux desktop, embedded/floating UI & GUI automation: [`docs/architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md`](architecture/LINUX_DESKTOP_FLOATING_AND_AUTOMATION.md).
- AI agent ecosystem, model hub, external providers & Stable Diffusion runtime: [`docs/architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md`](architecture/AI_AGENT_MODEL_AND_DIFFUSION_ECOSYSTEM.md).
- Archived physical-device evidence: [`docs/testing/evidence/0.4.2-m4-2026-12-24/`](testing/evidence/0.4.2-m4-2026-12-24/) and [`docs/testing/evidence/0.4.3-m4-2026-12-24/`](testing/evidence/0.4.3-m4-2026-12-24/).

## Independence policy

- DroidNux implementation, testing, release and support must remain self-contained.
- Local AI runtime, model lifecycle and hardware qualification are DroidNux-owned capabilities.
- Optional external integrations may save effort but cannot block core development or operation.
- Any external adapter requires explicit versioning, licence/security review and a standalone fallback.
