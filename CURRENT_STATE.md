# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-0.6.5-m5-e17-terminal-lock-custom-keys-gpu-rootcause-online-optin
strategic_priority: GPU-07 + answer quality — E8 proved the failure was not GPU-only: the 0.5B checkpoint looped on both backends because sampling had no repetition penalty and the prompt (1636 tokens) was far beyond what a 630M model can follow. 0.5.9-m4 fixes sampling, prompt size, history depth and the throughput measurement, and moves typing into the terminal itself (Termux model).
main_head: 22df3be # PR #31 (0.6.4-m5, code 23) — the build owner export E16 tested; 0.6.5-m5 (code 24) is this change set
active_branch: arena/510841f5-droidnux
candidate_version: 0.6.5-m5 (versionCode 24) — E16 (0.6.4-m5-gpu-debug) proved the Vulkan coherence probe fails again and the chat header lies about the backend. 0.6.5-m5 (a) fixes the terminal lock button (one button transforms in place; locked tabs show no close button) and replaces the key-order list with user-created custom shortcut buttons, (b) makes the chat header show the real backend (CPU/GPU/API) and handles mid-chat model switches with an explicit stop-and-switch confirm, (c) root-causes the GPU precision-safe failure in native code (env tuning now applied pre-enumeration via a JNI constructor; device re-verification still pending, GPU-07 stays IN_PROGRESS), and (d) adds opt-in networking behind a default-OFF master switch: any-provider remote chat (AI-17) and a categorized Model Store (AI-18)
maturity: M0–M3 + M4 CPU LLM (0.5.4-m4, Schema v5 benchmark export device-confirmed by owner export E4) + M4 GPU LLM offload build/runtime (0.5.5-m4 ggml-vulkan + shaderc) — GPU numerics on Adreno 825 still incorrect, tracked as GPU-07 and gated so it can no longer produce a garbage answer without a label
technical_authority: live repository soobujmiah/droidnux
last_verified: 2026-12-26
evidence_level: 0.6.1-m5 CI 51907442782 PASS and 0.6.2-m5 CI 51918398922 + 51918394684 PASS. Owner device evidence: E11 under docs/testing/evidence/0.6.1-m5-device-2026-12-26/ (CPU build answers, Bangla OK, Close-All fixed, benchmark verified 30 / passed 7 / failed 0) and E12 under docs/testing/evidence/0.6.1-m5-gpu-device-2026-12-26/ (GPU build babbles; after a Vulkan session the CPU model in the same process babbles too, top-1 probability 0.0052; suite verified 28 / failed 2). 0.6.2-m5 and 0.6.3-m5 are CI-only evidence until the next owner export
uncensored_by_design: 0.6.2-m5 — the app adds no topic restriction, no prohibition list and no privacy/use policy of its own. `AssistantPrompt.Policy.OPEN` (default) tells the model to answer whatever the user asks and to write code or long answers when needed; only the output language and "no invented measured numbers" rules survive. `Policy.GUARDED` keeps the old rule set behind an explicit switch in the AI settings sheet. `AgentPolicyBroker` remains, and it gates *actions* (tool allow-list, risk tiers, confirmations, offline lock) — never content: `PromptInjectionGuard` inspects untrusted file/tool text only, and the user's own instruction is never filtered.
new_in_e12: in the GPU build, a CPU model loaded after a Vulkan session in the same process produced near-uniform first-token logits (top1=0.0052) and babble, while the CPU-only build of the same commit answered (E11). 0.6.3 frees the llama backend registry after the last unload in GPU builds only and reports `nearUniform=yes(top1=…)`; whether that is the fix is UNPROVEN until an export shows a healthy topLogits for a CPU model loaded after a Vulkan one.
active_blockers:
  - Production release signing secrets not configured in GitHub Actions (AUD-09, unsigned-release-not-installable)
  - API 29–35 physical-device coverage remains open (QUAL-01 IN_PROGRESS; AND-06 IN_PROGRESS; AUD-10)
  - GPU numerics on Adreno 825 are wrong (GPU-07): 0.5.8-m4 ships the precision-safe experiment, but "GPU works" stays unproven until a run reports gpu_parity=MATCH and ai_llm_backend_coherence PASSED
  - GPU offload is limited to <1 GiB checkpoints at 3x GGUF + 1024 MB free RAM until that parity run passes; 1.5B-and-up on the GPU stays impossible by policy
  - GPU load still pays gpuWarmupMs≈11.2 s of shader compilation (GPU-07 / GPU-03)
  - SM8735 missing from published Google LiteRT Qualcomm supported SoC list (verify QAIRT QnnTypes.h enum before NPU-02)
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; M6.5 GUI/Floating remains NOT_STARTED; NET-01 ADR flavor split remains open as hardening (0.6.5-m5 ships the default-OFF runtime opt-in gate instead)
  - E17 features (AI-17 remote providers, AI-18 model store, NET-05 opt-in gate) are IMPLEMENTED_UNVERIFIED until an owner device export exercises them with a real network + provider key
  - A 16x throughput cliff was observed inside one E7 session (1.66 tok/s vs 26.40 tok/s); 0.5.8-m4 attributes failures through gpu_latch_history instead of guessing — re-measure with the new fields
next_gate: owner installs 0.6.5-m5 (cpu and gpu builds) and exports E18 — (a) GPU build, fresh process: load Qwen2.5-1.5B with GPU on FIRST (before any CPU load) and check the coherence probe result + READY • GPU header badge; then CPU-model load after GPU and confirm no nearUniform babble, (b) terminal: lock a tab (button fills, close disappears), create a custom key button and press it, (c) start a long answer and tap Load on another model mid-generation (confirm dialog -> stopped -> new model), (d) opt-in: enable Online features, add a provider key, chat via API; download Qwen2.5-0.5B from the Store tab and load it. See docs/testing/evidence/0.6.5-m5-e17-2026-12-26/README.md
``````

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **211 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 39** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01..03` offline SAF scope, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05` hash + `dim=896` neural, `AGT-01..03`, `AGT-05..07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 3** (`AND-06`, `QUAL-01`, `GPU-07` — Vulkan numerics parity; E16 root-caused, 0.6.5-m5 fix awaits E18 device re-verification)
- **`IMPLEMENTED_UNVERIFIED`: 19** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, `AI-17`, `AI-18`, `NET-05`, `BENCH-01..12`)
- **`NOT_STARTED`: 150** (planned across `M4.x` – `M8`, incl. `M6.5`)

## Authoritative Entry Points

- Documentation graph & update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Step-by-step blueprint: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Consolidated device evidence & test reports: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · Raw archives: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
