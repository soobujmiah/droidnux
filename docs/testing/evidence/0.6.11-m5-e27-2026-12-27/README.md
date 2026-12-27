# E27 evidence — 0.6.11-m5 (code 30) — 2026-12-27

Over the owner E25 export (0.6.10-m5, 2026-12-27T16:52Z, commit 85b67595,
main CI run 52135798252). That export verified: Offline Mode toggles sync
and persist; 3B preflight correctly RAM-gate refused (4618 MB needed);
Nara model fetch verified (52 models, keyVerified=true); GPU safe-mode
probe PASS x3, coherent chat, but 0.4-4.5 tok/s vs CPU 20-30 tok/s.
It also exposed the defects below.

## What E25 proved broken (owner report + log audit)

1. **Fast-mode attempt poisoned everything.** The one fast attempt
   (1.5B Q4_K_M, ~16:38Z) failed its probe and revoked the GLOBAL fast
   flag, including the proven 0.5B Q4_0 class. GPU speed therefore
   never survived a round trip. Safe-mode slowness itself is structural
   (n_ubatch=1 prefill + fp32/no-MMVQ decode paths off), not a bug:
   decode speed requires the fast paths, numerics require the probe.
2. **Remote chat could not be enabled in practice.** Log 16:49:42Z:
   saved with enabled=false. Causes: (a) only the remote section's own
   small Save persisted the draft — the sheet's primary Apply did not;
   (b) toggling master Online features off permanently parked
   remoteChatEnabled=false in DataStore. Launch gates already re-check
   opt-in/offline at call time, so parking was redundant and harmful.
3. **Benchmark procedure:** extended suite ran with no model loaded
   (coherence/bangla NOT_TESTED), so gpu_parity stayed UNKNOWN.

## E27 changes

- **Per-quant-class GPU tuning verdicts.** `gpu_fast_mode.txt` now holds
  `fast:<class>` / `safe:<class>` / `failed:<class>` lines. Safe PASS
  records the class; a later first-load attempts fast paths for that
  class only; a fast failure marks only that class (it then loads
  precision-safe instead of repeating the failure). Bridge tracks the
  requested mode + any-load-attempted so the pre-enumeration choice is
  made per class; CPU-first loads keep the Application-seeded mode.
- **Remote-save fix.** Primary Apply persists the remote draft too;
  sheet drafts are keyed to saved settings; master opt-in toggle no
  longer parks remoteChatEnabled; saving while parked banners the
  reason; local-model sheet sections collapse behind one row while
  remote chat is drafted on.
- **Multiple chat sessions.** Chats button in the stats strip opens a
  picker (new/open/delete, newest first, titles from first user turn).
  Sessions persist as capped JSON in DataStore (20 sessions x 300
  messages, ~1.2 MB ceiling with oldest-first trim), debounce-saved.
  Switching is refused mid-generation; deleting the active chat falls
  back to the newest remaining.
- **Terminal polish.** Locked tab ends at the filled lock disc (no
  reserved empty slot trailing it); unlocked tabs unchanged. Shortcut
  rows at 2-3 lines keep the one-line chip size (min 40dp, per-row
  horizontal scroll) instead of weight-squeezing every key on screen.
- **Answer presentation.** Backend/stats under an answer are now tidy
  pills (dot colour = CPU/GPU/API path). Code fences may carry a title
  (```kotlin:Main.kt) shown as the card header — groundwork for
  agent-style file/code answers. Parser unit-tested.
- **Store +4 verified entries (20 total).** SmolLM2-360M Q8_0
  (386,404,992 B), Qwen2.5-0.5B Q8_0 (675,710,816 B), Qwen2.5-0.5B Q4_0
  (428,730,208 B — the owner's device-proven file), Gemma-3-1B Q4_K_M
  (806,058,496 B). Sizes fetched from publisher listings 2026-12-27.
  Diffusion/TTS stay unlisted until runtimes exist (no fabricated files).

## Owner test script (this build)

1. GPU ladder: load 0.5B Q4_0 (safe pass records q4_0) -> relaunch ->
   fast attempt for q4_0 (probe log tuningMode=fast, tok/s above safe).
   Load 1.5B Q4_K_M (precision-safe first; a fast failure now marks
   only q4_k). Run Extended benchmark WITH a GPU model loaded:
   gpu_parity=MATCH closes GPU-07. 3B below 4618 MB free stays CPU
   (correct gate behaviour).
2. Remote: chat settings -> Use remote chat ON -> primary Save once
   (log enabled=true) -> chat via Nara. Toggle master Online features
   off/on: the preference must survive.
3. Chats: Chats button -> New chat -> send -> switch back; restart
   app: both sessions persist.
4. Terminal: locked tab has no trailing empty slot; shortcuts at
   2-3 lines keep one-line chip size per row.
5. Answers: a ```kotlin:Main.kt fence shows the file-name header;
   backend/stats pills tidy.
6. CPU spot-check. Export diagnostics.

## Automated evidence

CI on the PR: host C tests, SPIR-V check, unit tests (incl. parser
fence-title test and 20-entry catalog assertion), lint, APKs.
Strings 457 EN / 457 BN.
