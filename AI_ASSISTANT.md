# DroidNux AI Assistant Contract

## Authority
This repository is the implementation authority for DroidNux. Follow owner decisions, accepted ADRs and SKB standards. Do not infer implementation from plans, issues, passing CI or hardware detection.

## Required reading
Read README.md, CURRENT_STATE.md, the product blueprint, feature catalogue, roadmap, progress tracker, relevant architecture docs and ADRs, plus applicable SKB standards before substantive work.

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
For every implementation change, link feature IDs; update FEATURE_CATALOG.md and PROGRESS.md; update milestone evidence and CURRENT_STATE.md where relevant; update architecture docs/ADRs when behavior or decisions change; verify deterministic .repo synchronization through SKB tooling/CI. Never hand-edit generated commit/build/test fields.

Do not commit session transcripts or agent execution logs. Documentation must use durable project voice.

## Completion vocabulary
Planned means documented intent. Implemented means code exists. Tested means named tests passed. Device-verified means tested on a named device/build. Qualified means full acceptance and sustained behavior meet documented criteria. Compilation alone does not establish completion.
