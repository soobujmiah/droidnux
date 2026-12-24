package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ComputeOperation {
    VEC_TRANSFORM_I32,
    VEC_DOT_F32,
    GEMM_F32,
}

@Serializable
enum class BackendPreference {
    AUTO,
    CPU_ONLY,
    PREFER_GPU,
}

@Serializable
data class SelectionDecision(
    @SerialName("selected_backend_id") val selectedBackendId: String,
    @SerialName("selected_kind") val selectedKind: BackendKind,
    @SerialName("evidence_tier") val evidenceTier: EvidenceTier,
    @SerialName("reason") val reason: String,
    @SerialName("rejected_candidates") val rejectedCandidates: List<String> = emptyList(),
)

@Serializable
data class FallbackRecord(
    @SerialName("from_backend_id") val fromBackendId: String,
    @SerialName("to_backend_id") val toBackendId: String,
    @SerialName("error_code") val errorCode: ErrorCode,
    @SerialName("reason") val reason: String,
)

@Serializable
data class BackendDescriptor(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("kind") val kind: BackendKind,
    @SerialName("supported_operations") val supportedOperations: Set<ComputeOperation>,
    @SerialName("available") val available: Boolean,
    @SerialName("evidence_tier") val evidenceTier: EvidenceTier,
    @SerialName("provider_label") val providerLabel: String,
    @SerialName("detail") val detail: String,
    @SerialName("limitation") val limitation: String,
)

sealed interface ComputeWorkload {
    val operation: ComputeOperation
    val estimatedMemoryBytes: Long

    /** Bit-exact deterministic integer transform: out[i] = in[i] * 3 + 7 (wrapping 32-bit). */
    data class VecTransformI32(val input: IntArray) : ComputeWorkload {
        override val operation: ComputeOperation = ComputeOperation.VEC_TRANSFORM_I32
        override val estimatedMemoryBytes: Long get() = input.size.toLong() * 8L

        override fun equals(other: Any?): Boolean =
            this === other || (other is VecTransformI32 && input.contentEquals(other.input))

        override fun hashCode(): Int = input.contentHashCode()
    }

    /** Deterministic float32 dot product. */
    data class VecDotF32(val a: FloatArray, val b: FloatArray) : ComputeWorkload {
        init {
            require(a.size == b.size) { "VecDotF32 lengths must match (${a.size} vs ${b.size})" }
        }

        override val operation: ComputeOperation = ComputeOperation.VEC_DOT_F32
        override val estimatedMemoryBytes: Long get() = a.size.toLong() * 8L

        override fun equals(other: Any?): Boolean =
            this === other || (other is VecDotF32 && a.contentEquals(other.a) && b.contentEquals(other.b))

        override fun hashCode(): Int = 31 * a.contentHashCode() + b.contentHashCode()
    }

    /** Deterministic float32 row-major GEMM: C(m x n) = A(m x k) * B(k x n). */
    data class GemmF32(
        val m: Int,
        val n: Int,
        val k: Int,
        val a: FloatArray,
        val b: FloatArray,
    ) : ComputeWorkload {
        init {
            require(m > 0 && n > 0 && k > 0) { "GEMM dimensions must be positive" }
            require(a.size == m * k) { "Matrix A size ${a.size} != ${m * k}" }
            require(b.size == k * n) { "Matrix B size ${b.size} != ${k * n}" }
        }

        override val operation: ComputeOperation = ComputeOperation.GEMM_F32
        override val estimatedMemoryBytes: Long get() = (a.size.toLong() + b.size.toLong() + m.toLong() * n.toLong()) * 4L

        override fun equals(other: Any?): Boolean =
            this === other || (
                other is GemmF32 && m == other.m && n == other.n && k == other.k &&
                    a.contentEquals(other.a) && b.contentEquals(other.b)
                )

        override fun hashCode(): Int {
            var r = m
            r = 31 * r + n
            r = 31 * r + k
            r = 31 * r + a.contentHashCode()
            r = 31 * r + b.contentHashCode()
            return r
        }
    }
}

sealed interface ComputeOutput {
    data class IntVector(val data: IntArray) : ComputeOutput {
        override fun equals(other: Any?): Boolean =
            this === other || (other is IntVector && data.contentEquals(other.data))

        override fun hashCode(): Int = data.contentHashCode()
    }

    data class FloatScalar(val value: Float) : ComputeOutput

    data class FloatMatrix(val rows: Int, val cols: Int, val data: FloatArray) : ComputeOutput {
        override fun equals(other: Any?): Boolean =
            this === other || (other is FloatMatrix && rows == other.rows && cols == other.cols && data.contentEquals(other.data))

        override fun hashCode(): Int = 31 * (31 * rows + cols) + data.contentHashCode()
    }
}

data class ComputeExecutionRequest(
    val workload: ComputeWorkload,
    val preference: BackendPreference = BackendPreference.AUTO,
    val thermalLevel: ThermalPolicyLevel = ThermalPolicyLevel.NONE,
    val maxMemoryBytes: Long = DEFAULT_MAX_MEMORY_BYTES,
    val cancelled: AtomicBoolean = AtomicBoolean(false),
) {
    companion object {
        const val DEFAULT_MAX_MEMORY_BYTES = 64L * 1024L * 1024L
    }
}

data class ComputeExecutionResult(
    val backendId: String,
    val backendKind: BackendKind,
    val providerUsed: String,
    val evidenceTier: EvidenceTier,
    val output: ComputeOutput,
    val elapsedNanos: Long,
    val threadsUsed: Int,
    val selection: SelectionDecision? = null,
    val fallback: FallbackRecord? = null,
)

interface ComputeBackend {
    fun descriptor(): BackendDescriptor
    fun initialize(): AppResult<Unit>
    fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult>
    fun teardown()
}

/**
 * Pure reference arithmetic shared across CPU verification, GPU readback validation, and benchmarks.
 */
object ComputeReferenceKernels {
    fun vecTransformElement(x: Int): Int = x * 3 + 7

    fun vecTransformI32(input: IntArray, cancelled: AtomicBoolean? = null): AppResult<IntArray> {
        val out = IntArray(input.size)
        for (i in input.indices) {
            if ((i and 0x3FF) == 0 && cancelled?.get() == true) {
                return computeFailure(ErrorCode.COMPUTE_CANCELLED, "reference", "Workload cancelled")
            }
            out[i] = vecTransformElement(input[i])
        }
        return AppResult.Success(out)
    }

    fun vecDotF32(a: FloatArray, b: FloatArray, cancelled: AtomicBoolean? = null): AppResult<Float> {
        var acc = 0.0
        for (i in a.indices) {
            if ((i and 0x3FF) == 0 && cancelled?.get() == true) {
                return computeFailure(ErrorCode.COMPUTE_CANCELLED, "reference", "Workload cancelled")
            }
            acc += a[i].toDouble() * b[i].toDouble()
        }
        return AppResult.Success(acc.toFloat())
    }

    fun gemmF32(
        m: Int,
        n: Int,
        k: Int,
        a: FloatArray,
        b: FloatArray,
        cancelled: AtomicBoolean? = null,
    ): AppResult<FloatArray> {
        val out = FloatArray(m * n)
        for (row in 0 until m) {
            if (cancelled?.get() == true) {
                return computeFailure(ErrorCode.COMPUTE_CANCELLED, "reference", "Workload cancelled")
            }
            val rowOffsetA = row * k
            val rowOffsetC = row * n
            for (col in 0 until n) {
                var sum = 0.0
                for (t in 0 until k) {
                    sum += a[rowOffsetA + t].toDouble() * b[t * n + col].toDouble()
                }
                out[rowOffsetC + col] = sum.toFloat()
            }
        }
        return AppResult.Success(out)
    }

    fun deterministicIntInput(size: Int): IntArray = IntArray(size) { i -> (i * 17 + 5) and 0xFFFF }

    fun deterministicFloatInput(size: Int, seedOffset: Int = 0): FloatArray =
        FloatArray(size) { i -> (((i + seedOffset) % 29) - 14) / 16.0f }
}

internal fun computeFailure(
    code: ErrorCode,
    subsystem: String,
    message: String,
    recoverable: Boolean = true,
): AppResult.Failure = AppResult.Failure(
    DroidNuxError(
        code = code,
        message = message,
        severity = ErrorSeverity.WARNING,
        subsystem = subsystem,
        recoverable = recoverable,
    ),
)
