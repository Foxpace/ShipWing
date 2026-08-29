package com.tomasrepcik.shipwing.storeapps.googleplay

data class DownloadableApkSet(
    val downloadUrls: List<String>,
    val certificateSha256Hash: String?,
)
