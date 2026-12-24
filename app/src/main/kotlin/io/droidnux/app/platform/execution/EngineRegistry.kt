package io.droidnux.app.platform.execution

import io.droidnux.core.execution.EngineAvailability
import io.droidnux.core.execution.EngineTier
import io.droidnux.core.execution.ExecutionEngine
import io.droidnux.core.execution.ExecutionEngineDescriptor
import io.droidnux.core.execution.IsolationLevel
import io.droidnux.core.execution.ProcessSpec
import io.droidnux.core.execution.RunningProcessHandle
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity

/**
 * Honest non-vendored descriptors for the M2.4 ADR-0002 comparative spike candidates.
 * Neither engine is bundled, downloaded, or required in M2.
 */
class UnbundledSpikeEngine(
    override val descriptor: ExecutionEngineDescriptor,
) : ExecutionEngine {
    override suspend fun probeAvailability(): ExecutionEngineDescriptor = descriptor
    override suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle> = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.CAPABILITY_NOT_IMPLEMENTED,
            message = "${descriptor.displayName} is not bundled in M2 (${descriptor.availability}). See docs/research/M2_ZPROOT_VS_PROOT_SPIKE_REPORT.md.",
            severity = ErrorSeverity.INFO,
            subsystem = "engine-registry",
        ),
    )
}

object SpikeEngineDescriptors {
    const val ZPROOT_ID = "l1-zproot-spike"
    const val PROOT_ID = "l1-proot-reference"

    val zproot = ExecutionEngineDescriptor(
        id = ZPROOT_ID,
        displayName = "zproot (Zig ptrace tracer)",
        tier = EngineTier.L1_PTRACE_COMPAT,
        isolationLevel = IsolationLevel.PTRACE_USERSPACE_MEDIATED,
        availability = EngineAvailability.PENDING_DEVICE_SPIKE,
        license = "MIT",
        sourceRef = "https://github.com/zproot/zproot",
        pinnedCommit = "12de5d196953",
        detail = "Clean-room Zig ptrace tracer candidate (2026-12-22). Not bundled; M9/M10 Alpine & PT_INTERP await device spike on Xiaomi 25053RT47C.",
        limitations = "Ptrace tracing is NOT a security boundary stronger than the Android app sandbox. Not yet production-ready per upstream README.",
    )

    val prootReference = ExecutionEngineDescriptor(
        id = PROOT_ID,
        displayName = "PRoot v5.5.0 (Reference)",
        tier = EngineTier.L1_PTRACE_COMPAT,
        isolationLevel = IsolationLevel.PTRACE_USERSPACE_MEDIATED,
        availability = EngineAvailability.REFERENCE_ONLY_LICENCE_GATED,
        license = "GPL-2.0",
        sourceRef = "https://github.com/proot-me/proot",
        pinnedCommit = "25dc6a313489",
        detail = "Mature upstream C ptrace tracer (2026-10-02, v5.5.0). Reference comparison only; GPL-2.0 copyleft requires separate distribution review before bundling.",
        limitations = "Higher ptrace overhead, W^X/seccomp edge cases on Android 16, GPL-2.0 obligations if distributed statically/linked.",
    )
}
