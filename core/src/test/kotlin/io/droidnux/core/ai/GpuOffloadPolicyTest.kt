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
    fun `E7 1_5b model is refused because it is at or above the unverified offload limit`() {
        // Reference device 25053RT47C, 0.5.7-m4 (2026-12-25 16:14): qwen2.5-1.5b-q4_k_m (1100 MiB)
        // passed the old `2 x size + 1024` gate (3155 MB required, 3938 MB free) and the process was
        // killed 9 s after the load. 3 x 1100 + 1024 = 4324 MB > 3938 MB free, and the model is also
        // above MAX_UNVERIFIED_OFFLOAD_MODEL_MB, so it can never be planned onto the GPU again.
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 2_131L,
            modelSizeMb = 1_100L,
            availableRamMb = 3_938L,
        )
        assertFalse(plan.offloads)
        assertEquals(0, plan.gpuLayers)
        assertTrue(plan.reason.contains("1 GiB") || plan.reason.contains("1024 MB"))
    }

    @Test
    fun `ram gate refuses a sub 1 GiB model that no longer fits the revised peak`() {
        // E19: the multiplier is 2.25x + 768 MB (see GpuOffloadPolicy). A 900 MiB model needs
        // 2793 MB, so at 2700 MB free the plan stays on CPU (the RAM gate must stand alone,
        // below the unverified-size limit).
        val plan = GpuOffloadPolicy.plan(
            userOptIn = true,
            guardAllowed = true,
            runtimeSupportsGpuOffload = true,
            modelParamsMillions = 1_700L,
            modelSizeMb = 900L,
            availableRamMb = 2_700L,
        )
        assertFalse(plan.offloads)
        assertTrue(plan.reason.contains("2793 MB"))
        assertTrue(plan.reason.contains("2700 MB"))
    }

    @Test
    fun `E18 1_5b q4_0 passes the ram gate at the free ram the owner actually had`() {
        // E18 reference device: Qwen2.5-1.5B-Q4_0 (1011 MiB) was refused on every load with
        // "needs 4072 MB, device has 3880 MB free" under the old 3.0x gate, so GPU could never
        // become ACTIVE for it. At 2.25x + 768 = 3043 MB required it may offload at 3880 MB free.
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
        assertEquals(1_674L, GpuOffloadPolicy.requiredFreeRamMb(403L))
        assertEquals(5_083L, GpuOffloadPolicy.requiredFreeRamMb(1_918L))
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
