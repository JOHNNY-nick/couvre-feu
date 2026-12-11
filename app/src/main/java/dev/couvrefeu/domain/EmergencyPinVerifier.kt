package dev.couvrefeu.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Code de secours haché (jamais stocké en clair, NF-S04). */
class PinHash(val hash: ByteArray, val salt: ByteArray, val iterations: Int) {
    override fun equals(other: Any?): Boolean = other is PinHash &&
        hash.contentEquals(other.hash) &&
        salt.contentEquals(other.salt) &&
        iterations == other.iterations

    override fun hashCode(): Int = 31 * (31 * hash.contentHashCode() + salt.contentHashCode()) + iterations
}

/**
 * Hachage PBKDF2-HMAC-SHA256 salé et comparaison en temps constant (§7.2, MASVS-CRYPTO).
 */
class EmergencyPinVerifier(
    private val random: SecureRandom = SecureRandom(),
    private val iterations: Int = DEFAULT_ITERATIONS
) {
    fun isValidFormat(pin: CharArray): Boolean = pin.size in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun create(pin: CharArray): PinHash {
        require(isValidFormat(pin)) { "format de code invalide" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        return PinHash(derive(pin, salt, iterations), salt, iterations)
    }

    fun verify(pin: CharArray, stored: PinHash): Boolean {
        if (!isValidFormat(pin)) return false
        val candidate = derive(pin, stored.salt, stored.iterations)
        return MessageDigest.isEqual(candidate, stored.hash)
    }

    companion object {
        const val MIN_LENGTH = 6
        const val MAX_LENGTH = 12
        const val DEFAULT_ITERATIONS = 210_000
        private const val SALT_BYTES = 16
        private const val KEY_BITS = 256

        fun derive(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(pin, salt, iterations, KEY_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }
    }
}

/** Anti-force brute : délai exponentiel après 3 échecs (menace M08). */
object LockoutPolicy {
    const val FREE_ATTEMPTS = 3
    private val DELAYS_MS = longArrayOf(30_000, 60_000, 300_000, 900_000, 3_600_000)

    /** Délai imposé après le [failedAttempts]-ième échec consécutif. */
    fun delayAfter(failedAttempts: Int): Long {
        if (failedAttempts < FREE_ATTEMPTS) return 0
        val index = (failedAttempts - FREE_ATTEMPTS).coerceAtMost(DELAYS_MS.lastIndex)
        return DELAYS_MS[index]
    }
}
