package com.tomasrepcik.shipwing.feature.applications.data.remote

internal data class DeviceProfile(
    val sdkVersion: Int,
    val supportedAbis: List<String>,
    val densityDpi: Int,
)
