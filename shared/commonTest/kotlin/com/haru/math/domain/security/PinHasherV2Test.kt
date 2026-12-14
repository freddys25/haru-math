package com.haru.math.domain.security

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contrato PBKDF2 v2 del hasher de PIN y su convivencia con el legado SHA-256 v1.
 *
 * Las pruebas viven en commonTest y no dependen de reloj, red ni dispositivo.
 */
class PinHasherV2Test {

    @Test
    fun hash_v2_uses_pbkdf2_prefix_and_verifies_asynchronously() = runTest {
        val salt = PinHasher.newSalt()

        val hash = PinHasher.hashV2("1234", salt)

        assertTrue(hash.startsWith("pbkdf2:"), "El hash v2 debe declarar su formato")
        assertTrue(PinHasher.verifyAsync("1234", salt, hash))
    }

    @Test
    fun verify_async_rejects_wrong_pin_for_v2_hash() = runTest {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hashV2("1234", salt)

        assertFalse(PinHasher.verifyAsync("9999", salt, hash))
    }

    @Test
    fun verify_sync_rejects_v2_hash_with_explicit_error() {
        val salt = PinHasher.newSalt()

        assertFailsWith<IllegalStateException> {
            PinHasher.verify("1234", salt, "pbkdf2:00ff00ff")
        }
    }

    @Test
    fun legacy_v1_hash_still_verifies_sync_and_async() = runTest {
        val salt = PinHasher.newSalt()
        val v1 = PinHasher.hash("1234", salt)

        assertFalse(v1.startsWith("pbkdf2:"), "El hash v1 no lleva prefijo de formato")
        assertTrue(PinHasher.verify("1234", salt, v1))
        assertTrue(PinHasher.verifyAsync("1234", salt, v1))
        assertFalse(PinHasher.verifyAsync("9999", salt, v1))
    }

    @Test
    fun migration_from_v1_to_v2_keeps_both_hashes_valid() = runTest {
        val v1Salt = PinHasher.newSalt()
        val v1 = PinHasher.hash("1234", v1Salt)

        val v2Salt = PinHasher.newSalt()
        val v2 = PinHasher.hashV2("1234", v2Salt)

        assertTrue(PinHasher.verify("1234", v1Salt, v1))
        assertTrue(PinHasher.verifyAsync("1234", v2Salt, v2))
        assertFalse(PinHasher.verifyAsync("1234", v1Salt, v2), "La sal v1 no debe validar el hash v2")
        assertFalse(PinHasher.verifyAsync("1234", v2Salt, v1), "El hash v1 no debe validar con la sal v2")
    }
}
