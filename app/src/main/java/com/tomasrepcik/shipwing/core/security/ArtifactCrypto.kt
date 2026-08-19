package com.tomasrepcik.shipwing.core.security

import java.io.InputStream
import java.io.OutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal class ArtifactCrypto {
    data class EncryptingStream(
        val stream: CipherOutputStream,
        val nonce: ByteArray,
    )

    fun createEncryptingStream(output: OutputStream, key: ByteArray): EncryptingStream {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, KEY_ALGORITHM))
        return EncryptingStream(CipherOutputStream(output, cipher), cipher.iv)
    }

    fun createDecryptingStream(input: InputStream, key: ByteArray, nonce: ByteArray): InputStream {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, KEY_ALGORITHM),
            GCMParameterSpec(GCM_TAG_BITS, nonce),
        )
        return CipherInputStream(input, cipher)
    }

    private companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_ALGORITHM = "AES"
        private const val GCM_TAG_BITS = 128
    }
}
