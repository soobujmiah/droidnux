# `0.6.0-m5-debug` (code 19) — owner device run E10 (`2026-12-26T04:32:13Z`)

The run that changed the diagnosis: **two different models produced the same polyglot babble**, so the
checkpoint was never the cause. It also proved that the "coherent" guard was reporting a false positive,
and that "Stop All" left every terminal tab open.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.6.0-m5-debug`, code `19` |
| Build | commit `14ab587`, CI run `51850179467` (both jobs green) |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), RAM `2924/11233 MB`, thermal `NONE` |
| Models | `qwen2.5-0.5b-instruct-q4_0.gguf` (428,730,208 B, `params=630M`) and `llama-3.2-3b-instruct-q4_k_m.gguf` (2,019,373,920 B, `params=3212M`) |
| Self-test | `st-08dcf47f pass=13 warn=0 fail=0` |
| Checklist | `pass=7 (auto=7) fail=0 skipped=0 pending=9` |

## What this run proved

| Item | Evidence |
| --- | --- |
| The 0.5B checkpoint babbles on GPU **and** CPU | `GPU(vulkan,gpuLayers=99,safe)`: early abort at 36 chars, retry aborted at 24 chars, `tokens=7 promptTokens=105`. CPU after switching: early abort at 37 and 66 chars, `tokens=7 promptTokens=452` |
| **A 3B llama-3.2 does exactly the same** | `Loaded model=llama-3.2-3b-instruct-q4_k_m.gguf … backend=CPU`, then `Early abort: partial answer failed the quality probe at 111 chars`, `tokens=84 promptTokens=553 elapsed=45058ms qualityOk=false retried=true abortedEarly=true topK=20 topP=0.9 repeatPenalty=1.4 temperature=0.2` |
| The sampler settings really do reach the native chain | the log line now carries `topK/topP/repeatPenalty/temperature` per attempt; changing them changed nothing about the *kind* of output |
| The Bangla probe fails the same way | `ai_answer_language_bangla FAILED` `FOREIGN_SCRIPT_CONTAMINATION, LANGUAGE_MISMATCH`, excerpt `iquer horm Bergenplete Reco cá patchifold Holroadcast … stampاع.Identity榠hi.jet …` |
| The coherence guard was wrong | `ai_llm_backend_coherence **VERIFIED** coherent (20 words)`, `word_like_ratio=0.70`, excerpt = the same five-script salad. Word-shape alone cannot see babble |
| Stop All leaves dead tabs | supervisor `stopAll` marks the sessions `TERMINATED_BY_LIFECYCLE` but keeps the snapshots, so the tab strip never empties |

## Response in `0.6.1-m5` (code `20`)

1. **Double-BOS guard** — a chat template that already starts with the model's BOS no longer gets a second
   special prefix. The check renders control tokens with `special=true`, because `llama_token_to_piece`
   returns `""` for them and a naive comparison silently never matches.
2. **One short prompt** (`AssistantPrompt.composeMinimal`, ~60 tokens) for every model. The old compact
   prompt said *"answer only what DroidNux is or does"* (off-topic questions had no legal answer) and the
   full rule book was ~500 tokens.
3. **Pipeline diagnostics** — every generation logs and shows: template kind, BOS decision, prompt preview,
   first 8 prompt tokens with pieces, and the top-5 logits with softmax probabilities of the first token.
4. **`ScriptMix`** — three or more writing systems, or six foreign letters, is babble; the quality guard,
   the streaming early abort, the Bangla probe and the coherence benchmark all use it.
5. **Terminal** — `supervisor.closeAll()` stops the shells *and* drops the tabs; the button and its
   confirmation are relabelled "Close all tabs" in both locales.

## Still open

* Whether the double-BOS removal and the shorter prompt actually produce a real answer. The next export's
  `Pipeline …` line settles it: a sane model shows one dominant `topLogits` entry (`p≈0.3-0.9`) and a
  readable `prompt`/`firstTokens`. Five near-equal logits mean the forward pass is producing noise and the
  remaining suspect is the ggml CPU quantised kernels, not the prompt.
* `gpu_parity` is still `UNKNOWN`; E10's GPU path aborted faster than the CPU path but was equally
  unintelligible, which is consistent with a shared upstream cause.
