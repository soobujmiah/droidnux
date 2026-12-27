# DroidNux Current State

```yaml
project: droidnux
repo: soobujmiah/droidnux
status: m4-active-0.6.7-m5-e21-gpu-ubatch1-per-30654-compat-preflight-download-consent
strategic_priority: GPU-07 + answer quality — E8 proved the failure was not GPU-only: the 0.5B checkpoint looped on both backends because sampling had no repetition penalty and the prompt (1636 tokens) was far beyond what a 630M model can follow. 0.5.9-m4 fixes sampling, prompt size, history depth and the throughput measurement, and moves typing into the terminal itself (Termux model).
main_head: d489336 # PR #34 (0.6.6-m5, code 25) — the build owner export E20 tested; 0.6.7-m5 (code 26) is this change set
active_branch: arena/7d31133c-droidnux
candidate_version: 0.6.7-m5 (versionCode 26) — E20 (fresh-process GPU-first) proved GPU still incoherent even with all 16 precision-safe envs, while the strengthened probe correctly trips to CPU. Root cause per upstream llama.cpp #30654 (stale-closed, unfixed): quantized MUL_MAT is wrong on Adreno for n>=2 tokens, correct at n==1. 0.6.7-m5 (a) forces GPU n_ubatch=1 (decode-shaped matmuls; generation speed unchanged, prefill token-by-token), keeps the 16-knob safe set, and logs native env state + probe sample on every GPU load, (b) ships AI-12 backend-compatibility pre-flight (store-card line + import-time Pre-flight log, same numbers as GpuOffloadPolicy), (c) NET-02 lite: >=256MB store downloads confirm with exact size first, (d) evidence logs for TERM-05 (key-bar saved) and SYS-01 (Stop All trigger)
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
  - GPU offload is limited to <1 GiB checkpoints at 2.25x GGUF + 768 MB free RAM until that parity run passes (E19; the E7-killed 1100 MiB checkpoint stays size-blocked). E21: GPU prefill is forced to 1-token micro-batches (#30654) — prefill is decode-speed, generation unchanged
  - GPU load still pays gpuWarmupMs≈11.2 s of shader compilation (GPU-07 / GPU-03)
  - SM8735 missing from published Google LiteRT Qualcomm supported SoC list (verify QAIRT QnnTypes.h enum before NPU-02)
  - L1 Linux distros (ADR-0002 zproot MIT vs PRoot GPL-2.0, LNX-03) pending device spike under M6; M6.5 GUI/Floating remains NOT_STARTED; NET-01 ADR flavor split remains open as hardening (0.6.5-m5 ships the default-OFF runtime opt-in gate instead)
  - E17/E19/E21 features (AI-17 remote providers + model discovery, AI-18 expanded store, AI-12 compat pre-flight, NET-02 download consent, NET-05 gate, terminal Keys palette/drag-reorder, GPU ubatch=1 path) are IMPLEMENTED_UNVERIFIED until the E22 owner device export exercises them
  - A 16x throughput cliff was observed inside one E7 session (1.66 tok/s vs 26.40 tok/s); 0.5.8-m4 attributes failures through gpu_latch_history instead of guessing — re-measure with the new fields
next_gate: owner installs 0.6.7-m5-gpu-debug and exports E22 — (a) GPU build fresh process: load Qwen2.5-0.5B-Q4_0 FIRST (GPU auto-on), confirm GPU badge ACTIVE + coherent chat + probe sample log (tuningEnvSet=16/16); then load Qwen2.5-1.5B-Q4_0 GPU-first and run the extended benchmark (gpu_parity=MATCH + coherence PASSED is the GPU-07 gate); if the probe trips again, the log line shows whether envs landed and what the GPU actually sampled, (b) terminal Keys: add F5/KP_5 from palette, remove one, press-and-hold drag reorder, save (log records it), (c) store: check compat lines (0.5B GPU-ready, Mistral CPU-only), tap Download on Mistral 7B and confirm the size dialog, cancel it, (d) remote: opt-in ON, pick provider, Verify & fetch models with a real key, chat
``````

## Canonical Feature Inventory (`docs/FEATURE_CATALOG.md`, **211 unique IDs, 1 master table, 0 duplicates**)

- **`VERIFIED`: 39** (11 M1 + 7 M2 [`LNX-01` = store/contract scope] + 7 M3 + 12 M4: `AI-01..03` offline SAF scope, `AI-04` CPU `llama.cpp v1.2.0`, `AI-05` hash + `dim=896` neural, `AGT-01..03`, `AGT-05..07`, `SEC-07`; scoped to CI + Xiaomi `25053RT47C` / Android 16 API 36 debug APK)
- **`IN_PROGRESS`: 3** (`AND-06`, `QUAL-01`, `GPU-07` — Vulkan numerics parity; E20 still failing, 0.6.7-m5 ubatch=1 (#30654) awaits E22 re-verification)
- **`IMPLEMENTED_UNVERIFIED`: 21** (`NPU-01`, `AI-06`, `AI-07`, `AI-08`, `AI-12`, `AI-17`, `AI-18`, `NET-02`, `NET-05`, `BENCH-01..12`)
- **`NOT_STARTED`: 148** (planned across `M4.x` – `M8`, incl. `M6.5`)

## Authoritative Entry Points

- Documentation graph & update matrix: [`docs/DOCUMENTATION_MAP.md`](docs/DOCUMENTATION_MAP.md)
- Single master feature table: [`docs/FEATURE_CATALOG.md`](docs/FEATURE_CATALOG.md)
- Step-by-step blueprint: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Live ledger: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Consolidated device evidence & test reports: [`docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](docs/testing/DEVICE_EVIDENCE_AND_TEST_REPORTS.md) · Raw archives: [`docs/testing/evidence/README.md`](docs/testing/evidence/README.md)
- Repository audit (`AUD-01..10`): [`docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md`](docs/research/FULL_REPOSITORY_AUDIT_2026-12-24.md)
