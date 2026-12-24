package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NpuRuntimeAdapterTest {

    @Test
    fun unbundledAdapter_reportsUnavailableEvenWhenVendorHintsExist() {
        val adapter = UnbundledNpuRuntimeAdapter()
        val discovery = NpuDiscoveryInfo(
            hardwareHintDetected = true,
            hardwareHintDetail = "Read-only hint observed",
            vendorLibraryPathsFound = listOf("/vendor/lib64/libcdsprpc.so"),
            reason = "unbundled",
        )
        val report = adapter.availabilityReport(discovery)
        assertEquals(NpuAvailabilityStatus.UNAVAILABLE, report.status)
        assertEquals(NpuProviderKind.NONE_UNBUNDLED, report.providerKind)
        assertTrue(report.hardwareHintDetected)
        assertFalse(report.appAccessVerified)
        assertTrue(report.nnapiDefaultExcluded)

        val desc = adapter.descriptor()
        assertFalse(desc.available)
        assertEquals(EvidenceTier.NONE, desc.evidenceTier)
        assertTrue(desc.supportedOperations.isEmpty())

        val init = adapter.initialize()
        assertTrue(init is AppResult.Failure)
        assertEquals(ErrorCode.COMPUTE_BACKEND_UNAVAILABLE, (init as AppResult.Failure).error.code)

        val exec = adapter.execute(ComputeExecutionRequest(ComputeWorkload.VecTransformI32(intArrayOf(1, 2))))
        assertTrue(exec is AppResult.Failure)
        assertEquals(ErrorCode.COMPUTE_BACKEND_UNAVAILABLE, (exec as AppResult.Failure).error.code)
        adapter.teardown()
    }
}
