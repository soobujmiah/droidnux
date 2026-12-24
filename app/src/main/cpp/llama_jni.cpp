#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "DroidNuxLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
    uint32_t n_ctx = 2048;
    int32_t n_threads = 4;
    std::string model_summary;
};

std::mutex g_mutex;
std::mutex g_exec_mutex;
std::string g_last_error;
std::atomic<bool> g_backend_initialized{false};
std::atomic<bool> g_abort_requested{false};
std::atomic<bool> g_last_cancelled{false};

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
            continue; // continuation byte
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

std::string build_prompt(
    const llama_model * model,
    const std::string & system_prompt,
    const std::string & user_prompt
) {
    const char * tmpl = llama_model_chat_template(model, nullptr);
    std::vector<llama_chat_message> msgs;
    if (!system_prompt.empty()) {
        msgs.push_back({"system", system_prompt.c_str()});
    }
    msgs.push_back({"user", user_prompt.c_str()});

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
                return formatted;
            }
        }
    }

    // Fallback ChatML template (matches Qwen2.5/Qwen2/SmolLM/etc. GGUF models cleanly).
    std::string fallback;
    if (!system_prompt.empty()) {
        fallback += "<|im_start|>system\n" + system_prompt + "<|im_end|>\n";
    }
    fallback += "<|im_start|>user\n" + user_prompt + "<|im_end|>\n<|im_start|>assistant\n";
    return fallback;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeIsAvailable(JNIEnv *, jobject) {
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeSupportsGpuOffload(JNIEnv *, jobject) {
    return llama_supports_gpu_offload() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeSystemInfo(JNIEnv * env, jobject) {
    const char * raw = llama_print_system_info();
    std::string info = std::string("llama.cpp v1.2.0 (7b923e60) | gpuOffload=") +
        (llama_supports_gpu_offload() ? "true" : "false");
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

JNIEXPORT jlong JNICALL
Java_io_droidnux_app_platform_ai_NativeLlamaBridge_nativeLoadModel(
    JNIEnv * env,
    jobject,
    jstring model_path_j,
    jint n_ctx_j,
    jint n_threads_j
) {
    if (!g_backend_initialized.exchange(true)) {
        llama_log_set(droidnux_llama_log_callback, nullptr);
        llama_backend_init();
    }
    std::lock_guard<std::mutex> exec_lock(g_exec_mutex);
    g_abort_requested.store(false, std::memory_order_relaxed);
    g_last_cancelled.store(false, std::memory_order_relaxed);

    const std::string model_path = jstring_to_utf8(env, model_path_j);
    if (model_path.empty()) {
        set_last_error("Model path is empty.");
        return 0;
    }

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0; // CPU backend in v0.4.2-m4; ggml-vulkan offload planned next.
    llama_model * model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!model) {
        set_last_error("llama_model_load_from_file failed (unsupported architecture, corrupt GGUF, or low RAM).");
        return 0;
    }

    const int32_t train_ctx = llama_model_n_ctx_train(model);
    uint32_t n_ctx = static_cast<uint32_t>(std::clamp<int>(n_ctx_j, 256, 4096));
    if (train_ctx > 0 && n_ctx > static_cast<uint32_t>(train_ctx)) {
        n_ctx = static_cast<uint32_t>(train_ctx);
    }
    const int32_t n_threads = std::clamp<int>(n_threads_j, 1, 8);

    auto cparams = llama_context_default_params();
    cparams.n_ctx = n_ctx;
    cparams.n_batch = std::min<uint32_t>(512, n_ctx);
    cparams.n_ubatch = std::min<uint32_t>(256, cparams.n_batch);
    cparams.n_threads = n_threads;
    cparams.n_threads_batch = n_threads;
    cparams.abort_callback = abort_callback;
    cparams.abort_callback_data = nullptr;

    llama_context * ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        llama_model_free(model);
        set_last_error("llama_init_from_model failed (insufficient RAM for KV cache).");
        return 0;
    }

    auto * handle = new LlamaHandle();
    handle->model = model;
    handle->ctx = ctx;
    handle->vocab = llama_model_get_vocab(model);
    handle->n_ctx = n_ctx;
    handle->n_threads = n_threads;

    const uint64_t params_m = llama_model_n_params(model) / 1000000ULL;
    const uint64_t size_mb = llama_model_size(model) / (1024ULL * 1024ULL);
    handle->model_summary = "params=" + std::to_string(params_m) + "M; size=" +
        std::to_string(size_mb) + "MiB; ctx=" + std::to_string(n_ctx) +
        "/" + std::to_string(train_ctx) + "; threads=" + std::to_string(n_threads) +
        "; backend=CPU";
    LOGI("Loaded GGUF model: %s", handle->model_summary.c_str());
    return reinterpret_cast<jlong>(handle);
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

    g_abort_requested.store(false, std::memory_order_relaxed);
    g_last_cancelled.store(false, std::memory_order_relaxed);
    llama_set_abort_callback(handle->ctx, abort_callback, nullptr);
    llama_memory_clear(llama_get_memory(handle->ctx), true);

    const std::string sys_prompt = jstring_to_utf8(env, system_prompt_j);
    const std::string user_prompt = jstring_to_utf8(env, user_prompt_j);
    const std::string prompt = build_prompt(handle->model, sys_prompt, user_prompt);
    const int32_t max_tokens = std::clamp<int32_t>(max_tokens_j, 8, 1024);

    // Tokenize prompt
    int32_t n_prompt_tokens = -llama_tokenize(
        handle->vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        nullptr,
        0,
        true,
        true
    );
    if (n_prompt_tokens <= 0) {
        set_last_error("Prompt tokenization failed.");
        return -2;
    }
    const int32_t max_prompt = static_cast<int32_t>(handle->n_ctx) - 16;
    if (n_prompt_tokens > max_prompt) {
        set_last_error("Prompt exceeds loaded context window.");
        return -3;
    }

    std::vector<llama_token> tokens(static_cast<size_t>(n_prompt_tokens));
    int32_t actual = llama_tokenize(
        handle->vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (actual < 0) {
        set_last_error("Prompt tokenization buffer mismatch.");
        return -2;
    }
    tokens.resize(static_cast<size_t>(actual));

    // Resolve Java callback method (void onToken(String))
    jmethodID on_token_method = nullptr;
    if (callback) {
        jclass cls = env->GetObjectClass(callback);
        if (cls) {
            on_token_method = env->GetMethodID(cls, "onToken", "(Ljava/lang/String;)V");
            env->DeleteLocalRef(cls);
        }
    }

    // Feed prompt in chunks <= 256 so cancellation responds rapidly and ubatch fits cleanly.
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
        llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.90f, 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }

    std::string pending_utf8;
    char piece_buf[256];
    int32_t generated_count = 0;
    const int32_t budget = std::min(max_tokens, static_cast<int32_t>(handle->n_ctx) - static_cast<int32_t>(tokens.size()) - 1);

    for (int32_t step = 0; step < budget; ++step) {
        if (g_abort_requested.load(std::memory_order_relaxed)) {
            g_last_cancelled.store(true, std::memory_order_relaxed);
            break;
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
    LOGI("Unloaded GGUF model.");
}

} // extern "C"
