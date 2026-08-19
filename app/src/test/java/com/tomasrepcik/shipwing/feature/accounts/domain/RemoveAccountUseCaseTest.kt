package com.tomasrepcik.shipwing.feature.accounts.domain

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RemoveAccountUseCaseTest {
    private val calls = mutableListOf<String>()
    private lateinit var sut: RemoveAccountUseCase

    @Before
    fun setUp() {
        calls.clear()
        sut = RemoveAccountUseCase(
            accounts = FakeAccounts(calls),
            downloads = FakeDownloads(calls),
            history = FakeHistory(calls),
            settings = FakeSettings(calls),
            authorization = RecordingAuthorization(calls),
        )
    }

    @Test
    fun `Given a Google account when removed then authorization is revoked before local data`() = runTest {
        // GIVEN
        val accountId = TestFixtures.accountId

        // WHEN
        val result = sut(accountId)

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf("revoke", "downloads", "history", "settings", "account"), calls)
    }

    private class RecordingAuthorization(
        private val calls: MutableList<String>,
    ) : GoogleAuthorizationRepository {
        override suspend fun revoke(email: String): AppResult<Unit> {
            assertEquals("qa@example.com", email)
            calls += "revoke"
            return AppResult.Success(Unit)
        }
    }

    private class FakeAccounts(private val calls: MutableList<String>) : AccountRepository {
        override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = emptyFlow()
        override suspend fun accounts(): AppResult<List<AccountProfile>> = AppResult.Success(emptyList())
        override suspend fun importServiceAccount(json: String): AppResult<AccountId> = error("Not used")
        override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
            error("Not used")

        override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = AppResult.Success(
            AccountCredential.GoogleOAuth("qa@example.com", "token"),
        )

        override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> = error("Not used")
        override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = error("Not used")
        override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = error("Not used")
        override suspend fun remove(accountId: AccountId): AppResult<Unit> {
            calls += "account"
            return AppResult.Success(Unit)
        }
    }

    private class FakeDownloads(private val calls: MutableList<String>) : DownloadRepository {
        override fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>> = emptyFlow()
        override fun observeStorageBytes(): Flow<Long> = emptyFlow()
        override suspend fun enqueueBuildDownload(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String> =
            error("Not used")

        override suspend fun delete(downloadId: String): AppResult<Unit> = error("Not used")
        override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> {
            calls += "downloads"
            return AppResult.Success(Unit)
        }

        override suspend fun cleanupExpired(): AppResult<Unit> = error("Not used")
        override suspend fun eraseAll(): AppResult<Unit> = error("Not used")
    }

    private class FakeHistory(private val calls: MutableList<String>) : HistoryRepository {
        override fun observeHistory(): Flow<AppResult<List<InstallationHistory>>> = emptyFlow()
        override suspend fun record(attempt: InstallationAttempt): AppResult<Unit> = error("Not used")
        override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> {
            calls += "history"
            return AppResult.Success(Unit)
        }

        override suspend fun cleanup(): AppResult<Unit> = error("Not used")
    }

    private class FakeSettings(private val calls: MutableList<String>) : SettingsRepository {
        override fun observeSettings(): Flow<AppResult<AppSettings>> = emptyFlow()
        override fun observeApplicationNotifications(
            identity: AppIdentity,
        ): Flow<AppResult<ApplicationNotificationPreferences>> = emptyFlow()

        override suspend fun settings(): AppResult<AppSettings> = error("Not used")
        override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> = error("Not used")
        override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> = error("Not used")
        override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> = error("Not used")
        override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = error("Not used")
        override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> = error("Not used")
        override suspend fun setTrackNotifications(
            trackType: TrackType,
            status: NotificationStatus,
        ): AppResult<Unit> =
            error("Not used")

        override suspend fun setApplicationNotifications(
            identity: AppIdentity,
            preferences: NotificationPreferences?,
        ): AppResult<Unit> = error("Not used")

        override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> {
            calls += "settings"
            return AppResult.Success(Unit)
        }
    }
}
