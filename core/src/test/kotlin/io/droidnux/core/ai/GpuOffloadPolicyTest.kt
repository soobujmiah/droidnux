package io.droidnux.core.ai

import io.droidnux.core.model.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GPU-04: the layer-count decision is the only place where "offload to GPU" becomes an integer
 * handed to llama.cpp. It must be impossible to reach `n_gpu_layers > 0` without an explicit user
 * opt-in, a bundled backend, a runtime device and an unlatched crash guard.
 */
class GpuOffloadPolicyTest {

    private fun allowed(
        userOptIn: Boolean = true,
        guardAllowed: Boolean = true,
        runtimeSupportsGpuOffload: Boolean = true,
        modelParamsMillions: Long = 630L,
    ) = GpuOffloadPolicy.plan(
        userOptIn = userOptIn,
        guardAllowed = guardAllowed,
        runtimeSupportsGpuOffload = runtimeSupportsGpuOffload,
        modelParamsMillions = modelParamsMillions,
    )

    @Test
    fun `full offload only when every gate is open`() {
        val plan = allowed()
        assertTrue(plan.offloads)
        assertEquals(GpuOffloadPolicy.FULL_OFFLOAD_LAYERS, plan.gpuLayers)
        assertTrue(plan.reason.contains("630M"))
    }

    @Test
    fun `cpu only build never offloads`() {
        val plan = allowed(runtimeSupportsGpuOffload = false)
        assertFalse(plan.offloads)
        assertEquals(0, plan.gpuLayers)
        assertTrue(plan.reason.contains("no ggml-vulkan backend"))
    }

    @Test
    fun `user opt-in is mandatory`() {
        val plan = allowed(userOptIn = false)
        assertFalse(plan.offloads)
        assertTrue(plan.reason.contains("off by user setting"))
    }

    @Test
    fun `tripped crash latch blocks offload even when the user opted in`() {
        val plan = allowed(guardAllowed = false)
        assertFalse(plan.offloads)
        assertTrue(plan.reason.contains("GpuOffloadGuard"))
    }

    @Test
    fun `model larger than the offload budget stays on cpu`() {
        val plan = allowed(modelParamsMillions = GpuOffloadPolicy.MAX_OFFLOAD_PARAMS_MILLIONS + 1)
        assertFalse(plan.offloads)
        assertTrue(plan.reason.contains("exceeds"))
    }

    @Test
    fun `unknown model size still offloads`() {
        val plan = allowed(modelParamsMillions = 0L)
        assertTrue(plan.offloads)
        assertTrue(plan.reason.contains("unknown size"))
    }

    @Test
    fun `policy is exhaustive over the guard states`() {
        val store = InMemoryGpuLatchStore()
        val guard = GpuOffloadGuard(store = store, clockMillis = { 1_000L })
        val decision = guard.evaluate(
            userOptIn = true,
            backendBundled = true,
            runtimeSupportsGpuOffload = true,
        )
        assertEquals(GpuGuardState.ALLOWED, decision.state)
        assertTrue(
            GpuOffloadPolicy.plan(
                userOptIn = true,
                guardAllowed = decision.allowed,
                runtimeSupportsGpuOffload = true,
                modelParamsMillions = 630L,
            ).offloads,
        )
    }

    @Test
    fun `E5 device success is still allowed - 0_5b model with 4191 MB free offloads`() {
        // qwen2.5-0.5b-q4_0 (403 MiB) loaded on Vulkan and stayed alive: 3 x 403 + 1024 = 2233 MB.
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 817L,
            modelSizeMb = 403L,
            availableRamMb = 4_191L,
        )
        assertTrue(plan.offloads)
        assertEquals(GpuOffloadPolicy.FULL_OFFLOAD_LAYERS, plan.gpuLayers)
    }

    @Test
    fun `E7 1_5b shape is planned onto GPU under the E24 gates`() {
        // E24 revision: E23 (pin 6530e17a) produced coherent GPU output on the reference device
        // for the sub-1 GiB class, and the owner directed that the 1.5B class must attempt the
        // GPU. The E7 1100 MiB shape now passes the raised 2048 MiB cap and the 2.0x+768 RAM
        // gate (2968 MB required vs 3938 MB free). The 48-token probe + crash latch — not the
        // plan — are the guards that stop a bad session; >= 2048 MiB still stays on CPU.
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 2_131L,
            modelSizeMb = 1_100L,
            availableRamMb = 3_938L,
        )
        assertTrue(plan.offloads)
        assertEquals(GpuOffloadPolicy.FULL_OFFLOAD_LAYERS, plan.gpuLayers)
    }

    @Test
    fun `3b class passes the cap but the RAM gate stays binding`() {
        // E25: cap is 2048 MiB, so the 1918 MiB llama-3.2-3b-q4_k_m may attempt the GPU — but
        // only when the 2.0x+768 gate passes (4604 MB for 1918 MiB). E5 measured this exact shape dying
        // ~20 s after an offload at 4191 MB free, which this gate refuses.
        val refused = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 3_000L,
            modelSizeMb = 1_918L,
            availableRamMb = 4_500L,
        )
        assertFalse(refused.offloads)
        assertEquals(0, refused.gpuLayers)
        assertTrue(refused.reason.contains("4604 MB"))
        val allowed = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 3_000L,
            modelSizeMb = 1_918L,
            availableRamMb = 6_000L,
        )
        assertTrue(allowed.offloads)
        assertEquals(GpuOffloadPolicy.FULL_OFFLOAD_LAYERS, allowed.gpuLayers)
    }

    @Test
    fun `models at or above the 2048 MiB cap stay on CPU`() {
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 3_500L,
            modelSizeMb = 2_100L,
            availableRamMb = 6_000L,
        )
        assertFalse(plan.offloads)
        assertEquals(0, plan.gpuLayers)
        assertTrue(plan.reason.contains("2048 MB"))
    }

    @Test
    fun `ram gate refuses a sub cap model that no longer fits the revised peak`() {
        // E24: the multiplier is 2.0x + 768 MB (see GpuOffloadPolicy). A 900 MiB model needs
        // 2568 MB, so at 2500 MB free the plan stays on CPU (the RAM gate must stand alone,
        // below the unverified-size limit).
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 1_700L,
            modelSizeMb = 900L,
            availableRamMb = 2_500L,
        )
        assertFalse(plan.offloads)
        assertTrue(plan.reason.contains("2568 MB"))
        assertTrue(plan.reason.contains("2500 MB"))
    }

    @Test
    fun `E18 1_5b q4_0 passes the ram gate at the free ram the owner actually had`() {
        // E18 reference device: Qwen2.5-1.5B-Q4_0 (1011 MiB) was refused on every load with
        // "needs 4072 MB, device has 3880 MB free" under the old 3.0x gate, so GPU could never
        // become ACTIVE for it. At 2.0x + 768 = 2790 MB required it may offload at 3880 MB free.
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 1_777L,
            modelSizeMb = 1_011L,
            availableRamMb = 3_880L,
        )
        assertTrue(plan.offloads)
        assertEquals(GpuOffloadPolicy.FULL_OFFLOAD_LAYERS, plan.gpuLayers)
    }

    @Test
    fun `ram requirement scales with model size and adds fixed headroom`() {
        assertEquals(0L, GpuOffloadPolicy.requiredFreeRamMb(0L))
        assertEquals(1_574L, GpuOffloadPolicy.requiredFreeRamMb(403L))
        assertEquals(4_604L, GpuOffloadPolicy.requiredFreeRamMb(1_918L))
    }

    @Test
    fun `unknown ram never blocks offload`() {
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 817L,
            modelSizeMb = 403L,
            availableRamMb = 0L,
        )
        assertTrue(plan.offloads)
    }

    @Test
    fun `gpu offload opt in defaults to off in settings`() {
        assertFalse(AppSettings().aiGpuOffloadEnabled)
    }

    @Test
    fun `latch history records started then failed with the reason and stays readable`() {
        val store = InMemoryGpuLatchStore()
        val guard = GpuOffloadGuard(store = store, clockMillis = { 1_700_000_000_000L })
        guard.onAttemptStarted("model-load:qwen2.5-0.5b-instruct-q4_0.gguf")
        guard.onAttemptFailed("GPU output failed the LLM coherence guard")

        val history = guard.history()
        assertEquals(2, history.size)
        val (startedAt, startedEvent, startedDetail) = GpuLatchHistory.decode(history[0])
        assertEquals(1_700_000_000_000L, startedAt)
        assertEquals("ATTEMPT_STARTED", startedEvent)
        assertTrue(startedDetail.contains("qwen2.5-0.5b"))
        val (_, failedEvent, failedDetail) = GpuLatchHistory.decode(history[1])
        assertEquals("ATTEMPT_FAILED", failedEvent)
        assertTrue(failedDetail.contains("coherence guard"))
        // The latch itself is unaffected by history: the current marker still blocks offload.
        assertEquals(GpuGuardState.TRIPPED_PREVIOUS_FAILURE, guard.evaluate(true, true, true).state)
    }

    @Test
    fun `latch history keeps only the newest entries`() {
        val store = InMemoryGpuLatchStore()
        val guard = GpuOffloadGuard(store = store, clockMillis = { 0L })
        repeat(GpuOffloadGuard.MAX_HISTORY_ENTRIES + 10) { index ->
            guard.onAttemptStarted("attempt-$index")
        }
        val history = guard.history()
        assertEquals(GpuOffloadGuard.MAX_HISTORY_ENTRIES, history.size)
        assertTrue(GpuLatchHistory.decode(history.last()).third == "attempt-${GpuOffloadGuard.MAX_HISTORY_ENTRIES + 9}")
    }

    @Test
    fun `reset and healthy sessions are appended to the history`() {
        val store = InMemoryGpuLatchStore()
        val guard = GpuOffloadGuard(store = store, clockMillis = { 42L })
        guard.onAttemptStarted("model-load:x.gguf")
        guard.onSessionHealthy()
        guard.onAttemptFailed("driver validation error")
        guard.resetLatch()
        assertEquals(
            listOf("ATTEMPT_STARTED", "SESSION_HEALTHY", "ATTEMPT_FAILED", "LATCH_RESET"),
            guard.history().map { GpuLatchHistory.decode(it).second },
        )
        assertEquals(null, guard.currentMarker())
    }
}
