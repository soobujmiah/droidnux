# Architecture Decision Register

Consequential choices are recorded as sequential ADRs. A proposal remains proposed until owner acceptance. Mentioning a technology in planning documentation does not finalize it.

| ADR | Topic | Status |
|---|---|---|
| ADR-0001 | Native application architecture and module boundaries | PROPOSED |
| ADR-0002 | Kotlin/Rust boundary and FFI strategy | PROPOSED |
| ADR-0003 | Independent terminal, shell and userspace scope | PROPOSED |
| ADR-0004 | CPU/GPU/NPU capability model and runtime broker | PROPOSED |
| ADR-0005 | Local AI engine and model lifecycle | PROPOSED |
| ADR-0006 | Background services, boot restoration and scheduler | PROPOSED |
| ADR-0007 | Workspace filesystem, storage and backup | PROPOSED |
| ADR-0008 | Package registry, signing and installation trust | PROPOSED |
| ADR-0009 | Local API, IPC authentication and optional Ternux adapter | PROPOSED |
| ADR-0010 | Extension sandbox and permission model | PROPOSED |
| ADR-0011 | Hosting, network exposure and remote access | PROPOSED |
| ADR-0012 | Update, migration, signing and rollback | PROPOSED |
| ADR-0013 | Device qualification, performance and thermal acceptance | PROPOSED |

## ADR rules
Use the format in the SKB repository research and ADR standard. Include context, decision, alternatives, rationale, trade-offs, consequences and evidence. Cite official documentation and measurements. Owner approval is required for consequential decisions. Supersede accepted ADRs rather than rewriting history.

## Proposed decisions

| ADR | Topic | Status | Key question |
|---|---|---|---|
| ADR-0001 | Android capability broker and Shizuku adapter | proposed | How are public SDK, special access and Shizuku providers mediated? |
| ADR-0002 | Independent Linux userspace engine | proposed | Which engine best satisfies compatibility, independence, security and performance? |
| ADR-0003 | Android background lifecycle | proposed | How are jobs, foreground services, boot restoration and user-visible persistence coordinated? |
| ADR-0004 | CPU/GPU/NPU runtime broker | proposed | How is actual backend capability and qualification established? |
| ADR-0005 | Local AI agent tool authority | proposed | How are model plans separated from privileged and destructive authority? |

All five ADRs require owner acceptance. Their proposals do not constitute accepted architectural decisions.

| ADR-0006 | LAI runtime reuse and cross-project ownership | proposed | What stable artifact/API lets DroidNux reuse LAI inference without copying code or requiring the LAI app? |

ADR-0006 is cross-project and requires explicit owner acceptance. It does not authorize implementation until LAI current-build CPU correctness, API stability, artifact provenance and licence review pass.
