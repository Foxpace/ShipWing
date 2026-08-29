package com.tomasrepcik.shipwing.feature.accounts.data

import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoDto
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.data.repository.GoogleAccountAuthorizationRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleAccountAuthorizationRepositoryTest {
    @Test
    fun `Given a Google token when email is loaded then a bearer request returns the profile`() = runTest {
        // GIVEN
        val remoteUserInfoService = FakeUserInfoService(GoogleUserInfoDto(email = "qa@example.com"))
        val repository = GoogleAccountAuthorizationRepository(
            unusedAuthorizationClient(),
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
            unusedAuthorizationClient(),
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

    private fun unusedAuthorizationClient(): AuthorizationClient = Proxy.newProxyInstance(
        AuthorizationClient::class.java.classLoader,
        arrayOf(AuthorizationClient::class.java),
    ) { _, method, _ -> error("AuthorizationClient.${method.name} was not expected") } as AuthorizationClient

    private class FakeUserInfoService(
        private val remoteUserInfo: GoogleUserInfoDto,
    ) : GoogleUserInfoService {
        var authorization: String? = null

        override suspend fun fetchUserInfo(authorization: String): GoogleUserInfoDto {
            this.authorization = authorization
            return remoteUserInfo
        }
    }
}
