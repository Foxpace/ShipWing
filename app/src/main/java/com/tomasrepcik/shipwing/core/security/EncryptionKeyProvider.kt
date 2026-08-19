package com.tomasrepcik.shipwing.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

enum class EncryptionKey(val alias: String) {
    DATABASE_PASSPHRASE("shipwing.database.v1"),
    ACCOUNT_CREDENTIAL("shipwing.credentials.v1"),
    ARTIFACT_FILE("shipwing.artifacts.v1"),
}

interface EncryptionKeyProvider {
    fun getOrCreate(key: EncryptionKey): SecretKey
    fun existing(key: EncryptionKey): SecretKey?
    fun delete(key: EncryptionKey)
}

class AndroidEncryptionKeyProvider : EncryptionKeyProvider {
    override fun getOrCreate(key: EncryptionKey): SecretKey = existing(key) ?: KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        .apply {
            init(
                KeyGenParameterSpec.Builder(
                    key.alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
        }.generateKey()

    override fun existing(key: EncryptionKey): SecretKey? = keyStore().getKey(key.alias, null) as? SecretKey

    override fun delete(key: EncryptionKey) {
        keyStore().deleteEntry(key.alias)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_BITS = 256
    }
}
