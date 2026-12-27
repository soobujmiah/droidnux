# E24 — GPU verified fast mode + relaxed gates + multi-key failsafe rotation + Nara Router + terminal active-key visibility (`0.6.9-m5`, code 28)

**Branch:** `arena/e297f5b4-droidnux` from `38a9b434` (PR #36 merge, `0.6.8-m5` code 27).
**Trigger:** owner E23 device report (verbal; export pending): the small model (0.5B) now
loads and answers **on GPU** — the #30821 pin fix works on device — but (1) GPU speed is
*below* CPU, (2) the big model (1.5B) never activated the GPU, (3) latched terminal
shortcut keys (Ctrl/Alt) are not visibly distinct, (4) remote API works well and must not
stall behind GPU work. Owner direction: keep GPU improving **in parallel**, push the full
feature roadmap per build, add the **Nara Router** endpoint
(`https://router.bynara.id/v1`), and add **multiple API keys per provider with automatic
failsafe rotation** when one key hits its limit.

## GPU-07 round 6 — from "correct but slow" to verified-fast

Precision-safe mode (21 knobs off + `n_ubatch=1` + FA/KV off) was the right medicine for an
unknown bug, but it throws away most of the GPU: fp32 math, no MMVQ matvec, no dot-product,
no fusion, token-by-token prefill. Now that the actual miscompile (#30821) is fixed in the
pinned engine *and* the owner device proved coherent GPU output, speedup is earned back
**behind the probe**, not blindly:

- **Two tuning tiers** (JNI var list split; names verified against pin `6530e17a`):
  - *Always disabled (8):* cooperative-matrix family, graph replay, async, shader clock,
    FA flip — the paths with Adreno-specific failure history.
  - *Precision-safe-only speed set (13):* F16, BFLOAT16, BF16_NATIVE, MMVQ,
    INTEGER_DOT_PRODUCT, DOT2, GRAPH_OPTIMIZE, FUSION, MULTI_ADD, NARROW_MUL_MAT,
    STREAM_K, DESCRIPTOR_REUSE, HOST_VISIBLE_VIDMEM.
- **Verification ladder:** a process starts precision-safe (native default `true`) unless
  the persisted device flag `gpu_fast_mode.txt` (in `noBackupFilesDir`, next to the crash
  latch) says this device already passed. Safe-mode probe PASS → flag written → **next
  process** runs fast (envs are frozen at enumeration; the log says so honestly).
  Fast-mode probe FAIL → flag deleted (next process safe again), latch tripped, CPU reload.
  The 48-token probe runs on *every* GPU load, so fast mode can never chat garbage silently.
- **Fast-mode extras:** GPU `n_ubatch` 1 → 32 (prefill stops crawling token-by-token);
  flash-attention and KV-offload stay **off in both modes** until the subgroup-16 FA path
  earns its own verification.
- **Seeding move:** the E17 library constructor is replaced by seeding the mode flag from
  Kotlin at `Application.onCreate` (before any model can load) and applying envs on first
  backend init from that flag — the only mechanism that can differ per device history.
  Native default remains precision-safe, so any theoretical pre-seed load is still safe.
- **Telemetry:** probe lines now carry `tuningMode=fast|precision-safe` with the mode's
  expected count (`8/8` fast, `21/21` safe).
- **Gates relaxed** (owner-reported 1.5B refusal): size cap 1024 → **1536 MiB**, RAM gate
  2.25× → **2.0× + 768 MB** (`GpuOffloadPolicy`; estimator reads the same constants).
  The 1.5B-Q4_0 (1016 MiB) now needs ~2800 MB free — inside the ~3900 MB the device showed
  in E18/E19. 3B-class (≥1536 MiB) stays CPU until verified. Unit tests updated to the
  new numbers (`GpuOffloadPolicyTest`).

**Expected E24 shape:** first GPU load after install may run precision-safe (probe PASS
verifies the device and sets the flag); relaunch → fast mode, tok/s should exceed CPU.
If the 1.5B still falls back, the export's plan-reason line + probe sample show which
gate fired. GPU-07 closes when the extended benchmark reports `gpu_parity=MATCH` with
the 1.5B ACTIVE on GPU.

## Terminal active-key visibility

Armed Ctrl/Alt (and any selected shortcut chip) now render **solid `primary` fill,
`onPrimary` text, bold label** — previously `primaryContainer` tint was visually
indistinguishable from the resting `surfaceContainerHigh` (owner E23). Unlatch returns
to the normal chip instantly.

## Remote: Nara Router + multi-key failsafe rotation (AI-17)

- **Nara Router preset** added (`router.bynara.id/v1`, OpenAI-compatible, bearer key,
  fetch-models-first flow — no guessed default model name).
- **Key ring per provider:** the chat-settings sheet gains a key editor for the selected
  provider — masked rows (••••last4), Ready / cooldown-minutes status, remove buttons,
  and an add-key field (cap 10/provider). Storage: per-provider URL-encoded rings in the
  app's private DataStore (never logs/exports; only masked labels in logs). The legacy
  single key migrates into its provider's ring on first use, and the type-and-save flow
  auto-joins saved keys to the ring, so nothing about the E19 UX regresses.
- **Rotation:** chat tries usable keys in ring order; HTTP 429 parks the key 15 min,
  401/402/403 park it 60 min (persisted), and the next usable key answers the same turn.
  The answering key is re-synced into the legacy setting (diagnostics `remoteKeyPresent`
  stays truthful) and shown in the answer stats (`• key 2`). Policy is pure core code
  (`RemoteKeyRingPolicy`) with unit tests (`RemoteKeyRingTest`).

## Owner test script (E24)

1. Install **`0.6.9-m5-gpu-debug`** (uninstall the old build first).
2. **GPU speed ladder:** load Qwen2.5-0.5B-Q4_0 on GPU (chat a sentence; note tok/s).
   If the export probe line says `tuningMode=precision-safe`, fully close and reopen the
   app, load again — now expect `tuningMode=fast` and speed **above** the CPU figure.
   Then load **Qwen2.5-1.5B-Q4_0** (GPU should engage now) and run the **extended
   benchmark** — target `gpu_parity=MATCH` + coherence PASSED.
3. **Terminal:** latch **Ctrl**, then **Alt** — both chips must be solid-filled and
   unmistakable; tap again to unlatch.
4. **Remote failsafe:** open AI chat settings → pick a provider (Nara Router works) →
   add **two** keys in the key editor → Save → chat. When key 1 hits its limit the answer
   should still arrive (log: `Remote key limit … trying next key`); reopen settings and
   confirm key 1 shows a cooldown countdown. Remove a key to verify the editor.
5. Export diagnostics and send back (the E24 export also closes the E23 verbal report).
