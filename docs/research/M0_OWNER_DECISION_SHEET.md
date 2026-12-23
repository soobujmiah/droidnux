# M0 Owner Decision Sheet

- Date: 2026-12-24
- Purpose: make the remaining M0 owner decisions explicit.
- Status: 13 ADR baselines accepted by repository owner on 2026-12-24; other owner decisions remain pending.

## Recommended ADR disposition

| ADR | Recommended M0 baseline | Owner action |
|---|---|---|
| ADR-0001 | Public Android SDK first; typed capability broker; Shizuku/root/OEM are optional adapters | ACCEPTED — 2026-12-24 |
| ADR-0002 | DroidNux-owned replaceable ExecutionEngine; no vendor selection before physical-device spike; compare zproot and PRoot | ACCEPTED — 2026-12-24 |
| ADR-0003 | WorkManager/JobScheduler default; justified AlarmManager; correctly typed user-visible Foreground Services; no process-survival promise | ACCEPTED — 2026-12-24 |
| ADR-0004 | Separate CPU/GPU/NPU providers; CPU fallback; qualify actual placement and correctness; NNAPI not future sole path | ACCEPTED — 2026-12-24 |
| ADR-0005 | Model output never grants authority; typed allow-list, scoped grants, R0–R4 risk, confirmation, audit and cancellation | ACCEPTED — 2026-12-24 |
| ADR-0007 | App-private storage by default; user-selected SAF only; quotas, integrity and explicit backup policy | ACCEPTED — 2026-12-24 |
| ADR-0008 | Signed/provenanced package sources; digest, licence and architecture verification; Android APK install remains user-mediated | ACCEPTED — 2026-12-24 |
| ADR-0009 | Authenticated versioned IPC; loopback default; optional external adapter cannot affect core operation | ACCEPTED — 2026-12-24 |
| ADR-0010 | Declarative profiles separated from executable extensions; signed Tool Packs; executable third-party extensions disabled until sandbox-qualified | ACCEPTED — 2026-12-24 |
| ADR-0011 | Hosting off by default; loopback first; LAN/public exposure requires explicit approval and authentication | ACCEPTED — 2026-12-24 |
| ADR-0012 | Signed staged updates, versioned migrations, recovery and rollback | ACCEPTED — 2026-12-24 |
| ADR-0013 | Device/backend evidence ladder; no universal claims from one SoC or successful initialization | ACCEPTED — 2026-12-24 |
| ADR-0014 | One local orchestrator with independent Android Native and Workstation tool domains; explicit cross-domain handoff | ACCEPTED — 2026-12-24 |

ADR-0006 remains intentionally unassigned. Do not reuse the number without an owner decision.

## Other owner decisions

### SKB membership

Recommended outcome for the current documentation-only repository: SYNC_NOT_REQUIRED. There is no application source, build signal, test signal or generated state to synchronize. Reassess after M1 establishes authoritative build/test workflows.

- Owner action: CONFIRM / REVISE (still pending)
- Current record: operations/membership/droidnux.md

### Android support range

The reference device is Android 16 / API 36. Provisional engineering recommendation for M1: `minSdk = 29` (Android 10), subject to the feature/API matrix and audience evidence. For Google Play submissions from 2026-08-31, use `targetSdk = 36` (Android 16) or higher. Target SDK policy does not dictate minSdk. Google's public distribution dashboard snapshot surfaced in this review ends 2025-11-24; do not infer exact late-2026 coverage from it. Reassess minSdk using Play Console Reach and devices when app audience data exists.

- Owner action: ACCEPT minSdk 29 / DEFER final choice / REVISE.

- Owner action: specify minimum supported Android version or defer selection to M1 after market/API matrix review.

### Shizuku provider

The historical ADT device audit identifies thedjchi/Shizuku. Its latest repository notice says maintenance is paused. DroidNux does not require it. If another fork is intended, provide its exact repository before the adapter audit is finalized.

- Owner action: DEFER provider selection. No Shizuku provider is required for M0 or core operation. Reopen only when a concrete privileged use case requires it and a maintained provider can be audited.

### Accessibility policy boundary

Google Play prohibits using AccessibilityService for an app that autonomously initiates, plans and executes actions or decisions. DroidNux must not expose AccessibilityService as an AI-agent tool. Prefer public Android APIs and narrower scopes. Any future non-assistive use requires a narrow documented purpose, Play Console declaration, prominent in-app disclosure and affirmative consent. Do not claim `isAccessibilityTool=true` unless disability support is the app's primary purpose and it meets Play policy.

## What acceptance does not mean

Accepting these ADR baselines does not claim that a Linux execution engine, Shizuku adapter, NPU backend, extension sandbox, app, CI pipeline or device behavior is implemented or qualified. The physical-device feasibility spike and security adversarial tests remain evidence gates.
