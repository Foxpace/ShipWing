package com.tomasrepcik.shipwing.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreCipher {
    fun encrypt(alias: String, value: ByteArray, associatedData: ByteArray = byteArrayOf()): AppResult<String> =
        appResultOf(::storageError) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(alias))
            cipher.updateAAD(associatedData)
            KeystoreEnvelope(
                version = ENVELOPE_VERSION,
                nonce = cipher.iv,
                ciphertext = cipher.doFinal(value),
            ).encode()
        }

    fun decrypt(alias: String, envelope: String, associatedData: ByteArray = byteArrayOf()): AppResult<ByteArray> =
        appResultOf(::storageError) {
            val encrypted = KeystoreEnvelope.decode(envelope)
            val key = existingKey(alias) ?: error("Secure key is missing or invalidated")
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, encrypted.nonce))
            cipher.updateAAD(associatedData)
            cipher.doFinal(encrypted.ciphertext)
        }

    fun deleteKey(alias: String): AppResult<Unit> = appResultOf(::storageError) {
        keyStore().deleteEntry(alias)
    }

    private fun getOrCreateKey(alias: String): SecretKey = existingKey(alias) ?: KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        .apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
        }.generateKey()

    private fun existingKey(alias: String): SecretKey? = keyStore().getKey(alias, null) as? SecretKey

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Keystore encryption operation failed",
        cause = throwable,
    )

    companion object {
        const val CREDENTIAL_ALIAS = "shipwing.credentials.v1"
        const val DATABASE_ALIAS = "shipwing.database.v1"
        const val ARTIFACT_ALIAS = "shipwing.artifacts.v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENVELOPE_VERSION = "v1"
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128

        fun aad(value: String): ByteArray = value.toByteArray(StandardCharsets.UTF_8)
    }
}

private data class KeystoreEnvelope(
    val version: String,
    val nonce: ByteArray,
    val ciphertext: ByteArray,
) {
    fun encode(): String = listOf(
        version,
        Base64.encodeToString(nonce, Base64.NO_WRAP),
        Base64.encodeToString(ciphertext, Base64.NO_WRAP),
    ).joinToString(SEPARATOR)

    companion object {
        private const val CURRENT_VERSION = "v1"
        private const val SEPARATOR = ":"
        private const val ENVELOPE_PARTS = 3

        fun decode(value: String): KeystoreEnvelope {
            val parts = value.split(SEPARATOR)
            require(parts.size == ENVELOPE_PARTS) { "Encrypted envelope must contain version, nonce, and ciphertext" }
            val (version, encodedNonce, encodedCiphertext) = parts
            require(version == CURRENT_VERSION) { "Unsupported encrypted envelope version" }
            return KeystoreEnvelope(
                version = version,
                nonce = Base64.decode(encodedNonce, Base64.NO_WRAP),
                ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP),
            )
        }
    }
}
