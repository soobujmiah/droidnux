package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI-12 pre-flight estimator (E21). Numbers mirror the owner device from E20
 * (Xiaomi 25053RT47C: 11233 MB total, ~4041 MB free) and the E7-killed 1100 MiB checkpoint.
 */
class ModelCompatibilityTest {

    private fun estimate(
        category: GgufModelCategory? = GgufModelCategory.LLM,
        loadable: Boolean = true,
        mib: Long,
        totalRamMb: Long = 11_233L,
        availableRamMb: Long = 4_041L,
        gpuBundled: Boolean = true,
    ) = ModelCompatibilityEstimator.estimate(
        category = category,
        isLlamaLoadable = loadable,
        fileBytes = mib * 1024L * 1024L,
        totalRamMb = totalRamMb,
        availableRamMb = availableRamMb,
        gpuBundled = gpuBundled,
    )

    @Test
    fun fittingQ40IsGpuRecommended() {
        // qwen2.5-0.5b-q4_0 (428,730,208 B ≈ 409 MiB): gate ≈ 1688 MB <= 4041 MB free.
        val report = ModelCompatibilityEstimator.estimate(
            category = GgufModelCategory.LLM,
            isLlamaLoadable = true,
            fileBytes = 428_730_208L,
            totalRamMb = 11_233L,
            availableRamMb = 4_041L,
            gpuBundled = true,
        )
        assertEquals(CompatibilityVerdict.GPU_RECOMMENDED, report.verdict)
        assertEquals("GPU", report.recommendedBackend)
        assertTrue(report.reasons.contains(CompatibilityReason.GPU_GATE_OK))
        assertEquals(GpuOffloadPolicy.requiredFreeRamMb(408L), report.gpuRequiredFreeRamMb)
    }

    @Test
    fun onePointFiveBNowPassesTheGate() {
        // Eighteen-era blocker: 1011 MiB needed 4072 MB under the old 3x+1024 gate. Under
        // 2.0x+768 it needs ~2790 MB, which fits the E20 free-RAM snapshot.
        val report = estimate(mib = 1011L)
        assertEquals(CompatibilityVerdict.GPU_RECOMMENDED, report.verdict)
        assertEquals("GPU", report.recommendedBackend)
    }

    @Test
    fun overTheSizeCapStaysCpuOnly() {
        // E25: cap is 2048 MiB (the E7-killed 1100 MiB class passes it now and is guarded by
        // the RAM gate + load probe instead); >= 2048 MiB stays size-blocked for GPU.
        val report = estimate(mib = 2100L)
        assertEquals(CompatibilityVerdict.CPU_ONLY, report.verdict)
        assertEquals("CPU", report.recommendedBackend)
        assertTrue(report.reasons.contains(CompatibilityReason.GPU_SIZE_OVER_CAP))
    }

    @Test
    fun lowHeadroomKeepsCpuButLoadable() {
        // 900 MiB fits the cap and loads on CPU (est 1554 MB), but the GPU gate (2568 MB)
        // exceeds the 2000 MB free snapshot.
        val report = estimate(mib = 900L, availableRamMb = 2_000L)
        assertEquals(CompatibilityVerdict.CPU_ONLY, report.verdict)
        assertTrue(report.reasons.contains(CompatibilityReason.GPU_RAM_HEADROOM_LOW))
        assertEquals(900L * 13L / 10L + 384L, report.estimatedCpuRamMb)
    }

    @Test
    fun hugeFileIsTooLargeForDeviceRam() {
        // ~9 GiB file: est. footprint 12084 MB > 90% of the 11233 MB device.
        val report = estimate(mib = 9000L)
        assertEquals(CompatibilityVerdict.TOO_LARGE_FOR_RAM, report.verdict)
        assertEquals("NONE", report.recommendedBackend)
        assertTrue(report.reasons.contains(CompatibilityReason.ESTIMATED_RAM_OVER_FREE))
    }

    @Test
    fun cpuOnlyBuildReportsNotBundled() {
        val report = estimate(mib = 409L, gpuBundled = false)
        assertEquals(CompatibilityVerdict.CPU_ONLY, report.verdict)
        assertTrue(report.reasons.contains(CompatibilityReason.GPU_NOT_BUNDLED))
    }

    @Test
    fun unknownSizeCannotRecommendGpu() {
        val report = ModelCompatibilityEstimator.estimate(
            category = GgufModelCategory.LLM,
            isLlamaLoadable = true,
            fileBytes = null,
            totalRamMb = 11_233L,
            availableRamMb = 4_041L,
            gpuBundled = true,
        )
        assertEquals(CompatibilityVerdict.CPU_ONLY, report.verdict)
        assertTrue(report.reasons.contains(CompatibilityReason.SIZE_UNKNOWN))
        assertNull(report.estimatedCpuRamMb)
        assertNull(report.gpuRequiredFreeRamMb)
    }

    @Test
    fun nonLlmCategoriesAreRuntimePlanned() {
        val embedding = estimate(category = GgufModelCategory.EMBEDDING, loadable = false, mib = 300L)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, embedding.verdict)
        assertEquals("PLANNED", embedding.recommendedBackend)
        assertTrue(embedding.reasons.contains(CompatibilityReason.EMBEDDING_RUNTIME))

        val projector = estimate(category = GgufModelCategory.VLM_MMPROJ, loadable = false, mib = 600L)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, projector.verdict)
        assertTrue(projector.reasons.contains(CompatibilityReason.VISION_PROJECTOR_RUNTIME))

        val diffusion = estimate(category = GgufModelCategory.DIFFUSION_SD, loadable = false, mib = 4000L)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, diffusion.verdict)
        assertTrue(diffusion.reasons.contains(CompatibilityReason.DIFFUSION_RUNTIME))
    }

    @Test
    fun unknownCategoryStillEstimatesAsLlmWithReason() {
        val report = estimate(category = GgufModelCategory.UNKNOWN, mib = 409L)
        assertEquals(CompatibilityVerdict.GPU_RECOMMENDED, report.verdict)
        assertTrue(report.reasons.contains(CompatibilityReason.CATEGORY_UNKNOWN))
    }

    @Test
    fun storeEntriesMapToTheRightVerdicts() {
        fun forId(id: String, bundled: Boolean = true) = ModelCompatibilityEstimator.forStoreEntry(
            entry = ModelStoreCatalog.entries.single { it.id == id },
            totalRamMb = 11_233L,
            availableRamMb = 4_041L,
            gpuBundled = bundled,
        )

        assertEquals(CompatibilityVerdict.GPU_RECOMMENDED, forId("qwen25-05b-q4km").verdict)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, forId("nomic-embed-v15-q8").verdict)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, forId("qwen2vl-2b-mmproj").verdict)
        assertEquals(CompatibilityVerdict.RUNTIME_PLANNED, forId("minilm-l6-v2-onnx-int8").verdict)
        // 7B-class file: over the GPU size cap, comfortably loadable on CPU.
        val big = forId("mistral7b-v03-q4km")
        assertEquals(CompatibilityVerdict.CPU_ONLY, big.verdict)
        assertTrue(big.reasons.contains(CompatibilityReason.GPU_SIZE_OVER_CAP))
        // Same small LLM on a CPU-only artifact must not promise GPU.
        assertEquals(CompatibilityVerdict.CPU_ONLY, forId("qwen25-05b-q4km", bundled = false).verdict)
    }
}
