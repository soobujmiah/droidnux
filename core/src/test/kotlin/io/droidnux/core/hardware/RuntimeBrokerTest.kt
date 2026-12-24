package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeBrokerTest {

    private class FakeGpuBackend(
        private var available: Boolean,
        private var tier: EvidenceTier,
        private val shouldFail: Boolean = false,
    ) : ComputeBackend {
        override fun descriptor() = BackendDescriptor(
            id = "gpu-fake",
            displayName = "Fake GPU",
            kind = BackendKind.GPU,
            supportedOperations = setOf(ComputeOperation.VEC_TRANSFORM_I32),
            available = available,
            evidenceTier = tier,
            providerLabel = "Fake Vulkan",
            detail = "fake",
            limitation = "test",
        )

        override fun initialize(): AppResult<Unit> = AppResult.Success(Unit)

        override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
            if (shouldFail) {
                return computeFailure(ErrorCode.COMPUTE_DISPATCH_FAILED, "gpu-fake", "Simulated Vulkan dispatch error")
            }
            val w = request.workload as ComputeWorkload.VecTransformI32
            tier = EvidenceTier.CORRECT_EXECUTION
            return AppResult.Success(
                ComputeExecutionResult(
                    backendId = "gpu-fake",
                    backendKind = BackendKind.GPU,
                    providerUsed = "Fake Vulkan",
                    evidenceTier = tier,
                    output = ComputeOutput.IntVector(w.input.map { ComputeReferenceKernels.vecTransformElement(it) }.toIntArray()),
                    elapsedNanos = 100L,
                    threadsUsed = 1,
                ),
            )
        }

        override fun teardown() = Unit
    }

    @Test
    fun autoMode_rejectsUnqualifiedGpuAndUnbundledNpuAndSelectsCpu() {
        val cpu = CpuComputeBackend()
        val gpu = FakeGpuBackend(available = true, tier = EvidenceTier.INITIALIZED)
        val npu = UnbundledNpuRuntimeAdapter()
        val broker = RuntimeBroker(cpu, gpu, npu)

        val res = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1, 2, 3)),
                preference = BackendPreference.AUTO,
            ),
        ) as AppResult.Success

        assertEquals(CpuComputeBackend.BACKEND_ID, res.value.backendId)
        assertNull(res.value.fallback)
        assertTrue(res.value.selection!!.rejectedCandidates.any { it.contains("npu-unbundled") })
        assertTrue(res.value.selection!!.rejectedCandidates.any { it.contains("unqualified") })
    }

    @Test
    fun preferGpu_trialsGpuThenAutoModeSelectsQualifiedGpu() {
        val cpu = CpuComputeBackend()
        val gpu = FakeGpuBackend(available = true, tier = EvidenceTier.INITIALIZED)
        val broker = RuntimeBroker(cpu, gpu, UnbundledNpuRuntimeAdapter())

        val trial = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(3, 4)),
                preference = BackendPreference.PREFER_GPU,
            ),
        ) as AppResult.Success
        assertEquals("gpu-fake", trial.value.backendId)
        assertEquals(EvidenceTier.CORRECT_EXECUTION, trial.value.evidenceTier)

        val autoNext = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(5, 6)),
                preference = BackendPreference.AUTO,
            ),
        ) as AppResult.Success
        assertEquals("gpu-fake", autoNext.value.backendId)
    }

    @Test
    fun gpuDispatchFailure_fallsBackDeterministicallyToCpuWithTrace() {
        val cpu = CpuComputeBackend()
        val gpu = FakeGpuBackend(available = true, tier = EvidenceTier.CORRECT_EXECUTION, shouldFail = true)
        val broker = RuntimeBroker(cpu, gpu, UnbundledNpuRuntimeAdapter())

        val res = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(2, 5)),
                preference = BackendPreference.AUTO,
            ),
        ) as AppResult.Success

        assertEquals(CpuComputeBackend.BACKEND_ID, res.value.backendId)
        assertNotNull(res.value.fallback)
        assertEquals("gpu-fake", res.value.fallback!!.fromBackendId)
        assertEquals(ErrorCode.COMPUTE_DISPATCH_FAILED, res.value.fallback!!.errorCode)
        assertEquals(listOf(13, 22), (res.value.output as ComputeOutput.IntVector).data.toList())
    }

    @Test
    fun severeThermalState_forcesCpuFallbackEvenWhenGpuIsQualified() {
        val cpu = CpuComputeBackend(availableCores = 8)
        val gpu = FakeGpuBackend(available = true, tier = EvidenceTier.CORRECT_EXECUTION)
        val broker = RuntimeBroker(cpu, gpu, UnbundledNpuRuntimeAdapter())

        val res = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1)),
                preference = BackendPreference.AUTO,
                thermalLevel = ThermalPolicyLevel.SEVERE,
            ),
        ) as AppResult.Success

        assertEquals(CpuComputeBackend.BACKEND_ID, res.value.backendId)
        assertEquals(1, res.value.threadsUsed)
        assertTrue(res.value.selection!!.rejectedCandidates.any { it.contains("thermal") })
    }
}
