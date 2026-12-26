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
        }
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
    fun storeInfersCategoryFromFileNames() {
        assertEquals(StoreCategory.VISION, ModelStoreCatalog.inferCategory("mmproj-model-f32.gguf"))
        assertEquals(StoreCategory.ONNX, ModelStoreCatalog.inferCategory("model.onnx"))
        assertEquals(StoreCategory.TFLITE, ModelStoreCatalog.inferCategory("model.tflite"))
        assertEquals(StoreCategory.EMBEDDING, ModelStoreCatalog.inferCategory("nomic-embed-text.Q8_0.gguf"))
        assertEquals(StoreCategory.LLM_LLAMA, ModelStoreCatalog.inferCategory("qwen2.5-3b-instruct-q4_k_m.gguf"))
        assertEquals(ModelModality.EMBEDDING, ModelStoreCatalog.inferModality("nomic-embed-text.Q8_0.gguf"))
    }
}
