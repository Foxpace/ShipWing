package com.tomasrepcik.shipwing.platform.security

enum class EncryptionKey(val alias: String) {
    DATABASE_PASSPHRASE("shipwing.database.v1"),
    ACCOUNT_CREDENTIAL("shipwing.credentials.v1"),
    APK_FILE("shipwing.apk_files.v1"),
}
