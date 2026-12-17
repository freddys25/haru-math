package com.haru.math.server.audio

import com.haru.math.server.audio.TtsAudioCache
import io.ktor.http.ContentType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue


class TtsAudioCacheTest {

    @Test
    fun `cache is disabled when configured so`() = runTest {
        val cache = TtsAudioCache(enabled = false)
        val key = cache.generateKey("hola", "voice1", "model1")
        val audioData = byteArrayOf(1, 2, 3, 4)

        // Put should return false when disabled
        assertFalse(cache.put(key, audioData, ContentType.Audio.MPEG))

        // Get should return null (BYPASS behavior)
        assertNull(cache.get(key))
        assertEquals(0, cache.stats().hits)
        assertEquals(1, cache.stats().misses)
    }

    @Test
    fun `MISS then HIT cycle works correctly`() = runTest {
        val cache = TtsAudioCache(maxEntries = 10, maxTotalBytes = 1024, maxEntryBytes = 1024)
        val key = cache.generateKey("hola haru", "JBFqnCBsd6RMkjVDRZzb", "eleven_flash_v2_5")
        val audioData = byteArrayOf(1, 2, 3, 4, 5)

        // First get is MISS
        assertNull(cache.get(key))
        assertEquals(0, cache.stats().hits)
        assertEquals(1, cache.stats().misses)

        // Put the audio
        assertTrue(cache.put(key, audioData, ContentType.Audio.MPEG))

        // Second get is HIT
        val result = cache.get(key)
        assertNotNull(result)
        assertEquals(5, result.first.size)
        assertEquals(ContentType.Audio.MPEG, result.second)
        assertEquals(1, cache.stats().hits)
        assertEquals(1, cache.stats().misses)
    }

    @Test
    fun `different voiceId produces different cache keys`() = runTest {
        val cache = TtsAudioCache(enabled = true)

        val key1 = cache.generateKey("hola", "voice1", "model1")
        val key2 = cache.generateKey("hola", "voice2", "model1")
        val key3 = cache.generateKey("hola", "voice1", "model2")

        // Keys should be different for different voiceId or modelId
        assertTrue(key1 != key2)
        assertTrue(key1 != key3)
        assertTrue(key2 != key3)
    }

    @Test
    fun `different emocion produces different cache keys`() = runTest {
        val cache = TtsAudioCache(enabled = true)

        val key1 = cache.generateKey("muy bien", "voice1", "model1", "euforia")
        val key2 = cache.generateKey("muy bien", "voice1", "model1", "animando")
        val key3 = cache.generateKey("muy bien", "voice1", "model1", null)

        assertTrue(key1 != key2)
        assertTrue(key1 != key3)
        assertTrue(key2 != key3)
    }

    @Test
    fun `TTL expiration removes expired entries`() = runTest {
        var currentTime = 1000L
        val cache = TtsAudioCache(
            ttlHours = 24,
            clock = { currentTime }
        )
        val key = cache.generateKey("hola", "voice1", "model1")
        val audioData = byteArrayOf(1, 2, 3, 4, 5)

        // Put entry
        assertTrue(cache.put(key, audioData, ContentType.Audio.MPEG))
        assertEquals(0, cache.stats().hits) // put does not count as hit
        assertEquals(0, cache.stats().misses)

        // Get should succeed immediately
        assertNotNull(cache.get(key))
        assertEquals(1, cache.stats().hits)
        assertEquals(0, cache.stats().misses)

        // Advance time past TTL (24 hours = 86400000 ms)
        currentTime = 1000L + 86400001L

        // Get should return null (expired)
        assertNull(cache.get(key))
        assertEquals(1, cache.stats().hits) // unchanged
        assertEquals(1, cache.stats().misses)
    }

    @Test
    fun `LRU eviction removes least recently used entries`() = runTest {
        val cache = TtsAudioCache(
            maxEntries = 3,
            maxTotalBytes = 10000,
            maxEntryBytes = 10000
        )

        val key1 = cache.generateKey("uno", "voice1", "model1")
        val key2 = cache.generateKey("dos", "voice1", "model1")
        val key3 = cache.generateKey("tres", "voice1", "model1")
        val key4 = cache.generateKey("cuatro", "voice1", "model1")

        val audio1 = byteArrayOf(1)
        val audio2 = byteArrayOf(2)
        val audio3 = byteArrayOf(3)
        val audio4 = byteArrayOf(4)

        // Fill cache to max capacity
        assertTrue(cache.put(key1, audio1, ContentType.Audio.MPEG))
        assertTrue(cache.put(key2, audio2, ContentType.Audio.MPEG))
        assertTrue(cache.put(key3, audio3, ContentType.Audio.MPEG))
        assertEquals(3, cache.stats().entries)

        // Access key1 to make it most recently used
        assertNotNull(cache.get(key1))

        // Add key4, should evict key2 (LRU was key2 since it wasn't accessed)
        assertTrue(cache.put(key4, audio4, ContentType.Audio.MPEG))

        // Check eviction happened exactly once
        assertEquals(1, cache.stats().evictions)

        // key2 should be evicted
        assertNull(cache.get(key2))

        // key1, key3, key4 should still exist
        assertNotNull(cache.get(key1))
        assertNotNull(cache.get(key3))
        assertNotNull(cache.get(key4))
    }

    @Test
    fun `size limit evicts entries when total exceeds max bytes`() = runTest {
        val cache = TtsAudioCache(
            maxEntries = 100, // High enough to not trigger count eviction
            maxTotalBytes = 100,
            maxEntryBytes = 100
        )

        // Create entries larger than the total limit
        val key1 = cache.generateKey("uno", "voice1", "model1")
        val key2 = cache.generateKey("dos", "voice1", "model1")
        val key3 = cache.generateKey("tres", "voice1", "model1")

        val audio1 = ByteArray(40) { 1 }
        val audio2 = ByteArray(40) { 2 }
        val audio3 = ByteArray(40) { 3 }

        // First put succeeds
        assertTrue(cache.put(key1, audio1, ContentType.Audio.MPEG))

        // Second put should succeed but trigger eviction of first
        assertTrue(cache.put(key2, audio2, ContentType.Audio.MPEG))

        // Third put exceeds total, triggers eviction
        assertTrue(cache.put(key3, audio3, ContentType.Audio.MPEG))

        // Total should be under limit (last two entries = 80 bytes)
        val stats = cache.stats()
        assertTrue(stats.totalBytes <= 100, "Total bytes ${stats.totalBytes} should be <= 100")
    }

    @Test
    fun `entry exceeds max entry bytes is rejected`() = runTest {
        val cache = TtsAudioCache(maxEntryBytes = 10)
        val key = cache.generateKey("hola", "voice1", "model1")
        val largeAudio = ByteArray(100) { 1 }

        // Should return false - entry too large
        assertFalse(cache.put(key, largeAudio, ContentType.Audio.MPEG))

        // Entry should not exist
        assertNull(cache.get(key))
    }

    @Test
    fun `clear resets statistics and removes all entries`() = runTest {
        val cache = TtsAudioCache(maxEntries = 10, maxTotalBytes = 1000, maxEntryBytes = 1000)

        // Populate cache
        val key1 = cache.generateKey("uno", "voice1", "model1")
        val key2 = cache.generateKey("dos", "voice1", "model1")

        cache.put(key1, byteArrayOf(1), ContentType.Audio.MPEG)
        cache.put(key2, byteArrayOf(2), ContentType.Audio.MPEG)

        // Generate some traffic
        cache.get(key1) // HIT
        cache.get(key2) // HIT
        cache.get("nonexistent") // MISS

        // Clear
        cache.clear()

        // Verify reset
        assertEquals(0, cache.stats().entries)
        assertEquals(0, cache.stats().totalBytes)
        assertEquals(0, cache.stats().hits)
        assertEquals(0, cache.stats().misses)
        assertEquals(0, cache.stats().evictions)
    }

    @Test
    fun `normalize handles whitespace and case`() = runTest {
        val cache = TtsAudioCache()

        val key1 = cache.generateKey("Hola Haru", "VOICE1", "Model1")
        val key2 = cache.generateKey("  hola   haru  ", "voice1", "model1")
        val key3 = cache.generateKey("hola haru", "Voice1", "MODEL1")

        // All should normalize to the same key
        assertEquals(key1, key2)
        assertEquals(key1, key3)
    }

    @Test
    fun `generateKey produces consistent SHA-256 hash`() = runTest {
        val cache = TtsAudioCache()

        val key1 = cache.generateKey("test text", "test_voice", "test_model")
        val key2 = cache.generateKey("test text", "test_voice", "test_model")

        // Same input should produce same key
        assertEquals(key1, key2)

        // SHA-256 produces 64 character hex string
        assertEquals(64, key1.length)
        assertTrue(key1.all { it.isDigit() || it in 'a'..'f' })
    }

    @Test
    fun `audio bytes are preserved exactly`() = runTest {
        val cache = TtsAudioCache()
        val key = cache.generateKey("hola", "voice1", "model1")
        val originalData = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)

        assertTrue(cache.put(key, originalData, ContentType.Audio.MPEG))

        val cached = cache.get(key)
        assertNotNull(cached)

        assertArrayEquals(originalData, cached.first)
    }

    @Test
    fun `content type is preserved`() = runTest {
        val cache = TtsAudioCache()
        val key = cache.generateKey("hola", "voice1", "model1")
        val audioData = byteArrayOf(1, 2, 3)

        assertTrue(cache.put(key, audioData, ContentType.Audio.MPEG))

        val cached = cache.get(key)
        assertNotNull(cached)
        assertEquals(ContentType.Audio.MPEG, cached.second)
    }

    @Test
    fun `cache handles empty emocion parameter`() = runTest {
        val cache = TtsAudioCache()

        val key1 = cache.generateKey("hola", "voice1", "model1", null)
        val key2 = cache.generateKey("hola", "voice1", "model1", "")

        // Both should be treated the same
        assertEquals(key1, key2)
    }

    @Test
    fun `default configuration values`() = runTest {
        val cache = TtsAudioCache()

        // Test defaults are applied
        val stats = cache.stats()
        assertEquals(0, stats.entries)
        assertEquals(0, stats.totalBytes)
    }

    private fun assertArrayEquals(expected: ByteArray, actual: ByteArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(expected[i], actual[i], "Mismatch at index $i")
        }
    }
}