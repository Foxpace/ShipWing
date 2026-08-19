package com.tomasrepcik.shipwing.feature.accounts.data

import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoDto
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.data.repository.RetrofitGoogleProfileRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RetrofitGoogleProfileRepositoryTest {
    @Test
    fun `Given a Google token when email is loaded then a bearer request returns the profile`() = runTest {
        // GIVEN
        val service = FakeUserInfoService(GoogleUserInfoDto(email = "qa@example.com"))
        val repository = RetrofitGoogleProfileRepository(service)

        // WHEN
        val result = repository.email("access-token")

        // THEN
        assertEquals("Bearer access-token", service.authorization)
        assertEquals("qa@example.com", (result as AppResult.Success).value)
    }

    @Test
    fun `Given a Google profile without an email when it is loaded then validation fails`() = runTest {
        // GIVEN
        val repository = RetrofitGoogleProfileRepository(FakeUserInfoService(GoogleUserInfoDto()))

        // WHEN
        val result = repository.email("access-token")

        // THEN
        assertEquals(AppErrorCode.VALIDATION, (result as AppResult.Failure).error.code)
    }

    private class FakeUserInfoService(
        private val result: GoogleUserInfoDto,
    ) : GoogleUserInfoService {
        var authorization: String? = null

        override suspend fun userInfo(authorization: String): GoogleUserInfoDto {
            this.authorization = authorization
            return result
        }
    }
}
