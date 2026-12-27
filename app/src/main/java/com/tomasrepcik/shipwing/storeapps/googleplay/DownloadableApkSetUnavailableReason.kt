package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.AppErrorCode

enum class DownloadableApkSetUnavailableReason(val errorCode: AppErrorCode) {
    NO_APKS(AppErrorCode.NOT_FOUND),
    ASSET_DELIVERY(AppErrorCode.VALIDATION),
    NO_COMPATIBLE_VARIANT(AppErrorCode.VALIDATION),
    DYNAMIC_FEATURE(AppErrorCode.VALIDATION),
}
