package dev.couvrefeu.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyPinVerifierTest {
    // Itérations réduites pour la vitesse des tests ; la valeur de production est testée à part
    private val verifier = EmergencyPinVerifier(iterations = 1_000)

    @Test
    fun `code correct accepte, code faux refuse`() {
        val stored = verifier.create("123456".toCharArray())
        assertTrue(verifier.verify("123456".toCharArray(), stored))
        assertFalse(verifier.verify("123457".toCharArray(), stored))
        assertFalse(verifier.verify("12345".toCharArray(), stored))
    }

    @Test
    fun `sel aleatoire de 16 octets, hachage de 256 bits, jamais en clair`() {
        val a = verifier.create("123456".toCharArray())
        val b = verifier.create("123456".toCharArray())
        assertEquals(16, a.salt.size)
        assertEquals(32, a.hash.size)
        assertNotEquals(a, b)
        assertFalse(String(a.hash, Charsets.ISO_8859_1).contains("123456"))
    }

    @Test
    fun `format 6 a 12 chiffres`() {
        assertTrue(verifier.isValidFormat("123456".toCharArray()))
        assertTrue(verifier.isValidFormat("123456789012".toCharArray()))
        assertFalse(verifier.isValidFormat("12345".toCharArray()))
        assertFalse(verifier.isValidFormat("1234567890123".toCharArray()))
        assertFalse(verifier.isValidFormat("12345a".toCharArray()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `creation refusee pour un format invalide`() {
        verifier.create("abc".toCharArray())
    }

    @Test
    fun `iterations de production`() {
        val stored = EmergencyPinVerifier().create("987654".toCharArray())
        assertEquals(EmergencyPinVerifier.DEFAULT_ITERATIONS, stored.iterations)
        assertTrue(EmergencyPinVerifier().verify("987654".toCharArray(), stored))
    }

    @Test
    fun `egalite et hashCode de PinHash`() {
        val a = PinHash(byteArrayOf(1), byteArrayOf(2), 3)
        assertEquals(a, PinHash(byteArrayOf(1), byteArrayOf(2), 3))
        assertEquals(a.hashCode(), PinHash(byteArrayOf(1), byteArrayOf(2), 3).hashCode())
        assertNotEquals(a, PinHash(byteArrayOf(1), byteArrayOf(2), 4))
    }

    @Test
    fun `delai exponentiel apres trois echecs`() {
        assertEquals(0, LockoutPolicy.delayAfter(0))
        assertEquals(0, LockoutPolicy.delayAfter(2))
        assertEquals(30_000, LockoutPolicy.delayAfter(3))
        assertEquals(60_000, LockoutPolicy.delayAfter(4))
        assertEquals(300_000, LockoutPolicy.delayAfter(5))
        assertEquals(3_600_000, LockoutPolicy.delayAfter(50))
    }
}
