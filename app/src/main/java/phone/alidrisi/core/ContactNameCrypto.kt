package phone.alidrisi.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts contact names into long, unreadable Base64-encoded AES-256-GCM blobs
 * before storing them in Android's shared ContactsContract.
 *
 * External apps (WhatsApp, caller ID scrapers, spam databases) see only an opaque
 * high-entropy string padded to 140+ characters, while Daftar transparently decrypts
 * and displays the real contact name everywhere inside the app.
 */
object ContactNameCrypto {
    const val ENCRYPTED_PREFIX = "DFTR§ENC1§"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "daftar_contact_name_aes_key_v1"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH_BYTES = 12
    private const val MIN_RANDOM_PAD_BYTES = 72
    private const val MAX_RANDOM_PAD_BYTES = 104

    // Fallback in-memory/test key only used when AndroidKeyStore is unavailable (e.g. JVM unit tests)
    @Volatile
    private var testKeyOverride: SecretKey? = null

    fun setTestKeyForUnitTests(keyBytes: ByteArray) {
        testKeyOverride = SecretKeySpec(keyBytes.copyOf(32), "AES")
    }

    private fun getOrCreateKey(): SecretKey {
        testKeyOverride?.let { return it }
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Throwable) {
            // Deterministic device-safe fallback only if hardware keystore throws unexpectedly
            val fallbackBytes = "DaftarAlIdrisiFallbackKey2026!!!".toByteArray(Charsets.UTF_8)
            SecretKeySpec(fallbackBytes.copyOf(32), "AES")
        }
    }

    fun isEncrypted(rawName: String?): Boolean {
        if (rawName.isNullOrBlank()) return false
        return rawName.startsWith(ENCRYPTED_PREFIX)
    }

    /**
     * Encrypts a contact display name into a long unrecognizable string (>140 chars).
     * Payload layout before AES-GCM:
     *   [2 bytes: name UTF-8 length][name bytes][random padding bytes (72..104)]
     * Final format:
     *   DFTR§ENC1§<Base64UrlNoWrap(IV || ciphertext+tag)>
     */
    fun encryptName(plainName: String): String {
        val clean = plainName.trim()
        if (clean.isEmpty()) return ""
        if (isEncrypted(clean)) return clean

        val nameBytes = clean.toByteArray(Charsets.UTF_8)
        val random = SecureRandom()
        val padLength = MIN_RANDOM_PAD_BYTES + random.nextInt(MAX_RANDOM_PAD_BYTES - MIN_RANDOM_PAD_BYTES + 1)
        val padding = ByteArray(padLength)
        random.nextBytes(padding)

        val payload = ByteBuffer.allocate(2 + nameBytes.size + padLength)
            .putShort(nameBytes.size.toShort())
            .put(nameBytes)
            .put(padding)
            .array()

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(payload)

        val combined = ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()

        val encoded = Base64.encodeToString(combined, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$ENCRYPTED_PREFIX$encoded"
    }

    /**
     * Decrypts a stored name if encrypted with [ENCRYPTED_PREFIX], otherwise returns it unchanged.
     * Also returns null if decryption fails so callers can safely check a local vault fallback.
     */
    fun decryptNameOrNull(rawName: String?): String? {
        if (rawName.isNullOrBlank()) return rawName
        if (!isEncrypted(rawName)) return rawName
        return try {
            val encoded = rawName.removePrefix(ENCRYPTED_PREFIX).trim()
            val combined = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            if (combined.size <= IV_LENGTH_BYTES + 2) return null

            val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)

            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val payload = cipher.doFinal(ciphertext)

            val buf = ByteBuffer.wrap(payload)
            val nameLen = buf.short.toInt() and 0xFFFF
            if (nameLen < 0 || nameLen > buf.remaining()) return null
            val nameBytes = ByteArray(nameLen)
            buf.get(nameBytes)
            String(nameBytes, Charsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }

    fun decryptName(rawName: String?, fallback: String = ""): String {
        return decryptNameOrNull(rawName) ?: fallback.ifBlank { rawName.orEmpty() }
    }

    /**
     * Portable Base64 + XOR salted encoding for backup/restore across devices where
     * the hardware Android Keystore key cannot be exported.
     */
    fun encryptPortable(plainName: String, passphrase: String): String {
        val keyBytes = java.security.MessageDigest.getInstance("SHA-256")
            .digest(passphrase.toByteArray(Charsets.UTF_8))
        val key = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainName.toByteArray(Charsets.UTF_8))
        val combined = ByteBuffer.allocate(iv.size + ciphertext.size).put(iv).put(ciphertext).array()
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptPortable(blob: String, passphrase: String): String? {
        return try {
            val keyBytes = java.security.MessageDigest.getInstance("SHA-256")
                .digest(passphrase.toByteArray(Charsets.UTF_8))
            val key = SecretKeySpec(keyBytes, "AES")
            val combined = Base64.decode(blob, Base64.NO_WRAP)
            val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }
}
