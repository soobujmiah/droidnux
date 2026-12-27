# E21 — GPU round 4 (`n_ubatch=1`) + AI-12 pre-flight + NET-02 lite (`0.6.7-m5`, code 26)

**Branch:** `arena/7d31133c-droidnux` from `d489336` (PR #34 merge, `0.6.6-m5` code 25).
**Trigger:** owner export **E20** (fresh-process GPU-first still incoherent; strengthened probe
correctly fell back to CPU). Owner direction: fix GPU permanently **and** keep shipping other
features in parallel — do not block on GPU.

## GPU-07 round 4 — the permanent workaround for an unfixed upstream bug

Investigation against pinned `llama.cpp 7b923e60` (`ggml-vulkan.cpp`) plus upstream issue
research (#30654, #30106, #25734):

- All 16 `GGML_VK_DISABLE_*` names are spelled exactly as upstream reads them, and the JNI
  constructor applies them before first enumeration (CMake macro verified). Env application
  was **not** the remaining bug.
- **#30654**: on Adreno 830/840 (same driver family as the owner's Adreno 825), quantized
  `MUL_MAT` returns wrong results for n≥2 tokens; n=1 passes for every quant type. No env
  combination avoids it; the issue died by stale-bot, so it is unfixed upstream.
- Mechanism: prefill writes wrong hidden states into the KV cache at ubatch>1; decode (n=1)
  is correct but starts from a poisoned context → confident multilingual salad at full speed.

Fix shipped in `llama_jni.cpp`:

- **`n_ubatch = 1` for every GPU load** (`gpu_ubatch_cap()`), replacing the E15 32-token and
  E19 16-token caps. Every matmul becomes decode-shaped. Generation speed is unchanged
  (decode was always n=1; ~34 tok/s on this device); prefill runs token-by-token at decode
  speed (~4–6 s for a typical chat turn's new tokens — the accepted correctness cost).
- The 16-knob precision-safe set, flash-attention-off + KV-offload-off in safe mode, and the
  2.25x+768 RAM gate are unchanged.
- **Probe telemetry**: every GPU load now logs `GPU probe sample: tokens=… tuning=[tuningEnvSet=16/16 …]
  text="…"` (native env proof via the new `nativeVulkanTuningStatus` JNI + the probe's own
  output excerpt). E22 will show definitively whether ubatch=1 fixed numerics, and if not,
  exactly what the GPU sampled.
- The load-time probe remains the gate: if even n=1 matmuls are wrong on some driver, the
  latch trips and chat continues on CPU — never garbage.

GPU-07 stays `IN_PROGRESS` until E22 reports a coherent GPU answer and `gpu_parity=MATCH`.

## Parallel features (shipped alongside, per owner direction)

- **AI-12 backend-compatibility pre-flight** (`ModelCompatibilityEstimator`, core): predicts
  CPU-load footprint, the exact `GpuOffloadPolicy` GPU gate result and a verdict
  (`GPU_RECOMMENDED` / `CPU_ONLY` / `RUNTIME_PLANNED` / `TOO_LARGE_FOR_RAM`) from GGUF header
  category + file size + device RAM. Shown on every Model Store card and logged (`Pre-flight:`)
  at SAF import. Unit tests use the E20 device numbers (0.5B/1.5B GPU-recommended, 1100 MiB
  checkpoint CPU-only, 7B CPU-only, embeddings/projector/ONNX runtime-planned).
- **NET-02 lite**: store downloads ≥256 MB open a consent dialog with the exact model name and
  size before any byte moves (the Wi-Fi-only toggle half remains open).
- **Evidence logs**: terminal key-bar saves log `Terminal key bar saved: keys=…` (TERM-05
  checklist instruction updated to the E19 dialog), Stop All logs
  `trigger=user_stop_all …` under the `supervisor` tag (SYS-01 auto-evidence), and import-time
  pre-flight lines make exports self-describing.

## E22 owner test script

1. **GPU build, fresh process:** do not load anything on CPU first. Load `qwen2.5-0.5b-q4_0`
   (GPU auto-on): expect the GPU badge **ACTIVE**, coherent chat, and a log line
   `GPU probe sample: … tuning=[tuningEnvSet=16/16 …] text="…one sensible sentence…"`.
   Then import/load `qwen2.5-1.5b-q4_0` GPU-first and run the extended benchmark with the model
   loaded: **`gpu_parity=MATCH` + `ai_llm_backend_coherence=PASSED` closes GPU-07.**
   If the probe trips instead, the exported probe-sample line shows what Vulkan actually produced.
2. **Terminal Keys:** open the dialog → add `F5` and `KP_5` from the palette, remove one key
   with ×, press-and-hold-drag a row, Save. Confirm the bar order and the `Terminal key bar saved` log.
3. **Store:** check the compat line on cards (0.5B → “GPU-ready on this device”, Mistral 7B →
   “CPU only on this device”, nomic-embed → runtime-planned line only). Tap Download on
   Mistral 7B → size-confirm dialog appears → Cancel (nothing downloads).
4. **Remote:** opt-in ON → pick a provider (single-line) → paste a real key → **Verify key &
   fetch models** → pick from the list → chat. A wrong key should show the redacted HTTP error.
5. **Stop All:** lock one tab, tap Stop All, confirm the locked tab survives.
