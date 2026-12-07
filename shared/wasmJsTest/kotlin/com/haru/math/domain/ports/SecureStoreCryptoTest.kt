package com.haru.math.domain.ports

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Pruebas de la capa Web Crypto de SecureStore.
 *
 * Se ejecutan en Node 22, que expone WebCrypto y btoa/atob como globales. No
 * cubren IndexedDB (Node no lo implementa); esa parte se valida con prueba
 * manual en navegador segun la restriccion del ticket.
 */
class SecureStoreCryptoTest {

    @Test
    fun encrypted_payload_roundtrips() = runTest {
        val key = SecureStoreCrypto.generateKey()
        val plaintext = "api-key-super-secreta-1234"
        val payload = SecureStoreCrypto.encrypt(key, plaintext)
        assertNotEquals(plaintext, payload)
        assertFalse(payload.contains(plaintext))
        assertEquals(plaintext, SecureStoreCrypto.decrypt(key, payload))
    }

    @Test
    fun each_write_uses_a_fresh_iv() = runTest {
        val key = SecureStoreCrypto.generateKey()
        val first = SecureStoreCrypto.encrypt(key, "mismo valor")
        val second = SecureStoreCrypto.encrypt(key, "mismo valor")
        assertNotEquals(first, second)
    }

    @Test
    fun tampered_payload_is_rejected() = runTest {
        val key = SecureStoreCrypto.generateKey()
        val payload = SecureStoreCrypto.encrypt(key, "1234")
        val tampered = payload.dropLast(4) + "AAAA"
        val result = runCatching { SecureStoreCrypto.decrypt(key, tampered) }
        assertTrue(result.isFailure)
    }

    @Test
    fun empty_string_roundtrips() = runTest {
        val key = SecureStoreCrypto.generateKey()
        val payload = SecureStoreCrypto.encrypt(key, "")
        assertEquals("", SecureStoreCrypto.decrypt(key, payload))
    }
}
