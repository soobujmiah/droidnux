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
    fun `gpu offload opt in defaults to off in settings`() {
        assertFalse(AppSettings().aiGpuOffloadEnabled)
    }
}
