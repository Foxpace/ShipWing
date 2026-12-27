package com.tomasrepcik.shipwing.accounts.storage

import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.EncryptionKey
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.testing.InMemoryEncryptionKeyProvider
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
    private lateinit var keys: InMemoryEncryptionKeyProvider
    private lateinit var sut: RoomAccountRepository

    @Before
    fun prepare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        keys = InMemoryEncryptionKeyProvider()
        sut = RoomAccountRepository(
            localAccounts = database.accountDao(),
            dataEncryption = DataEncryption(keys),
            dispatchers = TEST_DISPATCHERS,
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

            // WHEN
            val accountIdResult = sut.saveGoogleAccount(email)
            val credentialResult = sut.credential((accountIdResult as AppResult.Success).value)

            // THEN
            assertTrue(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))
            val credential = (credentialResult as AppResult.Success).value as AccountCredential.GoogleOAuth
            assertEquals(email, credential.email)
        }

    @Test
    fun givenAnExistingCredentialAndMissingKeyWhenAnotherAccountIsSavedThenTheKeyIsNotRecreated() =
        runBlocking {
            // GIVEN
            sut.saveGoogleAccount("first@example.com")
            keys.delete(EncryptionKey.ACCOUNT_CREDENTIAL)

            // WHEN
            val accountSaveResult = sut.saveGoogleAccount("second@example.com")

            // THEN
            assertTrue(accountSaveResult is AppResult.Failure)
            assertFalse(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))
            assertEquals(1, database.accountDao().all().size)
        }

    @Test
    fun givenAPreviouslySavedTokenWhenReadingGoogleCredentialsThenOnlyTheEmailRemains() = runBlocking {
        // GIVEN
        val email = "qa@example.com"
        val id = (sut.saveGoogleAccount(email) as AppResult.Success).value
        val encryption = DataEncryption(keys)
        val key = EncryptionKey.ACCOUNT_CREDENTIAL
        val associatedData = DataEncryption.encodeAssociatedData(id.value)
        val oldJson = """{"type":"google_oauth","client_email":"$email","access_token":"old-token"}"""
        val oldPayload = encryption.encrypt(key, oldJson.encodeToByteArray(), associatedData) as AppResult.Success
        val account = database.accountDao().all().single()
        database.accountDao().upsert(account.copy(encryptedCredential = oldPayload.value))

        // WHEN
        val credential = sut.credential(id)

        // THEN
        assertEquals(AppResult.Success(AccountCredential.GoogleOAuth(email)), credential)
        val updated = database.accountDao().all().single()
        val plaintext = encryption.decrypt(key, updated.encryptedCredential, associatedData) as AppResult.Success
        assertEquals(AccountCredential.GoogleOAuth(email).encode(), plaintext.value.decodeToString())
        assertEquals(account.copy(encryptedCredential = updated.encryptedCredential), updated)
    }

    private companion object {
        val TEST_DISPATCHERS = DefaultDispatchersProvider()
    }
}
