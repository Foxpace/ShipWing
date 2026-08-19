package com.tomasrepcik.shipwing.core.security

import java.io.DataInputStream
import java.io.DataOutputStream

internal data class ArtifactHeader(
    val wrappedKey: String,
    val nonce: ByteArray,
) {
    fun writeTo(output: DataOutputStream) {
        output.writeInt(MAGIC)
        output.writeByte(FORMAT_VERSION)
        output.writeUTF(wrappedKey)
        output.writeInt(nonce.size)
        output.write(nonce)
    }

    companion object {
        private const val MAGIC = 0x53574150
        private const val FORMAT_VERSION = 1
        private const val MIN_NONCE_BYTES = 12
        private const val MAX_NONCE_BYTES = 32

        fun readFrom(input: DataInputStream): ArtifactHeader {
            require(input.readInt() == MAGIC) { "Encrypted artifact header is invalid" }
            require(input.readByte().toInt() == FORMAT_VERSION) { "Encrypted artifact version is unsupported" }
            val wrappedKey = input.readUTF()
            val nonceSize = input.readInt()
            require(nonceSize in MIN_NONCE_BYTES..MAX_NONCE_BYTES) { "Encrypted artifact nonce is invalid" }
            val nonce = ByteArray(nonceSize).also(input::readFully)
            return ArtifactHeader(wrappedKey, nonce)
        }
    }
}
