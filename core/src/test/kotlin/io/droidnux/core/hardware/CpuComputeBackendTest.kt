package io.droidnux.core.hardware

import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuComputeBackendTest {

    @Test
    fun deterministicKernels_matchExactReferenceAndAdvanceEvidence() {
        val backend = CpuComputeBackend(availableCores = 8)
        assertTrue(backend.initialize() is io.droidnux.core.model.AppResult.Success)

        val vecIn = intArrayOf(0, 1, 7, 0x55555555)
        val vecRes = backend.execute(ComputeExecutionRequest(ComputeWorkload.VecTransformI32(vecIn)))
        assertTrue(vecRes is io.droidnux.core.model.AppResult.Success)
        val out = (vecRes as io.droidnux.core.model.AppResult.Success).value
        assertEquals(EvidenceTier.CORRECT_EXECUTION, out.evidenceTier)
        assertArrayEquals(
            intArrayOf(7, 10, 28, ((0x55555555u * 3u) + 7u).toInt()),
            (out.output as ComputeOutput.IntVector).data,
        )

        val dotRes = backend.execute(
            ComputeExecutionRequest(
                ComputeWorkload.VecDotF32(floatArrayOf(1f, 2f, 3f), floatArrayOf(4f, 5f, 6f)),
            ),
        )
        assertEquals(
            32f,
            ((dotRes as io.droidnux.core.model.AppResult.Success).value.output as ComputeOutput.FloatScalar).value,
            1e-5f,
        )

        val gemmRes = backend.execute(
            ComputeExecutionRequest(
                ComputeWorkload.GemmF32(
                    m = 2,
                    n = 2,
                    k = 3,
                    a = floatArrayOf(1f, 2f, 3f, 4f, 5f, 6f),
                    b = floatArrayOf(7f, 8f, 9f, 10f, 11f, 12f),
                ),
            ),
        )
        val mat = ((gemmRes as io.droidnux.core.model.AppResult.Success).value.output as ComputeOutput.FloatMatrix)
        assertArrayEquals(floatArrayOf(58f, 64f, 139f, 154f), mat.data, 1e-4f)
        backend.teardown()
    }

    @Test
    fun memoryLimitAndCancellation_failExplicitlyWithoutCrash() {
        val backend = CpuComputeBackend(availableCores = 4)
        val oversized = ComputeExecutionRequest(
            workload = ComputeWorkload.VecTransformI32(IntArray(64)),
            maxMemoryBytes = 16L,
        )
        val memFail = backend.execute(oversized)
        assertTrue(memFail is io.droidnux.core.model.AppResult.Failure)
        assertEquals(
            io.droidnux.core.model.ErrorCode.COMPUTE_MEMORY_LIMIT,
            (memFail as io.droidnux.core.model.AppResult.Failure).error.code,
        )

        val cancelFlag = AtomicBoolean(true)
        val cancelFail = backend.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(IntArray(32)),
                cancelled = cancelFlag,
            ),
        )
        assertTrue(cancelFail is io.droidnux.core.model.AppResult.Failure)
        assertEquals(
            io.droidnux.core.model.ErrorCode.COMPUTE_CANCELLED,
            (cancelFail as io.droidnux.core.model.AppResult.Failure).error.code,
        )
    }

    @Test
    fun thermalLevel_capsThreadsUsed() {
        val backend = CpuComputeBackend(availableCores = 8)
        val moderate = backend.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1, 2, 3)),
                thermalLevel = ThermalPolicyLevel.MODERATE,
            ),
        ) as io.droidnux.core.model.AppResult.Success
        val severe = backend.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1, 2, 3)),
                thermalLevel = ThermalPolicyLevel.SEVERE,
            ),
        ) as io.droidnux.core.model.AppResult.Success
        assertEquals(2, moderate.value.threadsUsed)
        assertEquals(1, severe.value.threadsUsed)
    }
}
