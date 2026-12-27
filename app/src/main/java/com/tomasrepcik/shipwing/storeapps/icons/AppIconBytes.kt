package com.tomasrepcik.shipwing.storeapps.icons

class AppIconBytes private constructor(private val bytes: ByteArray) {
    fun copyBytes(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean =
        this === other || other is AppIconBytes && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    companion object {
        fun from(bytes: ByteArray): AppIconBytes = AppIconBytes(bytes.copyOf())
    }
}
