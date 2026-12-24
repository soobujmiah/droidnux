# DroidNux Progress Tracker

Human-maintained product progress ledger. It does not replace deterministic Git/build/test state in .repo.

## Overall state

- Product stage: M0–M2.x merged on `main` (`046a50d`, run `51538923515`); **M3 Hardware Runtime Platform (`0.3.0-m3`, `versionCode = 4`) implemented (`IMPLEMENTED_UNVERIFIED`) on `arena/bb73afc7-droidnux`**; zero M4–M8 features started
- Current milestone: M3 — Hardware Runtime Platform (`IMPLEMENTED_UNVERIFIED`; awaiting `Android M3 CI` & owner Xiaomi `25053RT47C` qualification; `TERM-01`/`QUAL-01` remain `IN_PROGRESS`, `NPU-02` remains `NOT_STARTED`)
- Completed milestones: M0 — Product and architecture baseline; M1 — Native platform foundation (PR #2 merged at `d8a17d1`); M2 — Independent execution and terminal (CI run `51527469971` + Xiaomi `25053RT47C` evidence, accepted `2026-12-24`)
- Verified product features: **17 `VERIFIED`** (11 M1 + 6 M2: `CORE-02`, `TERM-02`–`04`, `LNX-01`–`02`; scope: CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK), **3 `IN_PROGRESS`** (`AND-06`, `QUAL-01`, `TERM-01`), 112 M3–M8 `NOT_STARTED`
- Reference device: Xiaomi `25053RT47C` (Redmi Turbo 4 Pro) / Android 16 (API 36), `arm64-v8a`
- Delivery model: GitHub Actions/CI build, owner-run APK testing, diagnostic export and report-driven iteration
- Local builds and local agent-run device tests: not required in the current phase
- Next gate: M2 kickoff — implement `ExecutionEngine`, `ProcessSupervisor`, `PtyBroker` (JNI/NDK PTY), `RootfsStore`, Compose terminal UI, and `zproot` vs `PRoot` device-spike harness per `ADR-0002`.

## Milestone tracker

| Milestone | Status | Evidence | Exit review |
|---|---|---|---|
| M0 — Product and architecture baseline | COMPLETE | Product/architecture baseline, 13 accepted ADRs, research register, threat model, cloud delivery/diagnostic contract and owner-approved SYNC_NOT_REQUIRED decision | Documentation exit criteria and applicable owner decisions recorded; runtime/device evidence deferred to implementing milestones |
| M1 — Native platform foundation | COMPLETE (owner-accepted 2026-12-24; Android 16 scope) | `:core` + `:app` source, CI runs [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015), [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249), [`51518643036`](https://github.com/soobujmiah/droidnux/actions/runs/51518643036); Xiaomi `25053RT47C` (API 36) `manifest.json` + `capabilities.json` (SHA-256 64/64 match), `logs.jsonl` + `checksums.sha256` screenshots (8 clean entries, `18 ms`/`12 ms` integrity checks) | Owner accepted on `2026-12-24` (`"সব ঠিক আছে..."`). API 29–35 hardware stays tracked under `QUAL-01` (`IN_PROGRESS`). |
| M2 — Independent execution and terminal | COMPLETE (owner-accepted 2026-12-24; Android 16 scope, `TERM-01` live-typing follow-up open) | `Android M2 CI` run [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) (`7deef2c`, `25` `:core` + `9` `:app` tests, host `gcc` PTY PASS, `0x4000` ELF alignment PASS) + Xiaomi `25053RT47C` Schema v2 export (`summary.txt`, `manifest-2.json`, `capabilities-2.json`; `page_size=4096`, 3 PTY sessions, 0 errors, `"1 file"` verified) | Owner accepted on `2026-12-24` noting typed text showed after Enter (tracked under `TERM-01` `IN_PROGRESS`); API 29–35 hardware stays in `QUAL-01`. |
| M3 — Hardware runtime platform | NOT_STARTED | — | CI APK + owner acceptance report; backend evidence required |
| M4 — Local AI and model platform | NOT_STARTED | — | CI APK + owner acceptance report; model/backend evidence required |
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

The canonical feature-level inventory is FEATURE_CATALOG.md: **17 `VERIFIED`** (11 M1 + 6 M2: `CORE-02`, `TERM-02`–`04`, `LNX-01`–`02`; scope: CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK), **3 `IN_PROGRESS`** (`AND-06`, `QUAL-01`, `TERM-01`), and 112 M3–M8 features `NOT_STARTED`.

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
| Build/test evidence | NOT_YET_AVAILABLE | No application source or authoritative APK workflow currently verified |

## M0 closure and M1 entry

M0 has no remaining documentation or owner-decision blocker. The owner-approved SKB outcome is SYNC_NOT_REQUIRED and is not a product delivery blocker. Final minSdk selection is deliberately deferred to M1 until the API-feature matrix and supported-device strategy are reviewed; minSdk 29 is a candidate, not an accepted commitment. Physical-device validation is performed by the owner using milestone APKs, not by requiring local builds.

M0 is COMPLETE as a documentation/research/architecture baseline. No runtime capability is marked implemented or verified. M1 remains NOT_STARTED until implementation work begins.

## Documentation baseline snapshot

- Stable feature catalogue entries: 132 (`11 VERIFIED` for M1 Android 16 scope, `2 IN_PROGRESS`, `119 NOT_STARTED`).
- Long-term milestone gates: 9 (M0–M8; M0 COMPLETE, M1 COMPLETE — owner-accepted 2026-12-24, M2 next).
- Architecture decisions: 13 active ADRs (ADR-0001–ADR-0005 and ADR-0007–ADR-0014); all owner-accepted on 2026-12-24.
- M0 research report: docs/research/M0_FEASIBILITY_AND_RISK_REPORT.md (baseline complete; runtime tests deferred).
- M0 owner decision sheet: docs/research/M0_OWNER_DECISION_SHEET.md.
- M0 remaining gates: docs/research/M0_REMAINING_GATES.md.
- Build, release and diagnostics: docs/BUILD_RELEASE_DIAGNOSTICS.md.
- Threat model: docs/security/THREAT_MODEL.md.
- Device spike runbook: docs/testing/M0_DEVICE_SPIKE_RUNBOOK.md.

## Independence policy

- DroidNux implementation, testing, release and support must remain self-contained.
- Local AI runtime, model lifecycle and hardware qualification are DroidNux-owned capabilities.
- Optional external integrations may save effort but cannot block core development or operation.
- Any external adapter requires explicit versioning, licence/security review and a standalone fallback.
