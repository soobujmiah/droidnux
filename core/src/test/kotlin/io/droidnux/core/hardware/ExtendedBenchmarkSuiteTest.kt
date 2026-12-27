package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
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

    /** GPU double that rejects every dispatch, as an over-large workload does on the Adreno 825. */
    private class RejectingGpuBackend(private val message: String) : ComputeBackend {
        override fun descriptor() = BackendDescriptor(
            id = "gpu-fake-rejecting",
            displayName = "Fake rejecting GPU",
            kind = BackendKind.GPU,
            supportedOperations = setOf(ComputeOperation.VEC_TRANSFORM_I32),
            available = true,
            evidenceTier = EvidenceTier.CORRECT_EXECUTION,
            providerLabel = "fake",
            detail = "test double",
            limitation = "test double",
        )

        override fun initialize(): AppResult<Unit> = AppResult.Success(Unit)

        override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> =
            computeFailure(ErrorCode.COMPUTE_DISPATCH_FAILED, "gpu-fake-rejecting", message)

        override fun teardown() {}
    }

    /** GPU double that really executes the integer transform, so the happy path is covered too. */
    private class WorkingGpuBackend : ComputeBackend {
        override fun descriptor() = BackendDescriptor(
            id = "gpu-fake-working",
            displayName = "Fake working GPU",
            kind = BackendKind.GPU,
            supportedOperations = setOf(ComputeOperation.VEC_TRANSFORM_I32),
            available = true,
            evidenceTier = EvidenceTier.CORRECT_EXECUTION,
            providerLabel = "fake",
            detail = "test double",
            limitation = "test double",
        )

        override fun initialize(): AppResult<Unit> = AppResult.Success(Unit)

        override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
            val workload = request.workload as? ComputeWorkload.VecTransformI32
                ?: return computeFailure(ErrorCode.COMPUTE_DISPATCH_FAILED, "gpu-fake-working", "unsupported workload")
            val output = IntArray(workload.input.size) { ComputeReferenceKernels.vecTransformElement(workload.input[it]) }
            return AppResult.Success(
                ComputeExecutionResult(
                    backendId = "gpu-fake-working",
                    backendKind = BackendKind.GPU,
                    providerUsed = "fake",
                    evidenceTier = EvidenceTier.CORRECT_EXECUTION,
                    output = ComputeOutput.IntVector(output),
                    elapsedNanos = 1_000L,
                    threadsUsed = 1,
                ),
            )
        }

        override fun teardown() {}
    }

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
    fun gpuOffloadedLlmRowsAreLabelledVulkanNotCpu() {
        // GPU-04: the backend label must come from the native handle, never be assumed CPU.
        val probe = object : LlmTimingProbe {
            override fun sample() = LlmTimingSample(
                generatedTokens = 40,
                totalMs = 1_000L,
                timeToFirstTokenMs = 120L,
                tokensPerSecond = 40.0,
            )
        }
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmProbe = probe,
            llmBackendLabelProvider = { "GPU(vulkan,gpuLayers=99)" },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )
        val tps = report.caseById("ai_llm_tokens_per_second")!!
        assertEquals("llama.cpp-vulkan", tps.backendId)
        assertEquals("llama.cpp v1.2.0 (GPU(vulkan,gpuLayers=99))", tps.provider)
        assertEquals("llama.cpp-vulkan", report.caseById("ai_llm_ttft_ms")!!.backendId)
    }

    @Test
    fun llmRowsDefaultToTheCpuBackendId() {
        val probe = object : LlmTimingProbe {
            override fun sample() = LlmTimingSample(
                generatedTokens = 12,
                totalMs = 1_000L,
                timeToFirstTokenMs = 200L,
                tokensPerSecond = 12.0,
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
        assertEquals("llama.cpp-cpu", report.caseById("ai_llm_tokens_per_second")!!.backendId)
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

    @Test
    fun graphicsFrameWorkloadVerifiesWithFps() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            graphicsFrameProbe = GraphicsFrameProbe {
                GraphicsFrameSample(
                    renderer = "Adreno (TM) 825",
                    width = 640,
                    height = 360,
                    frameTimesMs = List(120) { 8.0 },
                    checksum = 123456L,
                    verified = true,
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.GPU_GRAPHICS)),
            environment = { environment() },
        )
        val case = report.cases.first()
        assertEquals("gpu_graphics_frame_time", case.caseId)
        assertEquals(BenchmarkStatus.VERIFIED, case.status)
        assertEquals(BenchmarkMetric.LATENCY_MS, case.metric)
        assertTrue(case.formattedValue.contains("fps"))
        assertEquals("125.00", case.metadata["fps"])
        assertEquals("120", case.metadata["frames"])
    }

    @Test
    fun graphicsFrameWorkloadFailureIsReportedHonestly() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            graphicsFrameProbe = GraphicsFrameProbe { _ ->
                GraphicsFrameSample(
                    renderer = "Adreno (TM) 825",
                    width = 640,
                    height = 360,
                    frameTimesMs = emptyList(),
                    checksum = 0L,
                    verified = false,
                    error = "shader compile failed",
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.GPU_GRAPHICS)),
            environment = { environment() },
        )
        val case = report.cases.first()
        assertEquals(BenchmarkStatus.FAILED, case.status)
        assertTrue(case.reason!!.contains("shader compile failed"))
    }

    @Test
    fun gpuRejectionIsReportedAsUnsupportedInsteadOfAFailedRow() {
        val broker = RuntimeBroker(
            cpuBackend = CpuComputeBackend(availableCores = 4),
            gpuBackend = RejectingGpuBackend("Device Vulkan compute limits insufficient for workload"),
            npuAdapter = null,
        )
        val suite = ExtendedBenchmarkSuite(broker = broker, thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.GPU_COMPUTE)),
            environment = { environment() },
        )

        val gpuInt = report.caseById("gpu_int_vector_4096_ops")!!
        assertEquals(BenchmarkStatus.UNSUPPORTED, gpuInt.status)
        assertTrue(gpuInt.reason!!.contains("limits insufficient"))
        assertEquals(0, gpuInt.statistics?.sampleCount ?: 0)
        assertEquals(0, report.failedCount)
        assertFalse(report.cases.any { it.status == BenchmarkStatus.FAILED })
        assertEquals(BenchmarkStatus.NOT_TESTED, report.caseById("gpu_supported_vector_cap")!!.status)
        assertEquals(BenchmarkStatus.UNSUPPORTED, report.caseById("gpu_dispatch_overhead_ms")!!.status)
        assertEquals(BenchmarkStatus.UNSUPPORTED, report.caseById("gpu_host_roundtrip_1mib_ms")!!.status)
    }

    @Test
    fun workingGpuProducesVerifiedNumbersAndACapRow() {
        val broker = RuntimeBroker(
            cpuBackend = CpuComputeBackend(availableCores = 4),
            gpuBackend = WorkingGpuBackend(),
            npuAdapter = null,
        )
        val suite = ExtendedBenchmarkSuite(broker = broker, thermalProvider = { ThermalPolicyLevel.NONE })
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.GPU_COMPUTE)),
            environment = { environment() },
        )

        val gpuInt = report.caseById("gpu_int_vector_4096_ops")!!
        assertEquals(BenchmarkStatus.VERIFIED, gpuInt.status)
        assertEquals("gpu-fake-working", gpuInt.backendId)
        val cap = report.caseById("gpu_supported_vector_cap")!!
        assertEquals(BenchmarkStatus.PASSED, cap.status)
        assertEquals(4_096.0, cap.value, 0.0)
        assertEquals(BenchmarkStatus.VERIFIED, report.caseById("gpu_dispatch_overhead_ms")!!.status)
        assertEquals(BenchmarkStatus.UNSUPPORTED, report.caseById("gpu_gemm_fp32_unsupported")!!.status)
    }

    @Test
    fun banglaAnswerCaseRecordsVerificationWhenTheLanguageGuardPasses() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmLanguageProbe = {
                LlmLanguageSample(
                    expectedLanguage = "BANGLA",
                    generatedTokens = 48,
                    elapsedMs = 9_000,
                    tokensPerSecond = 5.33,
                    qualityOk = true,
                    issues = emptyList(),
                    retried = false,
                    excerpt = "DroidNux ফোনে টার্মিনাল, লোকাল এআই আর বেঞ্চমার্ক চালাতে পারে।",
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )

        val case = report.caseById("ai_answer_language_bangla")!!
        assertEquals(BenchmarkStatus.VERIFIED, case.status)
        assertTrue(case.verifiedExecution)
        assertEquals("true", case.metadata["quality_ok"])
        assertEquals("BANGLA", case.metadata["expected_language"])
        assertEquals("false", case.metadata["retried"])
    }

    @Test
    fun banglaAnswerCaseFailsLoudlyWhenTheGuardRejectsTheAnswer() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmLanguageProbe = {
                LlmLanguageSample(
                    expectedLanguage = "BANGLA",
                    generatedTokens = 30,
                    elapsedMs = 6_000,
                    tokensPerSecond = 5.0,
                    qualityOk = false,
                    issues = listOf("LANGUAGE_MISMATCH"),
                    retried = true,
                    excerpt = "DroidNux is an offline workstation app.",
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )

        val case = report.caseById("ai_answer_language_bangla")!!
        assertEquals(BenchmarkStatus.FAILED, case.status)
        assertFalse(case.correct)
        assertTrue(case.reason!!.contains("LANGUAGE_MISMATCH"))
        assertEquals("true", case.metadata["retried"])
    }

    @Test
    fun banglaAnswerCaseIsNotTestedWhenNoModelIsLoaded() {
        val report = ExtendedBenchmarkSuite(broker = newBroker(), thermalProvider = { ThermalPolicyLevel.NONE })
            .run(
                config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
                environment = { environment() },
            )

        val case = report.caseById("ai_answer_language_bangla")!!
        assertEquals(BenchmarkStatus.NOT_TESTED, case.status)
        assertTrue(case.reason!!.contains("No GGUF model"))
    }

    @Test
    fun noiseOnTheGpuWithACoherentCpuReferenceIsReportedAsASuspectedBackend() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmBackendLabelProvider = { "GPU(vulkan,gpuLayers=99)" },
            llmCoherenceProbe = {
                LlmCoherenceSample(
                    backendLabel = "GPU(vulkan,gpuLayers=99)",
                    excerpt = "Kardashianbarabarachurchpreciengopreci沽 '\\'قيقओebra脖琐أجر Interviewsผม oldukları",
                    generatedTokens = 48,
                    elapsedMs = 3_000L,
                    cpuReferenceLabel = "CPU(reference)",
                    cpuReferenceExcerpt = "DroidNux runs a terminal, local AI models and benchmarks on your phone.",
                    switchedToCpu = true,
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )

        val row = report.caseById("ai_llm_backend_coherence")
        assertNotNull(row)
        assertEquals(BenchmarkStatus.FAILED, row!!.status)
        assertTrue(row.reason!!.contains("GPU numerics suspected"))
        assertEquals("true", row.metadata["switched_to_cpu"])
        assertEquals("true", row.metadata["cpu_reference_ok"])
        assertEquals("llama.cpp-vulkan", row.backendId)
    }

    @Test
    fun aWeakCheckpointIsBlamedOnTheModelNotTheBackend() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmBackendLabelProvider = { "GPU(vulkan,gpuLayers=99)" },
            llmCoherenceProbe = {
                LlmCoherenceSample(
                    backendLabel = "GPU(vulkan,gpuLayers=99)",
                    excerpt = "qw监事会منهج<<<<<<hsi",
                    generatedTokens = 24,
                    elapsedMs = 1_500L,
                    cpuReferenceLabel = "CPU(reference)",
                    cpuReferenceExcerpt = "qw监事会منهج<<<<<<hsi",
                    switchedToCpu = false,
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )

        val row = report.caseById("ai_llm_backend_coherence")!!
        assertEquals(BenchmarkStatus.FAILED, row.status)
        assertTrue(row.reason!!.contains("checkpoint is at fault"))
        assertEquals("non-word on both backends", row.formattedValue)
    }

    @Test
    fun wordLikeOutputPassesTheCoherenceCase() {
        val suite = ExtendedBenchmarkSuite(
            broker = newBroker(),
            thermalProvider = { ThermalPolicyLevel.NONE },
            llmCoherenceProbe = {
                LlmCoherenceSample(
                    backendLabel = "CPU",
                    excerpt = "DroidNux is an offline workstation with a terminal and local models.",
                    generatedTokens = 24,
                    elapsedMs = 900L,
                )
            },
        )
        val report = suite.run(
            config = fastConfig(categories = setOf(BenchmarkCategory.AI_INFERENCE)),
            environment = { environment() },
        )

        val row = report.caseById("ai_llm_backend_coherence")!!
        assertEquals(BenchmarkStatus.VERIFIED, row.status)
        assertNull(row.reason)
        assertEquals("llama.cpp-cpu", row.backendId)
    }
}
