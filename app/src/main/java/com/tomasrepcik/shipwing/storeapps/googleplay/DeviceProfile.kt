package com.tomasrepcik.shipwing.storeapps.googleplay

internal data class DeviceProfile(
    val sdkVersion: Int,
    val supportedAbis: List<String>,
    val densityDpi: Int,
)
