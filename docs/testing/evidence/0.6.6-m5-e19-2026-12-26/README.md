# E19 — Owner feedback round + GPU round 3 (`0.6.6-m5`, versionCode 25)

**Branch:** `arena/1b5e1013-droidnux` from `d4cc05e` (PR #32 merge, `0.6.5-m5` code 24).
**Trigger:** owner diagnostic export **E18** (`0.6.5-m5-gpu-debug`, run `52015653245`, 2026-12-26T22:53:33Z)
plus owner feedback (Bengali) on the E17 UI.

## What E18 proved (and what it did not)

E18 exercised the `153b` Same-process CPU→GPU sequence: the 0.5B checkpoint GPU-loaded, the
load probe said PASS, and then real chat prompts produced garbage (`FOREIGN_SCRIPT_CONTAMINATION`,
near-uniform top logits) while the same checkpoint answered coherently on CPU (`Hello`, P≈0.99).
The extended benchmark agreed: GPU speed 34.64 tok/s but coherence FAILED and `gpu_parity=DIVERGE`.
By then the latch had TRIPPED and the final state was CPU READY — with the Bangla quick-check
failing on CPU afterwards too (same device, late-night thermal state is a possible confound that
E20's fresh-process run will separate).

Three root causes were visible in E18's own numbers:

1. **The load probe lied.** `gpuProbe=PASS` came from a 12-token, one-word probe. The benchmark's
   48-token greedy coherence case is what actually catches this class of failure.
2. **The RAM gate refused the 1.5B on GPU.** `3 x GGUF + 1024 MB` needed ≈4072 MB against
   3880–4005 MB free, so the owner's main model never got an ACTIVE GPU session in E18.
3. **Precision-safe mode was still incomplete.** The E17 set (F16/COOPMAT/COOPMAT2/MMVQ/IDP/graph
   optimize) left ON: FUSION (graph-fuses mul+add patterns), MULTI_ADD, NARROW_MUL_MAT,
   STREAM_K, DESCRIPTOR_REUSE, DOT2, BFLOAT16, COOPMAT_MAINTENANCE1, FA_FLIP — plus llama.cpp's
   *defaults* `flash_attn_type=AUTO` and `offload_kqv=true` were still active on the GPU path,
   and the GPU micro-batch stayed at 32 tokens (two Adreno warp-groups per step).

## Changes in `0.6.6-m5`

### GPU (GPU-07 stays `IN_PROGRESS` until E20 reports parity `MATCH`)

- `llama_jni.cpp`: precision-safe env set grows 7→16 `GGML_VK_DISABLE_*` (all names re-verified
  against pinned `llama.cpp 7b923e60` `ggml-vulkan.cpp`); safe mode sets
  `flash_attn_type=DISABLED`, `offload_kqv=false`; GPU `n_ubatch` cap 32→16 (one Adreno subgroup).
- `GpuOffloadPolicy`: RAM requirement `2.25 x GGUF + 768 MB` (was 3x+1024); the `<1 GiB` cap is
  kept, so the E7-killed 1100 MiB checkpoint stays size-blocked (`policyApplied`).
- VM GPU probe now generates 48 greedy tokens for a one-sentence question and requires
  `LlmCoherence.evaluate` + the script guard to pass; incoherent → `GPU_PROBE_INCOHERENT`, latch
  trips, CPU takes over. (The probe costs ~1–2 s of GPU work per load.)
- GPU builds default auto-acceleration ON for fresh installs (`BuildConfig.GPU_LLM_OFFLOAD_BUILD`
  seeds the DataStore default; the owner's explicit later choice always wins). CPU artifacts keep
  it OFF. Priority label is now explicit in the Runtime UI: NPU (when a runtime is bundled) →
  GPU → CPU, with ACTIVE only when a model is actually loaded on that backend and FALLBACK when
  the latch tripped the GPU session onto CPU.

### Terminal Keys redesign (owner: "too complicated, reorder doesn't work")

- The Keys dialog is now the one place for everything: **On the key bar** (remove ×, or
  press-and-hold a row and drag to reorder), then an **Add a key** palette grouped
  Modifiers / Navigation / Symbols / Function / PC keys / Numpad / Ctrl combos / Alt combos /
  Shift+arrows that only ever lists keys **not already on the bar**. The catalog grows to ~50
  preconfigured PC-keyboard entries (F1–F12, Backspace/Enter, Alt+letters, Alt+arrows/Tab,
  KP0–9/KP ops, Shift+arrows, Ctrl+T/Y/W/Z/A/E/K/U…), so custom buttons are optional.
- Sticky Ctrl/Alt chips now fill when armed on both key-bar layouts (they were always unselected).

### Remote providers: key-first connection (AI-17)

- Provider selection is a **single-line button** that opens a scrollable picker; choosing a
  preset fills its endpoint (a custom-typed endpoint is never overwritten).
- New **Verify key & fetch models** action: with the network opt-in ON it calls the provider's
  model-list endpoint (`GET {base}/models` for OpenAI-compatible/Anthropic, `GET /v1beta/models`
  for Gemini; credentials in headers only, errors key-redacted). Success verifies the key against
  the live API and opens a model picker; the **model name field is now optional** and manual entry
  remains the fallback.
- A key-shape hint ("This looks like an Anthropic key — switch?") suggests, never forces, the
  matching provider (`sk-ant-`, `AIza`, `gsk_`, `sk-or-`, `xai-`, `sk-`).

### Model Store (AI-18): 16 entries + Recommended

- Eight exact-size entries added (Llama 3.2 1B, Gemma 2 2B, SmolLM2 1.7B, Qwen2.5-Coder 1.5B,
  DeepSeek-R1-Distill 1.5B, Mistral 7B v0.3, Qwen2.5 7B, all-MiniLM-L6-v2 ONNX INT8) — every file
  size verified against the publisher's Hugging Face tree on 2026-12-26. The official Qwen2.5-7B
  q4_k_m is **split** (3,993,201,344 + 689,872,288 B), so the bartowski single file (4,683,074,240 B)
  is used instead.
- Sub-type/variant labels (Coder, Reasoning-distilled, Vision-language, Embedding), a computed
  **Recommended** filter (`ModelStoreCatalog.recommendation` from exact size + device RAM), and an
  **NPU-supported** filter/tag for ONNX entries. The MiniLM entry honestly registers as
  runtime-planned (no ONNX runtime is bundled yet).

### Prompt (owner-visible correctness)

- `AssistantPrompt`'s online-opt-in parameter is now passed at every compose site (it existed in
  the core but was never wired), so the model is told the truth about network state.

## Tests

- Existing suites extended: `TerminalExtraKeysTest` (palette offers only missing keys, idempotent
  add, PC-catalog payloads incl. numpad/Alt/Backspace byte sequences), `RemoteChatAndStoreTest`
  (three model-list JSON shapes, `modelsUrl`/`normalizeBaseUrl`, key-shape detection, store of 16,
  recommendation bands), `GpuOffloadPolicyTest` (new gate numbers), plus the `terminal_keys_order`
  self-test step gained palette/PC-key checks. Full CI run is the gate (no local JDK in the sandbox).

## E20 owner test script (fresh process per build)

1. **GPU build:** cold-start, do NOT load anything on CPU first. Inference Runtime → the GPU row
   shows ACTIVE after loading Qwen2.5-1.5B-Q4_0 first; run the extended benchmark and confirm
   `gpu_parity=MATCH` + `ai_llm_backend_coherence=PASSED` (the GPU-07 acceptance). If the probe
   trips, the badge shows FALLBACK and chat continues on CPU — export `gpuProbe`/`gpu_latch_history`.
2. **Terminal:** Keys (drag icon) → Add `F5`, `KP_5`, `Alt+B` (already-on-bar keys must be absent);
   remove one with ×; press-and-hold a row and drag it; arm Ctrl via the bar and confirm the chip fills.
3. **Remote:** enable Online features → pick a provider (single line) → paste key → **Verify key &
   fetch models** → pick from the list → chat; then a wrong key to see the redacted error.
4. **Store:** Recommended filter on this device; NPU filter → MiniLM entry; download Llama-3.2-1B
   and load it.
