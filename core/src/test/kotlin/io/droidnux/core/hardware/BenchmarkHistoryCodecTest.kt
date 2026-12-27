package io.droidnux.core.hardware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkHistoryCodecTest {

    private fun entry(epochMs: Long = 1_700_000_000_000L, preset: String = "Standard (60 s sustained)") =
        BenchmarkHistoryEntry(
            epochMs = epochMs,
            presetLabel = preset,
            cases = 40,
            verified = 30,
            passed = 2,
            failed = 0,
            unsupported = 1,
            unavailable = 1,
            notTested = 1,
            durationMs = 220_387L,
            thermalBefore = "NONE",
            thermalAfter = "LIGHT",
        )

    @Test
    fun encodeDecodeRoundTrips() {
        val entries = listOf(entry(), entry(epochMs = 1_700_000_100_000L, preset = "Quick").copy(verified = 31))
        val decoded = BenchmarkHistoryCodec.decode(BenchmarkHistoryCodec.encode(entries))
        assertEquals(entries, decoded)
        assertTrue(decoded[0].headline.contains("30 verified"))
    }

    @Test
    fun decodeIsForgiving() {
        assertEquals(emptyList<BenchmarkHistoryEntry>(), BenchmarkHistoryCodec.decode(null))
        assertEquals(emptyList<BenchmarkHistoryEntry>(), BenchmarkHistoryCodec.decode(""))
        val mixed = "garbage line\n" + BenchmarkHistoryCodec.encode(listOf(entry())) + "\n1|2|3"
        val decoded = BenchmarkHistoryCodec.decode(mixed)
        assertEquals(1, decoded.size)
        assertEquals(30, decoded[0].verified)
    }

    @Test
    fun prependCapsAtTwentyAndKeepsNewestFirst() {
        val all = (0 until 20).map { entry(epochMs = it.toLong()) }
        val updated = BenchmarkHistoryCodec.prepend(all, entry(epochMs = 999L))
        assertEquals(20, updated.size)
        assertEquals(999L, updated[0].epochMs)
        // Encoding is capped as well, so storage stays one small document.
        assertEquals(20, BenchmarkHistoryCodec.encode(updated).lineSequence().count())
    }
}
