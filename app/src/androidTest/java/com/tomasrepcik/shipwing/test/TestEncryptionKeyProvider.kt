package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.security.EncryptionKey
import com.tomasrepcik.shipwing.core.security.EncryptionKeyProvider
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class TestEncryptionKeyProvider : EncryptionKeyProvider {
    private val keys = mutableMapOf<EncryptionKey, SecretKey>()

    @Synchronized
    override fun createIfMissing(key: EncryptionKey) {
        keys.getOrPut(key) {
            KeyGenerator.getInstance("AES").apply { init(KEY_BITS) }.generateKey()
        }
    }

    override fun existing(key: EncryptionKey): SecretKey? = keys[key]

    override fun delete(key: EncryptionKey) {
        keys.remove(key)
    }

    fun contains(key: EncryptionKey): Boolean = key in keys

    private companion object {
        private const val KEY_BITS = 256
    }
}
