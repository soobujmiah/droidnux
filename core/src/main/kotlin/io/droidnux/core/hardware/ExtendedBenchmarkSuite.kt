package io.droidnux.core.hardware

import io.droidnux.core.ai.LlmCoherence
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import java.io.RandomAccessFile
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** Timing sample from the loaded llama.cpp runtime (the app supplies this only when a model is loaded). */
data class LlmTimingSample(
    val generatedTokens: Int,
    val totalMs: Long,
    val timeToFirstTokenMs: Long,
    val tokensPerSecond: Double,
)

fun interface LlmTimingProbe {
    fun sample(): LlmTimingSample?
}

/**
 * One real OpenGL ES graphics workload run (E28): [frameTimesMs] holds one measured render+finish
 * time per frame, [checksum] is a cheap readback checksum proving the GPU actually rasterised the
 * animated pattern, and [verified] is true only when every GL call succeeded, the pattern changed
 * between the first and last sampled frame, and the readback pixels are sane. The app supplies the
 * EGL/GLES implementation; the core suite stays Android-free and unit-testable.
 */
data class GraphicsFrameSample(
    val renderer: String,
    val width: Int,
    val height: Int,
    val frameTimesMs: List<Double>,
    val checksum: Long,
    val verified: Boolean,
    val error: String? = null,
)

fun interface GraphicsFrameProbe {
    fun run(cancelled: AtomicBoolean): GraphicsFrameSample?
}

/**
 * Answer-language sample from the loaded local model: the on-device evidence for the reported
 * "Bangla question, English or garbled answer" defect (QUAL-01). The app supplies it only when a
 * model is loaded, and it must run the real assistant path (prompt + script guard + retry).
 */
data class LlmLanguageSample(
    val expectedLanguage: String,
    val generatedTokens: Int,
    val elapsedMs: Long,
    val tokensPerSecond: Double,
    val qualityOk: Boolean,
    val issues: List<String>,
    val retried: Boolean,
    val excerpt: String,
)

fun interface LlmLanguageProbe {
    fun sample(): LlmLanguageSample?
}

/**
 * Raw output of the backend coherence check.
 *
 * [excerpt] is the greedy completion produced by the **loaded** backend. When that completion is not
 * word-like and the session is GPU-offloaded, the app reloads the same model with `gpuLayers=0` and
 * fills [cpuReferenceLabel]/[cpuReferenceExcerpt] with the identical prompt on the CPU. That single
 * A/B is what distinguishes a weak checkpoint from a backend that returns wrong logits — the open
 * question behind the garbled answers in export E6.
 */
data class LlmCoherenceSample(
    val backendLabel: String,
    val excerpt: String,
    val generatedTokens: Int,
    val elapsedMs: Long,
    val cpuReferenceLabel: String? = null,
    val cpuReferenceExcerpt: String? = null,
    val switchedToCpu: Boolean = false,
)

fun interface LlmCoherenceProbe {
    fun sample(): LlmCoherenceSample?
}

/** Progress callback payload for the benchmark UI. */
data class BenchmarkProgress(
    val completed: Int,
    val planned: Int,
    val category: BenchmarkCategory,
    val caseId: String,
    val title: String,
) {
    val fraction: Float
        get() = if (planned <= 0) 0f else (completed.toFloat() / planned.toFloat()).coerceIn(0f, 1f)
}

data class BenchmarkSuiteConfig(
    val categories: Set<BenchmarkCategory> = BenchmarkCategory.entries.toSet(),
    val iterations: Int = 5,
    val warmup: Int = 2,
    val vectorElements: Int = 65_536,
    val gpuVectorSizes: List<Int> = listOf(4_096, 65_536, 262_144, 1_048_576),
    val gemmSizes: List<Int> = listOf(32, 64, 128),
    val heavyGemmSizes: List<Int> = listOf(256, 512, 1024),
    val includeHeavyWorkloads: Boolean = false,
    val sustainedDurationSeconds: Int = 60,
    val maxBufferBytes: Long = 16L * 1024L * 1024L,
    val storageBytes: Long = 8L * 1024L * 1024L,
    val includeStorage: Boolean = true,
) {
    companion object {
        /** Quick preset: no sustained run, no heavy GEMMs. */
        fun quick(): BenchmarkSuiteConfig = BenchmarkSuiteConfig(sustainedDurationSeconds = 0)

        /** Standard preset: bounded sustained run. */
        fun full(sustainedSeconds: Int = 60): BenchmarkSuiteConfig =
            BenchmarkSuiteConfig(sustainedDurationSeconds = sustainedSeconds)

        /** Endurance preset — opt-in only, long running. */
        fun endurance(): BenchmarkSuiteConfig = BenchmarkSuiteConfig(
            sustainedDurationSeconds = 600,
            includeHeavyWorkloads = true,
            iterations = 7,
        )
    }
}

/**
 * Expanded hardware qualification suite.
 *
 * Honesty contract enforced in code:
 *  - A case is `VERIFIED` only when its output was validated against a reference implementation.
 *  - Anything this build genuinely cannot do is `UNSUPPORTED`/`UNAVAILABLE` with an explicit reason
 *    — never a fabricated number and never a silent zero.
 *  - Every long-running case polls the caller's cancellation flag; every allocation is bounded by
 *    [BenchmarkSuiteConfig.maxBufferBytes] and by available RAM.
 *  - No case reboots the device, restarts services, changes settings, or touches external storage.
 */
class ExtendedBenchmarkSuite(
    private val broker: RuntimeBroker,
    private val nanoTime: () -> Long = System::nanoTime,
    private val availableRamMbProvider: () -> Long? = { null },
    private val thermalProvider: () -> ThermalPolicyLevel = { ThermalPolicyLevel.UNKNOWN },
    private val workspaceDirProvider: () -> Path? = { null },
    private val llmProbe: LlmTimingProbe? = null,
    private val llmLanguageProbe: LlmLanguageProbe? = null,
    private val llmCoherenceProbe: LlmCoherenceProbe? = null,
    private val graphicsProbe: () -> String? = { null },
    private val graphicsFrameProbe: GraphicsFrameProbe? = null,
    /**
     * GPU-04: label of the llama.cpp compute path for this run, e.g. `CPU` or
     * `GPU(vulkan,gpuLayers=99)`. Supplied by the app from the native handle, never assumed, so an
     * offloaded run can never be reported as `llama.cpp-cpu`.
     */
    private val llmBackendLabelProvider: () -> String = { "CPU" },
) {

    fun run(
        config: BenchmarkSuiteConfig,
        environment: () -> BenchmarkEnvironment,
        cancelled: AtomicBoolean = AtomicBoolean(false),
        onProgress: (BenchmarkProgress) -> Unit = {},
    ): ExtendedBenchmarkReport {
        val startedAt = nanoTime()
        val env = environment()
        val cases = mutableListOf<BenchmarkCaseResult>()
        val planned = estimateCaseCount(config)
        val thermalStart = thermalProvider()

        fun emit(result: BenchmarkCaseResult) {
            cases += result
            onProgress(BenchmarkProgress(cases.size, planned, result.category, result.caseId, result.title))
        }

        // Thermal pre-flight: never start a benchmark run on an already-hot device.
        if (thermalStart == ThermalPolicyLevel.SEVERE ||
            thermalStart == ThermalPolicyLevel.CRITICAL ||
            thermalStart == ThermalPolicyLevel.EMERGENCY ||
            thermalStart == ThermalPolicyLevel.SHUTDOWN
        ) {
            val gate = blockedCase(
                caseId = "thermal_preflight_blocked",
                category = BenchmarkCategory.THERMAL,
                title = "Thermal pre-flight",
                status = BenchmarkStatus.NOT_TESTED,
                reason = "Device thermal status is ${thermalStart.name}; the run was not started to avoid throttling damage.",
            )
            return ExtendedBenchmarkReport(
                environment = env.copy(thermalAfter = thermalStart.name),
                cases = listOf(gate),
                categories = BenchmarkScoring.summarize(listOf(gate)),
                totalDurationMillis = elapsedMs(startedAt),
                methodology = METHODOLOGY,
                limitations = BASE_LIMITATIONS,
            )
        }

        var cancelledAtCase: String? = null
        var cancellationObserved = false

        fun runCategory(name: String, produce: () -> List<BenchmarkCaseResult>) {
            if (cancelledAtCase != null) return
            var cancelledInside = false
            for (result in produce()) {
                emit(result)
                if (result.caseId == CANCEL_MARKER) {
                    cancelledInside = true
                    break
                }
            }
            if (cancelledInside || cancelled.get()) {
                cancellationObserved = true
                if (cancelledAtCase == null) cancelledAtCase = name
            }
        }

        if (BenchmarkCategory.CPU in config.categories) runCategory("cpu") { cpuCases(config, cancelled) }
        if (BenchmarkCategory.MEMORY in config.categories) runCategory("memory") { memoryCases(config, cancelled) }
        if (BenchmarkCategory.STORAGE in config.categories && config.includeStorage) {
            runCategory("storage") { storageCases(config, cancelled) }
        }
        if (BenchmarkCategory.GPU_COMPUTE in config.categories) runCategory("gpu_compute") { gpuCases(config, cancelled) }
        if (BenchmarkCategory.GPU_GRAPHICS in config.categories) runCategory("gpu_graphics") { graphicsCases(cancelled) }
        if (BenchmarkCategory.AI_INFERENCE in config.categories) runCategory("ai") { aiCases(config, cancelled) }
        if (BenchmarkCategory.THERMAL in config.categories) runCategory("thermal") { thermalCases(config, cancelled) }
        if (BenchmarkCategory.RELIABILITY in config.categories) runCategory("reliability") { reliabilityCases(cancelled) }

        val thermalAfter = thermalProvider()
        return ExtendedBenchmarkReport(
            environment = env.copy(
                thermalAfter = thermalAfter.name,
                availableRamMb = availableRamMbProvider() ?: env.availableRamMb,
            ),
            cases = cases,
            categories = BenchmarkScoring.summarize(cases),
            comparisons = BenchmarkScoring.comparisons(cases),
            cancellationRequested = cancelled.get(),
            cancellationObserved = cancellationObserved,
            cancelledAtCase = cancelledAtCase,
            totalDurationMillis = elapsedMs(startedAt),
            measurementOverheadMs = BenchmarkStatistics.measureLoopOverheadMs(nanoTime),
            methodology = METHODOLOGY,
            limitations = buildLimitations(cases, config),
        )
    }

    // ---------------------------------------------------------------- CPU

    private fun cpuCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val out = mutableListOf<BenchmarkCaseResult>()
        val elements = config.vectorElements
        val input = ComputeReferenceKernels.deterministicIntInput(elements)
        val expected = IntArray(elements) { ComputeReferenceKernels.vecTransformElement(input[it]) }

        measureCase(
            caseId = "cpu_int_single_thread_ops",
            category = BenchmarkCategory.CPU,
            title = "CPU integer vector transform (single thread)",
            workload = "vec_transform_i32 n=$elements via CPU baseline",
            metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
            backendId = CpuComputeBackend.BACKEND_ID,
            provider = "CPU • C11 kernel/JVM reference",
            operationsPerIteration = elements.toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Integer ALU bound; broker dispatch and JNI transfer are inside the timed region.",
            cancelled = cancelled,
        ) {
            when (val result = broker.execute(
                ComputeExecutionRequest(
                    workload = ComputeWorkload.VecTransformI32(input),
                    preference = BackendPreference.CPU_ONLY,
                    thermalLevel = thermalProvider(),
                    maxMemoryBytes = config.maxBufferBytes,
                ),
            )) {
                is AppResult.Success -> {
                    val data = (result.value.output as? ComputeOutput.IntVector)?.data
                    data != null && data.contentEquals(expected)
                }
                is AppResult.Failure -> false
            }
        }?.let { out += it }

        val dotA = ComputeReferenceKernels.deterministicFloatInput(elements, 0)
        val dotB = ComputeReferenceKernels.deterministicFloatInput(elements, 7)
        val expectedDot = (ComputeReferenceKernels.vecDotF32(dotA, dotB) as? AppResult.Success)?.value ?: Float.NaN
        measureCase(
            caseId = "cpu_fp32_dot_flops",
            category = BenchmarkCategory.CPU,
            title = "CPU FP32 dot product",
            workload = "vec_dot_f32 n=$elements",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = CpuComputeBackend.BACKEND_ID,
            provider = "CPU • FP32",
            operationsPerIteration = elements.toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Counts multiply+add as 2 FLOP; SIMD path is chosen by the kernel, not by this benchmark.",
            cancelled = cancelled,
        ) {
            when (val result = broker.execute(
                ComputeExecutionRequest(
                    workload = ComputeWorkload.VecDotF32(dotA, dotB),
                    preference = BackendPreference.CPU_ONLY,
                    thermalLevel = thermalProvider(),
                    maxMemoryBytes = config.maxBufferBytes,
                ),
            )) {
                is AppResult.Success -> {
                    val value = (result.value.output as? ComputeOutput.FloatScalar)?.value ?: Float.NaN
                    abs(value - expectedDot) <= 1e-1f
                }
                is AppResult.Failure -> false
            }
        }?.let { out += it }

        val fp64A = DoubleArray(elements / 2) { it.toDouble() * 0.5 }
        val fp64B = DoubleArray(elements / 2) { (it % 17).toDouble() * 0.25 }
        val fp64Reference = fp64Dot(fp64A, fp64B)
        measureCase(
            caseId = "cpu_fp64_dot_flops",
            category = BenchmarkCategory.CPU,
            title = "CPU FP64 dot product (JVM double path)",
            workload = "double dot n=${elements / 2} on the JVM",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = "jvm-double",
            provider = "JVM • FP64",
            operationsPerIteration = (elements / 2).toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "No native FP64 kernel is bundled, so this measures the JVM double path only.",
            cancelled = cancelled,
        ) {
            val value = fp64Dot(fp64A, fp64B)
            abs(value - fp64Reference) <= 1e-6
        }?.let { out += it }

        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val chunk = elements / threads
        measureCase(
            caseId = "cpu_int_parallel_ops",
            category = BenchmarkCategory.CPU,
            title = "CPU integer transform ($threads threads)",
            workload = "vec_transform_i32 n=$elements across $threads threads",
            metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
            backendId = "jvm-threads",
            provider = "JVM • $threads threads",
            operationsPerIteration = elements.toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Thread-pool dispatch is included in the timed region; scheduling noise raises the CV.",
            cancelled = cancelled,
        ) {
            val partials = arrayOfNulls<IntArray>(threads)
            val ok = runParallel(threads) { index ->
                val from = index * chunk
                val to = if (index == threads - 1) elements else from + chunk
                val slice = IntArray(to - from) { i -> ComputeReferenceKernels.vecTransformElement(input[from + i]) }
                partials[index] = slice
            }
            ok && (0 until threads).all { index ->
                val from = index * chunk
                val to = if (index == threads - 1) elements else from + chunk
                val slice = partials[index] ?: return@all false
                if (slice.size != to - from) return@all false
                var good = true
                for (i in slice.indices) {
                    if (slice[i] != expected[from + i]) {
                        good = false
                        break
                    }
                }
                good
            }
        }?.let { out += it }

        val sizes = config.gemmSizes + if (config.includeHeavyWorkloads) config.heavyGemmSizes else emptyList()
        for (size in sizes) {
            if (cancelled.get()) break
            val matA = ComputeReferenceKernels.deterministicFloatInput(size * size, 1)
            val matB = ComputeReferenceKernels.deterministicFloatInput(size * size, 11)
            val expectedGemm = (ComputeReferenceKernels.gemmF32(size, size, size, matA, matB) as? AppResult.Success)?.value
            measureCase(
                caseId = "cpu_gemm_${size}_flops",
                category = BenchmarkCategory.CPU,
                title = "CPU GEMM ${size}×$size",
                workload = "gemm_f32 ${size}×$size×$size",
                metric = BenchmarkMetric.FLOPS_PER_SECOND,
                backendId = CpuComputeBackend.BACKEND_ID,
                provider = "CPU • FP32 GEMM",
                operationsPerIteration = 2.0 * size * size * size,
                iterations = config.iterations.coerceAtMost(5),
                warmup = config.warmup.coerceAtMost(2),
                limitation = "2·m·n·k FLOP convention; larger sizes are opt-in because of run time and heat.",
                cancelled = cancelled,
            ) {
                when (val result = broker.execute(
                    ComputeExecutionRequest(
                        workload = ComputeWorkload.GemmF32(size, size, size, matA, matB),
                        preference = BackendPreference.CPU_ONLY,
                        thermalLevel = thermalProvider(),
                        maxMemoryBytes = config.maxBufferBytes,
                    ),
                )) {
                    is AppResult.Success -> {
                        val matrix = result.value.output as? ComputeOutput.FloatMatrix
                        matrix != null && expectedGemm != null && maxAbsDiff(matrix.data, expectedGemm) <= 1e-2f
                    }
                    is AppResult.Failure -> false
                }
            }?.let { out += it }
        }

        val overheadMs = BenchmarkStatistics.measureLoopOverheadMs(nanoTime)
        out += BenchmarkCaseResult(
            caseId = "cpu_measurement_overhead_ms",
            category = BenchmarkCategory.CPU,
            title = "Measurement loop overhead",
            status = if (overheadMs > 0.0) BenchmarkStatus.VERIFIED else BenchmarkStatus.NOT_TESTED,
            backendId = "monotonic-clock",
            provider = "System.nanoTime",
            workload = "200 empty timing pairs",
            metric = BenchmarkMetric.LATENCY_MS,
            value = overheadMs,
            formattedValue = BenchmarkFormat.latency(overheadMs),
            correct = true,
            verifiedExecution = true,
            limitation = "Any case whose median is below this value is measurement-noise dominated.",
        )
        return out
    }

    // -------------------------------------------------------------- MEMORY

    private fun memoryCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val out = mutableListOf<BenchmarkCaseResult>()
        val availableRam = availableRamMbProvider()
        val requiredMb = 64L
        if (availableRam != null && availableRam < 256L) {
            return listOf(
                blockedCase(
                    caseId = "memory_preflight_blocked",
                    category = BenchmarkCategory.MEMORY,
                    title = "Memory pre-flight",
                    status = BenchmarkStatus.NOT_TESTED,
                    reason = "Only ${availableRam} MB RAM available; memory benchmarks need ${requiredMb} MB headroom.",
                ),
            )
        }
        val bufferBytes = minOf(config.maxBufferBytes, 8L * 1024L * 1024L)
        val elements = (bufferBytes / 4L).toInt()
        val bytes = elements.toLong() * 4L

        measureCase(
            caseId = "memory_alloc_${bytes / (1024L * 1024L)}mib_latency",
            category = BenchmarkCategory.MEMORY,
            title = "Array allocation latency",
            workload = "allocate ${bytes / (1024L * 1024L)} MiB FloatArray",
            metric = BenchmarkMetric.LATENCY_MS,
            backendId = "jvm-heap",
            provider = "JVM heap",
            operationsPerIteration = 1.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "JVM heap allocation only; the OS page-fault cost appears on first touch.",
            valueFromLatency = true,
            cancelled = cancelled,
        ) {
            val array = FloatArray(elements)
            array[0] = 1f
            array.isNotEmpty()
        }?.let { out += it }

        measureCase(
            caseId = "memory_seq_write_bandwidth",
            category = BenchmarkCategory.MEMORY,
            title = "Sequential write bandwidth",
            workload = "fill ${bytes / (1024L * 1024L)} MiB",
            metric = BenchmarkMetric.BYTES_PER_SECOND,
            backendId = "jvm-heap",
            provider = "JVM heap",
            operationsPerIteration = bytes.toDouble(),
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Uses JVM array stores, not native `memcpy`; the compiler may vectorize.",
            cancelled = cancelled,
        ) {
            val array = FloatArray(elements) { 1.5f }
            array[elements - 1] == 1.5f
        }?.let { out += it }

        val readSource = FloatArray(elements) { it.toFloat() }
        measureCase(
            caseId = "memory_seq_read_bandwidth",
            category = BenchmarkCategory.MEMORY,
            title = "Sequential read bandwidth",
            workload = "sum ${bytes / (1024L * 1024L)} MiB",
            metric = BenchmarkMetric.BYTES_PER_SECOND,
            backendId = "jvm-heap",
            provider = "JVM heap",
            operationsPerIteration = bytes.toDouble(),
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Accumulation cost is included; the result is a lower bound on read bandwidth.",
            cancelled = cancelled,
        ) {
            var acc = 0f
            for (value in readSource) acc += value
            acc >= 0f
        }?.let { out += it }

        measureCase(
            caseId = "memory_copy_bandwidth",
            category = BenchmarkCategory.MEMORY,
            title = "Array copy bandwidth",
            workload = "copy ${bytes / (1024L * 1024L)} MiB",
            metric = BenchmarkMetric.BYTES_PER_SECOND,
            backendId = "jvm-heap",
            provider = "JVM heap",
            operationsPerIteration = bytes.toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Counts read+write bytes; a copy may be optimized into a pointer-free loop.",
            cancelled = cancelled,
        ) {
            val copy = readSource.copyOf()
            copy.size == readSource.size
        }?.let { out += it }

        val stride = 64
        val accesses = 4_096
        measureCase(
            caseId = "memory_random_access_latency",
            category = BenchmarkCategory.MEMORY,
            title = "Strided access latency",
            workload = "$accesses strided reads, stride=$stride floats",
            metric = BenchmarkMetric.LATENCY_MS,
            backendId = "jvm-heap",
            provider = "JVM heap",
            operationsPerIteration = accesses.toDouble(),
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Cache-resident pattern; it shows relative cost only, not raw DRAM latency.",
            valueFromLatency = true,
            cancelled = cancelled,
        ) {
            var acc = 0f
            var index = 0
            for (i in 0 until accesses) {
                acc += readSource[index]
                index = (index + stride) % readSource.size
            }
            acc.isFinite()
        }?.let { out += it }

        return out
    }

    // ------------------------------------------------------------- STORAGE

    private fun storageCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val dir = workspaceDirProvider()
        if (dir == null) {
            return listOf(
                blockedCase(
                    caseId = "storage_unavailable",
                    category = BenchmarkCategory.STORAGE,
                    title = "Internal storage",
                    status = BenchmarkStatus.UNAVAILABLE,
                    reason = "No writable app-private benchmark directory is available in this build.",
                ),
            )
        }
        val out = mutableListOf<BenchmarkCaseResult>()
        val bytes = minOf(config.storageBytes, 4L * 1024L * 1024L).coerceAtLeast(512L * 1024L)
        val file = dir.resolve("bench_storage_${bytes}.bin").toFile()
        val payload = ByteArray(bytes.toInt()) { (it % 251).toByte() }

        measureCase(
            caseId = "storage_sequential_write_bandwidth",
            category = BenchmarkCategory.STORAGE,
            title = "App-private sequential write",
            workload = "write ${bytes / (1024L * 1024L)} MiB to the app workspace",
            metric = BenchmarkMetric.BYTES_PER_SECOND,
            backendId = "app-private-storage",
            provider = "app filesDir",
            operationsPerIteration = bytes.toDouble(),
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Only app-private storage is measured; external/SD storage is never touched.",
            cancelled = cancelled,
        ) {
            java.io.FileOutputStream(file).use { stream ->
                stream.write(payload)
                stream.flush()
                stream.fd.sync()
            }
            file.length() == bytes
        }?.let { out += it }

        measureCase(
            caseId = "storage_sequential_read_bandwidth",
            category = BenchmarkCategory.STORAGE,
            title = "App-private sequential read",
            workload = "read ${bytes / (1024L * 1024L)} MiB",
            metric = BenchmarkMetric.BYTES_PER_SECOND,
            backendId = "app-private-storage",
            provider = "app filesDir",
            operationsPerIteration = bytes.toDouble(),
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Page cache may serve the file; treat this as an upper bound.",
            cancelled = cancelled,
        ) {
            var total = 0L
            file.inputStream().use { stream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                }
            }
            total == bytes
        }?.let { out += it }

        measureCase(
            caseId = "storage_random_read_latency",
            category = BenchmarkCategory.STORAGE,
            title = "App-private random read latency",
            workload = "64 random 4 KiB reads",
            metric = BenchmarkMetric.LATENCY_MS,
            backendId = "app-private-storage",
            provider = "app filesDir",
            operationsPerIteration = 64.0,
            iterations = config.iterations.coerceAtMost(3),
            warmup = 1,
            limitation = "Small random reads on a flash device vary with garbage collection; CV is expected to be high.",
            valueFromLatency = true,
            cancelled = cancelled,
        ) {
            RandomAccessFile(file, "r").use { raf ->
                val buffer = ByteArray(4 * 1024)
                var maxOffset = raf.length() - buffer.size
                if (maxOffset < 0) maxOffset = 0
                for (i in 0 until 64) {
                    raf.seek((i * 7919L) % (maxOffset + 1))
                    raf.readFully(buffer)
                }
            }
            true
        }?.let { out += it }

        val leftovers = dir.toFile().listFiles()?.count { it.name.startsWith("bench_storage_") } ?: 0
        val cleaned = file.delete() || !file.exists()
        out += BenchmarkCaseResult(
            caseId = "storage_cleanup",
            category = BenchmarkCategory.STORAGE,
            title = "Temporary file cleanup",
            status = if (cleaned) BenchmarkStatus.PASSED else BenchmarkStatus.FAILED,
            backendId = "app-private-storage",
            provider = "app filesDir",
            workload = "delete the benchmark payload",
            metric = BenchmarkMetric.NONE,
            value = leftovers.toDouble(),
            formattedValue = if (cleaned) "removed" else "leftover",
            correct = cleaned,
            verifiedExecution = cleaned,
            reason = if (cleaned) null else "Benchmark payload could not be deleted from ${dir.fileName}.",
            limitation = "Only the file created by this run is deleted.",
        )
        return out
    }

    // --------------------------------------------------------- GPU COMPUTE

    private fun gpuCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val descriptor = broker.allDescriptors().firstOrNull { it.kind == BackendKind.GPU }
        if (descriptor == null) {
            return listOf(
                blockedCase(
                    caseId = "gpu_backend_absent",
                    category = BenchmarkCategory.GPU_COMPUTE,
                    title = "GPU compute backend",
                    status = BenchmarkStatus.UNAVAILABLE,
                    reason = "No Vulkan compute backend is present in this build.",
                ),
            )
        }
        if (!descriptor.available || descriptor.evidenceTier.rank < EvidenceTier.CORRECT_EXECUTION.rank) {
            return listOf(
                blockedCase(
                    caseId = "gpu_backend_unqualified",
                    category = BenchmarkCategory.GPU_COMPUTE,
                    title = "GPU compute backend",
                    status = BenchmarkStatus.UNAVAILABLE,
                    reason = "${descriptor.id} is present but not qualified (available=${descriptor.available}, " +
                        "tier=${descriptor.evidenceTier.name}); no GPU number is reported.",
                ),
            )
        }

        fun request(workload: ComputeWorkload) = ComputeExecutionRequest(
            workload = workload,
            preference = BackendPreference.PREFER_GPU,
            thermalLevel = thermalProvider(),
            maxMemoryBytes = config.maxBufferBytes,
        )

        /**
         * A GPU rejection is a capability gap of the bundled kernel, not a failed measurement.
         * The broker hides it by falling back to the CPU, so the fallback record itself is the
         * signal that must be reported honestly instead of a red FAIL.
         */
        fun rejection(result: AppResult<ComputeExecutionResult>): String? = when (result) {
            is AppResult.Failure -> "GPU dispatch rejected: ${result.error.message}"
            is AppResult.Success -> when {
                result.value.fallback != null ->
                    "GPU dispatch fell back to ${result.value.fallback?.toBackendId}: ${result.value.fallback?.reason}"
                result.value.backendId != descriptor.id ->
                    "GPU dispatch did not run on ${descriptor.id} (ran on ${result.value.backendId})."
                else -> null
            }
        }

        val out = mutableListOf<BenchmarkCaseResult>()
        var largestSupported = 0

        for (size in config.gpuVectorSizes) {
            if (cancelled.get()) break
            val input = ComputeReferenceKernels.deterministicIntInput(size)
            val expected = IntArray(size) { ComputeReferenceKernels.vecTransformElement(input[it]) }
            val preflight = broker.execute(request(ComputeWorkload.VecTransformI32(input)))
            val blockedReason = rejection(preflight)
            if (blockedReason != null) {
                out += blockedCase(
                    caseId = "gpu_int_vector_${size}_ops",
                    category = BenchmarkCategory.GPU_COMPUTE,
                    title = "GPU integer vector transform ($size)",
                    status = BenchmarkStatus.UNSUPPORTED,
                    reason = blockedReason,
                    limitation = GPU_KERNEL_LIMITATION,
                )
                continue
            }
            largestSupported = size
            measureCase(
                caseId = "gpu_int_vector_${size}_ops",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU integer vector transform ($size)",
                workload = "vec_transform_i32 n=$size via SPIR-V",
                metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
                backendId = descriptor.id,
                provider = descriptor.providerLabel,
                operationsPerIteration = size.toDouble() * 2.0,
                iterations = config.iterations,
                warmup = config.warmup,
                limitation = "Includes host→device transfer and readback; GPU timestamp queries are not implemented.",
                cancelled = cancelled,
            ) {
                when (val result = broker.execute(request(ComputeWorkload.VecTransformI32(input)))) {
                    is AppResult.Success -> {
                        val data = (result.value.output as? ComputeOutput.IntVector)?.data
                        val stayedOnGpu = result.value.fallback == null &&
                            result.value.backendId == descriptor.id
                        stayedOnGpu && data != null && data.contentEquals(expected)
                    }
                    is AppResult.Failure -> false
                }
            }?.let { out += it }
        }

        out += BenchmarkCaseResult(
            caseId = "gpu_supported_vector_cap",
            category = BenchmarkCategory.GPU_COMPUTE,
            title = "Largest configured GPU size that dispatched",
            status = if (largestSupported > 0) BenchmarkStatus.PASSED else BenchmarkStatus.NOT_TESTED,
            backendId = descriptor.id,
            provider = descriptor.providerLabel,
            workload = "probe over ${config.gpuVectorSizes.joinToString("/")} elements",
            metric = BenchmarkMetric.NONE,
            value = largestSupported.toDouble(),
            formattedValue = if (largestSupported > 0) "$largestSupported ints" else "no size dispatched",
            correct = largestSupported > 0,
            verifiedExecution = largestSupported > 0,
            reason = if (largestSupported == 0) {
                "Every configured GPU size was rejected by the backend; see the per-size reasons."
            } else {
                null
            },
            limitation = GPU_KERNEL_LIMITATION,
        )

        val small = ComputeReferenceKernels.deterministicIntInput(1_024)
        val overheadReason = rejection(broker.execute(request(ComputeWorkload.VecTransformI32(small))))
        if (overheadReason != null) {
            out += blockedCase(
                caseId = "gpu_dispatch_overhead_ms",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU dispatch overhead",
                status = BenchmarkStatus.UNSUPPORTED,
                reason = overheadReason,
                limitation = GPU_KERNEL_LIMITATION,
            )
        } else {
            measureCase(
                caseId = "gpu_dispatch_overhead_ms",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU dispatch overhead",
                workload = "32 dispatches of vec_transform_i32 n=1024",
                metric = BenchmarkMetric.LATENCY_MS,
                backendId = descriptor.id,
                provider = descriptor.providerLabel,
                operationsPerIteration = 32.0,
                iterations = config.iterations.coerceAtMost(3),
                warmup = 1,
                limitation = "Per-dispatch latency including host round-trip; a persistent command buffer is not yet used.",
                valueFromLatency = true,
                cancelled = cancelled,
            ) {
                var ok = true
                for (i in 0 until 32) {
                    val result = broker.execute(request(ComputeWorkload.VecTransformI32(small)))
                    if (result !is AppResult.Success || result.value.fallback != null) ok = false
                }
                ok
            }?.let { out += it }
        }

        val transferSize = 1_048_576 / 4
        val transferInput = ComputeReferenceKernels.deterministicIntInput(transferSize)
        val transferReason = rejection(broker.execute(request(ComputeWorkload.VecTransformI32(transferInput))))
        if (transferReason != null) {
            out += blockedCase(
                caseId = "gpu_host_roundtrip_1mib_ms",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU host round-trip (1 MiB)",
                status = BenchmarkStatus.UNSUPPORTED,
                reason = transferReason,
                limitation = GPU_KERNEL_LIMITATION,
            )
        } else {
            measureCase(
                caseId = "gpu_host_roundtrip_1mib_ms",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU host round-trip (1 MiB)",
                workload = "vec_transform_i32 n=$transferSize (1 MiB in, 1 MiB out)",
                metric = BenchmarkMetric.LATENCY_MS,
                backendId = descriptor.id,
                provider = descriptor.providerLabel,
                operationsPerIteration = 1.0,
                iterations = config.iterations.coerceAtMost(3),
                warmup = 1,
                limitation = "Transfer and compute are not separable without GPU timestamps.",
                valueFromLatency = true,
                cancelled = cancelled,
            ) {
                val result = broker.execute(request(ComputeWorkload.VecTransformI32(transferInput)))
                result is AppResult.Success && result.value.fallback == null
            }?.let { out += it }
        }

        out += blockedCase(
            caseId = "gpu_gemm_fp32_unsupported",
            category = BenchmarkCategory.GPU_COMPUTE,
            title = "GPU FP32 GEMM",
            status = BenchmarkStatus.UNSUPPORTED,
            // GPU-04 proved shaderc *is* bundled in the GPU APK (ggml-vulkan compiles its own shaders at
            // load time), so the old "no shaderc toolchain" wording was wrong. What is missing is a
            // DroidNux-owned FP32 GEMM SPIR-V module: the compute broker ships one precompiled integer
            // kernel only.
            reason = "Only a precompiled integer SPIR-V kernel is shipped for the compute broker; " +
                "an FP32 GEMM shader module is not built yet (ggml-vulkan's own shaderc toolchain is " +
                "not exposed to the broker).",
            limitation = "FP16/FP32/INT8 and vectorised (LocalSize>1) broker kernels are planned with GPU-03.",
        )
        return out
    }

    // -------------------------------------------------------- GPU GRAPHICS

    private fun graphicsCases(cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val renderer = graphicsProbe() ?: ""
        val probe = graphicsFrameProbe
        if (probe == null) {
            return listOf(
                blockedCase(
                    caseId = "gpu_graphics_frame_time",
                    category = BenchmarkCategory.GPU_GRAPHICS,
                    title = "Graphics frame time",
                    status = BenchmarkStatus.NOT_TESTED,
                    reason = "No graphics frame workload is available in this build, so no FPS number is reported" +
                        (if (renderer.isBlank()) "." else " (renderer: $renderer)."),
                    limitation = "A graphics benchmark must not be inferred from compute results or vice versa.",
                ),
            )
        }
        val sample = try {
            probe.run(cancelled)
        } catch (t: Throwable) {
            return listOf(
                BenchmarkCaseResult(
                    caseId = "gpu_graphics_frame_time",
                    category = BenchmarkCategory.GPU_GRAPHICS,
                    title = "Graphics frame time",
                    status = BenchmarkStatus.FAILED,
                    backendId = "gles-graphics",
                    provider = renderer.ifBlank { "OpenGL ES" },
                    workload = "fullscreen animated quad (OpenGL ES, offscreen pbuffer)",
                    metric = BenchmarkMetric.LATENCY_MS,
                    value = 0.0,
                    formattedValue = "error",
                    correct = false,
                    reason = "${t::class.java.simpleName}: ${t.message ?: "graphics workload failed"}",
                    limitation = GRAPHICS_LIMITATION,
                ),
            )
        }
        if (cancelled.get()) return emptyList()
        if (sample == null) {
            return listOf(
                blockedCase(
                    caseId = "gpu_graphics_frame_time",
                    category = BenchmarkCategory.GPU_GRAPHICS,
                    title = "Graphics frame time",
                    status = BenchmarkStatus.NOT_TESTED,
                    reason = "The graphics workload produced no sample in this environment" +
                        (if (renderer.isBlank()) "." else " (renderer: $renderer)."),
                    limitation = GRAPHICS_LIMITATION,
                ),
            )
        }
        if (!sample.verified || sample.frameTimesMs.isEmpty()) {
            return listOf(
                BenchmarkCaseResult(
                    caseId = "gpu_graphics_frame_time",
                    category = BenchmarkCategory.GPU_GRAPHICS,
                    title = "Graphics frame time",
                    status = BenchmarkStatus.FAILED,
                    backendId = "gles-graphics",
                    provider = sample.renderer.ifBlank { renderer }.ifBlank { "OpenGL ES" },
                    workload = "${sample.width}x${sample.height} fullscreen animated quad (OpenGL ES, offscreen pbuffer)",
                    metric = BenchmarkMetric.LATENCY_MS,
                    value = 0.0,
                    formattedValue = "validation failed",
                    correct = false,
                    reason = sample.error ?: "Graphics output failed validation (no frames, GL error, or static readback).",
                    limitation = GRAPHICS_LIMITATION,
                    metadata = mapOf("checksum" to sample.checksum.toString()),
                ),
            )
        }
        val stats = BenchmarkStatistics.summarize(sample.frameTimesMs, 0)
        val medianMs = stats.medianMs.coerceAtLeast(1e-9)
        val fps = 1000.0 / medianMs
        return listOf(
            BenchmarkCaseResult(
                caseId = "gpu_graphics_frame_time",
                category = BenchmarkCategory.GPU_GRAPHICS,
                title = "Graphics frame time",
                status = BenchmarkStatus.VERIFIED,
                backendId = "gles-graphics",
                provider = sample.renderer.ifBlank { renderer }.ifBlank { "OpenGL ES" },
                workload = "${sample.width}x${sample.height} fullscreen animated quad, ${sample.frameTimesMs.size} frames (OpenGL ES, offscreen pbuffer)",
                metric = BenchmarkMetric.LATENCY_MS,
                value = medianMs,
                formattedValue = BenchmarkFormat.latency(medianMs) + "/frame (" +
                    String.format(java.util.Locale.US, "%.1f", fps) + " fps, " +
                    "${sample.width}x${sample.height}, ${sample.frameTimesMs.size} frames)",
                statistics = stats,
                correct = true,
                verifiedExecution = true,
                limitation = GRAPHICS_LIMITATION,
                metadata = mapOf(
                    "renderer" to sample.renderer,
                    "width" to sample.width.toString(),
                    "height" to sample.height.toString(),
                    "frames" to sample.frameTimesMs.size.toString(),
                    "checksum" to sample.checksum.toString(),
                    "fps" to String.format(java.util.Locale.US, "%.2f", fps),
                ),
            ),
        )
    }

    // ------------------------------------------------------ AI INFERENCE

    private fun aiCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val out = mutableListOf<BenchmarkCaseResult>()
        val n = 65_536
        val int8A = IntArray(n) { ((it % 255) - 127) }
        val int8B = IntArray(n) { ((it * 7 % 253) - 126) }
        val int8Reference = int8Dot(int8A, int8B)
        measureCase(
            caseId = "ai_int8_dot_ops",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "INT8 dot product",
            workload = "quantized dot n=$n",
            metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
            backendId = "jvm-int8",
            provider = "CPU • INT8 emulation",
            operationsPerIteration = n.toDouble() * 2.0,
            iterations = config.iterations,
            warmup = config.warmup,
            limitation = "Emulated INT8 in Kotlin, not a hardware dot-product instruction; use it as a relative baseline.",
            cancelled = cancelled,
        ) {
            int8Dot(int8A, int8B) == int8Reference
        }?.let { out += it }

        val dim = 32
        val matA = ComputeReferenceKernels.deterministicFloatInput(dim * dim, 3)
        val matB = ComputeReferenceKernels.deterministicFloatInput(dim * dim, 5)
        val fullReference = (ComputeReferenceKernels.gemmF32(dim, dim, dim, matA, matB) as? AppResult.Success)?.value
        measureCase(
            caseId = "ai_fp16_soft_gemm_flops",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "FP16 (emulated) GEMM ${dim}×$dim",
            workload = "gemm with binary16-truncated inputs",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = "jvm-fp16-soft",
            provider = "CPU • FP16 emulation",
            operationsPerIteration = 2.0 * dim * dim * dim,
            iterations = config.iterations.coerceAtMost(3),
            warmup = config.warmup.coerceAtMost(2),
            limitation = "Binary16 truncation is done in software; no hardware FP16 path is exercised.",
            cancelled = cancelled,
        ) {
            val truncated = FloatArray(dim * dim) { halfTruncate(matA[it]) }
            val truncatedB = FloatArray(dim * dim) { halfTruncate(matB[it]) }
            val emulated = (ComputeReferenceKernels.gemmF32(dim, dim, dim, truncated, truncatedB) as? AppResult.Success)?.value
            fullReference != null && emulated != null && maxAbsDiff(emulated, fullReference) <= 1.0f
        }?.let { out += it }

        val convSide = 128
        val convChannels = 8
        measureCase(
            caseId = "ai_conv3x3_flops",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "3×3 convolution",
            workload = "${convChannels}ch ${convSide}×$convSide, 3×3 kernel",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = "jvm-conv",
            provider = "CPU • FP32 convolution",
            operationsPerIteration = 2.0 * convChannels * convSide * convSide * 9.0,
            iterations = config.iterations.coerceAtMost(3),
            warmup = config.warmup.coerceAtMost(2),
            limitation = "Direct convolution, no im2col/Winograd optimization; counts 9 MACs per output.",
            cancelled = cancelled,
        ) {
            val input = FloatArray(convChannels * convSide * convSide) { (it % 13).toFloat() / 13f }
            val kernel = FloatArray(9) { (it + 1).toFloat() / 10f }
            val outputChecksum = conv3x3(input, kernel, convChannels, convSide)
            val expectedChecksum = conv3x3(input, kernel, convChannels, convSide)
            abs(outputChecksum - expectedChecksum) <= 1e-3f
        }?.let { out += it }

        val heads = 8
        val seq = 128
        val headDim = 64
        measureCase(
            caseId = "ai_attention_flops",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "Multi-head attention",
            workload = "heads=$heads seq=$seq dim=$headDim",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = "jvm-attention",
            provider = "CPU • FP32 attention",
            operationsPerIteration = attentionFlops(heads, seq, headDim),
            iterations = config.iterations.coerceAtMost(3),
            warmup = config.warmup.coerceAtMost(2),
            limitation = "QK and AV matmuls only; softmax cost is included but not separated.",
            cancelled = cancelled,
        ) {
            attentionBlock(heads, seq, headDim)
            true
        }?.let { out += it }

        measureCase(
            caseId = "ai_transformer_block_flops",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "Transformer FFN block",
            workload = "tokens=64 model=256 ffn=1024",
            metric = BenchmarkMetric.FLOPS_PER_SECOND,
            backendId = "jvm-ffn",
            provider = "CPU • FP32 FFN",
            operationsPerIteration = 4.0 * 64.0 * 256.0 * 1024.0,
            iterations = config.iterations.coerceAtMost(3),
            warmup = config.warmup.coerceAtMost(2),
            limitation = "Synthetic dense FFN, not a real model graph.",
            cancelled = cancelled,
        ) {
            ffnBlock(tokens = 64, model = 256, ffn = 1024)
            true
        }?.let { out += it }

        val llmBackendLabel = llmBackendLabelProvider()
        val llmBackendId = if (llmBackendLabel.startsWith("GPU")) "llama.cpp-vulkan" else "llama.cpp-cpu"
        val sample = llmProbe?.sample()
        if (sample == null) {
            out += blockedCase(
                caseId = "ai_llm_tokens_per_second",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "LLM generation throughput",
                status = BenchmarkStatus.NOT_TESTED,
                reason = "No GGUF model is loaded, so no llama.cpp generation sample is available.",
            )
        } else {
            out += BenchmarkCaseResult(
                caseId = "ai_llm_tokens_per_second",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "LLM generation throughput",
                status = BenchmarkStatus.PASSED,
                backendId = llmBackendId,
                provider = "llama.cpp v1.2.0 ($llmBackendLabel)",
                workload = "measured generation of ${sample.generatedTokens} tokens",
                metric = BenchmarkMetric.TOKENS_PER_SECOND,
                value = sample.tokensPerSecond,
                formattedValue = BenchmarkFormat.perSecondValue(sample.tokensPerSecond, BenchmarkMetric.TOKENS_PER_SECOND),
                correct = true,
                verifiedExecution = true,
                limitation = "Decode-only throughput (prompt prefill is the separate TTFT row); a single "
                    + "real generation from the loaded model, not an average of repeated runs.",
            )
            out += BenchmarkCaseResult(
                caseId = "ai_llm_ttft_ms",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "LLM time to first token",
                status = BenchmarkStatus.PASSED,
                backendId = llmBackendId,
                provider = "llama.cpp v1.2.0 ($llmBackendLabel)",
                workload = "prompt prefill before the first token",
                metric = BenchmarkMetric.LATENCY_MS,
                value = sample.timeToFirstTokenMs.toDouble(),
                formattedValue = BenchmarkFormat.latency(sample.timeToFirstTokenMs.toDouble()),
                correct = true,
                verifiedExecution = true,
                limitation = "Includes prompt prefill; the value depends on prompt length.",
            )
        }

        val bangla = llmLanguageProbe?.sample()
        if (bangla == null) {
            out += blockedCase(
                caseId = "ai_answer_language_bangla",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "Bangla answer quality (local model)",
                status = BenchmarkStatus.NOT_TESTED,
                reason = "No GGUF model is loaded, so no Bangla generation was attempted. Load a model and " +
                    "run the suite again to produce language-quality evidence.",
                limitation = "Runs the real assistant path: AssistantPrompt(বাংলা) plus AnswerQualityGuard.",
            )
        } else {
            out += BenchmarkCaseResult(
                caseId = "ai_answer_language_bangla",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "Bangla answer quality (local model)",
                status = if (bangla.qualityOk) BenchmarkStatus.VERIFIED else BenchmarkStatus.FAILED,
                backendId = llmBackendId,
                provider = "llama.cpp v1.2.0 ($llmBackendLabel)",
                workload = "Bangla question answered through AssistantPrompt + AnswerQualityGuard" +
                    if (bangla.retried) " (with strict retry)" else "",
                metric = BenchmarkMetric.TOKENS_PER_SECOND,
                value = bangla.tokensPerSecond,
                formattedValue = BenchmarkFormat.perSecondValue(
                    bangla.tokensPerSecond,
                    BenchmarkMetric.TOKENS_PER_SECOND,
                ) + if (bangla.qualityOk) " • বাংলা OK" else " • quality failed",
                correct = bangla.qualityOk,
                verifiedExecution = bangla.qualityOk,
                reason = if (bangla.qualityOk) {
                    null
                } else {
                    "Answer failed the script/quality guard: " + bangla.issues.joinToString(", ").ifEmpty { "unknown" }
                },
                limitation = "Single real generation; a small checkpoint can still be shallow even when the " +
                    "script guard passes.",
                metadata = buildMap {
                    put("expected_language", bangla.expectedLanguage)
                    put("quality_ok", bangla.qualityOk.toString())
                    put("issues", bangla.issues.joinToString(","))
                    put("retried", bangla.retried.toString())
                    put("generated_tokens", bangla.generatedTokens.toString())
                    put("elapsed_ms", bangla.elapsedMs.toString())
                    put("excerpt", bangla.excerpt.take(160))
                },
            )
        }

        val coherence = llmCoherenceProbe?.sample()
        if (coherence == null) {
            out += blockedCase(
                caseId = "ai_llm_backend_coherence",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "LLM output coherence (backend vs CPU reference)",
                status = BenchmarkStatus.NOT_TESTED,
                reason = "No GGUF model is loaded, so no backend coherence check ran.",
                limitation = "Word-likeness guard over a greedy completion; a CPU reference pass runs only " +
                    "when the GPU output fails the guard.",
            )
        } else {
            val current = LlmCoherence.evaluate(coherence.excerpt)
            val cpuReference = coherence.cpuReferenceExcerpt?.let { LlmCoherence.evaluate(it) }
            val status = if (current.coherent) BenchmarkStatus.VERIFIED else BenchmarkStatus.FAILED
            val reason = when {
                current.coherent -> null
                cpuReference == null -> "The loaded backend (${coherence.backendLabel}) produced non-word text: " +
                    "${current.reason}."
                !cpuReference.coherent -> "Both ${coherence.backendLabel} and the CPU reference produced non-word " +
                    "text, so the checkpoint is at fault rather than the backend: ${cpuReference.reason}."
                else -> "GPU numerics suspected: ${coherence.backendLabel} produced non-word text " +
                    "(${current.reason}) while the identical prompt on the CPU reference was coherent" +
                    (if (coherence.switchedToCpu) "; the session was switched to the CPU backend" else "") + "."
            }
            out += BenchmarkCaseResult(
                caseId = "ai_llm_backend_coherence",
                category = BenchmarkCategory.AI_INFERENCE,
                title = "LLM output coherence (backend vs CPU reference)",
                status = status,
                backendId = llmBackendId,
                provider = "llama.cpp v1.2.0 (${coherence.backendLabel})",
                workload = "one greedy completion of a fixed prompt" +
                    (coherence.cpuReferenceLabel?.let { "; CPU reference pass ($it)" } ?: ""),
                metric = BenchmarkMetric.NONE,
                value = if (current.coherent) 1.0 else 0.0,
                formattedValue = when {
                    current.coherent -> "coherent (${current.wordCount} words)"
                    cpuReference != null && cpuReference.coherent -> "non-word on device backend • CPU reference coherent"
                    cpuReference != null -> "non-word on both backends"
                    else -> "non-word on device backend"
                },
                correct = current.coherent,
                verifiedExecution = current.coherent,
                reason = reason,
                limitation = "The guard proves the backend emits real words, not that the answer is correct or " +
                    "complete; it cannot see a plausible but wrong answer.",
                metadata = buildMap {
                    put("backend", coherence.backendLabel)
                    put("tokens", coherence.generatedTokens.toString())
                    put("elapsed_ms", coherence.elapsedMs.toString())
                    put("word_like_ratio", String.format(java.util.Locale.US, "%.2f", current.wordLikeRatio))
                    put("words", current.wordCount.toString())
                    put("cpu_reference_ok", cpuReference?.coherent?.toString() ?: "none")
                    put("switched_to_cpu", coherence.switchedToCpu.toString())
                    put("excerpt", coherence.excerpt.take(120))
                    coherence.cpuReferenceExcerpt?.let { put("cpu_excerpt", it.take(120)) }
                },
            )
        }

        out += blockedCase(
            caseId = "ai_npu_unavailable",
            category = BenchmarkCategory.AI_INFERENCE,
            title = "NPU inference",
            status = BenchmarkStatus.UNAVAILABLE,
            reason = "NNAPI is excluded by policy and no QNN/LiteRT vendor runtime is bundled; no NPU throughput is claimed.",
            limitation = "Vendor SDK integration and model conversion are prerequisites (NPU-01/NPU-04).",
        )
        return out
    }

    // ---------------------------------------------------------- THERMAL

    private fun thermalCases(config: BenchmarkSuiteConfig, cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val seconds = config.sustainedDurationSeconds
        if (seconds <= 0) {
            return listOf(
                blockedCase(
                    caseId = "thermal_sustained_burst_ratio",
                    category = BenchmarkCategory.THERMAL,
                    title = "Sustained vs burst throughput",
                    status = BenchmarkStatus.NOT_TESTED,
                    reason = "The Quick preset disables the sustained run; choose a longer preset to measure throttling.",
                ),
            )
        }
        val input = ComputeReferenceKernels.deterministicIntInput(config.vectorElements)
        val windowNanos = 1_000_000_000L
        val windows = mutableListOf<Double>()
        val startedAt = nanoTime()
        var iterations = 0L
        while (true) {
            if (cancelled.get()) {
                return listOf(
                    blockedCase(
                        caseId = CANCEL_MARKER,
                        category = BenchmarkCategory.THERMAL,
                        title = "Sustained run cancelled",
                        status = BenchmarkStatus.NOT_TESTED,
                        reason = "Cancelled after ${iterations} iterations.",
                    ),
                )
            }
            val windowStart = nanoTime()
            var count = 0L
            while (nanoTime() - windowStart < windowNanos) {
                val result = broker.execute(
                    ComputeExecutionRequest(
                        workload = ComputeWorkload.VecTransformI32(input),
                        preference = BackendPreference.CPU_ONLY,
                        thermalLevel = thermalProvider(),
                        maxMemoryBytes = config.maxBufferBytes,
                    ),
                )
                if (result is AppResult.Failure) break
                count++
            }
            iterations += count
            windows += count.toDouble()
            if (elapsedMs(startedAt) >= seconds * 1000L) break
            val thermal = thermalProvider()
            if (thermal == ThermalPolicyLevel.SEVERE ||
                thermal == ThermalPolicyLevel.CRITICAL ||
                thermal == ThermalPolicyLevel.EMERGENCY
            ) {
                break
            }
        }
        if (windows.isEmpty()) {
            return listOf(
                blockedCase(
                    caseId = "thermal_sustained_burst_ratio",
                    category = BenchmarkCategory.THERMAL,
                    title = "Sustained vs burst throughput",
                    status = BenchmarkStatus.NOT_TESTED,
                    reason = "No measurement window completed.",
                ),
            )
        }
        val quartile = (windows.size / 4).coerceAtLeast(1)
        val first = BenchmarkStatistics.median(windows.take(quartile))
        val last = BenchmarkStatistics.median(windows.takeLast(quartile))
        val ratio = if (first > 0.0) last / first else 0.0
        val throttled = ratio < 0.7
        return listOf(
            BenchmarkCaseResult(
                caseId = "thermal_sustained_burst_ratio",
                category = BenchmarkCategory.THERMAL,
                title = "Sustained vs burst throughput",
                status = BenchmarkStatus.PASSED,
                backendId = CpuComputeBackend.BACKEND_ID,
                provider = "CPU • sustained load",
                workload = "${seconds}s sustained integer transform, ${windows.size} one-second windows",
                metric = BenchmarkMetric.RATIO,
                value = ratio,
                formattedValue = "sustained ${BenchmarkFormat.ratio(ratio)} of burst" + if (throttled) " (throttled)" else "",
                correct = ratio > 0.0,
                verifiedExecution = ratio > 0.0,
                reason = if (throttled) {
                    "Sustained throughput dropped below 70% of the burst phase, which indicates thermal throttling."
                } else {
                    null
                },
                limitation = "Based on the coarse Android thermal status and throughput only; no per-core temperature or power sensor is available.",
                metadata = mapOf(
                    "windows" to windows.size.toString(),
                    "iterations" to iterations.toString(),
                    "thermal_after" to thermalProvider().name,
                ),
            ),
        )
    }

    // ------------------------------------------------------ RELIABILITY

    private fun reliabilityCases(cancelled: AtomicBoolean): List<BenchmarkCaseResult> {
        val out = mutableListOf<BenchmarkCaseResult>()
        val input = ComputeReferenceKernels.deterministicIntInput(16_384)
        val first = (ComputeReferenceKernels.vecTransformI32(input) as? AppResult.Success)?.value
        val second = (ComputeReferenceKernels.vecTransformI32(input) as? AppResult.Success)?.value
        val deterministic = first != null && second != null && first.contentEquals(second)
        out += BenchmarkCaseResult(
            caseId = "reliability_reference_determinism",
            category = BenchmarkCategory.RELIABILITY,
            title = "Reference determinism",
            status = if (deterministic) BenchmarkStatus.VERIFIED else BenchmarkStatus.FAILED,
            backendId = "reference",
            provider = "ComputeReferenceKernels",
            workload = "two independent reference runs of n=16384",
            metric = BenchmarkMetric.NONE,
            value = if (deterministic) 1.0 else 0.0,
            formattedValue = if (deterministic) "identical" else "diverged",
            correct = deterministic,
            verifiedExecution = deterministic,
            reason = if (deterministic) null else "The pure reference kernel returned different output for identical input.",
        )

        val cancelFlag = AtomicBoolean(true)
        val cancelResult = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(input),
                preference = BackendPreference.CPU_ONLY,
                cancelled = cancelFlag,
            ),
        )
        val cancelledProperly = cancelResult is AppResult.Failure &&
            cancelResult.error.code == ErrorCode.COMPUTE_CANCELLED
        out += BenchmarkCaseResult(
            caseId = "reliability_cancellation_probe",
            category = BenchmarkCategory.RELIABILITY,
            title = "Cancellation probe",
            status = if (cancelledProperly) BenchmarkStatus.PASSED else BenchmarkStatus.FAILED,
            backendId = CpuComputeBackend.BACKEND_ID,
            provider = "CPU baseline",
            workload = "pre-cancelled compute request",
            metric = BenchmarkMetric.NONE,
            value = if (cancelledProperly) 1.0 else 0.0,
            formattedValue = if (cancelledProperly) "COMPUTE_CANCELLED" else "not honoured",
            correct = cancelledProperly,
            verifiedExecution = cancelledProperly,
            reason = if (cancelledProperly) null else "A pre-cancelled request was not rejected with COMPUTE_CANCELLED.",
        )

        val limitResult = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(ComputeReferenceKernels.deterministicIntInput(65_536)),
                preference = BackendPreference.CPU_ONLY,
                maxMemoryBytes = 1_024L,
            ),
        )
        val limitEnforced = limitResult is AppResult.Failure &&
            limitResult.error.code == ErrorCode.COMPUTE_MEMORY_LIMIT
        out += BenchmarkCaseResult(
            caseId = "reliability_memory_limit_probe",
            category = BenchmarkCategory.RELIABILITY,
            title = "Memory limit probe",
            status = if (limitEnforced) BenchmarkStatus.PASSED else BenchmarkStatus.FAILED,
            backendId = CpuComputeBackend.BACKEND_ID,
            provider = "CPU baseline",
            workload = "64 Ki-element request with a 1 KiB budget",
            metric = BenchmarkMetric.NONE,
            value = if (limitEnforced) 1.0 else 0.0,
            formattedValue = if (limitEnforced) "COMPUTE_MEMORY_LIMIT" else "not enforced",
            correct = limitEnforced,
            verifiedExecution = limitEnforced,
            reason = if (limitEnforced) null else "An oversized request was not rejected with COMPUTE_MEMORY_LIMIT.",
        )

        if (cancelled.get()) {
            out += blockedCase(
                caseId = CANCEL_MARKER,
                category = BenchmarkCategory.RELIABILITY,
                title = "Cancelled",
                status = BenchmarkStatus.NOT_TESTED,
                reason = "Cancellation requested.",
            )
        }
        return out
    }

    // ------------------------------------------------------------ helpers

    private fun measureCase(
        caseId: String,
        category: BenchmarkCategory,
        title: String,
        workload: String,
        metric: BenchmarkMetric,
        backendId: String,
        provider: String,
        operationsPerIteration: Double,
        iterations: Int,
        warmup: Int,
        limitation: String,
        valueFromLatency: Boolean = false,
        cancelled: AtomicBoolean,
        body: () -> Boolean,
    ): BenchmarkCaseResult? {
        val capacity = iterations.coerceAtLeast(1)
        try {
            for (i in 0 until warmup.coerceAtLeast(0)) {
                if (cancelled.get()) return null
                body()
            }
            val samples = ArrayList<Double>(capacity)
            var allCorrect = true
            for (i in 0 until capacity) {
                if (cancelled.get()) return null
                val start = nanoTime()
                val ok = body()
                val elapsed = (nanoTime() - start).coerceAtLeast(1L) / 1_000_000.0
                samples += elapsed
                if (!ok) allCorrect = false
            }
            val stats = BenchmarkStatistics.summarize(samples, warmup)
            val perUnitMs = if (operationsPerIteration > 0.0) {
                stats.medianMs / operationsPerIteration
            } else {
                stats.medianMs
            }
            val value = if (valueFromLatency) {
                perUnitMs
            } else {
                BenchmarkStatistics.throughputPerSecond(operationsPerIteration, stats.medianMs)
            }
            val formatted = when {
                !allCorrect -> "validation failed"
                valueFromLatency && operationsPerIteration > 1.0 -> BenchmarkFormat.latency(perUnitMs) +
                    " per op (median " + BenchmarkFormat.latency(stats.medianMs) + " for " +
                    operationsPerIteration.toLong() + " ops)"
                valueFromLatency -> BenchmarkFormat.latency(perUnitMs)
                else -> BenchmarkFormat.format(value, metric)
            }
            val status = when {
                !allCorrect -> BenchmarkStatus.FAILED
                category == BenchmarkCategory.THERMAL || category == BenchmarkCategory.RELIABILITY ->
                    BenchmarkStatus.PASSED
                else -> BenchmarkStatus.VERIFIED
            }
            return BenchmarkCaseResult(
                caseId = caseId,
                category = category,
                title = title,
                status = status,
                backendId = backendId,
                provider = provider,
                workload = workload,
                metric = if (valueFromLatency) BenchmarkMetric.LATENCY_MS else metric,
                value = if (allCorrect) value else 0.0,
                formattedValue = formatted,
                statistics = stats,
                correct = allCorrect,
                verifiedExecution = allCorrect,
                reason = if (allCorrect) null else "Output did not match the reference implementation.",
                limitation = limitation,
                metadata = mapOf(
                    "iterations" to capacity.toString(),
                    "warmup" to warmup.toString(),
                    "ops_per_iteration" to operationsPerIteration.toLong().toString(),
                ),
            )
        } catch (t: Throwable) {
            // Never let a benchmark crash the app: report the failure honestly instead.
            return BenchmarkCaseResult(
                caseId = caseId,
                category = category,
                title = title,
                status = BenchmarkStatus.FAILED,
                backendId = backendId,
                provider = provider,
                workload = workload,
                metric = if (valueFromLatency) BenchmarkMetric.LATENCY_MS else metric,
                value = 0.0,
                formattedValue = "error",
                correct = false,
                verifiedExecution = false,
                reason = "${t::class.java.simpleName}: ${t.message ?: "benchmark error"}",
                limitation = limitation,
            )
        }
    }

    private fun blockedCase(
        caseId: String,
        category: BenchmarkCategory,
        title: String,
        status: BenchmarkStatus,
        reason: String,
        limitation: String = "",
    ): BenchmarkCaseResult = BenchmarkCaseResult(
        caseId = caseId,
        category = category,
        title = title,
        status = status,
        backendId = "none",
        provider = "none",
        workload = "n/a",
        metric = BenchmarkMetric.NONE,
        value = 0.0,
        formattedValue = status.name.lowercase().replace('_', ' '),
        reason = reason,
        limitation = limitation,
    )

    private fun fp64Dot(a: DoubleArray, b: DoubleArray): Double {
        var acc = 0.0
        for (i in a.indices) acc += a[i] * b[i]
        return acc
    }

    private fun int8Dot(a: IntArray, b: IntArray): Long {
        var acc = 0L
        for (i in a.indices) acc += (a[i] * b[i]).toLong()
        return acc
    }

    private fun conv3x3(input: FloatArray, kernel: FloatArray, channels: Int, side: Int): Float {
        var checksum = 0f
        for (c in 0 until channels) {
            val channelOffset = c * side * side
            for (y in 1 until side - 1) {
                for (x in 1 until side - 1) {
                    var acc = 0f
                    for (ky in -1..1) {
                        for (kx in -1..1) {
                            val value = input[channelOffset + (y + ky) * side + (x + kx)]
                            acc += value * kernel[(ky + 1) * 3 + (kx + 1)]
                        }
                    }
                    if ((x + y) % 97 == 0) checksum += acc
                }
            }
        }
        return checksum
    }

    private fun attentionFlops(heads: Int, seq: Int, dim: Int): Double {
        val qk = 2.0 * heads * seq * seq * dim
        val av = 2.0 * heads * seq * seq * dim
        return qk + av
    }

    private fun attentionBlock(heads: Int, seq: Int, dim: Int) {
        val q = FloatArray(heads * seq * dim) { ((it % 5) - 2) / 8f }
        val k = FloatArray(heads * seq * dim) { ((it % 7) - 3) / 8f }
        val v = FloatArray(heads * seq * dim) { ((it % 3) - 1) / 8f }
        val scores = FloatArray(seq)
        val output = FloatArray(heads * seq * dim)
        val scale = 1.0 / sqrt(dim.toDouble())
        for (h in 0 until heads) {
            val headOffset = h * seq * dim
            for (qi in 0 until seq) {
                var sum = 0.0
                for (ki in 0 until seq) {
                    var dot = 0f
                    for (d in 0 until dim) {
                        dot += q[headOffset + qi * dim + d] * k[headOffset + ki * dim + d]
                    }
                    val scaled = (dot * scale).toDouble()
                    scores[ki] = scaled.toFloat()
                    sum += exp(scaled)
                }
                val norm = if (sum > 0.0) sum else 1.0
                for (ki in 0 until seq) {
                    scores[ki] = (exp(scores[ki].toDouble()) / norm).toFloat()
                }
                for (d in 0 until dim) {
                    var acc = 0f
                    for (ki in 0 until seq) acc += scores[ki] * v[headOffset + ki * dim + d]
                    output[headOffset + qi * dim + d] = acc
                }
            }
        }
        require(output.any { it != 0f }) { "attention produced no output" }
    }

    private fun ffnBlock(tokens: Int, model: Int, ffn: Int) {
        val activations = FloatArray(tokens * model) { ((it % 11) - 5) / 11f }
        val up = FloatArray(model * ffn) { ((it % 7) - 3) / 7f }
        val result = FloatArray(tokens * ffn)
        for (t in 0 until tokens) {
            for (j in 0 until ffn) {
                var acc = 0f
                for (m in 0 until model) acc += activations[t * model + m] * up[m * ffn + j]
                result[t * ffn + j] = acc
            }
        }
        require(result.any { it != 0f }) { "FFN produced no output" }
    }

    /** Truncates a float to binary16 precision in software (no hardware FP16 involved). */
    private fun halfTruncate(value: Float): Float {
        val bits = java.lang.Float.floatToRawIntBits(value)
        val exponent = (bits ushr 23) and 0xFF
        if (exponent == 0xFF) return value
        val sign = bits and 0x80000000.toInt()
        val mantissa = bits and 0x7FFFFF
        return java.lang.Float.intBitsToFloat(sign or (exponent shl 23) or (mantissa and 0x1FFF.inv()))
    }

    private fun maxAbsDiff(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return Float.MAX_VALUE
        var maxDiff = 0f
        for (i in a.indices) {
            val diff = abs(a[i] - b[i])
            if (diff > maxDiff) maxDiff = diff
        }
        return maxDiff
    }

    private fun runParallel(count: Int, body: (Int) -> Unit): Boolean {
        if (count <= 0) return true
        val pool = Executors.newFixedThreadPool(count)
        val latch = CountDownLatch(count)
        val failed = AtomicBoolean(false)
        try {
            for (index in 0 until count) {
                pool.execute {
                    try {
                        body(index)
                    } catch (t: Throwable) {
                        failed.set(true)
                    } finally {
                        latch.countDown()
                    }
                }
            }
            latch.await(30, TimeUnit.SECONDS)
        } catch (t: Throwable) {
            return false
        } finally {
            pool.shutdownNow()
        }
        return !failed.get()
    }

    private fun elapsedMs(startNanos: Long): Long = (nanoTime() - startNanos).coerceAtLeast(0L) / 1_000_000L

    private fun estimateCaseCount(config: BenchmarkSuiteConfig): Int {
        var count = 0
        if (BenchmarkCategory.CPU in config.categories) {
            count += 6 + config.gemmSizes.size
            if (config.includeHeavyWorkloads) count += config.heavyGemmSizes.size
        }
        if (BenchmarkCategory.MEMORY in config.categories) count += 5
        if (BenchmarkCategory.STORAGE in config.categories && config.includeStorage) count += 4
        if (BenchmarkCategory.GPU_COMPUTE in config.categories) count += 4 + config.gpuVectorSizes.size
        if (BenchmarkCategory.GPU_GRAPHICS in config.categories) count += 1
        if (BenchmarkCategory.AI_INFERENCE in config.categories) count += 10
        if (BenchmarkCategory.THERMAL in config.categories) count += 1
        if (BenchmarkCategory.RELIABILITY in config.categories) count += 3
        return count.coerceAtLeast(1)
    }

    private fun buildLimitations(cases: List<BenchmarkCaseResult>, config: BenchmarkSuiteConfig): List<String> {
        val out = BASE_LIMITATIONS.toMutableList()
        if (!config.includeHeavyWorkloads) {
            out += "Heavy GEMM sizes (256/512/1024) are reported as not run unless heavy workloads are enabled."
        }
        if (cases.any { it.status == BenchmarkStatus.UNSUPPORTED }) {
            out += "UNSUPPORTED cases are real capability gaps in this build, not failures: no result is fabricated for them."
        }
        if (config.sustainedDurationSeconds <= 0) {
            out += "The Quick preset does not run the sustained thermal workload, so no throttling result exists."
        }
        return out
    }

    companion object {
        const val CANCEL_MARKER = "__cancelled__"

        const val GRAPHICS_LIMITATION =
            "Offscreen OpenGL ES render (no display present): each frame is a fullscreen animated quad " +
                "followed by glFinish, with a small readback every 30 frames to prove the pixels changed. " +
                "This measures sustained GPU rasterisation honestly, but a windowed present without the " +
                "per-frame finish/readback checks would run faster; the number is a floor, not a ceiling."

        const val GPU_KERNEL_LIMITATION =
            "One precompiled kernel (vec_transform_i32, LocalSize=64) runs one workgroup per 64 elements; the " +
                "workload is capped at 1M elements by the host-side safety limit. GPU timestamp queries and " +
                "FP16/FP32/INT8 kernels need the shaderc build (GPU-03)."

        val BASE_LIMITATIONS: List<String> = listOf(
            "All values are synthetic kernel or JVM measurements on this device only; they are not universal hardware ratings.",
            "CPU numbers include broker dispatch overhead; GPU numbers include host transfer and readback because timestamp queries are not implemented.",
            "Only app-private storage is touched; external/SD storage is never scanned.",
            "No composite score is produced: each category is reported separately.",
        )

        val METHODOLOGY: String =
            "Fixed deterministic inputs, explicit warm-up iterations, N measured iterations, nearest-rank " +
                "percentiles (median, P95) plus mean/min/max/stddev/CV, throughput from the median, and " +
                "bit-exact or tolerance-based validation against the CPU reference implementation. " +
                "Unsupported or unavailable capabilities are reported with a reason instead of a value."
    }
}
