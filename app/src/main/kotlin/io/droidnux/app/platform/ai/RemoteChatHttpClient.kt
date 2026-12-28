package io.droidnux.app.platform.ai

import io.droidnux.core.ai.RemoteChatCodec
import io.droidnux.core.ai.RemoteChatProviders
import io.droidnux.core.ai.RemoteProviderPreset
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/** Outcome of one remote chat call. [error] never contains the API key or the request URL. */
data class RemoteChatHttpResult(
    val ok: Boolean,
    val text: String = "",
    val httpCode: Int = 0,
    val error: String = "",
    val cancelled: Boolean = false,
)

/** Outcome of one model-list call (E19). [error] never contains the API key or the URL. */
data class RemoteModelsHttpResult(
    val ok: Boolean,
    val models: List<io.droidnux.core.ai.RemoteModelInfo> = emptyList(),
    val httpCode: Int = 0,
    val error: String = "",
    val cancelled: Boolean = false,
)

/**
 * Thin HttpURLConnection transport for remote chat providers (E17). All request shaping lives in
 * [RemoteChatCodec] (core, unit-tested); this class only moves bytes: it POSTs the prebuilt body,
 * streams `data:` deltas for streaming shapes, and honours cooperative cancellation between
 * chunks and while a read is blocked.
 *
 * Redirects are handled explicitly rather than by HttpURLConnection's automatic redirect logic.
 * Authenticated chat/model-list requests only follow same-origin redirects. A cross-origin
 * redirect is returned as its original HTTP status instead of forwarding credentials. Downloads
 * may follow a bounded chain, but sensitive headers are removed when the origin changes.
 */
open class RemoteChatHttpClient {

    open fun chat(
        preset: RemoteProviderPreset,
        baseUrl: String,
        model: String,
        apiKey: String,
        requestBody: String,
        stream: Boolean,
        isCancelled: () -> Boolean,
        onDelta: (String) -> Unit,
    ): RemoteChatHttpResult {
        var connection: HttpURLConnection? = null
        var cancellationWatch: CancellationWatch? = null
        return try {
            val activeConnection = openFollowingRedirects(
                initialUrl = URL(RemoteChatCodec.requestUrl(preset, baseUrl, model, apiKey)),
                method = "POST",
                headers = RemoteChatCodec.requestHeaders(preset, apiKey) + ("Accept" to if (stream) "text/event-stream" else "application/json"),
                body = requestBody.toByteArray(StandardCharsets.UTF_8),
                readTimeout = if (stream) STREAM_READ_TIMEOUT_MS else READ_TIMEOUT_MS,
                allowCrossOrigin = false,
                isCancelled = isCancelled,
            )
            connection = activeConnection
            val code = activeConnection.responseCode
            if (code !in 200..299) {
                // Provider error bodies and redirect targets can echo the API key or request URL.
                // Do not include either untrusted value in logs or UI errors.
                return RemoteChatHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "HTTP $code",
                )
            }
            val input = activeConnection.inputStream
            cancellationWatch = CancellationWatch(isCancelled) {
                runCatching { input.close() }
                runCatching { activeConnection.disconnect() }
            }
            if (isCancelled()) throw CancellationException("Cancelled")
            val accumulated = StringBuilder()
            val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
            if (stream) {
                reader.use {
                    while (true) {
                        if (isCancelled()) {
                            return RemoteChatHttpResult(ok = false, text = accumulated.toString(), cancelled = true)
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
                val body = reader.use { it.readText() }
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
            if (isCancelled()) {
                RemoteChatHttpResult(ok = false, cancelled = true, error = "Cancelled")
            } else {
                // Deliberately generic: exception messages can embed the URL (Gemini key param).
                RemoteChatHttpResult(ok = false, error = "${e.javaClass.simpleName}: network request failed")
            }
        } finally {
            cancellationWatch?.stop()
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * E19: GETs the provider's model-list endpoint. This doubles as key verification — a 401
     * means the key was rejected, a 200 returns every model id the key may use. The key
     * travels in headers (or the Gemini query parameter built by the codec) and is never logged;
     * error strings follow the same redaction/generic-exception rules as [chat].
     */
    open fun listModels(
        preset: RemoteProviderPreset,
        baseUrl: String,
        apiKey: String,
        isCancelled: () -> Boolean,
    ): RemoteModelsHttpResult {
        var connection: HttpURLConnection? = null
        var cancellationWatch: CancellationWatch? = null
        return try {
            if (isCancelled()) return RemoteModelsHttpResult(ok = false, cancelled = true, error = "Cancelled")
            val activeConnection = openFollowingRedirects(
                initialUrl = URL(RemoteChatProviders.modelsUrl(preset, baseUrl, apiKey)),
                method = "GET",
                headers = RemoteChatProviders.modelsHeaders(preset, apiKey) + ("Accept" to "application/json"),
                body = null,
                readTimeout = READ_TIMEOUT_MS,
                allowCrossOrigin = false,
                isCancelled = isCancelled,
            )
            connection = activeConnection
            val code = activeConnection.responseCode
            if (code !in 200..299) {
                return RemoteModelsHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "HTTP $code",
                )
            }
            val input = activeConnection.inputStream
            cancellationWatch = CancellationWatch(isCancelled) {
                runCatching { input.close() }
                runCatching { activeConnection.disconnect() }
            }
            if (isCancelled()) throw CancellationException("Cancelled")
            val body = input.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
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
            if (isCancelled()) {
                RemoteModelsHttpResult(ok = false, cancelled = true, error = "Cancelled")
            } else {
                RemoteModelsHttpResult(ok = false, error = "${e.javaClass.simpleName}: model list request failed")
            }
        } finally {
            cancellationWatch?.stop()
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * Opens a GET download for the model store and returns the live connection + body stream.
     * The caller owns the connection and must disconnect it after handing the stream to the
     * registry importer (which reads it to EOF or quota failure). Redirects are bounded and
     * cross-origin hops do not carry authorization, cookie, or API-key headers.
     */
    open fun openDownload(url: String, isCancelled: () -> Boolean): DownloadHandle {
        require(url.startsWith("https://") || url.startsWith("http://")) { "Only http(s) model URLs are supported." }
        var connection: HttpURLConnection? = null
        var cancellationWatch: CancellationWatch? = null
        try {
            if (isCancelled()) throw CancellationException("Cancelled")
            val activeConnection = openFollowingRedirects(
                initialUrl = URL(url),
                method = "GET",
                headers = mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity",
                    "User-Agent" to "DroidNux-ModelStore/1.0",
                ),
                body = null,
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS,
                allowCrossOrigin = true,
                isCancelled = isCancelled,
            )
            connection = activeConnection
            val code = activeConnection.responseCode
            if (code !in 200..299) {
                throw DownloadHttpException(code)
            }
            val input = activeConnection.inputStream
            val watch = CancellationWatch(isCancelled) {
                runCatching { input.close() }
                runCatching { activeConnection.disconnect() }
            }
            cancellationWatch = watch
            if (isCancelled()) throw CancellationException("Cancelled")
            val total = activeConnection.contentLengthLong.takeIf { it > 0L }
            return DownloadHandle(
                connection = activeConnection,
                stream = input,
                totalBytes = total,
                isCancelled = isCancelled,
                stopCancellationWatch = { watch.stop() },
            )
        } catch (e: Exception) {
            cancellationWatch?.stop()
            runCatching { connection?.disconnect() }
            throw e
        }
    }

    class DownloadHttpException(val httpCode: Int) : Exception("HTTP $httpCode")

    /** Live download; [stream] reads are progress-counted by the caller via [CountingInputStream]. */
    class DownloadHandle(
        val connection: HttpURLConnection,
        val stream: java.io.InputStream,
        val totalBytes: Long?,
        val isCancelled: () -> Boolean,
        private val stopCancellationWatch: (() -> Unit)? = null,
    ) {
        fun closeQuietly() {
            stopCancellationWatch?.invoke()
            runCatching { stream.close() }
            runCatching { connection.disconnect() }
        }
    }

    private fun openFollowingRedirects(
        initialUrl: URL,
        method: String,
        headers: Map<String, String>,
        body: ByteArray?,
        readTimeout: Int,
        allowCrossOrigin: Boolean,
        isCancelled: () -> Boolean,
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var currentMethod = method
        var currentBody = body
        var currentHeaders = headers
        var redirectCount = 0
        while (true) {
            if (isCancelled()) throw CancellationException("Cancelled")
            val connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = currentMethod
                doOutput = currentBody != null
                connectTimeout = CONNECT_TIMEOUT_MS
                this.readTimeout = readTimeout
                // Automatic redirects can retain Authorization and other sensitive headers.
                instanceFollowRedirects = false
                currentHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            try {
                if (currentBody != null) {
                    connection.outputStream.use { out -> out.write(currentBody) }
                }
                val code = connection.responseCode
                if (isCancelled()) throw CancellationException("Cancelled")
                if (code !in REDIRECT_CODES || redirectCount >= MAX_REDIRECTS) return connection
                val location = connection.getHeaderField("Location") ?: return connection
                val nextUrl = try {
                    URL(currentUrl, location)
                } catch (_: Exception) {
                    return connection
                }
                if (nextUrl.protocol.lowercase() !in HTTP_SCHEMES) return connection
                val sameOrigin = sameOrigin(currentUrl, nextUrl)
                // Chat and model-list credentials must never cross an origin boundary.
                if (!sameOrigin && !allowCrossOrigin) return connection
                val nextMethod: String
                val nextBody: ByteArray?
                when {
                    code == HTTP_SEE_OTHER || ((code == HTTP_MOVED_PERM || code == HTTP_MOVED_TEMP) && currentMethod == "POST") -> {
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
                connection.disconnect()
                currentUrl = nextUrl
                currentMethod = nextMethod
                currentBody = nextBody
                currentHeaders = nextHeaders
                redirectCount += 1
            } catch (t: Throwable) {
                runCatching { connection.disconnect() }
                throw t
            }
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
        const val DOWNLOAD_READ_TIMEOUT_MS = 300_000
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
        // HttpURLConnection constants for the redirect statuses used above.
        const val HTTP_MOVED_PERM = 301
        const val HTTP_MOVED_TEMP = 302
        const val HTTP_SEE_OTHER = 303
    }
}

/** Wraps a stream and reports cumulative bytes read (for store download progress). */
class CountingInputStream(
    private val delegate: java.io.InputStream,
    private val onBytesRead: (Long) -> Unit,
) : java.io.InputStream() {
    private var total = 0L

    override fun read(): Int {
        val value = delegate.read()
        if (value >= 0) {
            total += 1
            onBytesRead(total)
        }
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = delegate.read(buffer, offset, length)
        if (read > 0) {
            total += read
            onBytesRead(total)
        }
        return read
    }

    override fun close() = delegate.close()
}
