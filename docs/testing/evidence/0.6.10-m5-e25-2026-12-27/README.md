# E25 evidence — 0.6.10-m5 (code 29) — 2026-12-27

Builds on E24 (PR #37, `0.6.9-m5`): probe-verified GPU fast mode, 2048 MiB GPU size
cap, 2.0x+768 MiB RAM gate, multi-key failsafe rotation + Nara Router preset,
terminal active-key solid fill.

## Why this build exists (E23 diagnostic audit)

Owner's full E23 export (Xiaomi 25053RT47C, Adreno 825) proved GPU numerics fixed
(probe PASS x2, coherent output, Bangla OK) but exposed three gaps:

1. **GPU chat speed.** Safe-mode GPU decode measured 7.06 tok/s (benchmark) yet
   chat TTFT dominated (3745 ms; 0.18-1.51 tok/s end-to-end) because prefill runs
   at `n_ubatch=1` with fp32/no-MMVQ safe settings. E24's probe-verified fast mode
   (13 safe-only envs unset, `n_ubatch=32`) is the fix path; this build verifies it.
2. **"Large model" refused on GPU.** The owner's 3B
   (`llama-3.2-3b-instruct-q4_k_m.gguf`, 1925 MiB) hit `GPU_SIZE_OVER_CAP` at the
   old 1024 MiB cap. Cap is now 2048 MiB; the 2.0x+768 MiB RAM gate (4604 MB free
   for this file) is the binding safety check — on the E23 device (4191 MB free at
   export) the gate correctly refuses and CPU runs instead.
3. **Parity unreachable.** `gpu_parity` stayed UNKNOWN even with healthy GPU output
   because the CPU comparison leg only ran when GPU output was incoherent. The leg
   now runs whenever the GPU is active (E25 fix below), restoring the GPU session
   afterwards when the GPU output is healthy.

## E25 changes

- **Parity leg always runs on GPU** (`DroidNuxViewModel` coherence probe): CPU
  reference generation + greedy comparison executes for healthy and unhealthy GPU
  output alike; `MATCH`/`DIVERGE` recorded in `llmParityStatus` and exported as
  `ai_platform.gpu_parity`. Healthy GPU -> GPU session restored for remaining
  suite cases; incoherent GPU + coherent CPU -> CPU kept (existing behaviour);
  CPU reload/sample failure -> GPU session restored instead of stranding CPU.
- **Master Offline Mode (AGT-07 user surface), default OFF.** New persisted
  `offlineMode` setting (default false — this remains a normal full-access test
  build per owner direction; restriction decisions come later). When ON:
  remote-chat launch refused, provider model-list fetch refused, store downloads
  refused, and the agent broker's `offlineOnly` lock engages (synced from the
  persisted flag in the settings collector, only on flag change so the manual
  agent-lock switch survives unrelated edits). Settings -> AI & Privacy ->
  "Offline Mode (whole app)" toggle, persisted across restarts.
- **Notification runtime permission wired.** The task-notifications toggle now
  requests `POST_NOTIFICATIONS` on Android 13+ and persists the grant outcome
  instead of silently storing a preference the OS would ignore.
- **Permissions posture (storage/network groundwork).** Manifest stays
  least-privilege: `INTERNET` + `POST_NOTIFICATIONS` only. Storage access remains
  SAF-based (user-picked documents/folders) by design — no broad storage
  permission is requested on modern Android. Network features stay behind the
  existing opt-in plus the new master Offline Mode.

## Owner test script (this build)

1. Native/GPU: load the 1.5B model on GPU, run Extended benchmark. Expect
   `gpu_parity=MATCH` in the export, coherent prose, and (after one successful
   safe-mode probe process) fast-mode speeds on the next launch.
2. Load the 3B Q4_K_M: preflight should no longer say GPU_SIZE_OVER_CAP. If free
   RAM < 4604 MB the gate refuses with the MB figure — that is correct; free RAM
   (close other apps) and retry to attempt GPU.
3. Offline Mode: Settings -> AI & Privacy -> toggle ON. Remote chat attempt and
   store download must refuse; local chat still works. Toggle OFF -> remote
   works again. Restart app -> mode persists.
4. Notifications: Settings -> toggle task notifications ON -> system permission
   dialog appears; grant -> switch stays on.
5. E24 items still apply: terminal active-key fill, two-key rotation, CPU
   spot-check. Export diagnostics and share.

## Chat UI polish (same build, owner screenshot 2026-12-27)

The owner's E23 screenshot showed remote answers rendering raw Markdown
(`###`, `---`, `>`, `*...*`) and the Ctx/usage/Out strip reading unevenly.
Fixed in this build:

- `ChatMarkdownParser` now emits typed blocks (heading, divider, quote,
  list items, pipe table) alongside prose/code, with unit tests; invalid
  tables fall back to verbatim prose.
- Assistant rendering: scaled heading styles, hairline rules, left-barred
  italic quotes, real bullet/numbered lists, scrollable monospace tables;
  inline formatter extended to italic/strike/links with nesting.
- Assistant bubbles: softer container + hairline border; metadata row
  (copy/backend/stats) pinned to one line.
- Status strip: Ctx pill left, usage pill centre, Out pill right at fixed
  anchors; clear-chat button keeps a constant slot (disabled while empty
  or generating) so Out never jumps; hairline usage meter under the strip.
- Composer placeholder follows the active backend ("Message your offline
  model…" locally, "Message your AI provider…" on API chats).

Whole-app UI reorganization continues screen-by-screen after this build's
device pass; Settings already gained the master Offline Mode grouping in
this round.

## Automated evidence

CI on the PR: host C tests, SPIR-V regen check, unit tests (incl. new 3B
gate-binding and >=2048 MiB cap tests), lint, debug APK packaging. Strings
452 EN / 452 BN.
