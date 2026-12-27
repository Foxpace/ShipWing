package com.tomasrepcik.shipwing.accounts.onboarding

import android.os.Looper
import android.os.Handler
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ServiceAccountFileReaderTest {
    @Test
    fun givenAMainThreadCallerWhenAFileIsSelectedThenTheProviderIsReadOffTheMainThread() = runBlocking {
        // GIVEN
        val reader = ServiceAccountFileReader({
            assertNotEquals(Looper.getMainLooper().thread, Thread.currentThread())
            "{credentials}".byteInputStream()
        }, DefaultDispatchersProvider())
        // WHEN
        val result = withContext(Handler(Looper.getMainLooper()).asCoroutineDispatcher()) { reader.read("file") }
        // THEN
        assertEquals(AppResult.Success("{credentials}"), result)
    }
}
