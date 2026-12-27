# E23 — llama.cpp pin bump `6530e17a` (Adreno pack/unpack fix) + terminal tab lock layout fix (`0.6.8-m5`, code 27)

**Branch:** `arena/66c350da-droidnux` from `9d0e9abf` (PR #35 merge, `0.6.7-m5` code 26).
**Trigger:** owner export **E22** (2026-12-27, Xiaomi `25053RT47C`, Adreno 825): fresh-process
GPU-first Qwen2.5-1.5B-Q4_0 still sampled multilingual salad (`sed 请cap 以免electachoachua…`,
176 chars / 3 words) → probe tripped latch → CPU reload healthy (`Hello`@0.9947).
Telemetry proved `tuningEnvSet=16/16 tuningApplied=1 precisionSafe=on missing=none`.

## Owner question: "can this phone's GPU do LLM at all?"

**Yes.** Two facts on this exact device: (1) DroidNux's own SPIR-V broker kernels executed on the
Adreno 825 with verdict `gpu-vulkan-spirv=CORRECT_EXECUTION` in the E22 extended benchmark —
the GPU computes correctly when given correct shaders. (2) Games/other apps use the GPU through
graphics APIs; LLM inference needs *compute* shaders, a different code path in ggml-vulkan.
The blocker was never the hardware: our pinned ggml-vulkan build contained a shader pattern
(8-bit vector pack/unpack in the quantized dequant path) that this Qualcomm driver miscompiles.
Upstream fixed exactly that on 2026-12-19 — **after** our Dec-16 pin. This round ships that fix.

## GPU-07 round 5 — pin bump to the Adreno fixes

E22 killed the last env-knob theory: with all 16 disables proven applied pre-enumeration and
every matmul decode-shaped (`n_ubatch=1`), output was still salad. So wrong logits occur at
n=1 in pin `7b923e60` — the #30654 "n≥2 only" framing is insufficient on this driver.
Upstream `ggml-vulkan.cpp` history since the pin (`gh api` audit, 2026-12-27):

| Commit | Date | Fix |
|---|---|---|
| `055a5ff6` #30821 | Dec 19 | **avoid 8-bit vector pack/unpack, which miscompiles on multiple Qualcomm Adreno GPUs** |
| `a2f6dc2c` #35202 | Dec 22 | add missing copy sync |
| `147ebbd5` #35601 | Dec 23 | one-warp mul_mat_id tiles for Adreno cooperative-matrix |
| `c3fb6724` #35596 | Dec 23 | submit more often on Qualcomm (GPU timeout) |
| `6530e17a` #34727 | Dec 24 | cap large-head scalar attention on the Qualcomm Android driver |

Safety verification before bumping (same audit): public `llama.h` diff `7b923e60..6530e17a`
contains **zero removed/changed declarations** we use (additions + comments only); all 16
existing `GGML_VK_DISABLE_*` names still exist at the new pin; post-`6530e17a` Vulkan commits
(iq mmvq, GATED_DELTA_NET, bf16 FA cast, DGX memory) are irrelevant to Q4_0/Qwen2.5 and were
deliberately excluded. Cherry-pick was rejected: the fix conflicts across intermediate commits
(codegen refactor), while the pin bump is one verified line in CI.

Changes (`llama_jni.cpp` + workflow):

- `LLAMA_CPP_COMMIT` → `6530e17ae042d7220bd28ae911a00053c9dca426` (v1.2.0+qcom). Cache key
  follows the commit automatically.
- Precision-safe knobs 16 → **21**: added `GRAPH_REPLAY`, `ASYNC`, `SHADER_CLOCK`,
  `HOST_VISIBLE_VIDMEM`, `BF16_NATIVE` (each verified present in the new pin's source).
  Telemetry denominator is computed from the array, so expect `tuningEnvSet=21/21`.
- `n_ubatch=1`, FA-off, KV-offload-off, RAM gate, 48-token probe + latch unchanged.

## Terminal tab lock layout fix (owner E22 report)

Tapping a tab's lock button covered the tab name and elongated the chip (owner had renamed a
tab to a long `Shell 1jvjbibin…`). Cause: the name sized intrinsically up to 120dp, and
locking removed the close button, letting the name stretch into the freed space and shifting
the drag-slot maths. Fix in `TerminalScreen.kt`:

- Name gets a **fixed 96dp slot**, ellipsized (`TextOverflow.Ellipsis`) — never covered,
  never stretches the chip; long names truncate with `…` instead.
- Locked tab keeps an invisible 24dp spacer where the close button was → **identical chip
  width locked/unlocked**, lock button always immediately after the name.
- Drag pitch corrected to the now-fixed geometry (156dp chip + 6dp spacing = 162dp).

## Owner test script (E23)

1. Install **`0.6.8-m5-gpu-debug`** (uninstall the old build first).
2. **GPU first (fresh process):** open AI chat, load **Qwen2.5-1.5B-Q4_0** first. Expect:
   GPU badge **ACTIVE**, coherent English answer (ignore minor repetition — small models do
   that), and in the diagnostic export the probe line `tuning=[tuningEnvSet=21/21 …]` with a
   readable sample. Then run the **extended benchmark** — target: `gpu_parity=MATCH` +
   coherence PASSED (this closes GPU-07). If the probe trips again, note the probe sample
   text exactly; that is the evidence for the next round.
3. **Terminal tabs:** rename a tab to a long name (e.g. `Shell 1jvjbibin…`), lock it — the
   name must stay fully visible and the tab must not grow; unlock — same. Drag a tab
   left/right to confirm reordering still lands correctly.
4. **Regression spot-check:** CPU chat once (healthy), Keys add/remove + save, Stop All with a
   locked tab present.
5. Export diagnostics and send back.

If GPU still trips on the new pin, the remaining suspects narrow to the subgroup-16 shared-
memory matmul tiles (#30106 family) — next round would patch or bypass those kernels directly,
with the probe telemetry to prove each step.
