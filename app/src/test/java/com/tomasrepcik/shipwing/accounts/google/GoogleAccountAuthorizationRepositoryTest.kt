package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleAccountAuthorizationRepositoryTest {
    @Test
    fun `Given a Google token when email is loaded then a bearer request returns the profile`() = runTest {
        // GIVEN
        val remoteUserInfoService = FakeUserInfoService(GoogleUserInfoDto(email = "qa@example.com"))
        val repository = GoogleAccountAuthorizationRepository(
            { error("No authorization needed for a profile lookup") },
            remoteUserInfoService,
        )

        // WHEN
        val googleAccountEmailResult = repository.loadEmailAddress("access-token")

        // THEN
        assertEquals("Bearer access-token", remoteUserInfoService.authorization)
        assertEquals("qa@example.com", (googleAccountEmailResult as AppResult.Success).value)
    }

    @Test
    fun `Given a Google profile without an email when it is loaded then validation fails`() = runTest {
        // GIVEN
        val repository = GoogleAccountAuthorizationRepository(
            { error("No authorization needed for a profile lookup") },
            FakeUserInfoService(GoogleUserInfoDto()),
        )

        // WHEN
        val googleAccountEmailResult = repository.loadEmailAddress("access-token")

        // THEN
        assertEquals(
            AppErrorCode.VALIDATION,
            (googleAccountEmailResult as AppResult.Failure).error.code,
        )
    }

    private class FakeUserInfoService(
        private val remoteUserInfo: GoogleUserInfoDto,
    ) : GoogleUserInfoService {
        var authorization: String? = null
            private set

        override suspend fun fetchUserInfo(authorization: String): GoogleUserInfoDto {
            this.authorization = authorization
            return remoteUserInfo
        }
    }
}
