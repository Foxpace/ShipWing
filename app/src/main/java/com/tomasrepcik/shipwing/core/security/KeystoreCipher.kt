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
            val ciphertext = cipher.doFinal(value)
            listOf(
                ENVELOPE_VERSION,
                Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
                Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ).joinToString(SEPARATOR)
        }

    fun decrypt(alias: String, envelope: String, associatedData: ByteArray = byteArrayOf()): AppResult<ByteArray> =
        appResultOf(::storageError) {
            val parts = envelope.split(SEPARATOR)
            require(parts.size == ENVELOPE_PARTS && parts.first() == ENVELOPE_VERSION) {
                "Unsupported encrypted envelope"
            }
            val key = existingKey(alias) ?: error("Secure key is missing or invalidated")
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val nonce = Base64.decode(parts[1], Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(associatedData)
            cipher.doFinal(Base64.decode(parts[2], Base64.NO_WRAP))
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
        private const val SEPARATOR = ":"
        private const val ENVELOPE_PARTS = 3
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128

        fun aad(value: String): ByteArray = value.toByteArray(StandardCharsets.UTF_8)
    }
}
