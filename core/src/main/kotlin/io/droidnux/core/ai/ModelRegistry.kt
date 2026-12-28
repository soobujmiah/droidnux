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
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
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
enum class GgufModelCategory {
    LLM,
    EMBEDDING,
    VLM_MMPROJ,
    DIFFUSION_SD,
    UNKNOWN,
}

@Serializable
data class GgufHeaderMetadata(
    @SerialName("version") val version: Int,
    @SerialName("tensor_count") val tensorCount: Long,
    @SerialName("metadata_kv_count") val metadataKvCount: Long,
    @SerialName("architecture") val architecture: String? = null,
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("category") val category: GgufModelCategory = GgufModelCategory.UNKNOWN,
    @SerialName("is_llama_loadable") val isLlamaLoadable: Boolean = true,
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
 * Pure-Kotlin binary header + bounded metadata KV inspector for GGUF v2/v3 files (AI-01, AI-04, AI-09).
 * Reads at most 1 MiB from the file prefix without loading multi-GB tensors into RAM.
 */
object GgufHeaderParser {
    private val MAGIC = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte())
    private const val HEADER_SIZE_BYTES = 24
    private const val MAX_INSPECT_BYTES = 1_048_576
    private const val MAX_KV_SCAN = 256
    private const val MAX_STRING_BYTES = 4096

    private val DIFFUSION_ARCHS = setOf("sd", "sd1", "sd15", "sd2", "sdxl", "sd3", "flux", "diffusion", "unet", "vae", "dit")
    private val VLM_PROJ_ARCHS = setOf("clip", "mmproj", "siglip")
    private val EMBEDDING_ARCHS = setOf("bert", "nomic-bert", "jina-bert-v2", "bge", "e5")
    private val LLM_ARCHS = setOf(
        "llama", "qwen", "qwen2", "qwen3", "gemma", "gemma2", "gemma3",
        "phi2", "phi3", "mistral", "mixtral", "deepseek", "deepseek2",
        "smollm", "starcoder", "starcoder2", "command-r", "gpt2", "gptj",
        "mpt", "internlm2", "yi", "baichuan", "olmo", "olmo2", "granite", "rwkv6",
    )

    fun inspect(bytes: ByteArray, fileNameHint: String = ""): AppResult<GgufHeaderMetadata> {
        if (bytes.size < HEADER_SIZE_BYTES) {
            return invalid("File is too small (${bytes.size} B) to contain a 24-byte GGUF header.")
        }
        for (i in 0 until 4) {
            if (bytes[i] != MAGIC[i]) {
                return invalid("Invalid GGUF magic bytes (expected 'GGUF').")
            }
        }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(4)
        val version = buf.int
        if (version !in 2..3) {
            return invalid("Unsupported GGUF header version: $version (expected 2 or 3).")
        }
        val tensorCount = buf.long
        val metadataKvCount = buf.long
        if (tensorCount < 0 || metadataKvCount < 0) {
            return invalid("Invalid negative counts in GGUF header.")
        }

        var architecture: String? = null
        var modelName: String? = null
        val kvLimit = metadataKvCount.coerceAtMost(MAX_KV_SCAN.toLong()).toInt()
        for (i in 0 until kvLimit) {
            val key = readBoundedString(buf) ?: break
            if (buf.remaining() < 4) break
            val valueType = buf.int
            when (key) {
                "general.architecture" -> if (valueType == 8) {
                    architecture = readBoundedString(buf)?.trim()?.lowercase()
                } else if (!skipValue(buf, valueType)) {
                    break
                }
                "general.name" -> if (valueType == 8) {
                    modelName = readBoundedString(buf)?.trim()?.take(120)
                } else if (!skipValue(buf, valueType)) {
                    break
                }
                else -> if (!skipValue(buf, valueType)) break
            }
            if (architecture != null && modelName != null) break
        }

        val (category, llamaLoadable) = classify(
            architecture = architecture,
            tensorCount = tensorCount,
            metadataKvCount = metadataKvCount,
            fileNameHint = fileNameHint,
        )
        return AppResult.Success(
            GgufHeaderMetadata(
                version = version,
                tensorCount = tensorCount,
                metadataKvCount = metadataKvCount,
                architecture = architecture,
                modelName = modelName,
                category = category,
                isLlamaLoadable = llamaLoadable,
            ),
        )
    }

    fun inspect(path: Path, fileNameHint: String = path.fileName?.toString().orEmpty()): AppResult<GgufHeaderMetadata> {
        return try {
            val prefix = ByteArray(MAX_INSPECT_BYTES)
            val read = Files.newInputStream(path).use { input ->
                var total = 0
                while (total < MAX_INSPECT_BYTES) {
                    val n = input.read(prefix, total, MAX_INSPECT_BYTES - total)
                    if (n < 0) break
                    total += n
                }
                total
            }
            if (read < HEADER_SIZE_BYTES) {
                invalid("Truncated GGUF file ($read bytes read).")
            } else {
                inspect(prefix.copyOf(read), fileNameHint = fileNameHint)
            }
        } catch (e: Exception) {
            invalid("Failed reading GGUF header: ${e.javaClass.simpleName}")
        }
    }

    private fun classify(
        architecture: String?,
        tensorCount: Long,
        metadataKvCount: Long,
        fileNameHint: String,
    ): Pair<GgufModelCategory, Boolean> {
        val lowerName = fileNameHint.lowercase()
        val arch = architecture?.lowercase()
        val looksLikeDiffusionName =
            lowerName.contains("stable-diffusion") ||
                lowerName.contains("stable_diffusion") ||
                lowerName.contains("sd15") ||
                lowerName.contains("sd-v1") ||
                lowerName.contains("sd_v1") ||
                lowerName.contains("sdxl") ||
                lowerName.contains("sd-v2") ||
                lowerName.contains("flux") ||
                lowerName.contains("unet")
        val looksLikeMmproj = lowerName.contains("mmproj")

        return when {
            arch != null && (arch in DIFFUSION_ARCHS || arch.startsWith("sd") || arch.contains("diffusion")) ->
                GgufModelCategory.DIFFUSION_SD to false
            arch != null && arch in VLM_PROJ_ARCHS ->
                GgufModelCategory.VLM_MMPROJ to false
            looksLikeMmproj && (arch == null || arch !in LLM_ARCHS) ->
                GgufModelCategory.VLM_MMPROJ to false
            arch != null && arch in EMBEDDING_ARCHS ->
                GgufModelCategory.EMBEDDING to true
            arch != null && arch in LLM_ARCHS ->
                GgufModelCategory.LLM to true
            metadataKvCount == 0L && (looksLikeDiffusionName || tensorCount >= 1000L) ->
                GgufModelCategory.DIFFUSION_SD to false
            looksLikeDiffusionName && arch == null ->
                GgufModelCategory.DIFFUSION_SD to false
            metadataKvCount == 0L ->
                GgufModelCategory.UNKNOWN to false
            else ->
                GgufModelCategory.UNKNOWN to true
        }
    }

    private fun readBoundedString(buf: ByteBuffer): String? {
        if (buf.remaining() < 8) return null
        val len = buf.long
        if (len < 0L || len > MAX_STRING_BYTES.toLong() || len > buf.remaining().toLong()) return null
        val bytes = ByteArray(len.toInt())
        buf.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun skipValue(buf: ByteBuffer, valueType: Int, depth: Int = 0): Boolean {
        if (depth > 2) return false
        return when (valueType) {
            0, 1, 7 -> skipBytes(buf, 1)
            2, 3 -> skipBytes(buf, 2)
            4, 5, 6 -> skipBytes(buf, 4)
            10, 11, 12 -> skipBytes(buf, 8)
            8 -> {
                if (buf.remaining() < 8) return false
                val len = buf.long
                if (len < 0L || len > buf.remaining().toLong()) return false
                skipBytes(buf, len.toInt())
            }
            9 -> {
                if (buf.remaining() < 12) return false
                val elemType = buf.int
                val count = buf.long
                if (count < 0L) return false
                val fixedSize = fixedElementSize(elemType)
                if (fixedSize != null) {
                    val totalBytes = if (count > Int.MAX_VALUE.toLong() / fixedSize) return false else (count * fixedSize).toInt()
                    skipBytes(buf, totalBytes)
                } else {
                    if (count > 2048L) return false
                    for (j in 0 until count.toInt()) {
                        if (!skipValue(buf, elemType, depth + 1)) return false
                    }
                    true
                }
            }
            else -> false
        }
    }

    private fun fixedElementSize(elemType: Int): Int? = when (elemType) {
        0, 1, 7 -> 1
        2, 3 -> 2
        4, 5, 6 -> 4
        10, 11, 12 -> 8
        else -> null
    }

    private fun skipBytes(buf: ByteBuffer, count: Int): Boolean {
        if (count < 0 || count > buf.remaining()) return false
        buf.position(buf.position() + count)
        return true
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
    private var registryLoadFailed = false
    private val expectedSha256Pattern = Regex("^[0-9a-f]{64}$")

    @Synchronized
    fun listModels(): List<ModelManifest> {
        val models = loadLocked()
        if (registryLoadFailed) {
            throw IllegalStateException("Model registry is unreadable or corrupt")
        }
        return models
    }

    /** Null means unreadable/corrupt; an empty list means a valid registry with no models. */
    @Synchronized
    fun listModelsOrNull(): List<ModelManifest>? {
        val models = loadLocked()
        return if (registryLoadFailed) null else models
    }

    /** True when the registry could not be read or decoded; callers must not treat it as empty. */
    @Synchronized
    fun isRegistryLoadFailed(): Boolean {
        loadLocked()
        return registryLoadFailed
    }

    @Synchronized
    fun totalStoredBytes(): Long {
        val models = listModels()
        return models.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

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
        val existingModels = loadLocked()
        if (registryLoadFailed) {
            return failure(
                ErrorCode.WORKSPACE_IO_ERROR,
                "Model registry is unreadable or corrupt; refusing to import or overwrite it.",
            )
        }
        val safeName = sanitizeDisplayFileName(fileName)
        val format = ModelFormat.fromFileName(safeName)
        val currentBytes = existingModels.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val maxAllowed = maxQuotaBytes.coerceAtLeast(1024L * 1024L)
        val normalizedExpected = expectedSha256?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (normalizedExpected != null && !expectedSha256Pattern.matches(normalizedExpected)) {
            return failure(
                ErrorCode.MODEL_DIGEST_MISMATCH,
                "Expected SHA-256 must be exactly 64 hexadecimal characters.",
            )
        }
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
            if (normalizedExpected != null && normalizedExpected != actualSha) {
                return failure(
                    ErrorCode.MODEL_DIGEST_MISMATCH,
                    "Model SHA-256 mismatch (expected ${normalizedExpected.take(12)}…, got ${actualSha.take(12)}…).",
                )
            }

            val targetBlob = blobsDir.resolve(actualSha)
            moveReplacingAtomic(tempFile, targetBlob)

            val ggufHeader = if (format == ModelFormat.GGUF) {
                when (val inspected = GgufHeaderParser.inspect(targetBlob, fileNameHint = safeName)) {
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
                ggufHeader?.category == GgufModelCategory.DIFFUSION_SD ->
                    "Diffusion model detected (GGUF v${ggufHeader.version}, tensors=${ggufHeader.tensorCount}, kv=${ggufHeader.metadataKvCount}). Not loadable in llama.cpp; Stable Diffusion runtime is planned."
                ggufHeader?.category == GgufModelCategory.VLM_MMPROJ ->
                    "Vision projector (mmproj) detected. Requires multimodal runtime (planned), not standalone llama.cpp text chat."
                ggufHeader != null && !ggufHeader.isLlamaLoadable ->
                    "GGUF v${ggufHeader.version} has no LLM metadata KV keys (kv=${ggufHeader.metadataKvCount}). Blocked from llama.cpp load."
                ggufHeader != null -> {
                    val archLabel = ggufHeader.architecture?.let { "arch=$it, " }.orEmpty()
                    "GGUF v${ggufHeader.version} (${archLabel}category=${ggufHeader.category.name}, ${ggufHeader.tensorCount} tensors, ${ggufHeader.metadataKvCount} KV). Loadable in offline llama.cpp CPU runtime."
                }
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

            val currentModels = loadLocked()
            if (registryLoadFailed) {
                return failure(
                    ErrorCode.WORKSPACE_IO_ERROR,
                    "Model registry became unreadable during import; refusing to overwrite it.",
                )
            }
            val updated = currentModels.filterNot { it.sha256 == actualSha } + entry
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
        if (registryLoadFailed) {
            return failure(
                ErrorCode.WORKSPACE_IO_ERROR,
                "Model registry is unreadable or corrupt; integrity verification refused.",
            )
        }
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
        val list = loadLocked()
        if (registryLoadFailed) return null
        val entry = list.firstOrNull { it.id == modelId } ?: return null
        val blob = blobsDir.resolve(entry.sha256)
        return if (Files.isRegularFile(blob)) blob else null
    }

    @Synchronized
    fun removeModel(modelId: String): AppResult<Boolean> {
        val list = loadLocked()
        if (registryLoadFailed) {
            return failure(
                ErrorCode.WORKSPACE_IO_ERROR,
                "Model registry is unreadable or corrupt; removal refused.",
            )
        }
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
        val attributes = try {
            Files.readAttributes(
                registryFile,
                BasicFileAttributes::class.java,
                LinkOption.NOFOLLOW_LINKS,
            )
        } catch (_: NoSuchFileException) {
            // A genuinely absent registry is the valid first-run state. Other I/O failures are not.
            registryLoadFailed = false
            return emptyList()
        } catch (_: Exception) {
            registryLoadFailed = true
            return emptyList()
        }
        if (!attributes.isRegularFile) {
            // In particular, never follow a registry symlink or treat a directory as an empty DB.
            registryLoadFailed = true
            return emptyList()
        }
        return try {
            // Use File.readText (not Java 11 Files.readString, absent in Android ART core-oj.jar).
            val raw = registryFile.toFile().readText(Charsets.UTF_8)
            json.decodeFromString(ListSerializer(ModelManifest.serializer()), raw).also {
                registryLoadFailed = false
            }
        } catch (_: Exception) {
            // Never confuse unreadable/corrupt state with a valid empty registry. In particular,
            // saveLocked refuses to overwrite the original file in this state.
            registryLoadFailed = true
            emptyList()
        }
    }

    private fun saveLocked(items: List<ModelManifest>) {
        if (registryLoadFailed) {
            throw IllegalStateException("Model registry is unreadable or corrupt; refusing to overwrite it")
        }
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
