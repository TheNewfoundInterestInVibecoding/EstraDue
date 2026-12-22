package app.phosphor.tracker.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Local AES-256-GCM encrypted backup envelope with PBKDF2WithHmacSHA256 key derivation.
 * Format: "PHOSPHOR_ENC_V1:" + base64(salt[16] || iv[12] || ciphertext+tag)
 */
object BackupCrypto {
    private const val PREFIX = "PHOSPHOR_ENC_V1:"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 100_000

    fun isEncrypted(payload: String): Boolean = payload.trimStart().startsWith(PREFIX)

    fun encrypt(plainJson: String, passphrase: String): String {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(salt.size + iv.size + ct.size)
        System.arraycopy(salt, 0, combined, 0, salt.size)
        System.arraycopy(iv, 0, combined, salt.size, iv.size)
        System.arraycopy(ct, 0, combined, salt.size + iv.size, ct.size)
        return PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decrypt(payload: String, passphrase: String): String {
        val trimmed = payload.trim()
        require(trimmed.startsWith(PREFIX)) { "Invalid backup header" }
        val raw = Base64.decode(trimmed.removePrefix(PREFIX), Base64.NO_WRAP)
        require(raw.size > SALT_LEN + IV_LEN + 16) { "Corrupted backup payload" }
        val salt = raw.copyOfRange(0, SALT_LEN)
        val iv = raw.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val ct = raw.copyOfRange(SALT_LEN + IV_LEN, raw.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
