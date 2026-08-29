package com.tomasrepcik.shipwing.app.di

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.work.WorkerParameters
import com.tomasrepcik.shipwing.core.common.AppResult
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify

@OptIn(KoinExperimentalAPI::class)
class ShipWingModuleTest {
    @Test
    fun `Given the app module when Koin verifies it then every dependency is defined`() {
        // GIVEN
        val platformTypes = listOf(
            Context::class,
            SavedStateHandle::class,
            WorkerParameters::class,
            AppResult::class,
            Function2::class,
            Function3::class,
        )

        // WHEN
        shipWingModule.verify(
            extraTypes = platformTypes,
        )
    }
}
