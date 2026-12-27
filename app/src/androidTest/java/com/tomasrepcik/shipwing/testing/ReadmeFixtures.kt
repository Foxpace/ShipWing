package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import java.time.Instant

internal object ReadmeFixtures {
    private val refreshedAt = Instant.parse("2026-08-19T12:00:00Z")
    private val notes = app("Aurora Notes — Workspace and Notebook", "com.example.aurora", 126, 128)

    val applications = AndroidTestFixtures.connectedApps(
        notes.copy(isFavorite = true),
        app("Pulse Mobile", "com.example.pulse", 84, 84),
        app("Northstar", "com.example.northstar", null, 19),
        app("Atlas Wallet", "com.example.atlas", 51, 54),
    )

    val darkSettings = ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK)

    fun savedBuilds() = with(checkNotNull(notes.latestBuild).copy(releaseName = "Summer polish")) {
        AndroidTestFixtures.savedBuild(
            this,
            notes,
            builds = listOf(
                this,
                copy(versionCode = 126, releaseName = "1.3.2"),
                copy(versionCode = 120, releaseName = "1.3.0"),
            ),
        )
    }

    private fun app(name: String, packageName: String, installed: Long?, latest: Long): StoreAppPackage {
        val app = AndroidTestFixtures.storeAppPackage(name, packageName).copy(
            accountLabel = FIXTURE_ACCOUNT,
            installedVersionCode = installed,
            latestVersionCode = latest,
            lastUpdatedAt = refreshedAt,
        )
        val build = AndroidTestFixtures.storeAppBuild(app).copy(
            releaseName = "1.4.0",
            buildState = BuildState.UPDATE,
            discoveredAt = refreshedAt,
        )
        return app.copy(latestBuild = build)
    }
}
