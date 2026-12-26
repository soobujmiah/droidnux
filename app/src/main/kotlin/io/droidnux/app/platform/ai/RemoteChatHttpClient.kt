package io.droidnux.app.platform.ai

import io.droidnux.core.ai.RemoteChatCodec
import io.droidnux.core.ai.RemoteChatProviders
import io.droidnux.core.ai.RemoteProviderPreset
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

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
 * `RemoteChatCodec` (core, unit-tested); this class only moves bytes: it POSTs the prebuilt body,
 * streams `data:` deltas for streaming shapes, and honours cooperative cancellation between
 * chunks. Keys travel in headers (or the Gemini query parameter built by the codec) and are
 * never logged.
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
        return try {
            val url = URL(RemoteChatCodec.requestUrl(preset, baseUrl, model, apiKey))
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = if (stream) STREAM_READ_TIMEOUT_MS else READ_TIMEOUT_MS
                instanceFollowRedirects = true
                RemoteChatCodec.requestHeaders(preset, apiKey).forEach { (name, value) ->
                    setRequestProperty(name, value)
                }
                if (stream) setRequestProperty("Accept", "text/event-stream")
            }
            connection.outputStream.use { out ->
                out.write(requestBody.toByteArray(StandardCharsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = runCatching {
                    (connection.errorStream ?: connection.inputStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val providerMessage = RemoteChatCodec.extractErrorMessage(errorBody)
                val safeMessage = providerMessage?.let { message ->
                    if (apiKey.isBlank()) message else message.replace(apiKey, "[redacted]")
                }
                return RemoteChatHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "HTTP $code" + (safeMessage?.let { ": $it" } ?: ""),
                )
            }
            val accumulated = StringBuilder()
            val reader = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8))
            if (stream) {
                while (true) {
                    if (isCancelled()) {
                        return RemoteChatHttpResult(ok = false, text = accumulated.toString(), cancelled = true)
                    }
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val delta = RemoteChatCodec.extractStreamDelta(preset.shape, line.removePrefix("data:"))
                        ?: continue
                    accumulated.append(delta)
                    onDelta(delta)
                }
            } else {
                val body = reader.use { it.readText() }
                accumulated.append(RemoteChatCodec.extractText(preset.shape, body))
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
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * E19: GETs the provider's model-list endpoint. This doubles as key verification — a 401
     * means the key was rejected, a 200 returns every model id the key may use. The key
     * travels in headers (or Gemini's query param, built by the codec) and is never logged;
     * error strings follow the same redaction/generic-exception rules as [chat].
     */
    open fun listModels(
        preset: RemoteProviderPreset,
        baseUrl: String,
        apiKey: String,
        isCancelled: () -> Boolean,
    ): RemoteModelsHttpResult {
        var connection: HttpURLConnection? = null
        return try {
            if (isCancelled()) return RemoteModelsHttpResult(ok = false, cancelled = true, error = "Cancelled")
            val url = URL(RemoteChatProviders.modelsUrl(preset, baseUrl, apiKey))
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                RemoteChatProviders.modelsHeaders(preset, apiKey).forEach { (name, value) ->
                    setRequestProperty(name, value)
                }
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = runCatching {
                    (connection.errorStream ?: connection.inputStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val providerMessage = RemoteChatCodec.extractErrorMessage(errorBody)
                val safeMessage = providerMessage?.let { message ->
                    if (apiKey.isBlank()) message else message.replace(apiKey, "[redacted]")
                }
                return RemoteModelsHttpResult(
                    ok = false,
                    httpCode = code,
                    error = "HTTP $code" + (safeMessage?.let { ": $it" } ?: ""),
                )
            }
            val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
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
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * Opens a GET download for the model store and returns the live connection + body stream.
     * The caller owns the connection and must disconnect it after handing the stream to the
     * registry importer (which reads it to EOF or quota failure).
     */
    open fun openDownload(url: String, isCancelled: () -> Boolean): DownloadHandle {
        require(url.startsWith("https://") || url.startsWith("http://")) { "Only http(s) model URLs are supported." }
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "DroidNux-ModelStore/1.0")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                connection.disconnect()
                throw DownloadHttpException(code)
            }
            val total = connection.contentLengthLong.takeIf { it > 0L }
            return DownloadHandle(connection = connection, stream = connection.inputStream, totalBytes = total, isCancelled = isCancelled)
        } catch (e: Exception) {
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
    ) {
        fun closeQuietly() {
            runCatching { stream.close() }
            runCatching { connection.disconnect() }
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 30_000
        const val READ_TIMEOUT_MS = 180_000
        const val STREAM_READ_TIMEOUT_MS = 180_000
        const val DOWNLOAD_READ_TIMEOUT_MS = 300_000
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
