package io.droidnux.core.ai

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
enum class ModelModality {
    TEXT,
    EMBEDDING,
    VISION_OCR,
    SPEECH_AUDIO,
    MULTIMODAL,
}

@Serializable
enum class ModelFormat {
    GGUF,
    ONNX,
    TFLITE,
    LITERT,
    SAFETENSORS,
    BIN_LOCAL,
    ;

    companion object {
        fun fromFileName(fileName: String): ModelFormat {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".gguf") -> GGUF
                lower.endsWith(".onnx") -> ONNX
                lower.endsWith(".tflite") -> TFLITE
                lower.endsWith(".litertlm") || lower.endsWith(".litert") -> LITERT
                lower.endsWith(".safetensors") -> SAFETENSORS
                else -> BIN_LOCAL
            }
        }
    }
}

@Serializable
enum class ModelProvenanceStatus {
    VERIFIED_LOCAL_DIGEST,
    DIGEST_MISMATCH,
    UNVERIFIED,
}

@Serializable
enum class ModelQualificationState {
    DISCOVERED,
    HEADER_INSPECTED,
    CORRECT_EXECUTION,
    UNAVAILABLE,
}

@Serializable
data class GgufHeaderMetadata(
    @SerialName("version") val version: Int,
    @SerialName("tensor_count") val tensorCount: Long,
    @SerialName("metadata_kv_count") val metadataKvCount: Long,
)

@Serializable
data class ModelManifest(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("format") val format: ModelFormat,
    @SerialName("modality") val modality: ModelModality,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("sha256") val sha256: String,
    @SerialName("source_label") val sourceLabel: String = "local-saf-import",
    @SerialName("license") val license: String = "unknown-user-supplied",
    @SerialName("quantization") val quantization: String = "unparsed",
    @SerialName("context_length") val contextLength: Int? = null,
    @SerialName("provenance_status") val provenanceStatus: ModelProvenanceStatus,
    @SerialName("qualification_state") val qualificationState: ModelQualificationState,
    @SerialName("gguf_header") val ggufHeader: GgufHeaderMetadata? = null,
    @SerialName("imported_at_iso") val importedAtIso: String,
    @SerialName("notes") val notes: String = "",
)

/**
 * Pure-Kotlin binary header inspector for GGUF v2/v3 model files (AI-01, AI-04).
 * Reads only the 24-byte header prefix without loading multi-GB tensors into RAM.
 */
object GgufHeaderParser {
    private val MAGIC = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte())
    private const val HEADER_SIZE_BYTES = 24

    fun inspect(bytes: ByteArray): AppResult<GgufHeaderMetadata> {
        if (bytes.size < HEADER_SIZE_BYTES) {
            return invalid("File is too small (${bytes.size} B) to contain a 24-byte GGUF header.")
        }
        for (i in 0 until 4) {
            if (bytes[i] != MAGIC[i]) {
                return invalid("Invalid GGUF magic bytes (expected 'GGUF').")
            }
        }
        val buf = ByteBuffer.wrap(bytes, 4, 20).order(ByteOrder.LITTLE_ENDIAN)
        val version = buf.int
        if (version !in 2..3) {
            return invalid("Unsupported GGUF header version: $version (expected 2 or 3).")
        }
        val tensorCount = buf.long
        val metadataKvCount = buf.long
        if (tensorCount < 0 || metadataKvCount < 0) {
            return invalid("Invalid negative counts in GGUF header.")
        }
        return AppResult.Success(
            GgufHeaderMetadata(
                version = version,
                tensorCount = tensorCount,
                metadataKvCount = metadataKvCount,
            ),
        )
    }

    fun inspect(path: Path): AppResult<GgufHeaderMetadata> {
        return try {
            val prefix = ByteArray(HEADER_SIZE_BYTES)
            val read = Files.newInputStream(path).use { input ->
                var total = 0
                while (total < HEADER_SIZE_BYTES) {
                    val n = input.read(prefix, total, HEADER_SIZE_BYTES - total)
                    if (n < 0) break
                    total += n
                }
                total
            }
            if (read < HEADER_SIZE_BYTES) {
                invalid("Truncated GGUF file ($read bytes read).")
            } else {
                inspect(prefix)
            }
        } catch (e: Exception) {
            invalid("Failed reading GGUF header: ${e.javaClass.simpleName}")
        }
    }

    private fun invalid(message: String): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.MODEL_INVALID_FORMAT,
            message = message,
            severity = ErrorSeverity.WARNING,
            subsystem = "model-registry",
        ),
    )
}

/**
 * Offline-first app-owned model registry & provenance store (AI-01, AI-02, SEC-07).
 * - Zero INTERNET calls: imports come strictly from user-selected local streams/SAF URIs.
 * - Streaming SHA-256 computation enforces integrity without buffering full model weights in RAM.
 * - Workspace quota limits prevent runaway storage usage.
 */
class ModelRegistryStore(
    private val modelsRoot: Path,
    private val clock: Clock = SystemClock,
) {
    private val blobsDir: Path = modelsRoot.resolve("blobs")
    private val registryFile: Path = modelsRoot.resolve("registry.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Synchronized
    fun listModels(): List<ModelManifest> = loadLocked()

    @Synchronized
    fun totalStoredBytes(): Long = loadLocked().sumOf { it.sizeBytes.coerceAtLeast(0L) }

    @Synchronized
    fun importFromStream(
        displayName: String,
        fileName: String,
        modality: ModelModality,
        inputStream: InputStream,
        maxQuotaBytes: Long,
        expectedSha256: String? = null,
        sourceLabel: String = "local-saf-import",
        license: String = "user-supplied",
        isCancelled: () -> Boolean = { false },
    ): AppResult<ModelManifest> {
        ensureDirs()
        val safeName = sanitizeDisplayFileName(fileName)
        val format = ModelFormat.fromFileName(safeName)
        val currentBytes = totalStoredBytes()
        val maxAllowed = maxQuotaBytes.coerceAtLeast(1024L * 1024L)
        if (currentBytes >= maxAllowed) {
            return failure(
                ErrorCode.MODEL_QUOTA_EXCEEDED,
                "Model storage quota exhausted ($currentBytes / $maxAllowed bytes).",
            )
        }

        val tempFile = Files.createTempFile(blobsDir, "import-", ".tmp")
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var written = 0L
            Files.newOutputStream(tempFile).use { out ->
                while (true) {
                    if (isCancelled()) {
                        return failure(ErrorCode.INFERENCE_CANCELLED, "Model import cancelled by user.")
                    }
                    val n = inputStream.read(buffer)
                    if (n < 0) break
                    if (written + n > maxAllowed - currentBytes) {
                        return failure(
                            ErrorCode.MODEL_QUOTA_EXCEEDED,
                            "Model exceeds remaining storage quota (${maxAllowed - currentBytes} bytes free).",
                        )
                    }
                    out.write(buffer, 0, n)
                    digest.update(buffer, 0, n)
                    written += n
                }
            }

            if (written == 0L) {
                return failure(ErrorCode.MODEL_INVALID_FORMAT, "Selected model file is empty (0 bytes).")
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val normalizedExpected = expectedSha256?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (normalizedExpected != null && normalizedExpected != actualSha) {
                return failure(
                    ErrorCode.MODEL_DIGEST_MISMATCH,
                    "Model SHA-256 mismatch (expected ${normalizedExpected.take(12)}…, got ${actualSha.take(12)}…).",
                )
            }

            val targetBlob = blobsDir.resolve(actualSha)
            moveReplacingAtomic(tempFile, targetBlob)

            val ggufHeader = if (format == ModelFormat.GGUF) {
                when (val inspected = GgufHeaderParser.inspect(targetBlob)) {
                    is AppResult.Success -> inspected.value
                    is AppResult.Failure -> null
                }
            } else {
                null
            }

            val qualification = when {
                ggufHeader != null -> ModelQualificationState.HEADER_INSPECTED
                format == ModelFormat.GGUF -> ModelQualificationState.DISCOVERED
                else -> ModelQualificationState.DISCOVERED
            }
            val notes = when {
                ggufHeader != null ->
                    "GGUF v${ggufHeader.version} header inspected (${ggufHeader.tensorCount} tensors, ${ggufHeader.metadataKvCount} KV). Loadable in offline llama.cpp CPU runtime when bundled."
                format == ModelFormat.GGUF ->
                    "File imported with .gguf extension, but GGUF v2/v3 header check failed."
                else ->
                    "Digest recorded offline. Backend inference adapter not bundled for ${format.name}."
            }

            val entry = ModelManifest(
                id = "mdl-${UUID.randomUUID().toString().take(8)}",
                displayName = displayName.trim().ifEmpty { safeName }.take(80),
                fileName = safeName,
                format = format,
                modality = modality,
                sizeBytes = written,
                sha256 = actualSha,
                sourceLabel = sourceLabel.trim().take(80).ifEmpty { "local-saf-import" },
                license = license.trim().take(60).ifEmpty { "user-supplied" },
                provenanceStatus = ModelProvenanceStatus.VERIFIED_LOCAL_DIGEST,
                qualificationState = qualification,
                ggufHeader = ggufHeader,
                importedAtIso = clock.nowIsoUtc(),
                notes = notes,
            )

            val updated = loadLocked().filterNot { it.sha256 == actualSha } + entry
            saveLocked(updated)
            AppResult.Success(entry)
        } catch (e: Exception) {
            failure(ErrorCode.WORKSPACE_IO_ERROR, "Model import failed: ${e.javaClass.simpleName}")
        } finally {
            runCatching { Files.deleteIfExists(tempFile) }
        }
    }

    @Synchronized
    fun verifyIntegrity(modelId: String): AppResult<ModelManifest> {
        val list = loadLocked()
        val existing = list.firstOrNull { it.id == modelId }
            ?: return failure(ErrorCode.MODEL_NOT_FOUND, "Model $modelId not found in registry.")
        val blobPath = blobsDir.resolve(existing.sha256)
        if (!Files.isRegularFile(blobPath)) {
            val missing = existing.copy(provenanceStatus = ModelProvenanceStatus.DIGEST_MISMATCH)
            saveLocked(list.map { if (it.id == modelId) missing else it })
            return failure(ErrorCode.MODEL_NOT_FOUND, "Backing blob missing for ${existing.displayName}.")
        }
        val actualSha = try {
            Sha256.digestFileHex(blobPath)
        } catch (e: Exception) {
            return failure(ErrorCode.WORKSPACE_IO_ERROR, "Failed hashing model blob: ${e.javaClass.simpleName}")
        }
        val nextStatus = if (actualSha.equals(existing.sha256, ignoreCase = true)) {
            ModelProvenanceStatus.VERIFIED_LOCAL_DIGEST
        } else {
            ModelProvenanceStatus.DIGEST_MISMATCH
        }
        val updated = existing.copy(provenanceStatus = nextStatus)
        saveLocked(list.map { if (it.id == modelId) updated else it })
        return if (nextStatus == ModelProvenanceStatus.VERIFIED_LOCAL_DIGEST) {
            AppResult.Success(updated)
        } else {
            failure(ErrorCode.MODEL_DIGEST_MISMATCH, "Integrity check failed for ${existing.displayName}.")
        }
    }

    @Synchronized
    fun getBlobPath(modelId: String): Path? {
        val entry = loadLocked().firstOrNull { it.id == modelId } ?: return null
        val blob = blobsDir.resolve(entry.sha256)
        return if (Files.isRegularFile(blob)) blob else null
    }

    @Synchronized
    fun removeModel(modelId: String): AppResult<Boolean> {
        val list = loadLocked()
        val target = list.firstOrNull { it.id == modelId }
            ?: return AppResult.Success(false)
        val remaining = list.filterNot { it.id == modelId }
        saveLocked(remaining)
        if (remaining.none { it.sha256 == target.sha256 }) {
            runCatching { Files.deleteIfExists(blobsDir.resolve(target.sha256)) }
        }
        return AppResult.Success(true)
    }

    private fun ensureDirs() {
        Files.createDirectories(modelsRoot)
        Files.createDirectories(blobsDir)
    }

    private fun loadLocked(): List<ModelManifest> {
        if (!Files.isRegularFile(registryFile)) return emptyList()
        return runCatching {
            // Use File.readText (not Java 11 Files.readString, absent in Android ART core-oj.jar).
            val raw = registryFile.toFile().readText(Charsets.UTF_8)
            json.decodeFromString(ListSerializer(ModelManifest.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private fun saveLocked(items: List<ModelManifest>) {
        ensureDirs()
        val tmp = modelsRoot.resolve("registry.json.tmp")
        // Use File.writeText (not Java 11 Files.writeString, absent in Android ART core-oj.jar).
        tmp.toFile().writeText(
            json.encodeToString(ListSerializer(ModelManifest.serializer()), items),
            Charsets.UTF_8,
        )
        moveReplacingAtomic(tmp, registryFile)
    }

    private fun moveReplacingAtomic(source: Path, target: Path) {
        try {
            Files.move(
                source,
                target,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun sanitizeDisplayFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.')
        return cleaned.ifEmpty { "model.bin" }.take(96)
    }

    private fun failure(code: ErrorCode, message: String): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = code,
            message = message,
            severity = ErrorSeverity.WARNING,
            subsystem = "model-registry",
        ),
    )
}
