# E28 — `0.6.12-m5` (code 31): graphics verified, GPU fast-first + crash isolation, thermal guard

Built from the owner E27 diagnostic export (`0.6.11-m5`, build `bd266adc`, exported
2026-12-27T18:59:46Z, Xiaomi 25053RT47C, Android 16/API 36).

## What the E27 export proved (keep)

- **Remote chat via Nara works**: `Remote generation ... ok=true http=200` twice
  (18:53:43Z, 18:57:45Z) after the E27 save fix. Key-ring doctoring (remove/re-add key) did not
  break the saved config.
- GPU precision-safe probe PASS ×2 on Qwen2.5-0.5B-Q4_0 with coherent output; CPU chat 7.80 tok/s.
- Extended benchmark: 30 verified / 0 failed / 1 unsupported (FP32 GEMM) / 1 unavailable (NPU) /
  1 not tested (graphics) over 40 cases; `gpu_parity=DIVERGE` because the GPU coherence leg came
  back non-word (`null`) deep into a long session — the E28 script below still asks for parity
  with a freshly loaded GPU model.
- The 1.5B Q4_K_M **died natively during its GPU load** (plan logged 18:31:39Z, process restarted
  18:31:44Z) while the 0.5B ran fine — and the global latch then blocked GPU for every model
  until a manual reset. That exact failure shape drives the E28 per-model crash mark.

## E28 changes (this build)

1. **GPU Graphics now verifies for real.** `gpu_graphics_frame_time` was NOT_TESTED because no
   frame workload existed. The Extended benchmark now runs an actual OpenGL ES render: offscreen
   640×360 pbuffer, animated fullscreen quad, 120 frames timed around draw+`glFinish`, centre
   readback every 30 frames whose checksum must change (proving the GPU rasterised new pixels).
   PASS → VERIFIED with ms/frame + FPS; any GL failure → FAILED with the reason. Never inferred
   from compute.
2. **GPU speed: fast paths first.** A GPU load no longer waits for a safe-mode PASS in an earlier
   process before trying fp16/MMVQ/ubatch=32 — it attempts fast immediately for its quant class
   (unless that class fast-failed before). The 48-token coherence probe still guards every load:
   fast failure → this class marked `failed:` and CPU reload now, precision-safe next process.
3. **One model crashing no longer blocks GPU for all.** If a previous process died during a GPU
   load, launch auto-recovery marks that exact model `crash:<file>` (it loads on CPU from then
   on), clears the global latch with a WARN log line, and other models keep offloading. The
   manual "reset latch" clears crash marks for a retry but keeps proven fast/safe verdicts.
4. **Thermal guard for local AI.** Live thermal status (fresh read, not the startup snapshot):
   SEVERE or hotter blocks local model loads and generation with a clear notice, and stops an
   in-flight answer cleanly (partial text kept, pill reads "Stopped: too hot"). A cool phone is
   never throttled — full speed is the default.
5. **Terminal shortcut bar (owner layout, 2 rows default).** Row 1: Esc Ctrl Alt Tab ↑ Home End
   ^C ^D ^L … Row 2: PgUp PgDn Ins ← ↓ → Del … — the ↑ sits exactly above ↓, ←/↓/→ at row-2
   positions 4-5-6, Home/End/^C visible on the first screen of row 1. Rows keep one-line chip
   size and scroll sideways. Stored E24/E27 defaults migrate automatically; custom orders are
   kept. Every tapped key now lights up solid-primary (~0.7s flash + live pressed fill), on top of
   the sticky Ctrl/Alt armed state.
6. **No more in-app ticker.** The floating top pill is removed. Statuses render as an inline
   dismissible card on Home. Finished long tasks (benchmark run, diagnostic export, integrity
   check) post ONE silent entry to the system notification shade (task notifications toggle) —
   nothing slides over the screen while you work.
7. **Benchmark history (new feature).** Every completed Extended run is listed on the Runtime
   screen (preset, date, verified/failed counts, duration, thermals), newest 20, persisted
   across restarts, with a Clear button — so per-build numbers can be compared without
   re-running the whole suite.
8. **Multi-chat polish.** The Chats picker now shows each session's title, last-message preview,
   message count + date, and a "Current" badge on the open chat; sessions can be renamed
   (persisted) from the row's edit button.

## Owner device test script (E28)

1. **Graphics**: Runtime → Extended benchmark (Standard) → the Graphics category headline must
   show a frame time + FPS with status VERIFIED (before: NOT_TESTED). It is also in
   `benchmarks` rows of the export as `gpu_graphics_frame_time`.
2. **GPU speed**: load Qwen2.5-0.5B-Q4_0 with GPU offload ON → probe log should show
   `tuningMode=fast` on this first load; chat and compare tok/s against CPU. Then load the model
   on GPU and run Extended benchmark **with it loaded** so `gpu_parity` can record MATCH.
3. **Crash isolation**: load Qwen2.5-1.5B-Q4_K_M on GPU once. If the app dies again, relaunch:
   the log must show `GPU crash auto-recovery`, the 1.5B must load on CPU with the
   GPU-unsafe explanation, and the 0.5B must still offload normally afterwards.
4. **Terminal**: open Terminal (fresh bar or reset keys) → two rows in the arrangement above;
   tap ↑, Tab, ^C — each lights up. Locked-tab ends at the lock disc (unchanged).
5. **Notices**: run a benchmark with task notifications ON → no pill appears; after completion
   exactly one silent notification sits in the shade. Trigger any status (e.g. lock a tab) →
   the notice appears as a card on Home, not floating.
6. **History**: after the run, Runtime → Benchmark history lists it; restart the app → still
   there; Clear empties it.
7. **Chats**: Chats button → rename a session, check preview + Current badge; restart → the
   name persists.
8. **Thermal**: nothing to do while cool. (If the phone ever reaches SEVERE thermal during a
   long GPU chat, generation stops with "Stopped: too hot" instead of cooking further.)
9. Export and send the diagnostic again — target: `gpu_graphics_frame_time=VERIFIED`,
   `gpu_parity=MATCH`, fast-mode GPU tok/s at/above CPU, zero errors.
