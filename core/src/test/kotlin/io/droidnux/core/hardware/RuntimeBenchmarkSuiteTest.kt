package io.droidnux.core.hardware

import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.Clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeBenchmarkSuiteTest {

    @Test
    fun benchmarkSuite_runsAllDeterministicWorkloadsAndChecksStabilityAndCancel() {
        val cpu = CpuComputeBackend(availableCores = 4)
        val broker = RuntimeBroker(cpu, gpuBackend = null, npuAdapter = UnbundledNpuRuntimeAdapter())
        val suite = RuntimeBenchmarkSuite(broker, clock = Clock { 1_000L })

        val buildInfo = BuildInfo(
            applicationId = "io.droidnux.app.debug",
            versionName = "0.3.0-m3-debug",
            versionCode = 4,
            buildVariant = "debug",
            sourceCommit = "testcommit",
            ciWorkflow = "test",
            ciRunId = "1",
            ciRunUrl = "",
            buildOrigin = "local",
            buildTimestamp = "2026-12-24T00:00:00Z",
            minSdk = 29,
            targetSdk = 36,
            compileSdk = "37.2",
            gradleVersion = "9.6.0",
            agpVersion = "9.5.3",
            kotlinVersion = "2.5.0",
            composeBom = "2026.11.01",
            isDebuggable = true,
        )

        val report = suite.runStandardSuite(
            buildInfo = buildInfo,
            deviceModel = "TestJVM",
            androidApi = 35,
            thermalBeforeProvider = { ThermalPolicyLevel.NONE },
            thermalAfterProvider = { ThermalPolicyLevel.NONE },
            vecSize = 256,
            dotSize = 256,
            gemmDim = 8,
            iterations = 3,
            warmup = 1,
        )

        assertEquals(3, report.workloads.size)
        assertTrue(report.workloads.all { it.correct })
        assertTrue(report.stabilityPassed)
        assertTrue(report.cancellationLatencyOk)
    }
}
