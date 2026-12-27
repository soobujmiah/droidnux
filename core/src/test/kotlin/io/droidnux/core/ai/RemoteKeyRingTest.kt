package io.droidnux.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E24: per-provider API key rings with failsafe rotation. The policy must park a limited key,
 * keep the others usable in order, never rotate on ordinary request errors (4xx typos, 5xx),
 * and never let a full key leak into a masked label.
 */
class RemoteKeyRingTest {

    private val now = 1_000_000L
    private val keyA = RemoteKeyEntry("sk-alpha-1111")
    private val keyB = RemoteKeyEntry("sk-bravo-2222", cooldownUntilEpochMs = now + 60_000L)
    private val keyC = RemoteKeyEntry("sk-charlie-3333")

    @Test
    fun `usable filters out cooling keys and preserves order`() {
        val usable = RemoteKeyRingPolicy.usable(listOf(keyA, keyB, keyC), now)
        assertEquals(listOf(keyA, keyC), usable)
    }

    @Test
    fun `cooldown durations match the limit semantics`() {
        assertEquals(15L * 60L * 1000L, RemoteKeyRingPolicy.cooldownDurationMs(429))
        assertEquals(60L * 60L * 1000L, RemoteKeyRingPolicy.cooldownDurationMs(401))
        assertEquals(60L * 60L * 1000L, RemoteKeyRingPolicy.cooldownDurationMs(402))
        assertEquals(60L * 60L * 1000L, RemoteKeyRingPolicy.cooldownDurationMs(403))
        assertEquals(0L, RemoteKeyRingPolicy.cooldownDurationMs(400))
        assertEquals(0L, RemoteKeyRingPolicy.cooldownDurationMs(404))
        assertEquals(0L, RemoteKeyRingPolicy.cooldownDurationMs(500))
        assertEquals(0L, RemoteKeyRingPolicy.cooldownDurationMs(0))
    }

    @Test
    fun `rotation-worthy only for limit and key-rejection codes`() {
        assertTrue(RemoteKeyRingPolicy.isRotationWorthy(429))
        assertTrue(RemoteKeyRingPolicy.isRotationWorthy(401))
        assertTrue(RemoteKeyRingPolicy.isRotationWorthy(402))
        assertTrue(RemoteKeyRingPolicy.isRotationWorthy(403))
        assertFalse(RemoteKeyRingPolicy.isRotationWorthy(400))
        assertFalse(RemoteKeyRingPolicy.isRotationWorthy(422))
        assertFalse(RemoteKeyRingPolicy.isRotationWorthy(500))
    }

    @Test
    fun `withCooldown parks only the failed key`() {
        val ring = RemoteKeyRingPolicy.withCooldown(listOf(keyA, keyC), keyA.key, now, 429)
        assertEquals(now + 15L * 60L * 1000L, ring[0].cooldownUntilEpochMs)
        assertEquals(0L, ring[1].cooldownUntilEpochMs)
        // The next usable key after A is skipped is C.
        assertEquals(listOf("sk-charlie-3333"), RemoteKeyRingPolicy.usable(ring, now).map { it.key })
    }

    @Test
    fun `withCooldown is a no-op for non-rotatable codes`() {
        val entries = listOf(keyA, keyC)
        assertEquals(entries, RemoteKeyRingPolicy.withCooldown(entries, keyA.key, now, 500))
    }

    @Test
    fun `upsert dedupes trims and caps the ring`() {
        val one = RemoteKeyRingPolicy.upsert(emptyList(), "  sk-one  ")
        assertEquals(listOf("sk-one"), one.map { it.key })
        assertEquals(one, RemoteKeyRingPolicy.upsert(one, "sk-one"))
        assertEquals(one, RemoteKeyRingPolicy.upsert(one, "   "))
        var ring = one
        for (i in 2..11) {
            ring = RemoteKeyRingPolicy.upsert(ring, "sk-$i")
        }
        assertEquals(RemoteKeyRingPolicy.MAX_KEYS_PER_PROVIDER, ring.size)
    }

    @Test
    fun `masked label shows only the last four characters`() {
        assertEquals("••••1111", keyA.maskedLabel())
        assertFalse(keyA.maskedLabel().contains("alpha"))
    }

    @Test
    fun `nara router preset is registered with the owner endpoint`() {
        val nara = RemoteChatProviders.byId("nara")
        assertEquals("Nara Router", nara.displayName)
        assertEquals("https://router.bynara.id/v1", nara.baseUrl)
        assertEquals(RemoteApiShape.OPENAI_COMPAT, nara.shape)
        assertTrue(nara.requiresApiKey)
    }
}
