# DroidNux Long-Term Roadmap

The roadmap uses broad milestone gates. Tasks may be decomposed inside each milestone, but milestones are not replaced by arbitrary micro-phases. The next milestone begins only after the current exit gate is accepted.

| Milestone | Scope | Exit gate |
|---|---|---|
| M0 — Product and architecture baseline | Product definition, feature inventory, Android/runtime research, threat model, architecture alternatives, ADRs, governance and measurable requirements | Owner-approved scope; critical ADRs accepted; risks and acceptance criteria recorded |
| M1 — Native platform foundation | Kotlin/Compose shell, lifecycle, persistence, app-owned workspace, permissions, diagnostics, design system and CI | Clean install/upgrade tests pass; stable native foundation; no Termux/PRoot dependency |
| M2 — Independent execution and terminal | Process supervisor, PTY, terminal UI, shell/userspace decision, sessions, task execution and cancellation | Interactive terminal and process lifecycle verified on reference device |
| M3 — Hardware runtime platform | Capability discovery, CPU/GPU/NPU backends, broker, resource policy, benchmarks and fallback | Each available backend passes correctness and stability gates on named devices |
| M4 — Local AI and model platform | Model registry/import, inference sessions, text/embedding/vision/audio capabilities and engine adapters | Repeatable offline AI workflow; model provenance and resource limits verified |
| M5 — Automation and persistent services | Scheduler, cron-like UX, WorkManager/JobScheduler/AlarmManager, foreground services, boot restoration and power management | Persistent jobs and reboot behavior tested within Android policy; restrictions visible |
| M6 — Developer workspace and software ecosystem | Git, build/test runner, package registry, software centre, extensions, backup and update foundations | Secure repository and package lifecycle pass; recovery tested |
| M7 — Hosting, networking and integrations | Local services, authenticated APIs, SSH/SFTP, LAN access, optional remote exposure, Ternux and MCP adapters | Services off by default, authenticated and independently removable |
| M8 — Production hardening and release | Performance/thermal tuning, compatibility, security, accessibility, localization, recovery, signing and staged release | Security review, device qualification, rollback rehearsal and owner acceptance pass |

## Milestone rules
1. Code merged does not by itself complete a milestone.
2. Exit gates require tests and evidence appropriate to the capability.
3. Device evidence records model, Android build/API, OEM firmware, method and date.
4. Unsupported behavior is documented, never hidden.
5. Scope changes update the feature catalogue, roadmap, progress and relevant ADRs.
6. M0 must close before architecture-baselined implementation is treated as approved.
