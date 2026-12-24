# DroidNux Long-Term Roadmap

The roadmap uses broad milestone gates. Tasks may be decomposed inside each milestone, but milestones are not replaced by arbitrary micro-phases. The next milestone begins only after the current exit gate is accepted.

| Milestone | Scope | Exit gate |
|---|---|---|
| M0 — Product and architecture baseline | Product definition, feature inventory, Android/runtime research, threat model, architecture alternatives, ADRs, governance and measurable requirements | Owner-approved scope; critical ADRs accepted; risks, acceptance criteria and governance decisions recorded. Runtime/device evidence is deferred to the milestone implementing each capability. (**COMPLETE**) |
| M1 — Native platform foundation | Kotlin/Compose shell, lifecycle, persistence, app-owned workspace, permissions, diagnostics, design system and CI | Clean install/upgrade tests pass; stable native foundation; no Termux/PRoot dependency (**COMPLETE** — owner-accepted 2026-12-24 on Xiaomi `25053RT47C` / Android 16 API 36, PR #2 run `51451434249`) |
| M2 — Independent execution and terminal | Process supervisor, PTY, terminal UI, L0 Bionic shell, rootfs/engine interfaces (`LNX-01`–`02`), sessions, task execution and cancellation | Interactive terminal and process lifecycle verified on reference device (**COMPLETE — L0 scope**, `TERM-01a..e` 5/5 PASS & `exit` auto-close verified on `0.4.1-m4` `7444b28`; **L1 Linux distro engine spike `ADR-0002` `zproot` vs `PRoot` still `PENDING_DEVICE_SPIKE`**) |
| M3 — Hardware runtime platform | Capability discovery, CPU/GPU/NPU backends, broker, resource policy, benchmarks and fallback | **7/8 M3 features device-verified** on Xiaomi `25053RT47C` / Android 16 API 36 (`7444b28` / `51640774732`, including `GPU-02` synthetic fallback drill); **`NPU-01` (unbundled discovery) / `NPU-02` (QNN/LiteRT execution) remain open** ([M3_HARDWARE_QUALIFICATION_REPORT.md](testing/M3_HARDWARE_QUALIFICATION_REPORT.md)) |
| M4 — Local AI and model platform | Model registry/import, inference sessions, text/embedding/vision/audio capabilities and engine adapters | **IN_PROGRESS (`0.4.3-m4`, `versionCode = 8`, NOT closed)**: **`AI-04` CPU (`llama.cpp v1.2.0`, `30.24–63.38 tok/s`) `VERIFIED` on Xiaomi `25053RT47C`** (`0.4.2-m4` `dde7d8f`, [evidence](testing/evidence/0.4.2-m4-2026-12-24/)). `0.4.3-m4` adds real `llama.cpp` neural embeddings + `Stop` cancel telemetry + `Max Tokens 512`. **Open gaps: GPU `ggml-vulkan` offload (`shaderc` dep), `AI-06` (OCR/VLM), `AI-07` (Speech/ASR), `AI-08` (Image/Multimodal), `AGT-04`, and `NPU-01`/`NPU-02`** |
| M5 — Automation and persistent services | Scheduler, cron-like UX, WorkManager/JobScheduler/AlarmManager, foreground services, Linux service adapter (`LNX-06`), boot restoration and power management | Persistent jobs and reboot behavior tested within Android policy; restrictions visible (**NOT_STARTED**) |
| M6 — Linux distributions, developer workspace and software ecosystem | **L1 ARM64 Linux distro support (`ADR-0002` spike → `LNX-03` Alpine/Debian/Ubuntu)**, Linux process/SAF bridge (`LNX-04`, `LNX-05`, `LNX-08`, `LNX-09`), library compatibility (`DEV-03`), Git, build/test runner, package registry, software centre, extensions, backup and update foundations | Engine decision (`zproot` MIT vs `PRoot` GPL-2.0) device-verified; ARM64 distro rootfs, package lifecycle, and recovery tested (**NOT_STARTED**) |
| M6.5 (L3, optional post-L1 gate) — Linux GUI & Display Bridge | DroidNux-owned **`LNX-07` `GraphicsBridge`** (X11/Wayland/Android surface bridge — zero Termux:X11 dependency) for explicitly named GUI workloads | Named L3 GUI apps render reliably on qualified device/driver pairs with honest input/audio/GPU limits documented (**NOT_STARTED** — requires M6 L1 Linux userspace first) |
| M7 — Hosting, networking and integrations | Local services, authenticated APIs, SSH/SFTP, LAN access, optional remote exposure, Ternux and MCP adapters | Services off by default, authenticated and independently removable |
| M8 — Production hardening and release | Performance/thermal tuning, compatibility, security, accessibility, localization, recovery, signing and staged release | Security review, device qualification, rollback rehearsal and owner acceptance pass |

## Milestone rules
1. Code merged does not by itself complete a milestone.
2. Each implementation milestone is built in GitHub Actions/CI and delivered as an identifiable APK; local builds are not required in the current phase. The owner tests the exact APK and returns a diagnostic export and acceptance report.
3. CI success proves buildability, not device/runtime acceptance.
4. Exit gates require tests and evidence appropriate to the capability.
5. Device evidence records model, Android build/API, OEM firmware, method and date.
6. Unsupported behavior is documented, never hidden.
7. Scope changes update the feature catalogue, roadmap, progress and relevant ADRs.
8. M0 must close before architecture-baselined implementation is treated as approved; M0 is now closed.

## Cross-cutting workstreams

The following requirements span multiple milestones and must not be hidden inside a single feature:
- Android capability broker, Shizuku fork adapter and Accessibility policy: M0 research, M1 integration foundation, M5 lifecycle use, M8 qualification.
- Linux userspace engine and rootfs lifecycle: M0 feasibility research/ADR, M2 implementation and owner APK acceptance, M6 package/workspace integration, M8 compatibility qualification.
- Multi-domain local AI agents: M0 tool-domain threat model, M1 native capability broker, M2 workstation tool adapters, M4 local inference, M5 Android/workstation automation, M6 AI-assisted developer workflows, M7 optional adapters and hosting.
- CPU/GPU/NPU compute and media rendering: M0 provider research, M3 backends, M4 AI and generation workloads, M8 sustained qualification.
- Hosting and service exposure: M1 security foundation, M5 lifecycle supervision, M7 LAN/remote adapters, M8 security qualification.

These workstreams do not change the milestone order. M0 exit criteria include owner-reviewed ADRs, security/privacy boundaries, source-based engine feasibility evidence and measurable acceptance criteria; runtime qualification is performed in the implementing milestones.

## Standalone implementation policy

DroidNux owns its complete local AI and workstation stack. Implementation milestones M1–M8 must deliver independently buildable, testable and operable capabilities. Do not introduce mandatory dependencies on another app, repository or runtime. Optional adapters may be evaluated only when they provide measurable time or maintenance savings, remain replaceable, and do not block the standalone implementation. The default plan is to implement and qualify DroidNux-owned components.

