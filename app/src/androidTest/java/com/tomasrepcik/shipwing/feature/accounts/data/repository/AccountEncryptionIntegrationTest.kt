package com.tomasrepcik.shipwing.feature.accounts.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.EncryptionKey
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.test.TestEncryptionKeyProvider
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountEncryptionIntegrationTest {
    private lateinit var database: ShipWingDatabase
    private lateinit var keys: TestEncryptionKeyProvider
    private lateinit var sut: RoomAccountRepository

    @Before
    fun prepare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        keys = TestEncryptionKeyProvider()
        sut = RoomAccountRepository(
            localAccounts = database.accountDao(),
            dataEncryption = DataEncryption(keys),
            dispatchers = TEST_DISPATCHERS,
            clock = CLOCK,
        )
    }

    @After
    fun cleanUp() {
        database.close()
    }

    @Test
    fun givenNoCredentialsWhenTheFirstGoogleAccountIsSavedThenItsKeyIsCreatedAndCredentialRoundTrips() =
        runBlocking {
            // GIVEN
            val email = "qa@example.com"
            val accessToken = "access-token"

            // WHEN
            val accountIdResult = sut.saveGoogleAccount(email, accessToken)
            val credentialResult = sut.credential((accountIdResult as AppResult.Success).value)

            // THEN
            assertTrue(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))
            val credential = (credentialResult as AppResult.Success).value as AccountCredential.GoogleOAuth
            assertEquals(email, credential.email)
            assertEquals(accessToken, credential.accessToken)
        }

    @Test
    fun givenAnExistingCredentialAndMissingKeyWhenAnotherAccountIsSavedThenTheKeyIsNotRecreated() =
        runBlocking {
            // GIVEN
            sut.saveGoogleAccount("first@example.com", "first-token")
            keys.delete(EncryptionKey.ACCOUNT_CREDENTIAL)

            // WHEN
            val accountSaveResult = sut.saveGoogleAccount("second@example.com", "second-token")

            // THEN
            assertTrue(accountSaveResult is AppResult.Failure)
            assertFalse(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))
            assertEquals(1, database.accountDao().all().size)
        }

    private companion object {
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-08-29T10:00:00Z"), ZoneOffset.UTC)
        val TEST_DISPATCHERS = object : DispatchersProvider {
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    }
}
