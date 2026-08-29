package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.util.Base64
import java.security.MessageDigest
import java.util.Locale

internal fun ByteArray.calculateCertificateDigest(): CertificateDigest {
    val digest = MessageDigest.getInstance("SHA-256").digest(this)
    return CertificateDigest(
        hex = digest.joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) },
        base64 = Base64.encodeToString(digest, Base64.NO_WRAP),
        base64Url = Base64.encodeToString(digest, Base64.NO_WRAP or Base64.URL_SAFE).trimEnd('='),
    )
}
