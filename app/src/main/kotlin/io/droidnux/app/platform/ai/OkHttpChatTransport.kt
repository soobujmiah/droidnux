package io.droidnux.app.platform.ai

import io.droidnux.core.ai.RemoteChatCodec
import io.droidnux.core.ai.RemoteChatProviders
import io.droidnux.core.ai.RemoteProviderPreset
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody

/** OkHttp transport for chat and model-list calls with real cancellation of blocking I/O. */
internal class OkHttpChatTransport {
    private val baseClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
        .writeTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
        .build()

    fun chat(
        preset: RemoteProviderPreset,
        baseUrl: String,
        model: String,
        apiKey: String,
        requestBody: String,
        stream: Boolean,
        isCancelled: () -> Boolean,
        onDelta: (String) -> Unit,
    ): RemoteChatHttpResult {
        val session = CallSession()
        var watch: CancellationWatch? = null
        return try {
            watch = CancellationWatch(isCancelled) { session.cancel() }
            val response = openFollowingRedirects(
                session = session,
                initialUrl = URL(RemoteChatCodec.requestUrl(preset, baseUrl, model, apiKey)),
                method = "POST",
                headers = RemoteChatCodec.requestHeaders(preset, apiKey) +
                    ("Accept" to if (stream) "text/event-stream" else "application/json"),
                body = requestBody.toByteArray(StandardCharsets.UTF_8),
                readTimeout = if (stream) STREAM_READ_TIMEOUT_MS else READ_TIMEOUT_MS,
                allowCrossOrigin = false,
                isCancelled = isCancelled,
            )
            if (isCancelled() || session.isCancelled) throw CancellationException("Cancelled")
            val code = response.code
            if (code !in 200..299) {
                return RemoteChatHttpResult(ok = false, httpCode = code, error = "HTTP $code")
            }
            val responseBody = response.body
                ?: throw IllegalStateException("Provider response body is missing")
            val accumulated = StringBuilder()
            if (stream) {
                responseBody.byteStream().bufferedReader(StandardCharsets.UTF_8).use { reader ->
                    while (true) {
                        if (isCancelled() || session.isCancelled) {
                            return RemoteChatHttpResult(
                                ok = false,
                                text = accumulated.toString(),
                                cancelled = true,
                            )
                        }
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isEmpty() || payload == "[DONE]") continue
                        val delta = try {
                            RemoteChatCodec.extractStreamDeltaOrThrow(preset.shape, payload)
                        } catch (_: Exception) {
                            return RemoteChatHttpResult(
                                ok = false,
                                text = accumulated.toString(),
                                httpCode = code,
                                error = "Provider returned malformed streaming data",
                            )
                        }
                        if (delta.isNullOrEmpty()) continue
                        accumulated.append(delta)
                        onDelta(delta)
                    }
                }
            } else {
                val body = responseBody.byteStream().bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                val text = try {
                    RemoteChatCodec.extractTextOrThrow(preset.shape, body)
                } catch (_: Exception) {
                    return RemoteChatHttpResult(
                        ok = false,
                        httpCode = code,
                        error = "Provider returned a malformed response",
                    )
                }
                if (text.isEmpty()) {
                    return RemoteChatHttpResult(
                        ok = false,
                        httpCode = code,
                        error = "Provider returned no assistant text",
                    )
                }
                accumulated.append(text)
            }
            if (accumulated.isEmpty()) {
                return RemoteChatHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "Provider returned an empty or malformed stream",
                )
            }
            RemoteChatHttpResult(ok = true, text = accumulated.toString(), httpCode = code)
        } catch (e: Exception) {
            if (isCancelled() || session.isCancelled) {
                RemoteChatHttpResult(ok = false, cancelled = true, error = "Cancelled")
            } else {
                // Never include a provider exception message: it may contain the API key or URL.
                RemoteChatHttpResult(ok = false, error = "${e.javaClass.simpleName}: network request failed")
            }
        } finally {
            watch?.stop()
            session.close()
        }
    }

    fun listModels(
        preset: RemoteProviderPreset,
        baseUrl: String,
        apiKey: String,
        isCancelled: () -> Boolean,
    ): RemoteModelsHttpResult {
        val session = CallSession()
        var watch: CancellationWatch? = null
        return try {
            watch = CancellationWatch(isCancelled) { session.cancel() }
            val response = openFollowingRedirects(
                session = session,
                initialUrl = URL(RemoteChatProviders.modelsUrl(preset, baseUrl, apiKey)),
                method = "GET",
                headers = RemoteChatProviders.modelsHeaders(preset, apiKey) + ("Accept" to "application/json"),
                body = null,
                readTimeout = READ_TIMEOUT_MS,
                allowCrossOrigin = false,
                isCancelled = isCancelled,
            )
            if (isCancelled() || session.isCancelled) throw CancellationException("Cancelled")
            val code = response.code
            if (code !in 200..299) {
                return RemoteModelsHttpResult(ok = false, httpCode = code, error = "HTTP $code")
            }
            val responseBody = response.body
                ?: throw IllegalStateException("Provider response body is missing")
            val body = responseBody.byteStream().bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val models = RemoteChatCodec.parseModelsList(preset.shape, body)
            if (models.isEmpty()) {
                RemoteModelsHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "Provider answered but listed no models. Type the model name manually.",
                )
            } else {
                RemoteModelsHttpResult(ok = true, models = models, httpCode = code)
            }
        } catch (e: Exception) {
            if (isCancelled() || session.isCancelled) {
                RemoteModelsHttpResult(ok = false, cancelled = true, error = "Cancelled")
            } else {
                RemoteModelsHttpResult(ok = false, error = "${e.javaClass.simpleName}: model list request failed")
            }
        } finally {
            watch?.stop()
            session.close()
        }
    }

    private fun openFollowingRedirects(
        session: CallSession,
        initialUrl: URL,
        method: String,
        headers: Map<String, String>,
        body: ByteArray?,
        readTimeout: Int,
        allowCrossOrigin: Boolean,
        isCancelled: () -> Boolean,
    ): Response {
        var currentUrl = initialUrl
        var currentMethod = method
        var currentBody = body
        var currentHeaders = headers
        var redirectCount = 0
        val client = baseClient.newBuilder()
            .readTimeout(readTimeout.toLong(), TimeUnit.MILLISECONDS)
            .build()
        while (true) {
            if (isCancelled() || session.isCancelled) throw CancellationException("Cancelled")
            val requestBuilder = Request.Builder()
                .url(currentUrl.toString())
                .method(currentMethod, currentBody?.toRequestBody())
            currentHeaders.forEach { (name, value) -> requestBuilder.header(name, value) }
            val call = client.newCall(requestBuilder.build())
            session.attachCall(call)
            if (isCancelled() || session.isCancelled) {
                call.cancel()
                throw CancellationException("Cancelled")
            }
            val response = try {
                call.execute()
            } catch (t: Throwable) {
                session.clearCall(call)
                throw t
            }
            session.attachResponse(response)
            if (isCancelled() || session.isCancelled) {
                runCatching { response.close() }
                throw CancellationException("Cancelled")
            }
            val code = response.code
            if (code !in REDIRECT_CODES || redirectCount >= MAX_REDIRECTS) return response
            val location = response.header("Location") ?: return response
            val nextUrl = try {
                URL(currentUrl, location)
            } catch (_: Exception) {
                return response
            }
            if (nextUrl.protocol.lowercase() !in HTTP_SCHEMES) return response
            val sameOrigin = sameOrigin(currentUrl, nextUrl)
            if (!sameOrigin && !allowCrossOrigin) return response
            val nextMethod: String
            val nextBody: ByteArray?
            when {
                code == HTTP_SEE_OTHER ||
                    ((code == HTTP_MOVED_PERM || code == HTTP_MOVED_TEMP) && currentMethod == "POST") -> {
                    nextMethod = "GET"
                    nextBody = null
                }
                else -> {
                    nextMethod = currentMethod
                    nextBody = currentBody
                }
            }
            val nextHeaders = if (sameOrigin) {
                currentHeaders
            } else {
                currentHeaders.filterKeys { name -> name.lowercase() !in SENSITIVE_HEADERS }
            }
            runCatching { response.close() }
            session.clearResponse(response)
            session.clearCall(call)
            currentUrl = nextUrl
            currentMethod = nextMethod
            currentBody = nextBody
            currentHeaders = nextHeaders
            redirectCount += 1
        }
    }

    private fun sameOrigin(first: URL, second: URL): Boolean =
        first.protocol.lowercase() == second.protocol.lowercase() &&
            first.host.lowercase() == second.host.lowercase() &&
            effectivePort(first) == effectivePort(second)

    private fun effectivePort(url: URL): Int = when {
        url.port >= 0 -> url.port
        url.protocol.lowercase() == "https" -> 443
        else -> 80
    }

    private class CallSession {
        private val cancelled = AtomicBoolean(false)
        private val currentCall = AtomicReference<Call?>()
        private val currentResponse = AtomicReference<Response?>()

        val isCancelled: Boolean get() = cancelled.get()

        fun attachCall(call: Call) {
            currentCall.set(call)
            if (cancelled.get()) call.cancel()
        }

        fun attachResponse(response: Response) {
            currentResponse.set(response)
            if (cancelled.get()) runCatching { response.close() }
        }

        fun clearCall(call: Call) {
            currentCall.compareAndSet(call, null)
        }

        fun clearResponse(response: Response) {
            currentResponse.compareAndSet(response, null)
        }

        fun cancel() {
            cancelled.set(true)
            currentCall.get()?.cancel()
        }

        fun close() {
            currentResponse.getAndSet(null)?.let { response ->
                runCatching { response.close() }
            }
            val call = currentCall.getAndSet(null)
            if (cancelled.get()) {
                call?.let { runCatching { it.cancel() } }
            }
        }
    }

    private class CancellationWatch(
        private val isCancelled: () -> Boolean,
        private val onCancelled: () -> Unit,
    ) {
        private val stopped = AtomicBoolean(false)
        private val thread = Thread({
            while (!stopped.get()) {
                val cancelled = runCatching { isCancelled() }.getOrDefault(false)
                if (cancelled && !stopped.get()) {
                    runCatching { onCancelled() }
                    return@Thread
                }
                try {
                    Thread.sleep(CANCELLATION_POLL_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
        }, "droidnux-http-cancellation")

        init {
            thread.isDaemon = true
            thread.start()
        }

        fun stop() {
            stopped.set(true)
            thread.interrupt()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 30_000
        const val READ_TIMEOUT_MS = 180_000
        const val STREAM_READ_TIMEOUT_MS = 180_000
        const val MAX_REDIRECTS = 5
        const val CANCELLATION_POLL_MS = 50L
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        val HTTP_SCHEMES = setOf("http", "https")
        val SENSITIVE_HEADERS = setOf(
            "authorization",
            "proxy-authorization",
            "cookie",
            "x-api-key",
            "x-auth-token",
        )
        const val HTTP_MOVED_PERM = 301
        const val HTTP_MOVED_TEMP = 302
        const val HTTP_SEE_OTHER = 303
    }
}
