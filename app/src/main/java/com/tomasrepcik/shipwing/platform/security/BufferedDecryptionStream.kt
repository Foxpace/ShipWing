package com.tomasrepcik.shipwing.platform.security

import java.io.IOException
import java.io.InputStream
import java.security.GeneralSecurityException
import javax.crypto.Cipher

/** Avoids a Keystore IPC operation for every tiny CipherInputStream input buffer. */
internal class BufferedDecryptionStream(
    private val input: InputStream,
    private val cipher: Cipher,
) : InputStream() {
    private val encrypted = ByteArray(64 * 1024)
    private var plaintext = byteArrayOf()
    private var position = 0
    private var finished = false
    private var closed = false
    private var failure: IOException? = null

    override fun read(): Int {
        val single = ByteArray(1)
        return if (read(single, 0, 1) < 0) -1 else single[0].toInt() and UNSIGNED_BYTE_MASK
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val error = if (closed) IOException("Decryption stream is closed") else failure
        if (error != null) throw error
        val negativeRange = offset < 0 || length < 0
        if (negativeRange || offset > buffer.size - length) {
            throw IndexOutOfBoundsException("Invalid decryption read range")
        }
        if (length == 0) return 0
        while (position == plaintext.size) {
            if (finished) return -1
            decryptNextBlock()
        }
        val count = minOf(length, plaintext.size - position)
        plaintext.copyInto(buffer, offset, position, position + count)
        position += count
        return count
    }

    private fun decryptNextBlock() {
        plaintext.fill(0)
        plaintext = byteArrayOf()
        position = 0
        try {
            plaintext = decryptNextEncryptedBlock()
        } catch (cause: GeneralSecurityException) {
            finished = true
            val error = IOException("Encrypted payload authentication failed", cause)
            failure = error
            throw error
        }
    }

    private fun decryptNextEncryptedBlock(): ByteArray {
        val encryptedByteCount = input.read(encrypted)
        if (encryptedByteCount >= 0) return cipher.update(encrypted, 0, encryptedByteCount) ?: byteArrayOf()

        finished = true
        return cipher.doFinal()
    }

    override fun close() {
        if (closed) return
        closed = true
        plaintext.fill(0)
        encrypted.fill(0)
        input.close()
    }
}

private const val UNSIGNED_BYTE_MASK = 0xff
