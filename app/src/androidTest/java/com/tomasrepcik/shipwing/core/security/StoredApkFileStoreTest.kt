package com.tomasrepcik.shipwing.core.security

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileMetadata
import com.tomasrepcik.shipwing.test.TestEncryptionKeyProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoredApkFileStoreTest {
    private lateinit var testDirectory: File
    private lateinit var keys: TestEncryptionKeyProvider
    private lateinit var sut: StoredApkFileStore

    @Before
    fun prepare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        testDirectory = File(context.cacheDir, "stored-apk-test-${UUID.randomUUID()}").apply { mkdirs() }
        val testContext = object : ContextWrapper(context) {
            override fun getFilesDir(): File = testDirectory
        }
        keys = TestEncryptionKeyProvider()
        sut = StoredApkFileStore(testContext, DataEncryption(keys))
    }

    @After
    fun cleanUp() {
        testDirectory.deleteRecursively()
    }

    @Test
    fun givenNoStoredApkFilesWhenTheFirstFileIsWrittenThenItsKeyIsCreatedAndPlaintextRoundTrips() =
        runBlocking {
            // GIVEN
            val storedApkFileKey = storedApkFileKey()
            val plaintext = byteArrayOf(1, 2, 3, 4)

            // WHEN
            val writeResult = sut.write(
                storedApkFileKey,
                ByteArrayInputStream(plaintext),
            ) {}
            val readResult = read(storedApkFileKey)

            // THEN
            assertTrue(writeResult is AppResult.Success)
            assertTrue(keys.contains(EncryptionKey.APK_FILE))
            assertArrayEquals(plaintext, (readResult as AppResult.Success).value)
        }

    @Test
    fun givenAnExistingFileAndMissingKeyWhenAnotherFileIsWrittenThenTheKeyIsNotRecreated() = runBlocking {
        // GIVEN
        val existingFileKey = storedApkFileKey()
        sut.write(existingFileKey, ByteArrayInputStream(byteArrayOf(1))) {}
        keys.delete(EncryptionKey.APK_FILE)

        // WHEN
        val writeResult = sut.write(
            storedApkFileKey(),
            ByteArrayInputStream(byteArrayOf(2)),
        ) {}

        // THEN
        assertTrue(writeResult is AppResult.Failure)
        assertFalse(keys.contains(EncryptionKey.APK_FILE))
        assertTrue(encryptedFile(existingFileKey).exists())
    }

    @Test
    fun givenTamperedCiphertextWhenTheFileIsReadThenAuthenticationFailsAndTheFileIsDeleted() = runBlocking {
        // GIVEN
        val storedApkFileKey = storedApkFileKey()
        sut.write(storedApkFileKey, ByteArrayInputStream(byteArrayOf(1, 2, 3))) {}
        tamper(encryptedFile(storedApkFileKey))

        // WHEN
        val readResult = read(storedApkFileKey)

        // THEN
        assertTrue(readResult is AppResult.Failure)
        assertFalse(encryptedFile(storedApkFileKey).exists())
    }

    @Test
    fun givenDifferentMetadataWhenTheFileIsReadThenAuthenticationFailsAndTheFileIsDeleted() = runBlocking {
        // GIVEN
        val storedApkFileKey = storedApkFileKey()
        sut.write(storedApkFileKey, ByteArrayInputStream(byteArrayOf(1, 2, 3))) {}
        val mismatchedFileKey = storedApkFileKey.copy(
            metadata = storedApkFileKey.metadata.copy(packageName = "com.example.other"),
        )

        // WHEN
        val readResult = read(mismatchedFileKey)

        // THEN
        assertTrue(readResult is AppResult.Failure)
        assertFalse(encryptedFile(storedApkFileKey).exists())
    }

    private fun read(storedApkFileKey: StoredApkFileKey): AppResult<ByteArray> =
        sut.read(storedApkFileKey) { plaintextInput ->
            AppResult.Success(plaintextInput.readBytes())
        }

    private fun storedApkFileKey() = StoredApkFileKey(
        id = StoredApkFileId.create(),
        metadata = StoredApkFileMetadata(
            accountId = "account",
            packageName = "com.example.app",
            versionCode = 1,
            expectedDigest = "digest",
        ),
    )

    private fun encryptedFile(storedApkFileKey: StoredApkFileKey): File =
        testDirectory.resolve("encrypted-apks/${storedApkFileKey.id.value}.swa")

    private fun tamper(encryptedFile: File) {
        RandomAccessFile(encryptedFile, "rw").use { encryptedFileAccess ->
            val lastBytePosition = encryptedFileAccess.length() - 1
            encryptedFileAccess.seek(lastBytePosition)
            val lastByte = encryptedFileAccess.read()
            encryptedFileAccess.seek(lastBytePosition)
            encryptedFileAccess.write(lastByte xor 1)
        }
    }
}
