package com.haru.math.data.settings

import com.haru.math.domain.security.PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica creacion, formato y verificacion del PIN sin depender de Android. */
class PinCredentialManagerTest {

    private class InMemoryPinStore : PinCredentialStore {
        override var salt: String? = null
        override var hash: String? = null

        override fun save(salt: String, hash: String) {
            this.salt = salt
            this.hash = hash
        }

        override fun clear() {
            salt = null
            hash = null
        }
    }

    @Test
    fun `crear pin desde cero guarda hash y verifica correcto e incorrecto`() = runBlocking {
        val store = InMemoryPinStore()
        val manager = PinCredentialManager(store)

        assertFalse(manager.hasPin())
        assertNull(store.salt)
        assertNull(store.hash)

        assertTrue(manager.setPin("1234"))

        assertTrue(manager.hasPin())
        assertNotNull(store.salt)
        assertNotNull(store.hash)
        assertTrue(store.hash!!.startsWith("pbkdf2:"))

        assertTrue(manager.verifyPinAsync("1234"))
        assertFalse(manager.verifyPinAsync("9999"))
    }

    @Test
    fun `rechaza pins con formato invalido`() = runBlocking {
        val store = InMemoryPinStore()
        val manager = PinCredentialManager(store)

        listOf("", "123", "12345", "12a4", "abcd", " 123").forEach { invalid ->
            assertFalse("debe rechazar '$invalid'", manager.setPin(invalid))
        }
        assertNull(store.salt)
        assertNull(store.hash)
        assertFalse(manager.hasPin())
    }

    @Test
    fun `cambiar pin exige el pin actual`() = runBlocking {
        val store = InMemoryPinStore()
        val manager = PinCredentialManager(store)
        assertTrue(manager.setPin("1234"))

        assertFalse(manager.changePin("9999", "5678"))
        assertTrue(manager.verifyPinAsync("1234"))

        assertTrue(manager.changePin("1234", "5678"))
        assertFalse(manager.verifyPinAsync("1234"))
        assertTrue(manager.verifyPinAsync("5678"))
    }

    @Test
    fun `hash legacy v1 migra a v2 al verificar`() = runBlocking {
        val store = InMemoryPinStore()
        val manager = PinCredentialManager(store)
        val salt = PinHasher.newSalt()
        val legacyHash = PinHasher.hash("1234", salt)
        store.save(salt, legacyHash)

        assertTrue(manager.verifyPin("1234"))
        assertTrue(manager.verifyPinAsync("1234"))
        assertTrue(store.hash!!.startsWith("pbkdf2:"))
        assertEquals(salt, store.salt)
    }

    @Test
    fun `clear pin deja el estado sin credenciales`() = runBlocking {
        val store = InMemoryPinStore()
        val manager = PinCredentialManager(store)
        assertTrue(manager.setPin("1234"))

        store.clear()

        assertFalse(manager.hasPin())
        assertFalse(manager.verifyPinAsync("1234"))
    }
}
