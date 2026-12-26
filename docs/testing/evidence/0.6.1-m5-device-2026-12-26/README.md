# `0.6.1-m5-debug` (code 20) — owner device run E11 (`2026-12-26T07:46:02Z`)

The run that closed the babble investigation: **the CPU build answers properly.** Two different checkpoints
produce readable text, the Bangla probe returns Bengali, the streaming transcript carries the answer above
the composer, and "Close all tabs" really leaves no tab behind. The remaining weakness is the checkpoint,
not the pipeline.

| Field | Value |
| --- | --- |
| App | `io.droidnux.app.debug` `0.6.1-m5-debug`, code `20` |
| Build | commit `6ba1bbd30525`, CI run `51907442782` (both jobs green), built `2026-12-26T06:11:43Z` |
| Device | Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, RAM `4564/11233 MB`, thermal `NONE` |
| Models | `qwen2.5-0.5b-instruct-q4_0.gguf` (`7671c0c304e6`) and `llama-3.2-3b-instruct-q4_k_m.gguf` (`c55a83bfb6396799`), total `2448104128 B` |
| Self-test | `st-13ad63c0 pass=13 warn=0 fail=0` |
| Checklist | `pass=6 pending=10 fail=0` |
| Export | Schema v5, `2026-12-26T07:46:02.111Z`, `errors: 0`, `log_entry_count: 63` |

## What this run proved

| Item | Evidence |
| --- | --- |
| **The pipeline is healthy** | 0.5B: `tmpl=model nVocab=151936 addBos=yes promptTokens=…`, `firstTokens=[151644:"<\|im_start\|>",8948:"system",198:" ",2610:"You",…]`, `topLogits=[40:"I"@0.4451, 9454:"Yes"@0.1739, …]` — one dominant entry, real pieces |
| Same for a 3B Llama-3 | `nVocab=128256`, BOS present exactly once, `topLogits=[9906:"Hello"@0.9757, …]` |
| **Answers are real** | `Hello`; the Bangla probe excerpt is Bengali text; the coherence case returns `I couldn't find any information on "DroidNux".` (`coherent (7 words)`) |
| Streaming works | text streams above the composer, `qualityOk=true retried=false abortedEarly=false` on every run |
| Terminal tabs close | `Closed 3 session tab(s) trigger=user_stop_all`, twice; the tab strip empties |
| Throughput | 0.5B `12.30 tok/s`, 3B `0.43–3.29 tok/s`; benchmark suite `Standard (60 s)` → `ai_llm_tokens_per_second 10.14 tok/s`, `ai_llm_ttft_ms 2195`, `ai_answer_language_bangla 4.33 tok/s • বাংলা OK`, `ai_llm_backend_coherence coherent` |
| Small checkpoints still hedge on some prompts | the 0.5B declined to write code; the 3B wrote it |

Benchmark totals: 40 cases — verified 30, passed 7, failed 0, unsupported 1, unavailable 1, not tested 1.
`gpu_parity=UNKNOWN`, `llmBackend=CPU`, `gpuOffloadBundled=false`, `gpuLatchState=BACKEND_NOT_BUNDLED`.
This export is the **CPU build**; the Vulkan build is measured separately and is not claimed by this row.

## Owner request after this run

> আমাদের সফটওয়্যার এমন কোন প্রাইভেসি পলিসি দেয়া যাবে না যাতে মডেল কোন কাজ করতে অস্বীকৃতি করে।

The app must not impose its own limits: if the user asks something the checkpoint itself can handle, the app
lets it through, and the app must never add a privacy-policy or safety preamble that makes the model refuse.
Only the model's own baked-in policy may decline.

## Response in `0.6.2-m5` (code `21`)

1. **`AssistantPrompt.Policy.OPEN` is the default.** The chat prompt is identity + "answer the request
   directly and completely, whatever the topic … do not refuse because a subject is sensitive, unusual, or
   outside this app's purpose. Write code, long explanations or lists when that is what the request needs."
   The old prohibitions (`never suggest root`, "answer in 2-4 short sentences") and the topic restriction are
   gone from the default path. Only two rules survive, both about honesty of *output*, not permission:
   the output language, and "do not present invented numbers as measured facts".
2. **`Policy.GUARDED` keeps the old rule set** behind an explicit switch in the AI settings sheet
   (`Open (default)` / `Guarded`, both locales), for users who want the assistant inside the product
   boundaries. Nothing is silently forced on either side.
3. **Output budget follows the policy.** A sub-1.5B checkpoint is no longer clamped to 512 tokens in Open
   mode, because a hard cap is what makes a small model answer "I can't" to "write this file for me".
4. **The agent broker stays, and it never was a content filter.** `AgentPolicyBroker` gates *actions*
   (allow-list, risk tiers, confirmations, offline lock) and `PromptInjectionGuard` only inspects untrusted
   file/tool text so injected text cannot escalate permissions; the user's own instruction is never screened.
   A KDoc note and three tests now pin that boundary.
5. New tests: `AssistantPromptPolicyTest` (default policy, no app-imposed restriction phrases, language +
   honesty kept, operator instructions, retry directive does not narrow the topic, token budget) and
   `AgentPolicyBrokerContentTest` (untrusted escalation blocked, user text passes, tool flow intact).

## Still open

* Whether a 0.5B Qwen can write real code at all; `0.6.2-m5` removes the app's own brake (prompt wording +
  512-token cap) and nothing more. A checkpoint that still declines is deciding for itself.
* `gpu_parity` remains `UNKNOWN`; the Vulkan build has no parity run in this archive.
