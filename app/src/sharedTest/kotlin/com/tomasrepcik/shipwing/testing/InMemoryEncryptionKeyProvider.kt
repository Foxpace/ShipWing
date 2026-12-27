package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.security.EncryptionKey
import com.tomasrepcik.shipwing.platform.security.EncryptionKeyProvider
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class InMemoryEncryptionKeyProvider : EncryptionKeyProvider {
    private val keys = mutableMapOf<EncryptionKey, SecretKey>()

    @Synchronized
    override fun createIfMissing(key: EncryptionKey) {
        if (key in keys) return
        keys[key] = KeyGenerator.getInstance("AES").apply { init(KEY_BITS) }.generateKey()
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
