package com.nexora.x.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed AES-256-GCM helper.
 * Wrapped safely so OEM Keystore/TEE issues never crash app startup.
 */
object KeystoreCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "nexora_x_master_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    @Volatile
    private var cachedReady: Boolean? = null

    fun isAvailable(): Boolean {
        cachedReady?.let { return it }
        return runCatching {
            getOrCreateKey()
            true
        }.getOrDefault(false).also { cachedReady = it }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val buffer = ByteBuffer.allocate(1 + iv.size + encrypted.size)
            buffer.put(iv.size.toByte())
            buffer.put(iv)
            buffer.put(encrypted)
            "NX1:" + Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
        }.getOrDefault(plainText)
    }

    fun decrypt(cipherText: String): String {
        if (cipherText.isEmpty()) return ""
        if (!cipherText.startsWith("NX1:")) return cipherText
        return runCatching {
            val raw = Base64.decode(cipherText.removePrefix("NX1:"), Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(raw)
            val ivLen = buffer.get().toInt()
            if (ivLen != IV_SIZE) return ""
            val iv = ByteArray(ivLen).also { buffer.get(it) }
            val body = ByteArray(buffer.remaining()).also { buffer.get(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun encryptBytes(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return ByteBuffer.allocate(4 + iv.size + body.size)
            .put("NXB1".toByteArray(Charsets.US_ASCII))
            .put(iv)
            .put(body)
            .array()
    }

    fun decryptBytes(data: ByteArray): ByteArray {
        require(data.size > 4 + IV_SIZE) { "Invalid encrypted backup header" }
        val magic = String(data, 0, 4, Charsets.US_ASCII)
        require(magic == "NXB1") { "Unrecognized backup format" }
        val iv = data.copyOfRange(4, 4 + IV_SIZE)
        val body = data.copyOfRange(4 + IV_SIZE, data.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }
}
