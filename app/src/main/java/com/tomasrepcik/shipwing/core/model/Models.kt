package com.tomasrepcik.shipwing.core.model

import java.time.Instant

@JvmInline
value class AccountId(val value: String)

enum class AccountType { GOOGLE, SERVICE_ACCOUNT }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AccountProfile(
    val id: AccountId,
    val label: String,
    val type: AccountType,
    val email: String,
    val isConnected: Boolean,
    val lastSyncedAt: Instant?,
)

data class AppIdentity(
    val accountId: AccountId,
    val packageName: String,
)

data class ApplicationSummary(
    val identity: AppIdentity,
    val name: String,
    val accountLabel: String,
    val isFavorite: Boolean,
    val installedVersionCode: Long?,
    val latestVersionCode: Long?,
    val lastUpdatedAt: Instant?,
)

enum class TrackType { INTERNAL, CLOSED, OPEN, PRODUCTION }

enum class BuildState {
    AVAILABLE,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLED,
    UPDATE,
    REINSTALL,
    DOWNGRADE,
    INCOMPATIBLE,
    UNAVAILABLE,
    FAILED,
}

data class ReleaseBuild(
    val identity: AppIdentity,
    val accountLabel: String,
    val applicationName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val state: BuildState,
    val compatibilityExplanation: String?,
    val releaseNotes: String,
    val downloadSizeBytes: Long?,
    val artifactUrls: List<String>,
    val discoveredAt: Instant,
    val expectedCertificateSha256: String? = null,
)

enum class DownloadState { QUEUED, DOWNLOADING, DOWNLOADED, FAILED }

data class DownloadRecord(
    val id: String,
    val identity: AppIdentity,
    val applicationName: String,
    val track: String,
    val versionCode: Long,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val expiresAt: Instant?,
    val failureMessage: String?,
)

enum class InstallAction { INSTALL, UPDATE, REINSTALL, DOWNGRADE }

enum class InstallResult { COMPLETED, CANCELLED, FAILED }

data class InstallationHistory(
    val id: Long,
    val identity: AppIdentity,
    val applicationName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val timestamp: Instant,
    val action: InstallAction,
    val result: InstallResult,
    val errorCode: String?,
    val safeDiagnostic: String?,
)

data class AppSettings(
    val privacyLockEnabled: Boolean = false,
    val allowCellularMetadata: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notifications: NotificationPreferences = NotificationPreferences(),
)

data class NotificationPreferences(
    val internal: Boolean = true,
    val closed: Boolean = true,
    val open: Boolean = true,
    val production: Boolean = false,
) {
    fun enabledFor(trackType: TrackType): Boolean = when (trackType) {
        TrackType.INTERNAL -> internal
        TrackType.CLOSED -> closed
        TrackType.OPEN -> open
        TrackType.PRODUCTION -> production
    }
}

data class ApplicationNotificationPreferences(
    val usesOverride: Boolean = false,
    val rules: NotificationPreferences = NotificationPreferences(),
)

data class ReleaseKey(
    val accountId: AccountId,
    val packageName: String,
    val track: String,
    val versionCode: Long,
)
