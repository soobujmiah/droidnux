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
    fun `request candidates never resurrect removed or cooled legacy keys`() {
        val cooled = listOf(keyB)
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = cooled,
                nowEpochMs = now,
                legacyKey = keyB.key,
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ).isEmpty(),
        )
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ).isEmpty(),
        )
        assertEquals(
            listOf(keyA.key),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ),
        )
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = false,
                requiresApiKey = true,
            ).isEmpty(),
        )
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = cooled,
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ).isEmpty(),
        )
    }

    @Test
    fun `no auth request does not receive another providers ring keys`() {
        assertEquals(
            listOf(""),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyA),
                nowEpochMs = now,
                legacyKey = "",
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
            ),
        )
        assertEquals(
            listOf(""),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyB),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = true,
                legacyProviderMatches = false,
                requiresApiKey = false,
            ),
        )
    }

    @Test
    fun `optional bearer custom provider uses ring without resurrecting an emptied legacy key`() {
        assertEquals(
            listOf(keyA.key),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyA),
                nowEpochMs = now,
                legacyKey = "",
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ),
        )
        assertEquals(
            listOf(""),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ),
        )
        assertEquals(
            listOf(keyA.key),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ),
        )
    }

    @Test
    fun `optional bearer cooled ring never becomes an anonymous request`() {
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyB),
                nowEpochMs = now,
                legacyKey = keyB.key,
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ).isEmpty(),
        )
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(RemoteKeyEntry("   ")),
                nowEpochMs = now,
                legacyKey = "",
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ).isEmpty(),
        )
        assertEquals(
            listOf(""),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = "",
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ),
        )
    }

    @Test
    fun `unknown pre marker or corrupt ring never falls back to credentials or anonymous access`() {
        for (requiresApiKey in listOf(true, false)) {
            assertTrue(
                RemoteKeyRingPolicy.candidatesForRequest(
                    entries = emptyList(),
                    nowEpochMs = now,
                    legacyKey = keyA.key,
                    ringInitialized = null,
                    legacyProviderMatches = true,
                    requiresApiKey = requiresApiKey,
                    usesApiKey = true,
                ).isEmpty(),
            )
        }
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyA),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = null,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ).isEmpty(),
        )
    }

    @Test
    fun `no auth endpoint never receives a matching legacy credential`() {
        assertEquals(
            listOf(""),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyA),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = false,
            ),
        )
    }

    @Test
    fun `malformed persisted keys fail closed instead of bypassing cooldown matching`() {
        for (entry in listOf(
            RemoteKeyEntry(" sk-alpha-1111 "),
            RemoteKeyEntry("sk-alpha-1111\n"),
            RemoteKeyEntry("sk-alpha-1111\u0000"),
        )) {
            assertTrue(
                RemoteKeyRingPolicy.candidatesForRequest(
                    entries = listOf(entry),
                    nowEpochMs = now,
                    legacyKey = keyA.key,
                    ringInitialized = true,
                    legacyProviderMatches = true,
                    requiresApiKey = false,
                    usesApiKey = true,
                ).isEmpty(),
            )
        }
    }

    @Test
    fun `invalid rings and inconsistent initialization fail closed`() {
        val invalidRings = listOf(
            listOf(keyA, keyA),
            listOf(RemoteKeyEntry("sk-negative", cooldownUntilEpochMs = -1L)),
            List(RemoteKeyRingPolicy.MAX_KEYS_PER_PROVIDER + 1) { RemoteKeyEntry("sk-$it") },
        )
        for (entries in invalidRings) {
            assertFalse(RemoteKeyRingPolicy.isValidRing(entries))
            assertTrue(
                RemoteKeyRingPolicy.candidatesForRequest(
                    entries = entries,
                    nowEpochMs = now,
                    legacyKey = "",
                    ringInitialized = true,
                    legacyProviderMatches = true,
                    requiresApiKey = false,
                    usesApiKey = true,
                ).isEmpty(),
            )
        }
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = listOf(keyA),
                nowEpochMs = now,
                legacyKey = "",
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ).isEmpty(),
        )
    }

    @Test
    fun `malformed legacy credentials never become a transport candidate`() {
        for (legacyKey in listOf(" sk-alpha-1111 ", "sk-alpha-1111\n", "sk-alpha-1111\u0000")) {
            assertTrue(
                RemoteKeyRingPolicy.candidatesForRequest(
                    entries = emptyList(),
                    nowEpochMs = now,
                    legacyKey = legacyKey,
                    ringInitialized = false,
                    legacyProviderMatches = true,
                    requiresApiKey = false,
                    usesApiKey = true,
                ).isEmpty(),
            )
        }
        assertTrue(
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = "sk-alpha-1111\u0000",
                ringInitialized = true,
                legacyProviderMatches = true,
                requiresApiKey = false,
                usesApiKey = true,
            ).isEmpty(),
        )
        assertEquals(
            listOf(keyA.key),
            RemoteKeyRingPolicy.candidatesForRequest(
                entries = emptyList(),
                nowEpochMs = now,
                legacyKey = keyA.key,
                ringInitialized = false,
                legacyProviderMatches = true,
                requiresApiKey = true,
            ),
        )
        val cooled = RemoteKeyRingPolicy.withCooldown(listOf(keyA), keyA.key, Long.MAX_VALUE, 429)
        assertEquals(Long.MAX_VALUE, cooled.single().cooldownUntilEpochMs)
    }

    @Test
    fun `legacy migration preserves exact keys and rejects malformed values`() {
        assertEquals(
            keyA,
            RemoteKeyRingPolicy.legacyMigrationEntry(keyA.key, legacyProviderMatches = true),
        )
        for (legacyKey in listOf(" sk-alpha-1111 ", "sk-alpha-1111\n", "sk-alpha-1111\u0000")) {
            assertEquals(
                null,
                RemoteKeyRingPolicy.legacyMigrationEntry(legacyKey, legacyProviderMatches = true),
            )
        }
        assertEquals(
            null,
            RemoteKeyRingPolicy.legacyMigrationEntry(keyA.key, legacyProviderMatches = false),
        )
        assertEquals(
            null,
            RemoteKeyRingPolicy.legacyMigrationEntry("", legacyProviderMatches = true),
        )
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
