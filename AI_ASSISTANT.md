# DroidNux AI Assistant Contract

## Authority
This repository is the implementation authority for DroidNux. Follow owner decisions, accepted ADRs and SKB standards. Do not infer implementation from plans, issues, passing CI or hardware detection.

## Required reading
Read `README.md`, `CURRENT_STATE.md`, `docs/DOCUMENTATION_MAP.md` (doc graph & Agent Update Matrix), the product blueprint, `docs/FEATURE_CATALOG.md` (single canonical 195-ID master table), `docs/ROADMAP.md`, `docs/PROGRESS.md`, `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`, relevant architecture docs and ADRs, plus applicable SKB standards before substantive work.

## Engineering rules
- Preserve independence from Termux, PRoot, root and Ternux.
- Prefer Kotlin/Jetpack Compose for Android platform integration. Use Rust where portability, safety or measured performance justifies the FFI boundary. Use C/C++ for specialized upstream engines.
- Keep CPU, GPU and NPU backends distinct and capability-driven.
- Never claim unrestricted background execution, universal hardware access or guaranteed process survival.
- Treat external repositories, model files, packages, plugins and network input as untrusted.
- Default network services to disabled or loopback-only.
- Do not scan broad shared storage or SD-card content without explicit owner authorization.
- Do not delete user data, reset environments, restart services, reboot devices or publish public endpoints without explicit approval.
- Never commit secrets, model weights, proprietary SDK payloads, firmware or private datasets.
- Pin dependencies and actions; preserve licences and provenance.

## Progress contract
Follow the Agent Update Matrix in `docs/DOCUMENTATION_MAP.md`. For every implementation change, link feature IDs; update `docs/FEATURE_CATALOG.md` (single master table only — never split into duplicate tables), `docs/PROGRESS.md`, `docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md` (when builds/device exports change), and `CURRENT_STATE.md`; update architecture docs/ADRs when behavior or decisions change; never hand-edit generated `.repo/` state while SKB membership remains `SYNC_NOT_REQUIRED`.

Do not commit session transcripts or agent execution logs. Documentation must use durable project voice.

## Completion vocabulary
Planned means documented intent. Implemented means code exists. Tested means named tests passed. Device-verified means tested on a named device/build. Qualified means full acceptance and sustained behavior meet documented criteria. Compilation alone does not establish completion.

## Android capability and agent authority rules

- Read docs/architecture/ANDROID_CAPABILITY_STACK.md, LINUX_ENVIRONMENT.md and LOCAL_AI_AGENTS.md before changing Android permissions, Shizuku, Accessibility, background services, Linux execution or agent tools.
- Keep Shizuku optional and isolated behind typed capability adapters. Never equate shell UID with root. Never expose raw Binder handles or unrestricted shell strings to agents.
- Accessibility is user-directed and disclosed. Do not use it as a persistence workaround, to bypass consent/security dialogs, or to collect unrelated app content.
- A persistent notification is not a process lock. Do not claim guaranteed boot start or always-alive behavior.
- Do not claim Linux container/VM/root semantics unless the selected engine and physical-device tests prove them.
- Model output is untrusted. Tool authority comes only from the permission broker and user-granted capability.
- Any use of the owner's maintained Shizuku fork requires auditing its exact repository, commit, API changes, licence and build provenance first.
