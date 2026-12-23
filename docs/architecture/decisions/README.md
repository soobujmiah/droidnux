# Architecture Decision Register

Consequential choices are recorded as sequential ADRs. An ADR remains proposed until owner acceptance. All 13 active ADRs listed below were accepted by the owner on 2026-12-24; acceptance does not mean implementation or device qualification. Mentioning a technology in planning documentation does not finalize it.

| ADR | Topic | Status |
|---|---|---|
| ADR-0001 | Android capability broker and Shizuku adapter | ACCEPTED — 2026-12-24 |
| ADR-0002 | Independent Linux userspace execution engine | ACCEPTED — 2026-12-24 |
| ADR-0003 | Android background lifecycle and persistence | ACCEPTED — 2026-12-24 |
| ADR-0004 | CPU/GPU/NPU capability model and runtime broker | ACCEPTED — 2026-12-24 |
| ADR-0005 | Local AI agent tool authority and safety | ACCEPTED — 2026-12-24 |
| ADR-0007 | Workspace filesystem, storage and backup | ACCEPTED — 2026-12-24 |
| ADR-0008 | Package registry, signing and installation trust | ACCEPTED — 2026-12-24 |
| ADR-0009 | Local API, IPC authentication and optional Ternux adapter | ACCEPTED — 2026-12-24 |
| ADR-0010 | Extension sandbox and permission model | ACCEPTED — 2026-12-24 |
| ADR-0011 | Hosting, network exposure and remote access | ACCEPTED — 2026-12-24 |
| ADR-0012 | Update, migration, signing and rollback | ACCEPTED — 2026-12-24 |
| ADR-0013 | Device qualification, performance and thermal acceptance | ACCEPTED — 2026-12-24 |
| ADR-0014 | Multi-domain agent tools and extension architecture | ACCEPTED — 2026-12-24 |

## ADR rules

Every ADR records context, decision, alternatives, rationale, trade-offs, consequences, acceptance criteria and evidence. Cite authoritative documentation and measurements where available. Owner approval is required for consequential decisions. Supersede accepted ADRs rather than rewriting history.

## Proposal status

All 13 listed ADR baselines are owner-accepted on 2026-12-24. Physical-device, security, licensing and release evidence gates remain mandatory. ADR-0006 is intentionally unassigned; do not reuse that identifier without an explicit owner decision.

## M0 closure

M0 is closed as a product, research and architecture baseline. Owner decisions and documentation gates are recorded in `docs/research/M0_REMAINING_GATES.md`. Physical-device, security, licensing, runtime and release evidence remains mandatory in the milestone that implements the relevant capability; no unresolved research question may be presented as a settled capability.
