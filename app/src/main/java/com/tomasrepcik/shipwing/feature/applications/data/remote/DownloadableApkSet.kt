package com.tomasrepcik.shipwing.feature.applications.data.remote

data class DownloadableApkSet(
    val downloadUrls: List<String>,
    val certificateSha256Hash: String?,
)
