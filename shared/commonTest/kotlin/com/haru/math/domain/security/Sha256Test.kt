package com.haru.math.domain.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Sha256Test {

    @Test
    fun hashes_empty_input() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.digest(ByteArray(0)).toHex(),
        )
    }

    @Test
    fun hashes_abc() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.digest("abc".encodeToByteArray()).toHex(),
        )
    }

    @Test
    fun hashes_single_block_boundary() {
        val message = "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Sha256.digest(message.encodeToByteArray()).toHex(),
        )
    }

    @Test
    fun hex_roundtrip() {
        val bytes = ByteArray(32) { index -> (index * 7 - 128).toByte() }
        assertTrue(bytes.toHex().hexToBytes().contentEquals(bytes))
    }
}

class PinHasherTest {

    @Test
    fun salt_has_32_hex_characters() {
        assertEquals(32, PinHasher.newSalt().length)
    }

    @Test
    fun hash_is_deterministic_for_same_salt() {
        val salt = PinHasher.newSalt()
        assertEquals(PinHasher.hash("1234", salt), PinHasher.hash("1234", salt))
    }

    @Test
    fun verify_accepts_correct_pin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.verify("1234", salt, hash))
    }

    @Test
    fun verify_rejects_wrong_pin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertFalse(PinHasher.verify("9999", salt, hash))
    }
}
