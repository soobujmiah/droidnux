package io.droidnux.core.hardware

/**
 * E28: one completed extended-benchmark run, kept so the owner can see the trend across builds
 * without re-running the full suite every time (first durable slice of the CPU-04 job-history
 * story; the SQLite + FTS5 catalog itself remains CPU-04 scope).
 *
 * The on-disk form is one pipe-delimited line per run (`epochMs|preset|cases|verified|passed|
 * failed|unsupported|unavailable|notTested|durationMs|thermalBefore|thermalAfter`) — the same
 * forgiving style as the GPU latch history: a corrupt line is skipped, never fatal.
 */
data class BenchmarkHistoryEntry(
    val epochMs: Long,
    val presetLabel: String,
    val cases: Int,
    val verified: Int,
    val passed: Int,
    val failed: Int,
    val unsupported: Int,
    val unavailable: Int,
    val notTested: Int,
    val durationMs: Long,
    val thermalBefore: String,
    val thermalAfter: String,
) {
    /** Headline counts line, e.g. `32 verified • 0 failed • 40 cases`. */
    val headline: String
        get() = "$verified verified • $failed failed • $cases cases"
}

object BenchmarkHistoryCodec {

    const val MAX_ENTRIES = 20

    private const val SEPARATOR = '|'

    fun encode(entries: List<BenchmarkHistoryEntry>): String =
        entries.take(MAX_ENTRIES).joinToString("\n") { entry ->
            listOf(
                entry.epochMs.toString(),
                entry.presetLabel.replace(SEPARATOR, ' ').trim(),
                entry.cases.toString(),
                entry.verified.toString(),
                entry.passed.toString(),
                entry.failed.toString(),
                entry.unsupported.toString(),
                entry.unavailable.toString(),
                entry.notTested.toString(),
                entry.durationMs.toString(),
                entry.thermalBefore.replace(SEPARATOR, ' ').trim(),
                entry.thermalAfter.replace(SEPARATOR, ' ').trim(),
            ).joinToString(SEPARATOR.toString())
        }

    fun decode(text: String?): List<BenchmarkHistoryEntry> {
        if (text.isNullOrBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.split(SEPARATOR)
            if (parts.size != 12) {
                return@mapNotNull null
            }
            val epochMs = parts[0].trim().toLongOrNull() ?: return@mapNotNull null
            val numbers = parts.subList(2, 10).map { it.trim().toIntOrNull() ?: return@mapNotNull null }
            BenchmarkHistoryEntry(
                epochMs = epochMs,
                presetLabel = parts[1].trim(),
                cases = numbers[0],
                verified = numbers[1],
                passed = numbers[2],
                failed = numbers[3],
                unsupported = numbers[4],
                unavailable = numbers[5],
                notTested = numbers[6],
                durationMs = numbers[7].toLong(),
                thermalBefore = parts[10].trim(),
                thermalAfter = parts[11].trim(),
            )
        }.take(MAX_ENTRIES).toList()
    }

    /** Newest-first list with [entry] prepended, capped at [MAX_ENTRIES]. */
    fun prepend(entries: List<BenchmarkHistoryEntry>, entry: BenchmarkHistoryEntry): List<BenchmarkHistoryEntry> =
        (listOf(entry) + entries).take(MAX_ENTRIES)
}
