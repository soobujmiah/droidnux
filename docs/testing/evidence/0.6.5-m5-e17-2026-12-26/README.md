# E17 — 0.6.5-m5 change evidence (code-level; device run = E18)

Date: 2026-12-26 · Base: `0.6.4-m5-gpu-debug` (code 23, commit `22df3be`, build run `51952835404`) · Device evidence consumed: owner export **E16** (same build, Xiaomi `25053RT47C`, Android 16/API 36).

This directory records what changed in `0.6.5-m5` and why. It is **not** device verification:
every claim below is code-inspected and CI/unit-tested only. The matching device round is **E18**
(checklist at the bottom).

## What E16 proved

1. **GPU acceleration still does not work on this device.** The Vulkan coherence probe failed
   twice on `qwen2.5-1.5b-instruct-q4-0.gguf` (`FOREIGN_SCRIPT_CONTAMINATION+MIXED_SCRIPT_SALAD`),
   tripped the latch (`TRIPPED_PREVIOUS_FAILURE`), and auto-reloaded on CPU. Vulkan is present
   (Adreno 825, driver 1.3.284) and the CPU path answers well (26–29 tok/s on 0.5B), so the
   failure is numerics/config, not missing hardware.
2. **The chat header lied.** It showed `READY • CPU` / `RUNNING • CPU` even with a model loaded
   on Vulkan — the badge strings were hard-coded CPU literals (`AiPlatformScreen`).
3. CPU generation works; the extended suite passed 28/28 verified cases; LLM benchmark cases were
   `NOT_TESTED` because no model was loaded at suite time.

## GPU root cause (found by reading pinned llama.cpp `7b923e60` source)

- ggml-vulkan reads every `GGML_VK_DISABLE_*` env var **once**, while building the `vk_device`
  feature flags (`device->fp16`, coopmat support, `mmvq_mode`, `disable_graph_optimize`, …)
  during the first `ggml_backend_load_all()` of the process.
- `llama_backend_free()` does **not** unload the registry — it only calls
  `ggml_quantize_free()`. So `ensure_backend_initialized()` re-applying env vars after an unload
  was a no-op in practice: the Vulkan device kept whatever feature set it was enumerated with.
- Consequence: in a typical session the user first loads a CPU model, which enumerates the
  Vulkan device with tuning **off** (all fast paths enabled). A later GPU load flips the env
  vars and logs "precision-safe ON", but the device never rebuilds — fast paths stay on and the
  Adreno numerics corrupt, exactly the E14/E16 shape. The E12-era comment ("freeing the registry
  guarantees a clean state") was wrong; the real E12 contamination was the `devices=NULL` CPU
  routing, already fixed by the CPU-only device policy.

### Fix in `0.6.5-m5` (`llama_jni.cpp`)

- A JNI **library constructor** applies the precision-safe env set at `System.loadLibrary`
  time — before the first `llama_backend_init()` can enumerate any device — in GPU builds.
- `ensure_backend_initialized()` now tracks the applied tuning honestly: a later toggle logs
  "applies after restart" instead of silently pretending.
- The CPU device pointer is re-resolved on every load (no cross-lifetime caching).
- Unload keeps `llama_backend_free()` for the quantize tables, with the corrected comment.

**Honest status:** GPU-07 stays `IN_PROGRESS`. Whether Adreno 825 ggml-vulkan numerics are
correct *even with* all fast paths disabled is still unproven — E14 suggested they might not be,
but under the frozen-device bug E14's "safe mode" may never actually have been applied. E18
decides: fresh process → GPU load **first** → probe verdict + `gpu_parity`. The coherence probe
remains the safety net either way (garbage ⇒ latch + CPU reload, never silent salad).

## Other E17 changes

| # | Change | Where |
|---|---|---|
| 1 | Terminal lock: ONE button that transforms in place (filled primary disc + white lock when locked, dim when unlocked); the duplicate 🔒 in the title is gone; a locked tab shows **no close button** (tab strip and long-press menu), and the ViewModel refuses `closeTerminalSession` for locked tabs as defence-in-depth | `TerminalScreen.kt`, `DroidNuxViewModel.kt` |
| 2 | Keys dialog: the per-key ↑/↓ order list is removed. New **custom buttons**: label + payload (escapes `\e \n \t \\ \xNN`, control notation `^C`, `^?`), created/deleted in the dialog, persisted, appended after catalog keys on the bar; pressing one clears the half-typed draft like `^C` does | `TerminalExtraKeys.kt` (core, unit-tested), `TerminalScreen.kt` |
| 3 | Chat header shows the real backend: `READY/RUNNING • CPU`, `• GPU`, or `• API`, driven by `loadedBackendIsGpu` from the live native handle and by remote-chat mode; per-message backend captions already existed and are reused (`ChatStatusText`) | `AiPlatformScreen.kt`, `DroidNuxViewModel.kt` |
| 4 | Mid-chat model switch: tapping Load on another model during generation no longer silently no-ops. A confirm dialog offers **Stop & switch** (cancels the answer — kept in transcript as `(Stopped)` — then loads; history preserved) or **Keep current model** | `DroidNuxViewModel.kt` (`pendingModelSwitch*`), `AiPlatformScreen.kt` |
| 5 | `removeModel` now unloads first when the removed model is the loaded one (previously deleted the blob under the live handle) | `DroidNuxViewModel.kt` |
| 6 | **Remote chat providers (AI-17):** presets for OpenAI, OpenRouter, Groq, Together, DeepSeek, Mistral, xAI, Anthropic, Google Gemini, local Ollama/LM Studio, and a custom OpenAI-compatible base URL. Model/key/base editable in the chat settings sheet; streaming for OpenAI-shape + Anthropic; the API key lives in app-private DataStore, is never logged, bannered, or exported (diagnostics carry provider id + key-present bool only) | `RemoteChat.kt` (core codec, tested), `RemoteChatHttpClient.kt`, settings sheet |
| 7 | **Model Store (AI-18):** curated open-source downloads categorized by runtime/type (LLM GGUF → llama.cpp CPU/GPU; Embedding GGUF; Vision + mmproj; Diffusion; ONNX; TFLite/LiteRT) with verified publisher URLs, plus a custom direct-URL field. Downloads stream through the existing quota + SHA-256 registry pipeline with progress and cancel; non-LLM categories register honestly as runtime-planned | `ModelStoreCatalog.kt`, `AiModelStoreTab.kt` |
| 8 | **Opt-in gate (NET-05):** `INTERNET` is declared but inert — a master Online-features switch (default OFF) gates remote chat and downloads; turning it off also parks remote chat. Manifest self-test now fails only on overlay/accessibility and reports the opt-in state. Hygiene script allows exactly one direct INTERNET declaration | `AndroidManifest.xml`, `verify_repo_hygiene.sh`, self-test |
| 9 | Audit-hygiene: self-test copy corrected 13→20 steps (EN+BN) and `MainUiState` default fixed to 20; privacy footer no longer claims "zero Internet permission"; version drift fixed (`CURRENT_STATE`, catalog counts 211/39/3/19/150, README network posture); bench-mode GPU header in settings sheet now reads the real backend | strings, docs |

## E18 device checklist (owner)

Install `0.6.5-m5-cpu-debug` and `0.6.5-m5-gpu-debug`, then export E18 covering:

1. **GPU (the big one):** force-stop the app, open it, enable GPU offload, load
   `qwen2.5-1.5b-instruct-q4-0.gguf` **before any CPU load**. Expect either
   `gpuProbe=PASS … READY • GPU` (root cause confirmed fixed) or the same salad → latch → CPU
   fallback (then Adreno numerics are broken below the env knobs and GPU-07 needs the upstream
   shader path). Either outcome is decisive — please export it.
2. **CPU-after-GPU:** in the same process, load the 0.5B on CPU and ask a question; watch for
   `nearUniform=yes` (should not appear) and a coherent answer.
3. **Terminal:** lock a tab (button fills solid, × disappears, Close All keeps it); open Keys,
   add a custom button `git st` → `git status\n`, press it in a shell tab.
4. **Mid-chat switch:** start a long answer, tap Load on another model → confirm dialog →
   stop & switch; transcript keeps the stopped answer and history.
5. **Online (optional):** Online features ON → paste a Groq/OpenAI key → chat (header shows
   `READY • API`) → Store tab → download `Qwen2.5 0.5B` → it appears in Models and loads.
   Confirm the export's `ai_platform` section shows `network_opt_in=true`, your provider id, and
   `remote_key_present=true` — and no key anywhere.
