package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import java.time.Instant

@Entity(
    tableName = "store_app_packages",
    primaryKeys = ["accountId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StoreAppPackageEntity(
    val accountId: String,
    val packageName: String,
    val storeAppName: String,
    val isFavorite: Boolean,
    val installedVersionCode: Long?,
    val latestVersionCode: Long?,
    val lastUpdatedAtEpochMillis: Long?,
    val hasNotificationBaseline: Boolean,
)

fun StoreAppPackageEntity.toDomain(accountLabel: String) = StoreAppPackage(
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    displayName = storeAppName,
    accountLabel = accountLabel,
    isFavorite = isFavorite,
    installedVersionCode = installedVersionCode,
    latestVersionCode = latestVersionCode,
    lastUpdatedAt = lastUpdatedAtEpochMillis?.let(Instant::ofEpochMilli),
)
