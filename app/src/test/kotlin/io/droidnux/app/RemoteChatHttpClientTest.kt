package io.droidnux.app

import com.sun.net.httpserver.HttpServer
import io.droidnux.app.platform.ai.RemoteChatHttpClient
import io.droidnux.core.ai.RemoteChatProviders
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteChatHttpClientTest {
    private lateinit var server: HttpServer

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun respond(path: String, body: String, contentType: String, status: Int = 200) {
        server.createContext(path) { exchange ->
            exchange.requestBody.use { it.readBytes() }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", contentType)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
    }

    private fun chat(stream: Boolean): io.droidnux.app.platform.ai.RemoteChatHttpResult =
        RemoteChatHttpClient().chat(
            preset = RemoteChatProviders.byId("custom"),
            baseUrl = "http://127.0.0.1:${server.address.port}/v1",
            model = "test-model",
            apiKey = "test-key",
            requestBody = "{}",
            stream = stream,
            isCancelled = { false },
            onDelta = {},
        )

    @Test
    fun malformedStreamingPayloadIsNotEmptySuccess() {
        respond("/v1/chat/completions", "data: not-json\n\n", "text/event-stream")
        val result = chat(stream = true)
        assertFalse(result.ok)
        assertTrue(result.error.contains("malformed", ignoreCase = true))
    }

    @Test
    fun emptyStreamingResponseIsNotSuccess() {
        respond("/v1/chat/completions", "data: [DONE]\n\n", "text/event-stream")
        val result = chat(stream = true)
        assertFalse(result.ok)
        assertTrue(result.error.contains("empty", ignoreCase = true) || result.error.contains("malformed", ignoreCase = true))
    }

    @Test
    fun validRoleOnlyAndTextEventsStillStream() {
        respond(
            "/v1/chat/completions",
            "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}\n\n" +
                "data: {\"choices\":[{\"delta\":{\"content\":\"hello\"}}]}\n\n" +
                "data: [DONE]\n\n",
            "text/event-stream",
        )
        val result = chat(stream = true)
        assertTrue(result.ok)
        assertEquals("hello", result.text)
    }

    @Test
    fun malformedNonStreamResponseIsNotEmptySuccess() {
        respond("/v1/chat/completions", "not-json", "application/json")
        val result = chat(stream = false)
        assertFalse(result.ok)
        assertTrue(result.error.contains("malformed", ignoreCase = true))
    }

    @Test
    fun emptyNonStreamResponseIsNotSuccess() {
        respond("/v1/chat/completions", "{}", "application/json")
        val result = chat(stream = false)
        assertFalse(result.ok)
        assertTrue(result.error.contains("no assistant text", ignoreCase = true))
    }

    @Test
    fun validNonStreamResponseIsAccepted() {
        respond(
            "/v1/chat/completions",
            "{\"choices\":[{\"message\":{\"content\":\"hello\"}}]}",
            "application/json",
        )
        val result = chat(stream = false)
        assertTrue(result.ok)
        assertEquals("hello", result.text)
    }

    @Test
    fun httpErrorDoesNotEchoProviderCredentialsOrUrl() {
        respond(
            "/v1/chat/completions",
            "{\"error\":{\"message\":\"test-key http://127.0.0.1/private\"}}",
            "application/json",
            status = 401,
        )
        val result = chat(stream = false)
        assertFalse(result.ok)
        assertEquals("HTTP 401", result.error)
        assertFalse(result.error.contains("test-key"))
        assertFalse(result.error.contains("127.0.0.1"))
    }

    @Test
    fun crossOriginRedirectDoesNotForwardCredentials() {
        val target = com.sun.net.httpserver.HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val targetCalls = AtomicInteger(0)
        target.createContext("/v1/chat/completions") { exchange ->
            targetCalls.incrementAndGet()
            val bytes = "{\"choices\":[{\"message\":{\"content\":\"unexpected\"}}]}".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
        target.start()
        try {
            server.createContext("/v1/chat/completions") { exchange ->
                exchange.requestBody.use { it.readBytes() }
                exchange.responseHeaders.add(
                    "Location",
                    "http://127.0.0.1:${target.address.port}/v1/chat/completions",
                )
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            val result = chat(stream = false)
            assertFalse(result.ok)
            assertEquals("HTTP 302", result.error)
            assertEquals(0, targetCalls.get())
        } finally {
            target.stop(0)
        }
    }

    @Test
    fun sameOriginRedirectRetainsCredentialsOnlyWithinOrigin() {
        val authorization = AtomicReference<String?>()
        server.createContext("/v1/chat/completions") { exchange ->
            exchange.requestBody.use { it.readBytes() }
            exchange.responseHeaders.add("Location", "/v1/final")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/v1/final") { exchange ->
            authorization.set(exchange.requestHeaders.getFirst("Authorization"))
            val bytes = "{\"choices\":[{\"message\":{\"content\":\"redirected\"}}]}".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
        val result = chat(stream = false)
        assertTrue(result.ok)
        assertEquals("redirected", result.text)
        assertEquals("Bearer test-key", authorization.get())
    }

    @Test
    fun downloadRedirectDoesNotForwardOriginalQueryCredentials() {
        val target = com.sun.net.httpserver.HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val targetQuery = AtomicReference<String?>()
        val targetCalls = AtomicInteger(0)
        target.createContext("/model.gguf") { exchange ->
            targetCalls.incrementAndGet()
            targetQuery.set(exchange.requestURI.rawQuery)
            val bytes = "model".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
        target.start()
        try {
            server.createContext("/model.gguf") { exchange ->
                exchange.responseHeaders.add(
                    "Location",
                    "http://127.0.0.1:${target.address.port}/model.gguf",
                )
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            val handle = RemoteChatHttpClient().openDownload(
                "http://127.0.0.1:${server.address.port}/model.gguf?key=secret",
            ) { false }
            try {
                assertEquals("model", handle.stream.readBytes().decodeToString())
                assertEquals(1, targetCalls.get())
                assertEquals(null, targetQuery.get())
            } finally {
                handle.closeQuietly()
            }
        } finally {
            target.stop(0)
        }
    }

    @Test
    fun cancellationInterruptsBlockingStreamRead() {
        val entered = CountDownLatch(1)
        val releaseHandler = CountDownLatch(1)
        server.createContext("/v1/chat/completions") { exchange ->
            exchange.requestBody.use { it.readBytes() }
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.write(
                "data: {\"choices\":[{\"delta\":{\"content\":\"partial\"}}]}\n\n".toByteArray(),
            )
            exchange.responseBody.flush()
            entered.countDown()
            releaseHandler.await(10, TimeUnit.SECONDS)
            exchange.close()
        }
        val cancelled = AtomicBoolean(false)
        val result = AtomicReference<io.droidnux.app.platform.ai.RemoteChatHttpResult?>()
        val thread = Thread {
            result.set(
                RemoteChatHttpClient().chat(
                    preset = RemoteChatProviders.byId("custom"),
                    baseUrl = "http://127.0.0.1:${server.address.port}/v1",
                    model = "test-model",
                    apiKey = "test-key",
                    requestBody = "{}",
                    stream = true,
                    isCancelled = { cancelled.get() },
                    onDelta = {},
                ),
            )
        }
        thread.isDaemon = true
        try {
            thread.start()
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            cancelled.set(true)
            thread.join(5_000)
            assertFalse(thread.isAlive)
            assertTrue(result.get()?.cancelled == true)
        } finally {
            releaseHandler.countDown()
            thread.interrupt()
        }
    }
}
