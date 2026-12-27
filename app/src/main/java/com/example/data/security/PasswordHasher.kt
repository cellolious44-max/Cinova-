package com.example.data.security

import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class PasswordDigest(
    val hashBase64: String,
    val saltBase64: String,
    val iterations: Long = PasswordHasher.DEFAULT_ITERATIONS,
)

/**
 * Secure salted PBKDF2-HMAC-SHA256 password hashing.
 * Plaintext passwords are never stored in Firestore or hardcoded in client source.
 * Uses pure-Kotlin RFC 4648 Base64 so it works identically on API 24–37 and JVM unit tests.
 */
object PasswordHasher {
    const val DEFAULT_ITERATIONS = 100_000L
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    // Pre-derived PBKDF2-HMAC-SHA256 digest for initial admin bootstrap (no plaintext password in code).
    const val ADMIN_USERNAME = "cinovaadmin"
    const val INITIAL_ADMIN_SALT_B64 = "op0QyhUypJq3ZeHd2Qy9fw=="
    const val INITIAL_ADMIN_HASH_B64 = "DhILNrVysEt6RapwJgXNN2xgLa5Cx09kr1JKQsKqMk4="
    const val INITIAL_ADMIN_ITERATIONS = 100_000L

    private val secureRandom = SecureRandom()
    private val b64Alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun hashPassword(password: String, iterations: Long = DEFAULT_ITERATIONS): PasswordDigest {
        val salt = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(salt)
        val hash = pbkdf2(password.toCharArray(), salt, iterations.toInt())
        return PasswordDigest(
            hashBase64 = encodeBase64(hash),
            saltBase64 = encodeBase64(salt),
            iterations = iterations,
        )
    }

    fun verifyPassword(
        password: String,
        expectedHashBase64: String,
        saltBase64: String,
        iterations: Long,
    ): Boolean {
        return try {
            val salt = decodeBase64(saltBase64)
            val expected = decodeBase64(expectedHashBase64)
            val actual = pbkdf2(password.toCharArray(), salt, iterations.toInt())
            constantTimeEquals(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            try {
                SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
            } catch (_: NoSuchAlgorithmException) {
                pbkdf2HmacSha256Fallback(password, salt, iterations, KEY_LENGTH_BITS / 8)
            }
        } finally {
            spec.clearPassword()
        }
    }

    internal fun pbkdf2HmacSha256Fallback(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        dkLen: Int,
    ): ByteArray {
        val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
        passwordBytes.fill(0)

        val hLen = mac.macLength
        val blocks = (dkLen + hLen - 1) / hLen
        val output = ByteArray(blocks * hLen)
        val blockSalt = ByteArray(salt.size + 4)
        System.arraycopy(salt, 0, blockSalt, 0, salt.size)

        for (block in 1..blocks) {
            blockSalt[salt.size] = ((block shr 24) and 0xFF).toByte()
            blockSalt[salt.size + 1] = ((block shr 16) and 0xFF).toByte()
            blockSalt[salt.size + 2] = ((block shr 8) and 0xFF).toByte()
            blockSalt[salt.size + 3] = (block and 0xFF).toByte()

            var u = mac.doFinal(blockSalt)
            val t = u.copyOf()
            for (i in 1 until iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, output, (block - 1) * hLen, hLen)
        }
        return output.copyOf(dkLen)
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].toInt() xor b[i].toInt())
        }
        return diff == 0
    }

    internal fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val n = (b0 shl 16) or (b1 shl 8) or b2
            out.append(b64Alphabet[(n shr 18) and 0x3F])
            out.append(b64Alphabet[(n shr 12) and 0x3F])
            out.append(if (hasB1) b64Alphabet[(n shr 6) and 0x3F] else '=')
            out.append(if (hasB2) b64Alphabet[n and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    internal fun decodeBase64(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (clean.length / 4) * 3 - padding
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val v0 = b64Index(clean[i])
            val v1 = b64Index(clean[i + 1])
            val v2 = if (clean[i + 2] == '=') 0 else b64Index(clean[i + 2])
            val v3 = if (clean[i + 3] == '=') 0 else b64Index(clean[i + 3])
            val n = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
            if (outIdx < outLen) out[outIdx++] = ((n shr 16) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = ((n shr 8) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = (n and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun b64Index(c: Char): Int {
        val idx = b64Alphabet.indexOf(c)
        if (idx < 0) throw IllegalArgumentException("Invalid Base64 char: $c")
        return idx
    }
}
