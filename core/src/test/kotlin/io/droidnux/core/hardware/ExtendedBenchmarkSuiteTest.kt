package io.droidnux.core.hardware

import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedBenchmarkSuiteTest {

    private fun newBroker(): RuntimeBroker = RuntimeBroker(
        cpuBackend = CpuComputeBackend(availableCores = 4),
        gpuBackend = null,
        npuAdapter = UnbundledNpuRuntimeAdapter(),
    )

    private fun fastConfig(
        categories: Set<BenchmarkCategory> = setOf(
            BenchmarkCategory.CPU,
            BenchmarkCategory.RELIABILITY,
        ),
        sustainedSeconds: Int = 0,
        includeStorage: Boolean = false,
    ) = BenchmarkSuiteConfig(
        categories = categories,
        iterations = 2,
        warmup = 1,
        vectorElements = 4_096,
        gpuVectorSizes = listOf(4_096),
        gemmSizes = listOf(16),
        heavyGemmSizes = emptyList(),
        includeHeavyWorkloads = false,
        sustainedDurationSeconds = sustainedSeconds,
        maxBufferBytes = 2L * 1024L * 1024L,
        storageBytes = 1L * 1024L * 1024L,
        includeStorage = includeStorage,
    )

    private fun environment() = BenchmarkEnvironment(
        capturedAtEpochMillis = 1_700_000_000_000L,
        appVersion = "0.5.2-m4-test",
        sourceCommit = "testcommit",
        deviceModel = "TestJVM",
        androidApi = 36,
        primaryAbi = "arm64-v8a",
        cpuCores = 8,
        cpuSimd = "ARM64 NEON",
        gpuRenderer = "none",
        vulkanApiVersion = "",
        vulkanDevice = "",
        llmRuntime = "llama.cpp test",
        thermalBefore = "NONE",
        thermalAfter = "NONE",
        availableRamMb = 2_048,
        totalRamMb = 8_192,
    )

    @Test
    fun cpuCasesAreVerifiedAgainstTheReference() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            availableRamMbProvider = { 4_096L },
            thermalProvider = { ThermalPolicyLevel.NONE },
        )
        val report = suite.run(config = fastConfig(), environment = { environment() })

        val intCase = report.caseById("cpu_int_single_thread_ops")
        assertNotNull(intCase)
        assertEquals(BenchmarkStatus.VERIFIED, intCase!!.status)
        assertEquals(2, intCase.statistics!!.sampleCount)
        assertEquals(1, intCase.statistics!!.warmupIterations)
        assertTrue(intCase.verifiedExecution)

        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("cpu_fp32_dot_flops")!!.status)
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("cpu_fp64_dot_flops")!!.status)
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("cpu_gemm_16_flops")!!.status)
        assertTrue(report.verifiedCount >= 5)
        assertNull(report.caseById("gpu_int_vector_4096_ops"))
    }

    @Test
    fun absentGpuAndNpuAreReportedHonestly() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(
                categories = setOf(BenchmarkCategory.GPU_COMPUTE, BenchmarkCategory.AI_INFERENCE),
            ),
            environment = { environment() },
        )
        val gpu = report.caseById("gpu_backend_absent")
        assertNotNull(gpu)
        assertEquals(BenchmarkStatus.UNAVAILABLE, gpu!!.status)
        assertNotNull(gpu.reason)
        val npu = report.caseById("ai_npu_unavailable")
        assertEquals(BenchmarkStatus.UNAVAILABLE, npu!!.status)
        assertEquals(1, report.casesOf(BenchmarkCategory.GPU_COMPUTE).size)
        assertTrue(report.limitations.isNotEmpty())
    }

    @Test
    fun aiMicroBenchmarksVerifyWithoutAModel() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("ai_int8_dot_ops")!!.status)
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("ai_conv3x3_flops")!!.status)
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("ai_attention_flops")!!.status)
        // Without a loaded model the real throughput cases must not invent numbers.
        assertEquals(BenchmarkStatus.NOT_TESTED, report.caseById("ai_llm_tokens_per_second")!!.status)
    }

    @Test
    fun llmProbeProvidesRealGenerationNumbers() {
        val probe = LlmTimingProbe {
            LlmTimingSample(
                generatedTokens = 24,
                totalMs = 1_000L,
                timeToFirstTokenMs = 250L,
                tokensPerSecond = 24.0,
            )
        }
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmProbe = probe,
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )
        val tps = report.caseById("ai_llm_tokens_per_second")!!
        assertEquals(BenchmarkStatus.PASSED, tps.status)
        assertEquals(24.0, tps.value, 1e-9)
        val ttft = report.caseById("ai_llm_ttft_ms")!!
        assertEquals(250.0, ttft.value, 1e-9)
    }

    @Test
    fun cancellationStopsTheRunAndIsRecorded() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(),
            environment = { environment() },
            cancelled = AtomicBoolean(true),
        )
        assertTrue(report.cancellationObserved)
        assertEquals("cpu", report.cancelledAtCase)
        assertNull(report.caseById("cpu_int_single_thread_ops"))
    }

    @Test
    fun hotDeviceBlocksTheWholeRun() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.SEVERE },
        )
        val report = suite.run(config = fastConfig(), environment = { environment() })
        assertEquals(1, report.cases.size)
        val gate = report.cases.first()
        assertEquals("thermal_preflight_blocked", gate.caseId)
        assertEquals(BenchmarkStatus.NOT_TESTED, gate.status)
        assertTrue(gate.reason!!.contains("SEVERE"))
    }

    @Test
    fun lowMemorySkipsMemoryBenchmarksWithAReason() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            availableRamMbProvider = { 64L },
            thermalProvider = { ThermalPolicyLevel.NONE },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.MEMORY)),
            environment = { environment() },
        )
        assertEquals(1, report.cases.size)
        assertEquals("memory_preflight_blocked", report.cases.first().caseId)
        assertEquals(BenchmarkStatus.NOT_TESTED, report.cases.first().status)
    }

    @Test
    fun storageCasesCleanUpTheirTemporaryFile() {
        val dir = Files.createTempDirectory("droidnux-bench")
        try {
            val suite = ExtendedBenchmarkSuite(
                broker = newBroker(),
                thermalProvider = { ThermalPolicyLevel.NONE },
                workspaceDirProvider = { dir },
            )
            val report = suite.run(
                config = fastConfig(categories = setOf(BenchmarkCategory.STORAGE), includeStorage = true),
                environment = { environment() },
            )
            assertEquals(
                BenchmarkStatus.VERIFIED,
                report.caseById("storage_sequential_write_bandwidth")!!.status,
            )
            assertEquals(BenchmarkStatus.PASSED, report.caseById("storage_cleanup")!!.status)
            val leftovers = dir.toFile().listFiles()?.filter { it.name.startsWith("bench_storage_") } ?: emptyList()
            assertTrue(leftovers.isEmpty())
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun storageWithoutADirectoryIsUnavailable() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            workspaceDirProvider = { null },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.STORAGE), includeStorage = true),
            environment = { environment() },
        )
        assertEquals(BenchmarkStatus.UNAVAILABLE, report.cases.first().status)
    }

    @Test
    fun quickPresetSkipsSustainedThermalWorkload() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.THERMAL), sustainedSeconds = 0),
            environment = { environment() },
        )
        val thermal = report.caseById("thermal_sustained_burst_ratio")!!
        assertEquals(BenchmarkStatus.NOT_TESTED, thermal.status)
        assertTrue(report.limitations.any { it.contains("sustained") })
    }

    @Test
    fun heavyGemmSizesStayOutUnlessEnabled() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(config = fastConfig(), environment = { environment() })
        assertFalse(report.cases.any { it.caseId.contains("cpu_gemm_256") })
    }

    @Test
    fun progressStaysBoundedAndMonotonic() {
        val progress = mutableListOf<BenchmarkProgress>()
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(),
            environment = { environment() },
            onProgress = { progress += it },
        )
        assertEquals(report.cases.size, progress.size)
        assertTrue(progress.all { it.fraction in 0f..1f })
        val completed = progress.map { it.completed }
        assertEquals(completed.sorted(), completed)
        assertEquals(report.cases.size, completed.last())
    }

    @Test
    fun reliabilityProbesPass() {
        val suite = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.RELIABILITY)),
            environment = { environment() },
        )
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("reliability_reference_determinism")!!.status)
        assertEquals(BenchmarkStatus.PASSED, report.caseById("reliability_cancellation_probe")!!.status)
        assertEquals(BenchmarkStatus.PASSED, report.caseById("reliability_memory_limit_probe")!!.status)
    }

    @Test
    fun unsupportedCaregoryStillProducesASummary() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            graphicsProbe = { "Adreno 825" },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.GPU_GRAPHICS)),
            environment = { environment() },
        )
        assertEquals(1, report.cases.size)
        assertEquals(BenchmarkStatus.NOT_TESTED, report.cases.first().status)
        assertTrue(report.cases.first().reason!!.contains("Adreno 825"))
        assertEquals(1, report.categories.size)
    }
}
