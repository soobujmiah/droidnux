package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E17: remote provider presets + wire codec + model-store catalog invariants.
 * Pure JSON in/out — no network anywhere near this test.
 */
class RemoteChatAndStoreTest {

    private val turns = listOf(
        RemoteChatTurn("user", "Hi"),
        RemoteChatTurn("assistant", "Hello!"),
        RemoteChatTurn("user", "How are you?"),
    )

    @Test
    fun presetsCoverMajorProvidersAndCustom() {
        val ids = RemoteChatProviders.presets.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        listOf("openai", "openrouter", "groq", "together", "deepseek", "mistral", "xai", "anthropic", "gemini", "ollama", "lmstudio", "custom")
            .forEach { assertTrue("missing preset $it", it in ids) }
        assertEquals("anthropic", RemoteChatProviders.byId("anthropic").id)
        assertEquals("openai", RemoteChatProviders.byId("nonsense").id)
        assertFalse(RemoteChatProviders.byId("ollama").requiresApiKey)
        assertTrue(RemoteChatProviders.byId("groq").requiresApiKey)
        assertEquals(
            RemoteApiShape.ANTHROPIC,
            RemoteChatProviders.byId("anthropic").shape,
        )
    }

    @Test
    fun openAiCompatBodyAndStreamingDelta() {
        val preset = RemoteChatProviders.byId("groq")
        val body = RemoteChatCodec.buildRequestBody(preset, "llama-3.3-70b-versatile", "SYS", turns, 512, 0.7f, stream = true)
        assertTrue(body.contains("\"model\":\"llama-3.3-70b-versatile\""))
        assertTrue(body.contains("\"stream\":true"))
        assertTrue(body.contains("\"role\":\"system\""))
        assertTrue(body.contains("\"content\":\"How are you?\""))

        val delta = """{"choices":[{"delta":{"content":"Hello "}}]}"""
        assertEquals("Hello ", RemoteChatCodec.extractStreamDelta(RemoteApiShape.OPENAI_COMPAT, delta))
        assertNull(RemoteChatCodec.extractStreamDelta(RemoteApiShape.OPENAI_COMPAT, "[DONE]"))
        assertNull(RemoteChatCodec.extractStreamDelta(RemoteApiShape.OPENAI_COMPAT, """{"choices":[{"delta":{"role":"assistant"}}]}"""))
        assertTrue(runCatching {
            RemoteChatCodec.extractStreamDeltaOrThrow(RemoteApiShape.OPENAI_COMPAT, "not-json")
        }.isFailure)
        assertTrue(runCatching {
            RemoteChatCodec.extractTextOrThrow(RemoteApiShape.OPENAI_COMPAT, "not-json")
        }.isFailure)

        val full = """{"choices":[{"message":{"content":"All good"}}]}"""
        assertEquals("All good", RemoteChatCodec.extractText(RemoteApiShape.OPENAI_COMPAT, full))
        assertEquals("", RemoteChatCodec.extractText(RemoteApiShape.OPENAI_COMPAT, "not json"))
    }

    @Test
    fun anthropicBodyDeltaAndError() {
        val preset = RemoteChatProviders.byId("anthropic")
        val body = RemoteChatCodec.buildRequestBody(preset, "claude-sonnet-4-20250514", "SYS", turns, 256, 0.5f, stream = true)
        assertTrue(body.contains("\"system\":\"SYS\""))
        assertTrue(body.contains("\"max_tokens\":256"))
        assertFalse(body.contains("\"role\":\"system\""))

        val delta = """{"type":"content_block_delta","delta":{"type":"text_delta","text":"Hey"}}"""
        assertEquals("Hey", RemoteChatCodec.extractStreamDelta(RemoteApiShape.ANTHROPIC, delta))
        val full = """{"content":[{"type":"text","text":"Answer"}]}"""
        assertEquals("Answer", RemoteChatCodec.extractText(RemoteApiShape.ANTHROPIC, full))

        val headers = RemoteChatCodec.requestHeaders(preset, "sk-ant-test")
        assertEquals("sk-ant-test", headers["x-api-key"])
        assertEquals("2023-06-01", headers["anthropic-version"])
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            RemoteChatCodec.requestUrl(preset, preset.baseUrl, "claude-sonnet-4-20250514", "sk-ant-test"),
        )
    }

    @Test
    fun geminiUrlBodyAndText() {
        val preset = RemoteChatProviders.byId("gemini")
        val url = RemoteChatCodec.requestUrl(preset, preset.baseUrl, "gemini-2.0-flash", "KEY123")
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=KEY123",
            url,
        )
        val body = RemoteChatCodec.buildRequestBody(preset, "gemini-2.0-flash", "SYS", turns, 128, 0.9f, stream = false)
        assertTrue(body.contains("\"role\":\"model\""))
        assertTrue(body.contains("\"systemInstruction\""))
        val full = """{"candidates":[{"content":{"parts":[{"text":"Hi "},{"text":"there"}]}}]}"""
        assertEquals("Hi there", RemoteChatCodec.extractText(RemoteApiShape.GEMINI, full))
    }

    @Test
    fun geminiQueryKeysAreUrlEncoded() {
        val preset = RemoteChatProviders.byId("gemini")
        val key = "key+&=?#"
        val encoded = "key%2B%26%3D%3F%23"
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$encoded",
            RemoteChatCodec.requestUrl(preset, preset.baseUrl, "gemini-2.0-flash", key),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models?key=$encoded",
            RemoteChatProviders.modelsUrl(preset, preset.baseUrl, key),
        )
    }

    @Test
    fun bearerHeadersAndErrorExtractionAreKeyFree() {
        val preset = RemoteChatProviders.byId("openai")
        val headers = RemoteChatCodec.requestHeaders(preset, "sk-live")
        assertEquals("Bearer sk-live", headers["Authorization"])
        assertTrue(RemoteChatCodec.requestHeaders(preset, "  ").none { it.value.contains("Bearer") })

        val errorBody = """{"error":{"message":"Incorrect API key provided","type":"invalid_request_error"}}"""
        assertEquals("Incorrect API key provided", RemoteChatCodec.extractErrorMessage(errorBody))
        assertNull(RemoteChatCodec.extractErrorMessage("""{"ok":true}"""))
        // Oversized provider errors are capped so nothing unbounded flows into UI/logs.
        val huge = """{"error":{"message":"${"x".repeat(1000)}"}}"""
        assertEquals(240, RemoteChatCodec.extractErrorMessage(huge)?.length)
    }

    @Test
    fun effectiveBaseUrlAndModelPreferUserInput() {
        val preset = RemoteChatProviders.byId("custom")
        assertEquals("https://example.com/v1", RemoteChatProviders.effectiveBaseUrl(preset, " https://example.com/v1/ "))
        assertEquals(preset.baseUrl, RemoteChatProviders.effectiveBaseUrl(preset, "  "))
        assertEquals("my-model", RemoteChatProviders.effectiveModel(preset, " my-model "))
        val groq = RemoteChatProviders.byId("groq")
        assertEquals("llama-3.3-70b-versatile", groq.defaultModel)
        assertEquals(groq.defaultModel, RemoteChatProviders.effectiveModel(groq, ""))
    }

    @Test
    fun storeCatalogIsWellFormedAndCategorized() {
        val ids = ModelStoreCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        ModelStoreCatalog.entries.forEach { entry ->
            assertTrue("entry ${entry.id} url must be https", entry.url.startsWith("https://"))
            assertTrue("entry ${entry.id} fileName must match url tail", entry.url.endsWith("/" + entry.fileName))
            assertTrue("entry ${entry.id} license must be recorded", entry.license.isNotBlank())
            assertTrue(
                "entry ${entry.id} must have a pinned upstream SHA-256",
                entry.expectedSha256?.matches(Regex("^[0-9a-f]{64}$")) == true,
            )
        }
        assertEquals(
            "20868587821c6b9f82089daac35918f8150c3568e3c4a2cdd51a24b6dd75ab79",
            ModelStoreCatalog.entryById("qwen2vl-2b-q4km")?.expectedSha256,
        )
        // Every runnable-today LLM entry is a GGUF text model.
        ModelStoreCatalog.entriesFor(StoreCategory.LLM_LLAMA).forEach { entry ->
            assertEquals(ModelModality.TEXT, entry.modality)
            assertTrue(entry.fileName.endsWith(".gguf"))
        }
        assertTrue(ModelStoreCatalog.entriesFor(StoreCategory.EMBEDDING).isNotEmpty())
        assertTrue(ModelStoreCatalog.entriesFor(StoreCategory.VISION).isNotEmpty())
        assertTrue(ModelStoreCatalog.entriesFor(StoreCategory.LLM_LLAMA).any { it.fileName.contains("qwen2.5-0.5b") })
    }

    @Test
    fun modelListParsingCoversAllThreeShapes() {
        val openAiBody = """{"object":"list","data":[{"id":"gpt-4o-mini"},{"id":"gpt-4o","owned_by":"openai"}]}"""
        assertEquals(
            listOf("gpt-4o-mini", "gpt-4o"),
            RemoteChatCodec.parseModelsList(RemoteApiShape.OPENAI_COMPAT, openAiBody).map { it.id },
        )
        val anthropicBody = """{"data":[{"id":"claude-sonnet-4-20250514","display_name":"Claude Sonnet 4"}],"has_more":false}"""
        val anthropic = RemoteChatCodec.parseModelsList(RemoteApiShape.ANTHROPIC, anthropicBody)
        assertEquals(listOf("claude-sonnet-4-20250514"), anthropic.map { it.id })
        assertEquals("Claude Sonnet 4", anthropic.single().displayName)
        val geminiBody = """{"models":[{"name":"models/gemini-2.0-flash","displayName":"Gemini 2.0 Flash"},{"name":"models/gemini-2.0-flash"}]}"""
        assertEquals(
            listOf("gemini-2.0-flash"),
            RemoteChatCodec.parseModelsList(RemoteApiShape.GEMINI, geminiBody).map { it.id },
        )
        // Garbage in -> empty out (manual entry remains available).
        assertTrue(RemoteChatCodec.parseModelsList(RemoteApiShape.OPENAI_COMPAT, "not json").isEmpty())
        assertTrue(RemoteChatCodec.parseModelsList(RemoteApiShape.OPENAI_COMPAT, "{}").isEmpty())
    }

    @Test
    fun modelListUrlsAndBaseUrlNormalization() {
        val groq = RemoteChatProviders.byId("groq")
        assertEquals("https://api.groq.com/openai/v1/models", RemoteChatProviders.modelsUrl(groq, groq.baseUrl))
        val gemini = RemoteChatProviders.byId("gemini")
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models?key=AIzaTEST",
            RemoteChatProviders.modelsUrl(gemini, gemini.baseUrl, "AIzaTEST"),
        )
        // Pasting a full endpoint still yields the base.
        assertEquals(
            "https://api.openai.com/v1",
            RemoteChatProviders.normalizeBaseUrl("https://api.openai.com/v1/chat/completions"),
        )
        assertEquals(
            "https://api.anthropic.com/v1",
            RemoteChatProviders.normalizeBaseUrl("https://api.anthropic.com/v1/messages"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta",
            RemoteChatProviders.normalizeBaseUrl(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent",
            ),
        )
        assertEquals(
            "https://api.openai.com/v1",
            RemoteChatProviders.normalizeBaseUrl("https://api.openai.com/v1/chat/completions?stream=true"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta",
            RemoteChatProviders.normalizeBaseUrl(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=secret",
            ),
        )
    }

    @Test
    fun apiKeyShapeDetectionIsOnlyASuggestion() {
        assertEquals("anthropic", RemoteChatProviders.detectProviderIdFromApiKey("sk-ant-api03-xyz"))
        assertEquals("gemini", RemoteChatProviders.detectProviderIdFromApiKey("AIzaSy123"))
        assertEquals("groq", RemoteChatProviders.detectProviderIdFromApiKey("gsk_abc"))
        assertEquals("openrouter", RemoteChatProviders.detectProviderIdFromApiKey("sk-or-v1-abc"))
        assertEquals("xai", RemoteChatProviders.detectProviderIdFromApiKey("xai-abc"))
        assertEquals("openai", RemoteChatProviders.detectProviderIdFromApiKey("sk-proj-abc"))
        assertNull(RemoteChatProviders.detectProviderIdFromApiKey("not-a-key"))
        assertNull(RemoteChatProviders.detectProviderIdFromApiKey("  "))
    }

    @Test
    fun storeE19ExpansionAndRecommendations() {
        // 16 curated entries across the original 8 plus 7 LLMs and 1 ONNX/NPU embedding.
        assertEquals(20, ModelStoreCatalog.entries.size)
        val brands = ModelStoreCatalog.entries.map { it.publisher }.distinct()
        assertTrue(brands.any { it.startsWith("Google") })
        assertTrue(brands.any { it.startsWith("DeepSeek") })
        assertTrue(brands.any { it.startsWith("Mistral") })
        assertTrue(brands.any { it.startsWith("Hugging Face") })
        // NPU-tagged entries exist and are honest ONNX downloads (runtime planned).
        val npu = ModelStoreCatalog.npuSupportedEntries()
        assertEquals(listOf("minilm-l6-v2-onnx-int8"), npu.map { it.id })
        assertEquals(StoreCategory.ONNX, npu.single().category)
        assertEquals(ModelModality.EMBEDDING, npu.single().modality)
        // Recommendation rule: exact size + device RAM, no hand labels.
        val llama1b = ModelStoreCatalog.entryById("llama32-1b-q4km")!!
        assertEquals(ModelStoreCatalog.Recommendation.RECOMMENDED, ModelStoreCatalog.recommendation(llama1b, 11_233L))
        val gemma2 = ModelStoreCatalog.entryById("gemma2-2b-q4km")!!
        assertEquals(ModelStoreCatalog.Recommendation.GOOD_FIT, ModelStoreCatalog.recommendation(gemma2, 11_233L))
        assertNull(ModelStoreCatalog.recommendation(gemma2, 3_072L))
        val qwen7b = ModelStoreCatalog.entryById("qwen25-7b-q4km")!!
        assertNull(ModelStoreCatalog.recommendation(qwen7b, 11_233L))
        assertTrue(ModelStoreCatalog.entriesForRecommendation(ModelStoreCatalog.Recommendation.RECOMMENDED, 11_233L).isNotEmpty())
    }

    @Test
    fun storeInfersCategoryFromFileNames() {
        assertEquals(StoreCategory.VISION, ModelStoreCatalog.inferCategory("mmproj-model-f32.gguf"))
        assertEquals(StoreCategory.ONNX, ModelStoreCatalog.inferCategory("model.onnx"))
        assertEquals(StoreCategory.TFLITE, ModelStoreCatalog.inferCategory("model.tflite"))
        assertEquals(StoreCategory.EMBEDDING, ModelStoreCatalog.inferCategory("nomic-embed-text.Q8_0.gguf"))
        assertEquals(StoreCategory.LLM_LLAMA, ModelStoreCatalog.inferCategory("qwen2.5-3b-instruct-q4_k_m.gguf"))
        assertEquals(ModelModality.EMBEDDING, ModelStoreCatalog.inferModality("nomic-embed-text.Q8_0.gguf"))
    }
}
