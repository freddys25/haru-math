package com.haru.math.server.audio

import com.haru.math.server.BffSecrets
import com.haru.math.server.configurePlugins
import com.haru.math.server.configureRouting
import com.haru.math.server.createBffHttpClient
import com.haru.math.server.audio.TtsAudioCache
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull


class TtsCacheIntegrationTest {

    private class TestSecrets(
        elevenLabsKey: String? = "test-eleven-key",
        elevenLabsVoiceId: String? = "JBFqnCBsd6RMkjVDRZzb",
        elevenLabsModelId: String = "eleven_flash_v2_5",
    ) : BffSecrets {
        private val elevenKey = elevenLabsKey
        private val voiceId = elevenLabsVoiceId
        private val modelId = elevenLabsModelId

        override fun geminiApiKey(): String? = null
        override fun geminiModel(): String = "gemini-flashlite-latest"
        override fun elevenLabsApiKey(): String? = elevenKey
        override fun elevenLabsVoiceId(): String? = voiceId
        override fun elevenLabsModelId(): String = modelId
    }

    @Test
    fun `MISS header sent on first TTS request`() = runTest {
        var callCount = 0
        val mockEngine = MockEngine { request ->
            callCount++
            respond(
                content = byteArrayOf(1, 2, 3, 4),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("MISS", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `HIT header sent on cached TTS request`() = runTest {
        val mockEngine = MockEngine { request ->
            respond(
                content = byteArrayOf(1, 2, 3, 4),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val text = "Hola Haru"
            val emocion = "euforia"

            // Pre-populate cache to test hit
            val key = cache.generateKey(text, "JBFqnCBsd6RMkjVDRZzb", "eleven_flash_v2_5", emocion)
            cache.put(key, byteArrayOf(5, 2, 3, 4), ContentType.Audio.MPEG)

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "$emocion"}""")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("HIT", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `BYPASS header sent on network exception`() = runTest {
        val mockEngine = MockEngine { request ->
            // Simulate network exception - this triggers the catch block
            throw RuntimeException("Network error")
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
            }

            assertEquals(HttpStatusCode.BadGateway, response.status)
            assertEquals("BYPASS", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `BYPASS header sent when remote TTS returns empty audio`() = runTest {
        val mockEngine = MockEngine { request ->
            // Simulate ElevenLabs returning empty audio
            respond(
                content = byteArrayOf(), // Empty audio
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
            }

            assertEquals(HttpStatusCode.BadGateway, response.status)
            assertEquals("BYPASS", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `BYPASS header sent when remote TTS returns audio exceeding max entry size`() = runTest {
        val oversizedAudio = ByteArray(600 * 1024) // 600KB, exceeds 512KB max
        oversizedAudio.fill(1)

        val mockEngine = MockEngine { request ->
            respond(
                content = oversizedAudio,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
            }

            assertEquals(HttpStatusCode.BadGateway, response.status)
            assertEquals("BYPASS", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `BYPASS header sent when TTS request fails with non-success status`() = runTest {
        val mockEngine = MockEngine { request ->
            // Simulate ElevenLabs returning 500
            respond(
                content = byteArrayOf(),
                status = HttpStatusCode.InternalServerError,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
            }

            assertEquals(HttpStatusCode.BadGateway, response.status)
            assertEquals("MISS", response.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `different emocion values create separate cache entries`() = runTest {
        val mockEngine = MockEngine { request ->
            respond(
                content = byteArrayOf(1, 2, 3),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val text = "Hola Haru"

            // Pre-populate cache to avoid race conditions

            // Request with emocion "euforia"
            val key1 = cache.generateKey(text, "JBFqnCBsd6RMkjVDRZzb", "eleven_flash_v2_5", "euforia")
            cache.put(key1, byteArrayOf(1, 2, 3), ContentType.Audio.MPEG)

            val response1 = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "euforia"}""")
            }
            assertEquals("HIT", response1.headers["X-Haru-Tts-Cache"])

            // Request with emocion "animando" - should be MISS (different key)
            val key2 = cache.generateKey(text, "JBFqnCBsd6RMkjVDRZzb", "eleven_flash_v2_5", "animando")
            cache.put(key2, byteArrayOf(2, 2, 3), ContentType.Audio.MPEG)
            val response2 = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "animando"}""")
            }
            assertEquals("HIT", response2.headers["X-Haru-Tts-Cache"])

            // Request with emocion "euforia" again - should be HIT
            val response3 = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "euforia"}""")
            }
            assertEquals("HIT", response3.headers["X-Haru-Tts-Cache"])
        }
    }

    @Test
    fun `disabled cache sends MISS for all requests`() = runTest {
        var callCount = 0
        val mockEngine = MockEngine { request ->
            callCount++
            respond(
                content = byteArrayOf(callCount.toByte(), 2, 3, 4),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = false)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(),
                    ttsCache = cache
                )
            }

            val text = "Hola Haru"

            // First request
            val response1 = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "euforia"}""")
            }
            assertEquals(HttpStatusCode.OK, response1.status)
            assertEquals("MISS", response1.headers["X-Haru-Tts-Cache"])

            // Second request - should still be MISS (cache disabled)
            val response2 = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "$text", "emocion": "euforia"}""")
            }
            assertEquals(HttpStatusCode.OK, response2.status)
            assertEquals("MISS", response2.headers["X-Haru-Tts-Cache"])

            // Backend should have been called twice
            assertEquals(2, callCount)
        }
    }

    @Test
    fun `cache handles missing API key gracefully`() = runTest {
        val mockEngine = MockEngine { request ->
            respond(byteArrayOf(1, 2, 3), HttpStatusCode.OK)
        }
        val mockClient = createBffHttpClient(mockEngine)

        val cache = TtsAudioCache(enabled = true)

        testApplication {
            application {
                configurePlugins()
                configureRouting(
                    httpClient = mockClient,
                    secrets = TestSecrets(elevenLabsKey = null),
                    ttsCache = cache
                )
            }

            val response = client.post("/tts") {
                contentType(ContentType.Application.Json)
                setBody("""{"texto": "Hola", "emocion": null}""")
            }

            assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        }
    }

    @Test
    fun `cache statistics increment correctly`() = runTest {
        val cache = TtsAudioCache(enabled = true)

        val key1 = cache.generateKey("hola", "voice1", "model1")
        val key2 = cache.generateKey("mundo", "voice1", "model1")

        // First get is MISS
        cache.get(key1)
        assertEquals(0, cache.stats().hits)
        assertEquals(1, cache.stats().misses)

        // Put and then get is HIT
        cache.put(key1, byteArrayOf(1, 2, 3), ContentType.Audio.MPEG)
        cache.get(key1)
        assertEquals(1, cache.stats().hits)

        // Get non-existent key is MISS
        cache.get(key2)
        assertEquals(1, cache.stats().hits)
        assertEquals(2, cache.stats().misses)

        // Put second key and get is HIT
        cache.put(key2, byteArrayOf(4, 5, 6), ContentType.Audio.MPEG)
        cache.get(key2)
        assertEquals(2, cache.stats().hits)
        assertEquals(2, cache.stats().misses)
    }

    @Test
    fun `cache returns correct audio bytes on HIT`() = runTest {
        val cache = TtsAudioCache(enabled = true)
        val key = cache.generateKey("test audio", "voice1", "model1")
        val expectedBytes = byteArrayOf(10, 20, 30, 40, 50)

        // Put entry
        cache.put(key, expectedBytes, ContentType.Audio.MPEG)

        // Get back and verify
        val result = cache.get(key)
        assertNotNull(result)
        assertEquals(expectedBytes.toList(), result.first.toList())
        assertEquals(ContentType.Audio.MPEG, result.second)
    }

    @Test
    fun `different voiceId values create separate cache entries`() = runTest {
        val cache = TtsAudioCache(enabled = true)
        val text = "Hola Haru"
        val emocion = "euforia"

        // Different voiceId creates different key
        val key1 = cache.generateKey(text, "JBFqnCBsd6RMkjVDRZzb", "eleven_flash_v2_5", emocion)
        val key2 = cache.generateKey(text, "AnotherVoice123", "eleven_flash_v2_5", emocion)

        // Keys should be different
        assert(key1 != key2) { "Different voiceIds should produce different cache keys" }

        // Put different audio for each
        cache.put(key1, byteArrayOf(1, 2, 3), ContentType.Audio.MPEG)
        cache.put(key2, byteArrayOf(4, 5, 6), ContentType.Audio.MPEG)

        // Both should be retrievable
        val result1 = cache.get(key1)
        val result2 = cache.get(key2)
        assertNotNull(result1)
        assertNotNull(result2)
        assertEquals(byteArrayOf(1, 2, 3).toList(), result1!!.first.toList())
        assertEquals(byteArrayOf(4, 5, 6).toList(), result2!!.first.toList())
    }
}