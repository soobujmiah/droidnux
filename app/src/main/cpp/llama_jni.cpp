#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"
#include "ggml-backend.h"

#define LOG_TAG "DroidNuxLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
    uint32_t n_ctx = 2048;
    int32_t n_ctx_train = 0;
    int32_t n_threads = 4;
    int32_t n_gpu_layers = 0;   // requested ggml-vulkan offload (0 = CPU only)
    bool gpu_offload_active = false;
    int64_t gpu_warmup_ms = -1; // GPU smoke decode latency at load time (-1 = not run)
    std::string model_summary;
};

struct ChatTurn {
    std::string role;
    std::string content;
};

std::mutex g_mutex;
std::mutex g_exec_mutex;
std::string g_last_error;
std::atomic<bool> g_backend_initialized{false};

// E8: ggml-vulkan precision-safe tuning. E7 showed the Adreno 825 producing non-word output on the
// same checkpoint the CPU decodes coherently, which points at a Vulkan fast path (fp16 math, coopmat,
// quantised MMVQ, integer dot product, graph fusion) rather than at the weights. Kotlin flips this
// flag before a GPU load; the knobs are read by ggml-vulkan once, while its device is enumerated,
// so they are applied before the first enumeration (flag seeded by Kotlin at app startup,
// E24; safe default true) — the backend registry is never unloaded mid-process, so a later
// mode change needs a restart.
std::atomic<bool> g_vulkan_precision_safe{true}; // E24: safe default until Kotlin seeds the mode at startup
std::atomic<int> g_backend_tuning{-1};
std::atomic<bool> g_abort_requested{false};
std::atomic<bool> g_last_cancelled{false};
std::atomic<int32_t> g_last_prompt_tokens{0};
// Diagnostics for the "the answer is gibberish" class of report. Without these the only visible fact
// was `qualityOk=false`; with them the next export shows the rendered prompt, the first tokens and the
// model's own top-5 logits, which separates a broken pipeline from a weak checkpoint.
std::mutex g_diag_mutex;
std::string g_last_diagnostics;
std::atomic<int32_t> g_last_dropped_turns{0};

void set_last_error(const std::string & msg) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_last_error = msg;
    LOGE("%s", msg.c_str());
}

void droidnux_llama_log_callback(ggml_log_level level, const char * text, void * /*user_data*/) {
    if (!text) return;
    if (level == GGML_LOG_LEVEL_ERROR) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "%s", text);
    }
}

bool abort_callback(void * /*user_data*/) {
    return g_abort_requested.load(std::memory_order_relaxed);
}

// Convert complete standard UTF-8 code points into UTF-16LE for safe JNI NewString().
// Any incomplete multi-byte trailing sequence remains in `pending` until the next token.
jstring utf8_to_jstring_safe(JNIEnv * env, const std::string & input) {
    std::vector<jchar> out;
    out.reserve(input.size());
    size_t i = 0;
    const size_t n = input.size();
    while (i < n) {
        uint8_t c = static_cast<uint8_t>(input[i]);
        uint32_t cp = 0;
        size_t len = 1;
        if ((c & 0x80) == 0) {
            cp = c;
            len = 1;
        } else if ((c & 0xE0) == 0xC0 && i + 1 < n) {
            cp = ((c & 0x1F) << 6) | (static_cast<uint8_t>(input[i + 1]) & 0x3F);
            len = 2;
        } else if ((c & 0xF0) == 0xE0 && i + 2 < n) {
            cp = ((c & 0x0F) << 12) |
                 ((static_cast<uint8_t>(input[i + 1]) & 0x3F) << 6) |
                 (static_cast<uint8_t>(input[i + 2]) & 0x3F);
            len = 3;
        } else if ((c & 0xF8) == 0xF0 && i + 3 < n) {
            cp = ((c & 0x07) << 18) |
                 ((static_cast<uint8_t>(input[i + 1]) & 0x3F) << 12) |
                 ((static_cast<uint8_t>(input[i + 2]) & 0x3F) << 6) |
                 (static_cast<uint8_t>(input[i + 3]) & 0x3F);
            len = 4;
        } else {
            cp = 0xFFFD;
            len = 1;
        }
        i += len;
        if (cp <= 0xFFFF) {
            out.push_back(static_cast<jchar>(cp));
        } else if (cp <= 0x10FFFF) {
            cp -= 0x10000;
            out.push_back(static_cast<jchar>(0xD800 + (cp >> 10)));
            out.push_back(static_cast<jchar>(0xDC00 + (cp & 0x3FF)));
        } else {
            out.push_back(static_cast<jchar>(0xFFFD));
        }
    }
    return env->NewString(out.data(), static_cast<jsize>(out.size()));
}

// Extracts complete UTF-8 prefix from `pending` and leaves any incomplete trailing bytes in `pending`.
std::string drain_complete_utf8(std::string & pending) {
    size_t n = pending.size();
    size_t valid_end = n;
    for (size_t back = 1; back <= 3 && back <= n; ++back) {
        size_t pos = n - back;
        uint8_t byte = static_cast<uint8_t>(pending[pos]);
        if ((byte & 0xC0) == 0x80) {
            continue;
        }
        size_t expected = 1;
        if ((byte & 0xE0) == 0xC0) expected = 2;
        else if ((byte & 0xF0) == 0xE0) expected = 3;
        else if ((byte & 0xF8) == 0xF0) expected = 4;
        if (pos + expected > n) {
            valid_end = pos;
        }
        break;
    }
    if (valid_end == 0) return "";
    std::string chunk = pending.substr(0, valid_end);
    pending.erase(0, valid_end);
    return chunk;
}

std::string jstring_to_utf8(JNIEnv * env, jstring value) {
    if (!value) return "";
    const jchar * chars = env->GetStringChars(value, nullptr);
    const jsize len = env->GetStringLength(value);
    if (!chars || len <= 0) {
        if (chars) env->ReleaseStringChars(value, chars);
        return "";
    }
    std::string out;
    out.reserve(static_cast<size_t>(len));
    for (jsize i = 0; i < len; ++i) {
        uint32_t cp = chars[i];
        if (cp >= 0xD800 && cp <= 0xDBFF && i + 1 < len) {
            uint32_t low = chars[i + 1];
            if (low >= 0xDC00 && low <= 0xDFFF) {
                cp = 0x10000 + (((cp - 0xD800) << 10) | (low - 0xDC00));
                ++i;
            }
        }
        if (cp <= 0x7F) {
            out.push_back(static_cast<char>(cp));
        } else if (cp <= 0x7FF) {
            out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else if (cp <= 0xFFFF) {
            out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else {
            out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return out;
}

struct BuiltPrompt {
    std::string text;
    bool used_model_template = false;
};

BuiltPrompt build_chat_prompt(
    const llama_model * model,
    const std::string & system_prompt,
    const std::vector<ChatTurn> & turns,
    size_t start_turn_idx
) {
    const char * tmpl = llama_model_chat_template(model, nullptr);
    std::vector<llama_chat_message> msgs;
    msgs.reserve(turns.size() - start_turn_idx + 1);
    if (!system_prompt.empty()) {
        msgs.push_back({"system", system_prompt.c_str()});
    }
    for (size_t i = start_turn_idx; i < turns.size(); ++i) {
        msgs.push_back({turns[i].role.c_str(), turns[i].content.c_str()});
    }

    if (tmpl && tmpl[0] != '\0') {
        int32_t needed = llama_chat_apply_template(
            tmpl,
            msgs.data(),
            msgs.size(),
            true,
            nullptr,
            0
        );
        if (needed > 0) {
            std::string formatted(static_cast<size_t>(needed) + 1, '\0');
            int32_t written = llama_chat_apply_template(
                tmpl,
                msgs.data(),
                msgs.size(),
                true,
                formatted.data(),
                static_cast<int32_t>(formatted.size())
            );
            if (written > 0) {
                formatted.resize(static_cast<size_t>(written));
                return {formatted, true};
            }
        }
    }

    // Fallback ChatML template (matches Qwen2.5/Qwen2/SmolLM/etc. GGUF models cleanly).
    std::string fallback;
    if (!system_prompt.empty()) {
        fallback += "<|im_start|>system\n" + system_prompt + "<|im_end|>\n";
    }
    for (size_t i = start_turn_idx; i < turns.size(); ++i) {
        fallback += "<|im_start|>" + turns[i].role + "\n" + turns[i].content + "<|im_end|>\n";
    }
    fallback += "<|im_start|>assistant\n";
    return {fallback, false};
}

/**
 * Text form of a single token.
 *
 * `special` must be true when the caller needs control tokens rendered: `llama_token_to_piece` returns
 * an empty string for special/control tokens unless it is set, which is exactly why a BOS comparison
 * written with `special=false` silently never matches.
 */
std::string token_piece_utf8(const llama_vocab * vocab, llama_token token, bool special = false) {
    char buf[256];
    const int32_t len = llama_token_to_piece(vocab, token, buf, sizeof(buf), 0, special);
    if (len <= 0) return {};
    return std::string(buf, static_cast<size_t>(std::min<int32_t>(len, sizeof(buf))));
}

/**
 * True when the rendered prompt already starts with the model's own BOS token text.
 *
 * llama_chat_apply_template already emits it for every model whose template begins with a special
 * token (Llama-3 `<|begin_of_text|>`, ChatML `<|im_start|>`…). Passing `add_special=true` on top of
 * that prepends a second start token, which pushes the model into an out-of-distribution babbling
 * state — one of the candidate causes of the polyglot junk seen in E8/E9/E10.
 */
bool prompt_starts_with_bos(const llama_vocab * vocab, const std::string & prompt) {
    const std::string bos_piece = token_piece_utf8(vocab, llama_vocab_bos(vocab), /*special=*/true);
    if (bos_piece.empty() || prompt.size() < bos_piece.size()) return false;
    return prompt.compare(0, bos_piece.size(), bos_piece) == 0;
}

std::vector<llama_token> tokenize_prompt(
    const llama_vocab * vocab,
    const std::string & prompt,
    bool add_special,
    bool * ok
) {
    *ok = false;
    int32_t n_prompt_tokens = -llama_tokenize(
        vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        nullptr,
        0,
        add_special,
        true
    );
    if (n_prompt_tokens <= 0) {
        return {};
    }
    std::vector<llama_token> tokens(static_cast<size_t>(n_prompt_tokens));
    int32_t actual = llama_tokenize(
        vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        add_special,
        true
    );
    if (actual < 0) {
        return {};
    }
    tokens.resize(static_cast<size_t>(actual));
    *ok = true;
    return tokens;
}

/**
 * User-tunable sampler values, mirrored from AppSettings so the chat settings sheet really controls
 * decoding (top-k / top-p / repetition penalty used to be hard-coded up to 0.5.9-m4).
 */
struct SamplingConfig {
    int32_t top_k = 40;
    float top_p = 0.90f;
    float repeat_penalty = 1.15f;
};

int32_t run_generation_core(
    JNIEnv * env,
    LlamaHandle * handle,
    const std::string & system_prompt,
    const std::vector<ChatTurn> & turns,
    int32_t max_tokens_j,
    jfloat temperature_j,
    jobject callback,
    const SamplingConfig & sampling = SamplingConfig{}
) {
    g_abort_requested.store(false, std::memory_order_relaxed);
    g_last_cancelled.store(false, std::memory_order_relaxed);
    g_last_prompt_tokens.store(0, std::memory_order_relaxed);
    g_last_dropped_turns.store(0, std::memory_order_relaxed);
    {
        std::lock_guard<std::mutex> lock(g_diag_mutex);
        g_last_diagnostics.clear();
    }
    llama_set_abort_callback(handle->ctx, abort_callback, nullptr);
    llama_memory_clear(llama_get_memory(handle->ctx), true);

    const int32_t max_tokens = std::clamp<int32_t>(max_tokens_j, 8, 1048576);
    const int32_t min_output_reserve = std::min<int32_t>(
        max_tokens,
        std::max<int32_t>(64, static_cast<int32_t>(handle->n_ctx / 8))
    );
    const int32_t hard_prompt_cap = std::max<int32_t>(16, static_cast<int32_t>(handle->n_ctx) - 16);
    const int32_t target_prompt_cap = std::max<int32_t>(16, static_cast<int32_t>(handle->n_ctx) - min_output_reserve);

    // Slide window over oldest turns while keeping system prompt + latest user turn intact.
    size_t start_idx = 0;
    const size_t last_idx = turns.empty() ? 0 : turns.size() - 1;
    std::vector<llama_token> tokens;
    bool tok_ok = false;

    bool used_model_template = false;
    std::string prompt_text;
    while (true) {
        const BuiltPrompt prompt = build_chat_prompt(handle->model, system_prompt, turns, start_idx);
        prompt_text = prompt.text;
        used_model_template = prompt.used_model_template;
        // Only ask for the tokenizer's special prefix when the rendered prompt does not already carry
        // the model's BOS. This keeps Llama-2-style templates (which need one) working while never
        // double-prefixing Llama-3 / ChatML prompts.
        const bool add_special = !prompt_starts_with_bos(handle->vocab, prompt.text);
        tokens = tokenize_prompt(handle->vocab, prompt.text, add_special, &tok_ok);
        if (!tok_ok) {
            set_last_error("Prompt tokenization failed.");
            return -2;
        }
        const int32_t tok_count = static_cast<int32_t>(tokens.size());
        if (tok_count <= target_prompt_cap || start_idx >= last_idx) {
            if (tok_count > hard_prompt_cap) {
                set_last_error("Latest prompt exceeds effective context window (" +
                    std::to_string(handle->n_ctx) + " tokens).");
                return -3;
            }
            break;
        }
        // Drop oldest (user, assistant) pair to preserve template role alternation.
        if (start_idx + 2 <= last_idx) {
            start_idx += 2;
        } else {
            start_idx += 1;
        }
    }

    g_last_prompt_tokens.store(static_cast<int32_t>(tokens.size()), std::memory_order_relaxed);
    g_last_dropped_turns.store(static_cast<int32_t>(start_idx), std::memory_order_relaxed);

    // Build the diagnostic line *before* decoding: prompt render + first tokens are the two things that
    // separate "the model is weak" from "we fed it nonsense".
    {
        std::string preview = prompt_text.substr(0, std::min<size_t>(prompt_text.size(), 180));
        for (auto & ch : preview) {
            if (ch == '\n') ch = '|';
            else if (ch == '\r') ch = ' ';
        }
        std::string first_tokens;
        const size_t n_first = std::min<size_t>(tokens.size(), 8);
        for (size_t i = 0; i < n_first; ++i) {
            if (i) first_tokens += ",";
            first_tokens += std::to_string(tokens[i]) + ":\"" +
                token_piece_utf8(handle->vocab, tokens[i], /*special=*/true) + "\"";
        }
        std::lock_guard<std::mutex> lock(g_diag_mutex);
        g_last_diagnostics =
            "tmpl=" + std::string(used_model_template ? "model" : "chatml-fallback") +
            " nVocab=" + std::to_string(llama_vocab_n_tokens(handle->vocab)) +
            " addBos=" + std::string(prompt_starts_with_bos(handle->vocab, prompt_text) ? "no(already)" : "yes") +
            " promptTokens=" + std::to_string(tokens.size()) +
            " prompt=\"" + preview + "\"" +
            " firstTokens=[" + first_tokens + "]";
    }

    jmethodID on_token_method = nullptr;
    if (callback) {
        jclass cls = env->GetObjectClass(callback);
        if (cls) {
            on_token_method = env->GetMethodID(cls, "onToken", "(Ljava/lang/String;)V");
            env->DeleteLocalRef(cls);
        }
    }

    const size_t chunk_size = 256;
    for (size_t offset = 0; offset < tokens.size(); offset += chunk_size) {
        if (g_abort_requested.load(std::memory_order_relaxed)) {
            g_last_cancelled.store(true, std::memory_order_relaxed);
            return 0;
        }
        const int32_t count = static_cast<int32_t>(std::min(chunk_size, tokens.size() - offset));
        llama_batch batch = llama_batch_get_one(tokens.data() + offset, count);
        int32_t rc = llama_decode(handle->ctx, batch);
        if (rc == 2 || g_abort_requested.load(std::memory_order_relaxed)) {
            g_last_cancelled.store(true, std::memory_order_relaxed);
            return 0;
        }
        if (rc != 0) {
            set_last_error("Prompt decode failed (rc=" + std::to_string(rc) + ").");
            return -4;
        }
    }

    auto sparams = llama_sampler_chain_default_params();
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    const float temp = std::clamp<float>(temperature_j, 0.0f, 1.5f);
    if (temp <= 0.01f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        // E8: the 0.5.7-m4 export showed a small checkpoint collapsing into loops ("… toHaveBeenCalledTimes
        // … toHaveBeenCalledTimes …") because nothing penalised repeated tokens. Upstream's own examples
        // always pair top-k/top-p with a repetition penalty; without it a 0.5B model rambles for the full
        // 1024-token budget and the quality guard (correctly) rejects every answer.
        const int32_t n_vocab_i = static_cast<int32_t>(llama_vocab_n_tokens(handle->vocab));
        const float repeat_penalty = std::clamp<float>(sampling.repeat_penalty, 1.0f, 2.0f);
        if (repeat_penalty > 1.0f) {
            llama_sampler_chain_add(
                smpl,
                llama_sampler_init_penalties(n_vocab_i, 128, repeat_penalty, 0.0f, 0.0f));
        }
        // Order: penalise the raw distribution first, then cut the tail, then sample.
        const int32_t top_k = std::clamp<int32_t>(sampling.top_k, 0, 128);
        if (top_k > 0) {
            llama_sampler_chain_add(smpl, llama_sampler_init_top_k(top_k));
        }
        const float top_p = std::clamp<float>(sampling.top_p, 0.0f, 1.0f);
        if (top_p > 0.0f && top_p < 1.0f) {
            llama_sampler_chain_add(smpl, llama_sampler_init_top_p(top_p, 1));
        }
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }

    std::string pending_utf8;
    char piece_buf[256];
    int32_t generated_count = 0;
    const int32_t budget = std::min(
        max_tokens,
        std::max<int32_t>(0, static_cast<int32_t>(handle->n_ctx) - static_cast<int32_t>(tokens.size()) - 1)
    );

    for (int32_t step = 0; step < budget; ++step) {
        if (g_abort_requested.load(std::memory_order_relaxed)) {
            g_last_cancelled.store(true, std::memory_order_relaxed);
            break;
        }
        if (step == 0) {
            // Top-5 of the raw distribution for the first generated token. A sane instruct model puts a
            // clear winner here (e.g. " Paris" for "The capital of France is"); five near-equal scores
            // mean the forward pass produced noise and no sampler setting can save the answer.
            const float * logits = llama_get_logits_ith(handle->ctx, -1);
            if (logits) {
                const int32_t n_vocab = static_cast<int32_t>(llama_vocab_n_tokens(handle->vocab));
                float best[5];
                llama_token best_id[5];
                for (int k = 0; k < 5; ++k) { best[k] = -INFINITY; best_id[k] = 0; }
                for (int32_t id = 0; id < n_vocab; ++id) {
                    const float v = logits[id];
                    if (v > best[4]) {
                        int k = 4;
                        while (k > 0 && v > best[k - 1]) { best[k] = best[k - 1]; best_id[k] = best_id[k - 1]; --k; }
                        best[k] = v;
                        best_id[k] = id;
                    }
                }
                // softmax over the whole vocab for a comparable probability
                float max_logit = best[0];
                double denom = 0.0;
                for (int32_t id = 0; id < n_vocab; ++id) denom += std::exp(static_cast<double>(logits[id]) - max_logit);
                std::string top;
                for (int k = 0; k < 5; ++k) {
                    const double p = denom > 0.0 ? std::exp(static_cast<double>(best[k]) - max_logit) / denom : 0.0;
                    char pbuf[32];
                    std::snprintf(pbuf, sizeof(pbuf), "%.4f", p);
                    if (k) top += ",";
                    top += std::to_string(best_id[k]) + ":\"" + token_piece_utf8(handle->vocab, best_id[k]) +
                        "\"@" + pbuf;
                }
                // E12 (GPU build, owner device): after a Vulkan session the *CPU* model produced
                // near-uniform logits (top1 ~0.005) and therefore babble, while the same model was healthy
                // in the CPU-only build. A flat distribution is the fingerprint of a broken forward pass,
                // so it is reported explicitly instead of leaving it to be inferred from the text.
                const double top1 = denom > 0.0
                    ? std::exp(static_cast<double>(best[0]) - max_logit) / denom
                    : 0.0;
                std::lock_guard<std::mutex> lock(g_diag_mutex);
                g_last_diagnostics += " topLogits=[" + top + "]";
                if (top1 < 0.02) {
                    char warnbuf[96];
                    std::snprintf(warnbuf, sizeof(warnbuf), " nearUniform=yes(top1=%.4f)", top1);
                    g_last_diagnostics += warnbuf;
                    LOGW("First-token distribution is near-uniform (top1=%.4f): the forward pass is "
                         "producing noise for this prompt, not a decision", top1);
                }
            }
        }
        const llama_token next_tok = llama_sampler_sample(smpl, handle->ctx, -1);
        if (llama_vocab_is_eog(handle->vocab, next_tok)) {
            break;
        }
        int32_t len = llama_token_to_piece(handle->vocab, next_tok, piece_buf, sizeof(piece_buf), 0, false);
        if (len > 0) {
            pending_utf8.append(piece_buf, static_cast<size_t>(std::min<int32_t>(len, sizeof(piece_buf))));
            std::string ready = drain_complete_utf8(pending_utf8);
            if (!ready.empty() && callback && on_token_method) {
                jstring jchunk = utf8_to_jstring_safe(env, ready);
                env->CallVoidMethod(callback, on_token_method, jchunk);
                env->DeleteLocalRef(jchunk);
                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                    break;
                }
            }
        }
        ++generated_count;

        llama_token single = next_tok;
        llama_batch batch = llama_batch_get_one(&single, 1);
        int32_t rc = llama_decode(handle->ctx, batch);
        if (rc == 2 || g_abort_requested.load(std::memory_order_relaxed)) {
            g_last_cancelled.store(true, std::memory_order_relaxed);
            break;
        }
        if (rc != 0) {
            set_last_error("Token decode stopped (rc=" + std::to_string(rc) + ").");
            break;
        }
    }

    if (!pending_utf8.empty() && callback && on_token_method) {
        jstring jtail = utf8_to_jstring_safe(env, pending_utf8);
        env->CallVoidMethod(callback, on_token_method, jtail);
        env->DeleteLocalRef(jtail);
        if (env->ExceptionCheck()) env->ExceptionClear();
    }

    llama_sampler_free(smpl);
    return generated_count;
}

/**
 * Disables every ggml-vulkan knob that trades precision for speed. Names are runtime lookups inside
 * ggml-vulkan, so an unknown one is a no-op rather than a build error.
 */
/** The 21 precision-safe env names, shared by the applier and the tuning-status probe. */
static constexpr size_t kVulkanAlwaysDisabledCount = 8;

/** Master list above; [precision_safe] decides how many leading entries the mode expects set. */
static const char * const * vulkan_tuning_var_names(size_t & count, bool precision_safe) {
    // E24 split (order matters — the first kVulkanAlwaysDisabledCount entries stay disabled
    // in BOTH modes; the rest are the precision-safe-only speed set):
    //  * Always disabled: cooperative-matrix tiles (subgroup-16 family), graph replay and
    //    async submission (the Qualcomm submit/timeout family, #35596), shader clock, FA flip.
    //  * Safe-only: fp16/bf16 storage, MMVQ matvec, integer dot product and dot2, graph
    //    fusion/multi-add, narrow mul_mat, Stream-K, descriptor reuse, host-visible vidmem.
    //    A device whose precision-safe GPU load passed the coherence probe re-enables these
    //    (fast mode) from the next process; a fast-mode probe failure revokes the flag.
    static const char * const vars[] = {
        "GGML_VK_DISABLE_COOPMAT",
        "GGML_VK_DISABLE_COOPMAT2",
        "GGML_VK_DISABLE_COOPMAT2_DECODE_VECTOR",
        "GGML_VK_DISABLE_COOPMAT_MAINTENANCE1",
        "GGML_VK_DISABLE_GRAPH_REPLAY",
        "GGML_VK_DISABLE_ASYNC",
        "GGML_VK_DISABLE_SHADER_CLOCK",
        "GGML_VK_DISABLE_FA_FLIP",
        "GGML_VK_DISABLE_F16",
        "GGML_VK_DISABLE_BFLOAT16",
        "GGML_VK_DISABLE_BF16_NATIVE",
        "GGML_VK_DISABLE_MMVQ",
        "GGML_VK_DISABLE_INTEGER_DOT_PRODUCT",
        "GGML_VK_DISABLE_DOT2",
        "GGML_VK_DISABLE_GRAPH_OPTIMIZE",
        "GGML_VK_DISABLE_FUSION",
        "GGML_VK_DISABLE_MULTI_ADD",
        "GGML_VK_DISABLE_NARROW_MUL_MAT",
        "GGML_VK_DISABLE_STREAM_K",
        "GGML_VK_DISABLE_DESCRIPTOR_REUSE",
        "GGML_VK_DISABLE_HOST_VISIBLE_VIDMEM",
    };
    const size_t total = sizeof(vars) / sizeof(vars[0]);
    count = precision_safe ? total : kVulkanAlwaysDisabledCount;
    return vars;
}

void apply_vulkan_tuning_env(bool precision_safe) {
    // Every name below was checked against the pinned ggml-vulkan.cpp (6530e17a) env reads.
    // E23: pin bumped 7b923e60 -> 6530e17a (v1.2.0 + upstream Qualcomm Adreno fixes, chiefly
    // #30821 "avoid 8-bit vector pack/unpack, which miscompiles on multiple Qualcomm Adreno
    // GPUs" — the 8-bit dequant path behind Q4_0 decode salad even at n_ubatch=1, see E22).
    // E19 expansion: E18 still produced salad with the E14/E17 seven-knob list active, so the
    // remaining correctness-relevant paths are closed too — fused multi-add and narrow
    // mul_mat (bug-prone fused kernels), Stream-K splitting (prefill tiling), descriptor
    // reuse, dot2, bf16 storage, coopmat maintenance-1, the separate FUSION switch (the old
    // list only set GRAPH_OPTIMIZE), and the flash-attention flip variant. All are slower;
    // precision-safe mode is correctness-first by definition.
    // E24: fast mode (device-verified only) keeps just the always-disabled subset set and
    // explicitly unsets the speed set, so one applier drives both modes and the tuning-status
    // probe can prove which one enumeration actually saw.
    size_t expected_count = 0;
    const char * const * vars = vulkan_tuning_var_names(expected_count, precision_safe);
    size_t total_count = 0;
    (void) vulkan_tuning_var_names(total_count, true);
    for (size_t i = 0; i < expected_count; ++i) {
        setenv(vars[i], "1", 1);
    }
    for (size_t i = expected_count; i < total_count; ++i) {
        unsetenv(vars[i]);
    }
    LOGI("Vulkan tuning mode=%s: %zu fast paths disabled, %zu re-enabled",
         precision_safe ? "precision-safe" : "fast",
         expected_count, total_count - expected_count);
}

/**
 * E17 GPU root-cause fix, E24 mechanism. ggml-vulkan reads every GGML_VK_DISABLE_* env var
 * exactly once, while its vk_device feature flags are built during the first
 * ggml_backend_load_all() of the process (device->fp16, coopmat support, mmvq_mode, ...).
 * llama_backend_free() does NOT unload the registry, so a Vulkan device enumerated with the
 * wrong env keeps those feature flags for the whole process lifetime. That is why E16's GPU
 * coherence probe still failed twice with salad while the UI claimed precision-safe was ON:
 * the user's earlier CPU loads had already enumerated the device with tuning=0, and every
 * later setenv was a no-op.
 *
 * E17 applied the env from a library constructor; E24 instead seeds the mode flag from
 * Kotlin at Application.onCreate (before any model can load) and applies the env here, on
 * first backend init, from that flag. The flag's default is true (precision-safe), so even a
 * theoretical load before seeding enumerates safely. The seeding exists so a device that
 * already passed the probe in precision-safe mode can start its NEXT process in fast mode —
 * something a constructor-time constant could never express. Toggling the mode afterwards
 * still cannot rebuild the device; ensure_backend_initialized() says so instead of
 * pretending otherwise.
 */

/**
 * Brings the llama backend up once per process. The env tuning is applied exactly once, here
 * on first use, from the flag Kotlin seeded at app startup if nothing enumerated a device yet.
 * Only ever called from nativeLoadModel, after Kotlin has released the previous handle.
 */
void ensure_backend_initialized(bool precision_safe) {
    const int tuning = precision_safe ? 1 : 0;
    const int applied = g_backend_tuning.load();
    if (applied < 0) {
        // Nothing has enumerated devices yet in this process, so env set now still counts.
        apply_vulkan_tuning_env(precision_safe);
        g_backend_tuning.store(tuning);
    } else if (applied != tuning) {
        // ggml-vulkan froze its feature flags when the device was enumerated; re-setting env
        // vars now cannot change them. Be honest instead of claiming the mode was applied.
        LOGI("Vulkan tuning requested=%d but device was enumerated with %d; "
             "the new mode applies after the app is restarted",
             tuning, applied);
    }
    if (!g_backend_initialized.exchange(true)) {
        llama_log_set(droidnux_llama_log_callback, nullptr);
        llama_backend_init();
    }
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeIsAvailable(JNIEnv *, jobject) {
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeSetVulkanPrecisionSafe(JNIEnv *, jobject, jboolean enabled) {
    // Stored only: Kotlin seeds this at Application.onCreate (before any load can enumerate
    // the Vulkan device), and ensure_backend_initialized() applies it on first backend init.
    // Later calls cannot re-tune an enumerated device — that path logs honestly instead.
    // This call is safe from the Kotlin main thread while no handle is live.
    g_vulkan_precision_safe.store(enabled == JNI_TRUE);
    LOGI("Vulkan precision-safe mode requested: %s", enabled == JNI_TRUE ? "on" : "off");
}

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeSupportsGpuOffload(JNIEnv *, jobject) {
    // True only when the ggml-vulkan backend is compiled into this .so (GPU-04 build flag) AND
    // ggml registered a GPU device. A CPU-only build returns false, never a false promise.
    return llama_supports_gpu_offload() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGpuOffloadBundled(JNIEnv *, jobject) {
#if defined(DROIDNUX_GPU_OFFLOAD_BUNDLED) && DROIDNUX_GPU_OFFLOAD_BUNDLED
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeVulkanTuningStatus(JNIEnv * env, jobject) {
    // Device-verifiable proof (E21) of which tuning env vars are actually set in this
    // process right now. The diagnostic export carries only the Kotlin log ring, so the GPU
    // probe logs this string verbatim: set < expected-for-mode in a future export would prove
    // the envs never landed before enumeration — no more guessing from salad alone.
    const bool safe_mode = g_vulkan_precision_safe.load();
    size_t count = 0;
    const char * const * vars = vulkan_tuning_var_names(count, safe_mode);
    size_t set_count = 0;
    std::string missing;
    for (size_t i = 0; i < count; ++i) {
        if (getenv(vars[i]) != nullptr) {
            ++set_count;
        } else {
            if (!missing.empty()) {
                missing += ",";
            }
            missing += vars[i];
        }
    }
    std::string info = "tuningEnvSet=" + std::to_string(set_count) + "/" + std::to_string(count) +
        " tuningApplied=" + std::to_string(g_backend_tuning.load()) +
        " precisionSafe=" + std::string(safe_mode ? "on" : "off") +
        " tuningMode=" + std::string(safe_mode ? "precision-safe" : "fast") +
        " missing=" + (missing.empty() ? std::string("none") : missing);
    return env->NewStringUTF(info.c_str());
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeSystemInfo(JNIEnv * env, jobject) {
    const char * raw = llama_print_system_info();
    std::string info = std::string("llama.cpp v1.2.0+qcom (6530e17a) | gpuOffload=") +
        (llama_supports_gpu_offload() ? "true" : "false");
#if defined(DROIDNUX_GPU_OFFLOAD_BUNDLED) && DROIDNUX_GPU_OFFLOAD_BUNDLED
    info += " (ggml-vulkan bundled)";
#else
    info += " (CPU-only build)";
#endif
    info += " | devices=";
    const size_t n_devs = ggml_backend_dev_count();
    if (n_devs == 0) {
        info += "none";
    } else {
        for (size_t i = 0; i < n_devs; ++i) {
            ggml_backend_dev_t dev = ggml_backend_dev_get(i);
            const char * name = dev ? ggml_backend_dev_name(dev) : nullptr;
            if (i > 0) info += ",";
            info += (name && name[0] != '\0') ? name : "unknown";
        }
    }
    if (raw && raw[0] != '\0') {
        info += " | ";
        info += raw;
    }
    return utf8_to_jstring_safe(env, info);
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLastError(JNIEnv * env, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return utf8_to_jstring_safe(env, g_last_error);
}

/**
 * E15: keeps a CPU-only model off the Vulkan device entirely.
 *
 * llama.cpp registers every compiled backend and, when `model_params.devices` is null, builds the
 * model's host buffers and graph on *any* registered device - so `n_gpu_layers = 0` still routed the
 * "CPU" turn through ggml-vulkan. That is the best explanation for E14, where the CPU 3B produced
 * `nearUniform=yes` inside the GPU build but decoded sharply in the CPU build. Passing an explicit
 * CPU-only device list removes the Vulkan device from the model's scheduler.
 */
void apply_cpu_only_device_policy(llama_model_params & mparams) {
    // `llama_model_params::devices` is a NULL-terminated array of ggml_backend_dev_t (llama.h), not of
    // names. The array is static so it outlives the load call, but the device pointer is
    // re-resolved on every load (E17): a registry lookup is trivial at load time and a cached
    // pointer must never be trusted across backend lifetimes.
    static ggml_backend_dev_t cpu_only_devices[2] = {nullptr, nullptr};
    ggml_backend_dev_t cpu = ggml_backend_dev_by_name("CPU");
    if (cpu == nullptr) {
        LOGW("CPU backend device not found by name; leaving device list unset");
        return;
    }
    cpu_only_devices[0] = cpu;
    cpu_only_devices[1] = nullptr;
    mparams.devices = cpu_only_devices;
}

/**
 * E21 (GPU-07 round 4): GPU prefill is forced through ONE token per micro-batch.
 *
 * Why not 16 (E19) or 32 (E15/E17)? Both still failed on device (E20: fresh-process,
 * GPU-first load of Qwen2.5-0.5B-Q4_0 still produced multilingual salad, and the
 * strengthened probe correctly rejected it to CPU). Upstream llama.cpp issue #30654
 * (Adreno 840, same driver family as this Adreno 825) shows quantized MUL_MAT returns
 * WRONG results for n >= 2 tokens while n == 1 passes for every quant type; the issue
 * was closed by the stale bot, i.e. it is unfixed upstream and no GGML_VK_DISABLE_*
 * combination avoids it. Prefill at ubatch > 1 therefore writes wrong hidden states
 * into the KV cache, and decode (n == 1, correct) can never recover from a poisoned
 * context — confident gibberish at full speed, exactly the E7..E20 shape. Related
 * tiling history: #30106 (small-tile WM per subgroup, in our pin) and #25734.
 *
 * E24 note: with the `6530e17a` pin the owner device run (E23) produced coherent GPU
 * output at ubatch=1, so decode-shaped prefill was the remaining speed cost — fast mode
 * (entered only after that probe PASS) restores ubatch=32 under the same per-load probe.
 * n_ubatch = 1 makes every matmul decode-shaped (n == 1). Generation speed is unchanged
 * (decode was always n == 1; ~34 tok/s measured on this device in E18); only prefill
 * slows to token-by-token decode speed. The load-time coherence probe still verifies
 * end-to-end numerics before the handle is accepted, so a device where even n == 1 is
 * broken trips the latch and falls back to CPU rather than chatting garbage.
 */
uint32_t gpu_ubatch_cap(bool precision_safe) {
    // E24: fast mode (only ever entered after a precision-safe probe PASS on this device)
    // restores a normal 32-token micro-batch so prefill stops crawling token-by-token; the
    // probe still verifies every fast-mode load end-to-end and a failure revokes fast mode.
    return precision_safe ? 1u : 32u;
}

JNIEXPORT jlong JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeLoadModel(
    JNIEnv * env,
    jobject,
    jstring model_path_j,
    jint n_ctx_j,
    jint n_threads_j,
    jint n_gpu_layers_j
) {
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    ensure_backend_initialized(g_vulkan_precision_safe.load());
    g_abort_requested.store(false, std::memory_order_relaxed);
    g_last_cancelled.store(false, std::memory_order_relaxed);

    const std::string model_path = jstring_to_utf8(env, model_path_j);
    if (model_path.empty()) {
        set_last_error("Model path is empty.");
        return 0;
    }

    // GPU-04: offload only when the caller asks for it *and* this build actually carries the
    // ggml-vulkan backend. The Kotlin GpuOffloadGuard latch decides whether to ask.
    const bool gpu_bundled = llama_supports_gpu_offload();
    int32_t requested_gpu_layers = std::clamp<int>(n_gpu_layers_j, 0, 1024);
    if (!gpu_bundled) {
        requested_gpu_layers = 0;
    }

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = requested_gpu_layers;
    if (requested_gpu_layers == 0) {
        // Never leave the Vulkan device reachable for a CPU turn (see apply_cpu_only_device_policy).
        apply_cpu_only_device_policy(mparams);
    }
    llama_model * model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!model) {
        set_last_error("llama_model_load_from_file failed (unsupported architecture, corrupt GGUF, or low RAM).");
        return 0;
    }

    const int32_t train_ctx = llama_model_n_ctx_train(model);
    uint32_t n_ctx = static_cast<uint32_t>(std::clamp<int>(n_ctx_j, 256, 1048576));
    if (train_ctx > 0 && n_ctx > static_cast<uint32_t>(train_ctx)) {
        n_ctx = static_cast<uint32_t>(train_ctx);
    }
    const int32_t n_threads = std::clamp<int>(n_threads_j, 1, 8);

    auto cparams = llama_context_default_params();
    cparams.n_ctx = n_ctx;
    cparams.n_batch = std::min<uint32_t>(512, n_ctx);
    // GPU prefill runs one token per micro-batch (see gpu_ubatch_cap); CPU keeps the wide one.
    const uint32_t ubatch_cap =
        requested_gpu_layers > 0 ? gpu_ubatch_cap(g_vulkan_precision_safe.load()) : 256u;
    cparams.n_ubatch = std::min<uint32_t>(ubatch_cap, cparams.n_batch);
    cparams.n_threads = n_threads;
    cparams.n_threads_batch = n_threads;
    cparams.abort_callback = abort_callback;
    cparams.abort_callback_data = nullptr;
    // E19 precision-safe mode also keeps attention and the KV cache off the Vulkan fast paths:
    // flash-attention kernels and GPU-resident KV are both device-specific code paths that the
    // GGML_VK_DISABLE_* envs do not cover. Standard attention on CPU + GPU-resident weights is
    // markedly slower, but it removes two whole suspect classes in one move.
    // E24: flash-attention and GPU-resident KV stay off in BOTH modes until the subgroup-16
    // FA path is separately device-verified — fast mode re-enables the env-gated speed set
    // (fp16/MMVQ/dot-product/ubatch), not these two context-level paths.
    if (requested_gpu_layers > 0) {
        cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_DISABLED;
        cparams.offload_kqv = false;
    }

    LOGI(
        "Load tuning: gpuLayers=%d devices=%s n_batch=%u n_ubatch=%u precisionSafe=%s",
        requested_gpu_layers,
        requested_gpu_layers > 0 ? "auto(vulkan+cpu)" : "CPU-only",
        cparams.n_batch,
        cparams.n_ubatch,
        g_vulkan_precision_safe.load() ? "on" : "off");

    llama_context * ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        llama_model_free(model);
        set_last_error("llama_init_from_model failed (insufficient RAM for KV cache at ctx=" +
            std::to_string(n_ctx) + "). Try a smaller context window.");
        return 0;
    }

    auto * handle = new LlamaHandle();
    handle->model = model;
    handle->ctx = ctx;
    handle->vocab = llama_model_get_vocab(model);
    handle->n_ctx = n_ctx;
    handle->n_ctx_train = train_ctx;
    handle->n_threads = n_threads;
    handle->n_gpu_layers = requested_gpu_layers;
    handle->gpu_offload_active = requested_gpu_layers > 0 && gpu_bundled;

    // GPU-04 smoke: decode one token through the Vulkan graph before the handle reaches Kotlin.
    // shaderc compiles ggml's shaders on first use (measured 14.3 s on an Adreno 825 for the first
    // GPU embedding call), so paying it here keeps the user's first token from looking like a hang.
    // It also fails fast: a broken/incompatible driver now dies at load time instead of mid-chat.
    if (handle->gpu_offload_active) {
        const int64_t warm_start = ggml_time_us();
        const llama_token bos = llama_vocab_bos(handle->vocab);
        llama_token smoke = bos;
        if (smoke < 0) {
            const llama_token nl = llama_vocab_nl(handle->vocab);
            smoke = nl >= 0 ? nl : 0;
        }
        llama_token probe = smoke;
        llama_batch warm_batch = llama_batch_get_one(&probe, 1);
        const int32_t warm_rc = llama_decode(handle->ctx, warm_batch);
        handle->gpu_warmup_ms = (ggml_time_us() - warm_start) / 1000;
        if (warm_rc != 0) {
            const int64_t warm_ms = handle->gpu_warmup_ms;
            const int32_t layers = handle->n_gpu_layers;
            llama_free(handle->ctx);
            llama_model_free(handle->model);
            delete handle;
            set_last_error(
                "GPU warmup decode failed (rc=" + std::to_string(warm_rc) + ", layers=" +
                std::to_string(layers) + ", " + std::to_string(warm_ms) +
                " ms). This device/driver cannot run ggml-vulkan for this model; "
                "turn GPU offload off or pick a smaller model.");
            return 0;
        }
        llama_memory_clear(llama_get_memory(handle->ctx), true);
        LOGI("GPU warmup: 1-token Vulkan decode %lld ms", static_cast<long long>(handle->gpu_warmup_ms));
    }

    const uint64_t params_m = llama_model_n_params(model) / 1000000ULL;
    const uint64_t size_mb = llama_model_size(model) / (1024ULL * 1024ULL);
    handle->model_summary = "params=" + std::to_string(params_m) + "M; size=" +
        std::to_string(size_mb) + "MiB; ctx=" + std::to_string(n_ctx) +
        "/" + std::to_string(train_ctx) + "; threads=" + std::to_string(n_threads) +
        "; backend=" + (handle->gpu_offload_active
            ? ("GPU(vulkan,gpuLayers=" + std::to_string(handle->n_gpu_layers) +
                (g_vulkan_precision_safe.load() ? ",safe" : "") + ")")
            : std::string("CPU"));
    if (handle->gpu_offload_active && handle->gpu_warmup_ms >= 0) {
        handle->model_summary += "; gpuWarmupMs=" + std::to_string(handle->gpu_warmup_ms);
    }
    LOGI("Loaded GGUF model: %s", handle->model_summary.c_str());
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT jlong JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetGpuWarmupMs(
    JNIEnv *, jobject, jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    return handle ? static_cast<jlong>(handle->gpu_warmup_ms) : -1;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLoadedGpuLayers(
    JNIEnv *, jobject, jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    return handle ? handle->n_gpu_layers : 0;
}

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeIsGpuOffloadActive(
    JNIEnv *, jobject, jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    return (handle && handle->gpu_offload_active) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetTrainContext(
    JNIEnv *, jobject, jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    return handle ? handle->n_ctx_train : 0;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLoadedContext(
    JNIEnv *, jobject, jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    return handle ? static_cast<jint>(handle->n_ctx) : 0;
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLastDiagnostics(JNIEnv * env, jobject) {
    std::lock_guard<std::mutex> lock(g_diag_mutex);
    return utf8_to_jstring_safe(env, g_last_diagnostics);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLastPromptTokens(JNIEnv *, jobject) {
    return g_last_prompt_tokens.load(std::memory_order_relaxed);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetLastDroppedTurns(JNIEnv *, jobject) {
    return g_last_dropped_turns.load(std::memory_order_relaxed);
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGetModelSummary(
    JNIEnv * env,
    jobject,
    jlong handle_ptr
) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle) return utf8_to_jstring_safe(env, "");
    return utf8_to_jstring_safe(env, handle->model_summary);
}

JNIEXPORT void JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeRequestCancel(JNIEnv *, jobject) {
    g_abort_requested.store(true, std::memory_order_relaxed);
}

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeWasLastCancelled(JNIEnv *, jobject) {
    return g_last_cancelled.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGenerate(
    JNIEnv * env,
    jobject,
    jlong handle_ptr,
    jstring system_prompt_j,
    jstring user_prompt_j,
    jint max_tokens_j,
    jfloat temperature_j,
    jobject callback
) {
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->ctx || !handle->model || !handle->vocab) {
        set_last_error("No GGUF model loaded.");
        return -1;
    }
    const std::string sys_prompt = jstring_to_utf8(env, system_prompt_j);
    std::vector<ChatTurn> turns;
    turns.push_back({"user", jstring_to_utf8(env, user_prompt_j)});
    return run_generation_core(env, handle, sys_prompt, turns, max_tokens_j, temperature_j, callback);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeGenerateChat(
    JNIEnv * env,
    jobject,
    jlong handle_ptr,
    jstring system_prompt_j,
    jobjectArray roles_j,
    jobjectArray contents_j,
    jint max_tokens_j,
    jfloat temperature_j,
    jint top_k_j,
    jfloat top_p_j,
    jfloat repeat_penalty_j,
    jobject callback
) {
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->ctx || !handle->model || !handle->vocab) {
        set_last_error("No GGUF model loaded.");
        return -1;
    }
    const std::string sys_prompt = jstring_to_utf8(env, system_prompt_j);
    std::vector<ChatTurn> turns;
    if (roles_j && contents_j) {
        const jsize r_len = env->GetArrayLength(roles_j);
        const jsize c_len = env->GetArrayLength(contents_j);
        const jsize count = std::min(r_len, c_len);
        turns.reserve(static_cast<size_t>(count));
        for (jsize i = 0; i < count; ++i) {
            auto r_obj = static_cast<jstring>(env->GetObjectArrayElement(roles_j, i));
            auto c_obj = static_cast<jstring>(env->GetObjectArrayElement(contents_j, i));
            std::string role = jstring_to_utf8(env, r_obj);
            std::string content = jstring_to_utf8(env, c_obj);
            if (r_obj) env->DeleteLocalRef(r_obj);
            if (c_obj) env->DeleteLocalRef(c_obj);
            if (!content.empty() && (role == "user" || role == "assistant" || role == "system")) {
                turns.push_back({std::move(role), std::move(content)});
            }
        }
    }
    if (turns.empty()) {
        set_last_error("Chat turn history is empty.");
        return -2;
    }
    SamplingConfig sampling;
    sampling.top_k = top_k_j;
    sampling.top_p = top_p_j;
    sampling.repeat_penalty = repeat_penalty_j;
    return run_generation_core(
        env, handle, sys_prompt, turns, max_tokens_j, temperature_j, callback, sampling);
}

// Compute L2-normalized real transformer embedding vector from the loaded GGUF model.
// Uses an ephemeral embeddings context sharing the model weights (zero chat KV-cache side effects).
JNIEXPORT jfloatArray JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeEmbedText(
    JNIEnv * env,
    jobject,
    jlong handle_ptr,
    jstring text_j
) {
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->model || !handle->vocab) {
        set_last_error("No GGUF model loaded for neural embeddings.");
        return nullptr;
    }
    const std::string text = jstring_to_utf8(env, text_j);
    if (text.empty()) {
        set_last_error("Embedding input text is empty.");
        return nullptr;
    }

    int32_t n_tok = -llama_tokenize(
        handle->vocab,
        text.c_str(),
        static_cast<int32_t>(text.size()),
        nullptr,
        0,
        true,
        true
    );
    if (n_tok <= 0) {
        set_last_error("Failed to tokenize text for neural embedding.");
        return nullptr;
    }
    const int32_t max_emb_tok = 500;
    std::vector<llama_token> tokens(static_cast<size_t>(n_tok));
    int32_t actual = llama_tokenize(
        handle->vocab,
        text.c_str(),
        static_cast<int32_t>(text.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (actual <= 0) {
        set_last_error("Embedding token buffer mismatch.");
        return nullptr;
    }
    tokens.resize(static_cast<size_t>(std::min(actual, max_emb_tok)));

    auto eparams = llama_context_default_params();
    eparams.n_ctx = 512;
    eparams.n_batch = 512;
    eparams.n_ubatch = 512;
    eparams.n_threads = handle->n_threads;
    eparams.n_threads_batch = handle->n_threads;
    eparams.embeddings = true;
    eparams.pooling_type = LLAMA_POOLING_TYPE_LAST;
    eparams.attention_type = LLAMA_ATTENTION_TYPE_CAUSAL;

    llama_context * emb_ctx = llama_init_from_model(handle->model, eparams);
    if (!emb_ctx) {
        set_last_error("Failed creating ephemeral embedding context.");
        return nullptr;
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    int32_t rc = llama_decode(emb_ctx, batch);
    if (rc != 0) {
        llama_free(emb_ctx);
        set_last_error("Embedding decode failed (rc=" + std::to_string(rc) + ").");
        return nullptr;
    }

    const int32_t n_embd = llama_model_n_embd(handle->model);
    const float * raw_embd = llama_get_embeddings_seq(emb_ctx, 0);
    if (!raw_embd) {
        raw_embd = llama_get_embeddings_ith(emb_ctx, -1);
    }
    if (!raw_embd || n_embd <= 0) {
        llama_free(emb_ctx);
        set_last_error("Model did not return embedding vector.");
        return nullptr;
    }

    std::vector<float> vec(raw_embd, raw_embd + n_embd);
    llama_free(emb_ctx);

    double norm_sq = 0.0;
    for (float v : vec) norm_sq += static_cast<double>(v) * static_cast<double>(v);
    const double norm = std::sqrt(norm_sq);
    if (norm > 1e-12) {
        for (float & v : vec) v = static_cast<float>(v / norm);
    }

    jfloatArray out = env->NewFloatArray(n_embd);
    if (!out) return nullptr;
    env->SetFloatArrayRegion(out, 0, n_embd, vec.data());
    return out;
}

JNIEXPORT void JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeUnloadModel(JNIEnv *, jobject, jlong handle_ptr) {
    g_abort_requested.store(true, std::memory_order_relaxed);
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle) return;
    if (handle->ctx) {
        llama_free(handle->ctx);
        handle->ctx = nullptr;
    }
    if (handle->model) {
        llama_model_free(handle->model);
        handle->model = nullptr;
    }
    delete handle;
    // E17 correction of the E12 theory: llama_backend_free() only calls ggml_quantize_free();
    // it does NOT unload the ggml registry, so devices (and their frozen Vulkan feature flags)
    // persist for the process lifetime and the next load does not start from a "clean" registry.
    // The real E12/E14 contamination was devices=NULL routing CPU turns through Vulkan (fixed by
    // apply_cpu_only_device_policy). Keep the call for its quantize-table reset; deliberately do
    // not reset g_backend_initialized, because the registry is still registered.
    llama_backend_free();
    LOGI("Unloaded GGUF model.");
}

} // extern "C"
