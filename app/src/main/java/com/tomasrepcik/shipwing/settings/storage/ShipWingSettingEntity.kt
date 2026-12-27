package com.tomasrepcik.shipwing.settings.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId

@Entity(tableName = "shipwing_settings")
data class ShipWingSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

internal fun ShipWingSettingEntity.toSelectedTrack(): Pair<StoreAppPackageId, String>? {
    if (!key.startsWith(SELECTED_TRACK_PREFIX)) return null

    val accountAndPackage = key.removePrefix(SELECTED_TRACK_PREFIX).split('|', limit = 2)
    if (accountAndPackage.size != 2) return null

    val accountId = AccountId(accountAndPackage[0])
    val packageName = accountAndPackage[1]
    return StoreAppPackageId(accountId, packageName) to value
}

internal fun StoreAppPackageId.selectedTrackSettingKey(): String =
    "$SELECTED_TRACK_PREFIX${accountId.value}|$packageName"

private const val SELECTED_TRACK_PREFIX = "selected_track:"
