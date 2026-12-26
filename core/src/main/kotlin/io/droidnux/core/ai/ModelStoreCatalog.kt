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
 * Curated open-source downloads (E17). Every URL below was verified against the publisher
 * repository file listing at implementation time; direct `resolve/main` links need no account.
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
            sizeBytes = null,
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
            sizeBytes = null,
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
        ),
    )

    fun entryById(id: String): StoreEntry? = entries.firstOrNull { it.id == id }

    fun entriesFor(category: StoreCategory): List<StoreEntry> =
        entries.filter { it.category == category }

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
