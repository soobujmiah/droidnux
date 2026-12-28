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
 * One downloadable model in the store. [url] is a direct file link (no login wall). Curated
 * entries carry the upstream Hub LFS SHA-256 in [expectedSha256], which is enforced by the
 * registry's streaming digest check. A locally computed digest alone does not establish publisher
 * authenticity; the entry also records its publisher + upstream license.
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
    /** Upstream Hub LFS SHA-256; downloads must match this value when present. */
    val expectedSha256: String? = null,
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
            expectedSha256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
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
            expectedSha256 = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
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
            expectedSha256 = "626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d",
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
            expectedSha256 = "6c1a2b41161032677be168d354123594c0e6e67d2b9227c84f296ad037c728ff",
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
            expectedSha256 = "8a83c7fb9049a9b2e92266fa7ad04933bb53aa1e85136b7b30f1b8000ff2edef",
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
            expectedSha256 = "3e24342164b3d94991ba9692fdc0dd08e3fd7362e0aacc396a9a5c54a544c3b7",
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
            expectedSha256 = "20868587821c6b9f82089daac35918f8150c3568e3c4a2cdd51a24b6dd75ab79",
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
            expectedSha256 = "3b5a4e3b50652c60f7a027fb113d7e9d8f9411b0702f4de4e0743f71a3355530",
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
            expectedSha256 = "6f85a640a97cf2bf5b8e764087b1e83da0fdb51d7c9fab7d0fece9385611df83",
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
            expectedSha256 = "e0aee85060f168f0f2d8473d7ea41ce2f3230c1bc1374847505ea599288a7787",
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
            expectedSha256 = "decd2598bc2c8ed08c19adc3c8fdd461ee19ed5708679d1c54ef54a5a30d4f33",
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
            expectedSha256 = "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046",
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
            expectedSha256 = "f3bdf9cf31dee4b57ae4e455a1cb0d01b5c2c1b50d72d3112141c195506c2840",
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
            expectedSha256 = "1270d22c0fbb3d092fb725d4d96c457b7b687a5f5a715abe1e818da303e562b6",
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
            expectedSha256 = "65b8fcd92af6b4fefa935c625d1ac27ea29dcb6ee14589c55a8f115ceaaa1423",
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
            expectedSha256 = "48ab3034d0dd401fbc721eb1df3217902fee7dab9078992d66431f09b7750201",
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
            expectedSha256 = "ca59ca7f13d0e15a8cfa77bd17e65d24f6844b554a7b6c12e07a5f89ff76844e",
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
            expectedSha256 = "7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed",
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
            expectedSha256 = "12bf0fff8815d5f73a3c9b586bd8fee8e7b248c935de70dec367679873d0f29d",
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
            expectedSha256 = "4278337fd0ff3c68bfb6291042cad8ab363e1d9fbc43dcb499fe91c871902474",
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
