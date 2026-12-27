package com.tomasrepcik.shipwing.architecture

import com.tomasrepcik.shipwing.accounts.AccountDataRemover
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.ConnectAccountUseCase
import com.tomasrepcik.shipwing.accounts.RemoveAccountUseCase
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.PrepareBuildForInstallationUseCase
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationQueue
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsViewModel
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkflowArchitectureTest {
    @Test
    fun `Given account changes when saving or removing a profile then only the owning use case calls storage`() {
        // GIVEN
        val accounts = AccountRepository::class.java

        // WHEN
        val google = callersOf(accounts, AccountRepository::saveGoogleAccount.name)
        val service = callersOf(accounts, AccountRepository::importServiceAccount.name)
        val removal = callersOf(AccountDataRemover::class.java, AccountDataRemover::removeAccountData.name)

        // THEN
        assertEquals("Google connection", setOf(ConnectAccountUseCase::class.java.name), google)
        assertEquals("Service account import", setOf(ConnectAccountUseCase::class.java.name), service)
        assertEquals("Account removal", setOf(RemoveAccountUseCase::class.java.name), removal)
    }

    @Test
    fun `Given a metadata refresh when contacting Play then the refresh use case owns the request`() {
        // GIVEN
        val apps = StoreAppRepository::class.java

        // WHEN
        val refresh = callersOf(apps, StoreAppRepository::refresh.name)

        // THEN
        assertEquals(setOf(RefreshStoreAppsUseCase::class.java.name), refresh)
    }

    @Test
    fun `Given either app screen when installing then both delegate to the same app management workflow`() {
        // GIVEN
        val queueType = PackageInstallationQueue::class.java
        val screens = setOf(ApplicationsViewModel::class.java.name, ApplicationDetailsViewModel::class.java.name)

        // WHEN
        val install = callersOf(ManageStoreAppUseCase::class.java, ManageStoreAppUseCase::install.name)
        val download = callersOf(DownloadRepository::class.java, DownloadRepository::downloadBuild.name)
        val queue = callersOf(queueType, PackageInstallationQueue::install.name)
        val uninstall = callersOf(queueType, PackageInstallationQueue::uninstall.name)

        // THEN
        assertEquals("Install actions", screens, install)
        assertEquals("APK downloads", setOf(PrepareBuildForInstallationUseCase::class.java.name), download)
        assertEquals("Queued installs", setOf(ManageStoreAppUseCase::class.java.name), queue)
        assertEquals("Queued uninstalls", setOf(ManageStoreAppUseCase::class.java.name), uninstall)
    }

    private fun callersOf(owner: Class<*>, method: String): Set<String> =
        ShipWingClasses.calls
            .filter { call ->
                // Kotlin adds a suffix to methods with value-class parameters such as AccountId.
                call.target.owner.isEquivalentTo(owner) && call.target.name.substringBefore('-') == method
            }
            .mapTo(mutableSetOf()) { it.originOwner.ownerName }
}
