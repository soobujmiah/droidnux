package io.droidnux.core.ai

/**
 * Model-store categories, grouped by the runtime that would execute the file (E17). The store
 * covers every model type the app knows about; entries whose runtime is not bundled yet are
 * still downloadable and registered (with an honest "runtime planned" note) so the catalog is
 * complete without pretending they can run today.
 */
enum class StoreCategory(
    val runtimeLabel: String,
    /** True when a bundled runtime in this build can actually execute the category. */
    val runnableToday: Boolean,
) {
    LLM_LLAMA("llama.cpp (CPU / Vulkan GPU)", runnableToday = true),
    EMBEDDING("embeddings (registry; engine planned)", runnableToday = false),
    VISION("vision / mmproj (runtime planned)", runnableToday = false),
    DIFFUSION("Stable Diffusion (runtime planned)", runnableToday = false),
    ONNX("ONNX Runtime (not bundled)", runnableToday = false),
    TFLITE("LiteRT / TFLite (not bundled)", runnableToday = false),
}

/**
 * One downloadable model in the store. [url] is a direct file link (no login wall); integrity
 * is established at download time by the registry's streaming SHA-256, exactly like a SAF
 * import, and the entry records its publisher + upstream license.
 */
data class StoreEntry(
    val id: String,
    val displayName: String,
    val publisher: String,
    val category: StoreCategory,
    val modality: ModelModality,
    val fileName: String,
    val url: String,
    /** Exact upstream size when known, else null (quota is still enforced while streaming). */
    val sizeBytes: Long?,
    val license: String,
    /** Quantization / variant label, e.g. "Q4_K_M". */
    val quantization: String = "",
    /** Sub-brand / type label shown on the card, e.g. "Coder", "Reasoning (distilled)". */
    val variant: String = "",
    /**
     * E19: the file is built for an NPU execution path (quantised ONNX intended for a vendor
     * NPU delegate). The NPU runtime itself is still not bundled, so such entries download and
     * register honestly as "runtime planned" — the tag exists so NPU-supported models are
     * findable as their runtime lands, never as a claim they execute today.
     */
    val npuSupported: Boolean = false,
) {
    /** Human size label for store cards, e.g. `~397 MB` / `2.0 GB`. */
    fun sizeLabel(): String {
        val bytes = sizeBytes ?: return "size varies"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            val gb = mb / 1024.0
            "~" + (kotlin.math.round(gb * 10) / 10.0).toString() + " GB"
        } else {
            "~" + kotlin.math.round(mb).toInt().toString() + " MB"
        }
    }
}

/**
 * Curated open-source downloads (E17, expanded E19 to 16 entries across 9 publishers).
 * Every URL below was verified against the publisher repository file listing at
 * implementation time (2026-12-26); direct `resolve/main` links need no account.
 * Anything else can be fetched through the store's custom-URL field.
 */
object ModelStoreCatalog {

    private const val HF = "https://huggingface.co"

    val categories: List<StoreCategory> = StoreCategory.entries

    val entries: List<StoreEntry> = listOf(
        // ---- LLM (llama.cpp, runnable today) ----
        StoreEntry(
            id = "qwen25-05b-q4km",
            displayName = "Qwen2.5 0.5B Instruct",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            url = "$HF/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 491_400_032L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "qwen25-15b-q4km",
            displayName = "Qwen2.5 1.5B Instruct",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            url = "$HF/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_117_320_736L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "qwen25-3b-q4km",
            displayName = "Qwen2.5 3B Instruct",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            url = "$HF/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
            sizeBytes = 2_104_932_768L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "llama32-3b-q4km",
            displayName = "Llama 3.2 3B Instruct",
            publisher = "Meta (via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            url = "$HF/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            sizeBytes = 2_019_377_696L,
            license = "Llama 3.2 Community License",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "phi3-mini-q4",
            displayName = "Phi-3 Mini 4K Instruct",
            publisher = "Microsoft",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "Phi-3-mini-4k-instruct-q4.gguf",
            url = "$HF/microsoft/Phi-3-mini-4k-instruct-gguf/resolve/main/Phi-3-mini-4k-instruct-q4.gguf",
            sizeBytes = 2_393_231_072L,
            license = "MIT",
            quantization = "Q4",
        ),
        // ---- Embedding GGUF (registry today; embedding engine planned) ----
        StoreEntry(
            id = "nomic-embed-v15-q8",
            displayName = "Nomic Embed Text v1.5",
            publisher = "Nomic AI",
            category = StoreCategory.EMBEDDING,
            modality = ModelModality.EMBEDDING,
            fileName = "nomic-embed-text-v1.5.Q8_0.gguf",
            url = "$HF/nomic-ai/nomic-embed-text-v1.5-GGUF/resolve/main/nomic-embed-text-v1.5.Q8_0.gguf",
            sizeBytes = 146_146_432L,
            license = "Apache-2.0",
            quantization = "Q8_0",
            variant = "Embedding",
        ),
        // ---- Vision (VL model + its mmproj projector; multimodal runtime planned) ----
        StoreEntry(
            id = "qwen2vl-2b-q4km",
            displayName = "Qwen2-VL 2B Instruct",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.VISION,
            modality = ModelModality.MULTIMODAL,
            fileName = "Qwen2-VL-2B-Instruct-Q4_K_M.gguf",
            url = "$HF/lmstudio-community/Qwen2-VL-2B-Instruct-GGUF/resolve/main/Qwen2-VL-2B-Instruct-Q4_K_M.gguf",
            sizeBytes = 986_046_944L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
            variant = "Vision-language",
        ),
        StoreEntry(
            id = "qwen2vl-2b-mmproj",
            displayName = "Qwen2-VL 2B Vision Projector (mmproj)",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.VISION,
            modality = ModelModality.VISION_OCR,
            fileName = "mmproj-model-f32.gguf",
            url = "$HF/lmstudio-community/Qwen2-VL-2B-Instruct-GGUF/resolve/main/mmproj-model-f32.gguf",
            sizeBytes = 2_661_115_392L,
            license = "Apache-2.0",
            quantization = "F32 projector",
            variant = "Vision projector",
        ),
        // ---- E19: more brands and sub-types, every file verified against the publisher repo ----
        StoreEntry(
            id = "llama32-1b-q4km",
            displayName = "Llama 3.2 1B Instruct",
            publisher = "Meta (via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            url = "$HF/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            sizeBytes = 807_694_464L,
            license = "Llama 3.2 Community License",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "gemma2-2b-q4km",
            displayName = "Gemma 2 2B IT",
            publisher = "Google (via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "gemma-2-2b-it-Q4_K_M.gguf",
            url = "$HF/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            sizeBytes = 1_708_582_752L,
            license = "Gemma Terms of Use",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "smollm2-17b-q4km",
            displayName = "SmolLM2 1.7B Instruct",
            publisher = "Hugging Face",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "smollm2-1.7b-instruct-q4_k_m.gguf",
            url = "$HF/HuggingFaceTB/SmolLM2-1.7B-Instruct-GGUF/resolve/main/smollm2-1.7b-instruct-q4_k_m.gguf",
            sizeBytes = 1_055_609_536L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "qwen25-coder-15b-q4km",
            displayName = "Qwen2.5 Coder 1.5B Instruct",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            url = "$HF/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_117_320_768L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
            variant = "Coder",
        ),
        StoreEntry(
            id = "deepseek-r1-distill-15b-q4km",
            displayName = "DeepSeek R1 Distill Qwen 1.5B",
            publisher = "DeepSeek (via unsloth)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            url = "$HF/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            sizeBytes = 1_117_321_312L,
            license = "MIT",
            quantization = "Q4_K_M",
            variant = "Reasoning (distilled)",
        ),
        StoreEntry(
            id = "mistral7b-v03-q4km",
            displayName = "Mistral 7B Instruct v0.3",
            publisher = "Mistral AI (via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "Mistral-7B-Instruct-v0.3-Q4_K_M.gguf",
            url = "$HF/bartowski/Mistral-7B-Instruct-v0.3-GGUF/resolve/main/Mistral-7B-Instruct-v0.3-Q4_K_M.gguf",
            sizeBytes = 4_372_812_000L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        StoreEntry(
            id = "qwen25-7b-q4km",
            displayName = "Qwen2.5 7B Instruct",
            publisher = "Qwen (Alibaba, via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "Qwen2.5-7B-Instruct-Q4_K_M.gguf",
            url = "$HF/bartowski/Qwen2.5-7B-Instruct-GGUF/resolve/main/Qwen2.5-7B-Instruct-Q4_K_M.gguf",
            sizeBytes = 4_683_074_240L,
            license = "Apache-2.0",
            quantization = "Q4_K_M",
        ),
        // ---- E27: small phone-first additions (sizes re-verified against the publisher
        // repo listings 2026-12-27; the Q4_0 file matches the owner's device checkpoint) ----
        StoreEntry(
            id = "smollm2-360m-q8",
            displayName = "SmolLM2 360M Instruct",
            publisher = "Hugging Face",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "smollm2-360m-instruct-q8_0.gguf",
            url = "$HF/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q8_0.gguf",
            sizeBytes = 386_404_992L,
            license = "Apache-2.0",
            quantization = "Q8_0",
            variant = "Tiny / fastest",
        ),
        StoreEntry(
            id = "qwen25-05b-q8",
            displayName = "Qwen2.5 0.5B Instruct (Q8_0)",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-0.5b-instruct-q8_0.gguf",
            url = "$HF/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q8_0.gguf",
            sizeBytes = 675_710_816L,
            license = "Apache-2.0",
            quantization = "Q8_0",
            variant = "Quality small",
        ),
        StoreEntry(
            id = "qwen25-05b-q40",
            displayName = "Qwen2.5 0.5B Instruct (Q4_0)",
            publisher = "Qwen (Alibaba)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "qwen2.5-0.5b-instruct-q4_0.gguf",
            url = "$HF/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_0.gguf",
            sizeBytes = 428_730_208L,
            license = "Apache-2.0",
            quantization = "Q4_0",
            variant = "GPU-proven class",
        ),
        StoreEntry(
            id = "gemma3-1b-q4km",
            displayName = "Gemma 3 1B IT",
            publisher = "Google (via bartowski)",
            category = StoreCategory.LLM_LLAMA,
            modality = ModelModality.TEXT,
            fileName = "google_gemma-3-1b-it-Q4_K_M.gguf",
            url = "$HF/bartowski/google_gemma-3-1b-it-GGUF/resolve/main/google_gemma-3-1b-it-Q4_K_M.gguf",
            sizeBytes = 806_058_496L,
            license = "Gemma Terms of Use",
            quantization = "Q4_K_M",
            variant = "Multimodal-ready arch (text GGUF)",
        ),
        // ---- ONNX embedding built for NPU-class delegates (runtime still planned) ----
        StoreEntry(
            id = "minilm-l6-v2-onnx-int8",
            displayName = "all-MiniLM-L6-v2 (ONNX)",
            publisher = "sentence-transformers",
            category = StoreCategory.ONNX,
            modality = ModelModality.EMBEDDING,
            fileName = "model_qint8_arm64.onnx",
            url = "$HF/sentence-transformers/all-MiniLM-L6-v2/resolve/main/onnx/model_qint8_arm64.onnx",
            sizeBytes = 23_026_053L,
            license = "Apache-2.0",
            quantization = "INT8 (ARM64)",
            variant = "Embedding",
            npuSupported = true,
        ),
    )

    fun entryById(id: String): StoreEntry? = entries.firstOrNull { it.id == id }

    fun entriesFor(category: StoreCategory): List<StoreEntry> =
        entries.filter { it.category == category }

    /** Device-fit badge for a store card (E19): computed, never hardcoded per entry. */
    enum class Recommendation {
        /** Small enough to run comfortably on almost any current phone. */
        RECOMMENDED,

        /** Fits this device class; heavier than the RECOMMENDED band. */
        GOOD_FIT,
    }

    /**
     * E19 "which model will work better on this device" rule, from the entry's exact size and
     * the device's total RAM only — no entry is hand-labelled. Unknown-size entries get no
     * badge (their upstream listing did not carry a size we verified).
     */
    fun recommendation(entry: StoreEntry, deviceTotalRamMb: Long): Recommendation? {
        val sizeBytes = entry.sizeBytes ?: return null
        val sizeMb = sizeBytes / (1024L * 1024L)
        return when {
            entry.category == StoreCategory.EMBEDDING && sizeMb <= 350L -> Recommendation.RECOMMENDED
            entry.category == StoreCategory.LLM_LLAMA && sizeMb <= 900L -> Recommendation.RECOMMENDED
            entry.category == StoreCategory.LLM_LLAMA && sizeMb <= 1_400L -> Recommendation.GOOD_FIT
            entry.category == StoreCategory.LLM_LLAMA && sizeMb <= 2_400L && deviceTotalRamMb >= 6_144L ->
                Recommendation.GOOD_FIT
            else -> null
        }
    }

    fun entriesForRecommendation(recommendation: Recommendation, deviceTotalRamMb: Long): List<StoreEntry> =
        entries.filter { recommendation(it, deviceTotalRamMb) == recommendation }

    /** Entries carrying an NPU execution path (runtime planned; see [StoreEntry.npuSupported]). */
    fun npuSupportedEntries(): List<StoreEntry> = entries.filter { it.npuSupported }

    /**
     * Best-effort store category for an arbitrary downloaded file name, used by the custom-URL
     * download so the registry entry lands in the right modality bucket.
     */
    fun inferCategory(fileName: String): StoreCategory {
        val name = fileName.lowercase()
        return when {
            name.contains("mmproj") -> StoreCategory.VISION
            name.endsWith(".onnx") -> StoreCategory.ONNX
            name.endsWith(".tflite") || name.endsWith(".litert") -> StoreCategory.TFLITE
            name.contains("embed") -> StoreCategory.EMBEDDING
            name.contains("sd") || name.contains("flux") || name.contains("diffus") -> StoreCategory.DIFFUSION
            else -> StoreCategory.LLM_LLAMA
        }
    }

    fun inferModality(fileName: String): ModelModality = when (inferCategory(fileName)) {
        StoreCategory.LLM_LLAMA -> ModelModality.TEXT
        StoreCategory.EMBEDDING -> ModelModality.EMBEDDING
        StoreCategory.VISION -> ModelModality.MULTIMODAL
        StoreCategory.DIFFUSION -> ModelModality.MULTIMODAL
        StoreCategory.ONNX, StoreCategory.TFLITE -> ModelModality.TEXT
    }
}
