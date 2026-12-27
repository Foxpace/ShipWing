package com.tomasrepcik.shipwing.app.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.accounts.manage.AccountsViewModel
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingViewModel
import com.tomasrepcik.shipwing.app.MainViewModel
import com.tomasrepcik.shipwing.introduction.IntroductionViewModel
import com.tomasrepcik.shipwing.diagnostics.DiagnosticsViewModel
import com.tomasrepcik.shipwing.settings.SettingsViewModel
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsViewModel
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf

class ShipWingModuleTest {
    @Test
    fun givenTheOfflineGraphWhenOpeningEveryScreenThenAllViewModelsResolve() {
        // GIVEN
        val graph = GlobalContext.get()
        val args = SavedStateHandle(
            mapOf(
                ApplicationDetailsViewModel.ACCOUNT_ID_ARG to "test",
                ApplicationDetailsViewModel.PACKAGE_ARG to "com.example.app",
            ),
        )
        val store = ViewModelStore()
        val factory = viewModelFactory {
            initializer { graph.get<MainViewModel>() }
            initializer { graph.get<IntroductionViewModel> { parametersOf(args) } }
            initializer { graph.get<AccountsViewModel>() }
            initializer { graph.get<OnboardingViewModel>() }
            initializer { graph.get<ApplicationsViewModel>() }
            initializer { graph.get<ApplicationDetailsViewModel> { parametersOf(args) } }
            initializer { graph.get<SettingsViewModel>() }
            initializer { graph.get<DiagnosticsViewModel>() }
        }

        // WHEN
        val screens = listOf(
            IntroductionViewModel::class,
            MainViewModel::class, AccountsViewModel::class, OnboardingViewModel::class, ApplicationsViewModel::class,
            ApplicationDetailsViewModel::class, SettingsViewModel::class, DiagnosticsViewModel::class,
        )

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val provider = ViewModelProvider.create(store, factory)
            val resolved = screens.map { provider[it]::class }
            store.clear()

            // THEN
            assertEquals(screens, resolved)
        }
    }
}
