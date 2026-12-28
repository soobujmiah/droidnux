package io.droidnux.core.workspace

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.stream.Collectors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class LocalWorkspaceManager(
    private val workspaceRoot: Path,
    private val clock: Clock = SystemClock,
    private val freeSpaceBytesProvider: (Path) -> Long = { path ->
        try {
            val target = if (Files.exists(path)) path else path.parent ?: path
            Files.getFileStore(target).usableSpace
        } catch (_: Exception) {
            -1L
        }
    },
    private val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    },
) : WorkspaceRepository {

    private val mutex = Mutex()

    override suspend fun initialize(): AppResult<WorkspaceSchemaMarker> = withContext(Dispatchers.IO) {
        mutex.withLock {
            initializeUnlocked()
        }
    }

    private fun initializeUnlocked(): AppResult<WorkspaceSchemaMarker> {
        return try {
            Files.createDirectories(workspaceRoot)
            WorkspaceStorageClass.entries.forEach { storageClass ->
                Files.createDirectories(workspaceRoot.resolve(storageClass.directoryName))
            }
            val markerPath = when (val resolved = SafePathValidator.resolveSafe(workspaceRoot, WorkspaceLayout.SCHEMA_MARKER_PATH)) {
                is AppResult.Success -> resolved.value
                is AppResult.Failure -> return resolved
            }
            if (!Files.exists(markerPath, LinkOption.NOFOLLOW_LINKS)) {
                val now = clock.nowIsoUtc()
                val marker = WorkspaceSchemaMarker(
                    schemaVersion = WorkspaceLayout.CURRENT_SCHEMA_VERSION,
                    createdAtIso = now,
                    updatedAtIso = now,
                    migrationHistory = listOf("init:v${WorkspaceLayout.CURRENT_SCHEMA_VERSION}"),
                )
                val writeResult = AtomicFileOps.writeBytesAtomic(
                    markerPath,
                    json.encodeToString(WorkspaceSchemaMarker.serializer(), marker).toByteArray(Charsets.UTF_8),
                )
                when (writeResult) {
                    is AppResult.Success -> AppResult.Success(marker)
                    is AppResult.Failure -> writeResult
                }
            } else {
                val raw = String(Files.readAllBytes(markerPath), Charsets.UTF_8)
                val existing = json.decodeFromString(WorkspaceSchemaMarker.serializer(), raw)
                when {
                    existing.schemaVersion == WorkspaceLayout.CURRENT_SCHEMA_VERSION -> AppResult.Success(existing)
                    existing.schemaVersion > WorkspaceLayout.CURRENT_SCHEMA_VERSION -> AppResult.Failure(
                        DroidNuxError(
                            code = ErrorCode.WORKSPACE_MIGRATION_FAILED,
                            message = "Workspace schema v${existing.schemaVersion} is newer than supported v${WorkspaceLayout.CURRENT_SCHEMA_VERSION}; refusing unsafe downgrade",
                            severity = ErrorSeverity.CRITICAL,
                            subsystem = "workspace",
                            recoverable = false,
                        ),
                    )
                    else -> {
                        val migrated = existing.copy(
                            schemaVersion = WorkspaceLayout.CURRENT_SCHEMA_VERSION,
                            updatedAtIso = clock.nowIsoUtc(),
                            migrationHistory = existing.migrationHistory +
                                "migrate:v${existing.schemaVersion}->v${WorkspaceLayout.CURRENT_SCHEMA_VERSION}",
                        )
                        val writeResult = AtomicFileOps.writeBytesAtomic(
                            markerPath,
                            json.encodeToString(WorkspaceSchemaMarker.serializer(), migrated).toByteArray(Charsets.UTF_8),
                        )
                        when (writeResult) {
                            is AppResult.Success -> AppResult.Success(migrated)
                            is AppResult.Failure -> writeResult
                        }
                    }
                }
            }
        } catch (e: Exception) {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.WORKSPACE_MIGRATION_FAILED,
                    message = "Unable to initialize workspace layout",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "workspace",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
    }

    override suspend fun snapshot(quotaBytes: Long): AppResult<WorkspaceSnapshot> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val init = initializeUnlocked()
            val marker = when (init) {
                is AppResult.Success -> init.value
                is AppResult.Failure -> return@withLock init
            }
            try {
                var totalUsed = 0L
                var totalFiles = 0
                val classUsage = WorkspaceStorageClass.entries.map { sc ->
                    val stats = computeDirStats(workspaceRoot.resolve(sc.directoryName))
                    totalUsed += stats.usedBytes
                    totalFiles += stats.fileCount
                    StorageClassUsage(sc, stats.fileCount, stats.usedBytes)
                }
                val lastReport = readIntegrityReportUnlocked()
                val grants = readSafGrantsUnlocked()
                AppResult.Success(
                    WorkspaceSnapshot(
                        schemaVersion = marker.schemaVersion,
                        totalUsedBytes = totalUsed,
                        quotaBytes = quotaBytes,
                        partitionFreeBytes = freeSpaceBytesProvider(workspaceRoot),
                        totalFileCount = totalFiles,
                        classUsage = classUsage,
                        lastIntegrityReport = lastReport,
                        safGrantCount = grants.count { it.active },
                    ),
                )
            } catch (e: Exception) {
                ioFailure("Failed to inspect workspace usage", e)
            }
        }
    }

    override suspend fun listEntries(storageClass: WorkspaceStorageClass): AppResult<List<WorkspaceEntry>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val init = initializeUnlocked()
                if (init is AppResult.Failure) return@withLock init
                try {
                    val dir = workspaceRoot.resolve(storageClass.directoryName)
                    val entries = Files.list(dir).use { stream ->
                        stream.collect(Collectors.toList())
                    }
                        .filter { path ->
                            val name = path.fileName?.toString().orEmpty()
                            !name.startsWith(AtomicFileOps.TEMP_PREFIX) && !Files.isSymbolicLink(path)
                        }
                        .map { path ->
                            val isDir = Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                            val size = if (isDir) 0L else Files.size(path)
                            val rel = "${storageClass.directoryName}/${path.fileName}"
                            WorkspaceEntry(
                                relativePath = rel,
                                name = path.fileName.toString(),
                                storageClass = storageClass,
                                isDirectory = isDir,
                                sizeBytes = size,
                                modifiedAtEpochMillis = Files.getLastModifiedTime(path, LinkOption.NOFOLLOW_LINKS).toMillis(),
                            )
                        }
                        .sortedWith(compareByDescending<WorkspaceEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                    AppResult.Success(entries)
                } catch (e: Exception) {
                    ioFailure("Failed to list workspace directory", e)
                }
            }
        }

    override suspend fun readText(relativePath: String, maxBytes: Int): AppResult<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val target = when (val resolved = SafePathValidator.resolveSafe(workspaceRoot, relativePath)) {
                is AppResult.Success -> resolved.value
                is AppResult.Failure -> return@withLock resolved
            }
            if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS) || !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
                return@withLock AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.WORKSPACE_NOT_FOUND,
                        message = "Workspace file not found",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "workspace",
                    ),
                )
            }
            try {
                val size = Files.size(target)
                if (size > maxBytes.toLong()) {
                    return@withLock AppResult.Failure(
                        DroidNuxError(
                            code = ErrorCode.WORKSPACE_IO_ERROR,
                            message = "File exceeds preview limit ($maxBytes bytes)",
                            severity = ErrorSeverity.WARNING,
                            subsystem = "workspace",
                        ),
                    )
                }
                AppResult.Success(String(Files.readAllBytes(target), Charsets.UTF_8))
            } catch (e: Exception) {
                ioFailure("Failed to read workspace file", e)
            }
        }
    }

    override suspend fun writeTextAtomic(
        relativePath: String,
        content: String,
        quotaBytes: Long,
    ): AppResult<WorkspaceEntry> = writeBytesAtomic(relativePath, content.toByteArray(Charsets.UTF_8), quotaBytes)

    override suspend fun writeBytesAtomic(
        relativePath: String,
        bytes: ByteArray,
        quotaBytes: Long,
    ): AppResult<WorkspaceEntry> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val init = initializeUnlocked()
            if (init is AppResult.Failure) return@withLock init

            val storageClass = SafePathValidator.storageClassFor(relativePath)
                ?: return@withLock AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.WORKSPACE_PATH_INVALID,
                        message = "Writes must target a declared workspace storage class directory",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "workspace",
                    ),
                )
            if (storageClass == WorkspaceStorageClass.RUNTIME_RESERVED) {
                return@withLock AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.CAPABILITY_NOT_IMPLEMENTED,
                        message = "The runtime/ boundary is reserved for future M2 execution engines",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "workspace",
                    ),
                )
            }

            val target = when (val resolved = SafePathValidator.resolveSafe(workspaceRoot, relativePath)) {
                is AppResult.Success -> resolved.value
                is AppResult.Failure -> return@withLock resolved
            }

            val currentUsed = WorkspaceStorageClass.entries.sumOf {
                computeDirStats(workspaceRoot.resolve(it.directoryName)).usedBytes
            }
            val existingSize = if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) &&
                Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)
            ) {
                Files.size(target)
            } else {
                0L
            }
            val freeBytes = freeSpaceBytesProvider(workspaceRoot)

            when (
                val quotaCheck = WorkspaceQuotaPolicy.checkWrite(
                    currentUsedBytes = currentUsed,
                    existingTargetBytes = existingSize,
                    incomingBytes = bytes.size.toLong(),
                    quotaBytes = quotaBytes,
                    partitionFreeBytes = freeBytes,
                )
            ) {
                is AppResult.Failure -> return@withLock quotaCheck
                is AppResult.Success -> Unit
            }

            when (val write = AtomicFileOps.writeBytesAtomic(target, bytes)) {
                is AppResult.Failure -> return@withLock write
                is AppResult.Success -> {
                    val normalizedRel = relativePath.trim().replace('\\', '/')
                    AppResult.Success(
                        WorkspaceEntry(
                            relativePath = normalizedRel,
                            name = target.fileName.toString(),
                            storageClass = storageClass,
                            isDirectory = false,
                            sizeBytes = bytes.size.toLong(),
                            modifiedAtEpochMillis = Files.getLastModifiedTime(target, LinkOption.NOFOLLOW_LINKS).toMillis(),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun deleteEntry(relativePath: String): AppResult<Boolean> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (WorkspaceLayout.isProtectedPath(relativePath)) {
                return@withLock AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.WORKSPACE_PATH_INVALID,
                        message = "Workspace schema and metadata cannot be deleted",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "workspace",
                    ),
                )
            }
            val target = when (val resolved = SafePathValidator.resolveSafe(workspaceRoot, relativePath)) {
                is AppResult.Success -> resolved.value
                is AppResult.Failure -> return@withLock resolved
            }
            try {
                if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    return@withLock AppResult.Success(false)
                }
                if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
                    val isTopLevelClassDir = WorkspaceStorageClass.entries.any {
                        target == workspaceRoot.resolve(it.directoryName)
                    }
                    if (isTopLevelClassDir) {
                        return@withLock AppResult.Failure(
                            DroidNuxError(
                                code = ErrorCode.WORKSPACE_PATH_INVALID,
                                message = "Core workspace storage class directories cannot be deleted",
                                severity = ErrorSeverity.WARNING,
                                subsystem = "workspace",
                            ),
                        )
                    }
                    val paths = Files.walk(target).use { stream ->
                        stream.sorted(Comparator.reverseOrder()).collect(Collectors.toList())
                    }
                    paths.forEach { Files.deleteIfExists(it) }
                    AppResult.Success(true)
                } else {
                    AppResult.Success(Files.deleteIfExists(target))
                }
            } catch (e: Exception) {
                ioFailure("Failed to delete workspace entry", e)
            }
        }
    }

    override suspend fun clearCacheAndEphemeral(): AppResult<Long> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val init = initializeUnlocked()
            if (init is AppResult.Failure) return@withLock init
            try {
                var reclaimed = 0L
                listOf(WorkspaceStorageClass.CACHE, WorkspaceStorageClass.EPHEMERAL).forEach { sc ->
                    val dir = workspaceRoot.resolve(sc.directoryName)
                    if (Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
                        val children = Files.walk(dir).use { stream ->
                            stream.filter { it != dir }.sorted(Comparator.reverseOrder()).collect(Collectors.toList())
                        }
                        children.forEach { path ->
                            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                                reclaimed += Files.size(path)
                            }
                            Files.deleteIfExists(path)
                        }
                    }
                }
                AppResult.Success(reclaimed)
            } catch (e: Exception) {
                ioFailure("Failed to clear cache and ephemeral files", e)
            }
        }
    }

    override suspend fun runIntegrityCheck(quotaBytes: Long): AppResult<WorkspaceIntegrityReport> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val init = initializeUnlocked()
                val marker = when (init) {
                    is AppResult.Success -> init.value
                    is AppResult.Failure -> return@withLock init
                }
                try {
                    var dirsVerified = 0
                    var filesScanned = 0
                    var totalBytes = 0L
                    var tempCleaned = 0
                    val issues = mutableListOf<String>()

                    WorkspaceStorageClass.entries.forEach { sc ->
                        val dir = workspaceRoot.resolve(sc.directoryName)
                        if (Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
                            dirsVerified++
                            val entries = Files.walk(dir).use { stream -> stream.collect(Collectors.toList()) }
                            entries.forEach { path ->
                                if (Files.isSymbolicLink(path)) {
                                    issues.add("Unexpected symbolic link detected in ${sc.directoryName}/")
                                } else if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                                    val name = path.fileName?.toString().orEmpty()
                                    if (name.startsWith(AtomicFileOps.TEMP_PREFIX)) {
                                        if (Files.deleteIfExists(path)) tempCleaned++
                                    } else {
                                        filesScanned++
                                        totalBytes += Files.size(path)
                                    }
                                }
                            }
                        } else {
                            issues.add("Missing workspace directory: ${sc.directoryName}")
                        }
                    }

                    val freeBytes = freeSpaceBytesProvider(workspaceRoot)
                    if (quotaBytes > 0L && totalBytes > quotaBytes) {
                        issues.add("Workspace usage ($totalBytes bytes) exceeds configured quota ($quotaBytes bytes)")
                    }
                    if (freeBytes in 0L until WorkspaceLayout.MIN_DEVICE_FREE_BYTES) {
                        issues.add("Low free space on app-private storage partition ($freeBytes bytes)")
                    }

                    val markerPath = workspaceRoot.resolve(WorkspaceLayout.SCHEMA_MARKER_PATH)
                    val digest = if (Files.exists(markerPath, LinkOption.NOFOLLOW_LINKS)) {
                        Sha256.digestFileHex(markerPath)
                    } else {
                        issues.add("Workspace schema marker missing")
                        ""
                    }

                    val report = WorkspaceIntegrityReport(
                        checkedAtIso = clock.nowIsoUtc(),
                        schemaVersion = marker.schemaVersion,
                        directoriesVerified = dirsVerified,
                        filesScanned = filesScanned,
                        totalBytes = totalBytes,
                        quotaBytes = quotaBytes,
                        partitionFreeBytes = freeBytes,
                        orphanedTempFilesCleaned = tempCleaned,
                        issues = issues,
                        healthy = issues.isEmpty(),
                        metadataDigestSha256 = digest,
                    )
                    val reportPath = workspaceRoot.resolve(WorkspaceLayout.INTEGRITY_REPORT_PATH)
                    val writeResult = AtomicFileOps.writeBytesAtomic(
                        reportPath,
                        json.encodeToString(WorkspaceIntegrityReport.serializer(), report).toByteArray(Charsets.UTF_8),
                    )
                    when (writeResult) {
                        is AppResult.Success -> AppResult.Success(report)
                        is AppResult.Failure -> writeResult
                    }
                } catch (e: Exception) {
                    ioFailure("Workspace integrity check failed", e)
                }
            }
        }

    override suspend fun recordSafGrant(record: SafGrantRecord): AppResult<List<SafGrantRecord>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val init = initializeUnlocked()
                if (init is AppResult.Failure) return@withLock init
                val current = readSafGrantsUnlocked().filterNot { it.uriString == record.uriString }
                val updated = listOf(record.copy(active = true)) + current
                writeSafGrantsUnlocked(updated)
            }
        }

    override suspend fun revokeSafGrant(grantId: String): AppResult<List<SafGrantRecord>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val init = initializeUnlocked()
                if (init is AppResult.Failure) return@withLock init
                val updated = readSafGrantsUnlocked().map { record ->
                    if (record.id == grantId) record.copy(active = false) else record
                }
                writeSafGrantsUnlocked(updated)
            }
        }

    override suspend fun listSafGrants(): AppResult<List<SafGrantRecord>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val init = initializeUnlocked()
            if (init is AppResult.Failure) return@withLock init
            AppResult.Success(readSafGrantsUnlocked())
        }
    }

    override suspend fun reconcileSafGrants(activeUriChecker: (String) -> Boolean): AppResult<List<SafGrantRecord>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val init = initializeUnlocked()
                if (init is AppResult.Failure) return@withLock init
                val current = readSafGrantsUnlocked()
                val reconciled = current.map { record ->
                    if (record.active && !activeUriChecker(record.uriString)) {
                        record.copy(active = false)
                    } else {
                        record
                    }
                }
                if (reconciled != current) {
                    writeSafGrantsUnlocked(reconciled)
                } else {
                    AppResult.Success(current)
                }
            }
        }

    private fun readIntegrityReportUnlocked(): WorkspaceIntegrityReport? {
        val path = workspaceRoot.resolve(WorkspaceLayout.INTEGRITY_REPORT_PATH)
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return null
        return try {
            json.decodeFromString(
                WorkspaceIntegrityReport.serializer(),
                String(Files.readAllBytes(path), Charsets.UTF_8),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readSafGrantsUnlocked(): List<SafGrantRecord> {
        val path = workspaceRoot.resolve(WorkspaceLayout.SAF_GRANTS_PATH)
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        return try {
            json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(SafGrantRecord.serializer()),
                String(Files.readAllBytes(path), Charsets.UTF_8),
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeSafGrantsUnlocked(grants: List<SafGrantRecord>): AppResult<List<SafGrantRecord>> {
        val path = workspaceRoot.resolve(WorkspaceLayout.SAF_GRANTS_PATH)
        val payload = json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(SafGrantRecord.serializer()),
            grants,
        ).toByteArray(Charsets.UTF_8)
        return when (val result = AtomicFileOps.writeBytesAtomic(path, payload)) {
            is AppResult.Success -> AppResult.Success(grants)
            is AppResult.Failure -> result
        }
    }

    private data class DirStats(val fileCount: Int, val usedBytes: Long)

    private fun computeDirStats(dir: Path): DirStats {
        if (!Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) return DirStats(0, 0L)
        var count = 0
        var bytes = 0L
        Files.walk(dir).use { stream ->
            stream.forEach { path ->
                if (!Files.isSymbolicLink(path) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    val name = path.fileName?.toString().orEmpty()
                    if (!name.startsWith(AtomicFileOps.TEMP_PREFIX)) {
                        count++
                        bytes += try {
                            Files.size(path)
                        } catch (_: IOException) {
                            0L
                        }
                    }
                }
            }
        }
        return DirStats(count, bytes)
    }

    private fun ioFailure(message: String, cause: Throwable): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.WORKSPACE_IO_ERROR,
            message = message,
            severity = ErrorSeverity.ERROR,
            subsystem = "workspace",
            detail = cause.javaClass.simpleName,
        ),
    )
}
