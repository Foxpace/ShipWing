package com.tomasrepcik.shipwing.feature

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsUiState
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsScreen
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsUiState
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@Suppress("MagicNumber")
class ReadmeScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test
    fun givenApplicationFixturesWhenCapturedThenTheLightReadmeImageIsWritten() {
        compose.setContent {
            ShipWingTheme(darkTheme = false) {
                ApplicationsScreen(
                    state = ApplicationsUiState(
                        isLoading = false,
                        applications = listOf(
                            storeAppPackage("Aurora Notes", "com.example.aurora", 126, 128, true),
                            storeAppPackage("Pulse Mobile", "com.example.pulse", 84, 84, false),
                            storeAppPackage("Northstar", "com.example.northstar", null, 19, false),
                            storeAppPackage("Atlas Wallet", "com.example.atlas", 51, 54, false),
                        ),
                        accounts = listOf(
                            Account(ACCOUNT_ID, "QA team", AccountType.GOOGLE, "qa@example.com", true, null),
                        ),
                    ),
                    onAction = {},
                )
            }
        }
        saveScreenshot("applications-light.png")
    }

    @Test
    fun givenAReleaseFixtureWhenCapturedThenTheBuildReadmeImageIsWritten() {
        compose.setContent {
            ShipWingTheme(darkTheme = false) {
                BuildDetailsScreen(
                    state = BuildDetailsUiState(isLoading = false, build = storeAppBuild()),
                    onAction = {},
                )
            }
        }
        saveScreenshot("build-light.png")
    }

    @Test
    fun givenDarkSettingsWhenCapturedThenTheDarkReadmeImageIsWritten() {
        compose.setContent {
            ShipWingTheme(darkTheme = true) {
                SettingsScreen(
                    state = SettingsUiState(
                        isLoading = false,
                        settings = ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK),
                    ),
                    onAction = {},
                    showEraseConfirmation = false,
                )
            }
        }
        saveScreenshot("settings-dark.png")
    }

    private fun saveScreenshot(fileName: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        compose.runOnIdle {
            val relativePath = "${Environment.DIRECTORY_PICTURES}/ShipWing/"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = compose.activity.contentResolver
            resolver.delete(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?",
                arrayOf(fileName, relativePath),
            )
            val outputUri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            checkNotNull(resolver.openOutputStream(outputUri)).use { output ->
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(outputUri, values, null, null)
        }
    }

    private fun storeAppPackage(
        name: String,
        packageName: String,
        installedVersion: Long?,
        latestVersion: Long,
        favorite: Boolean,
    ) = StoreAppPackage(
        storeAppPackageId = StoreAppPackageId(ACCOUNT_ID, packageName),
        displayName = name,
        accountLabel = "QA team",
        isFavorite = favorite,
        installedVersionCode = installedVersion,
        latestVersionCode = latestVersion,
        lastUpdatedAt = Instant.parse("2026-08-19T12:00:00Z"),
    )

    private fun storeAppBuild() = StoreAppBuild(
        storeAppPackageId = StoreAppPackageId(ACCOUNT_ID, "com.example.aurora"),
        accountLabel = "QA team",
        storeAppName = "Aurora Notes",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Summer polish",
        versionCode = 128,
        lifecycleStatus = "completed",
        buildState = BuildState.UPDATE,
        compatibilityExplanation = null,
        releaseNotes = "Improved offline editing, faster launch, and clearer conflict resolution.",
        downloadSizeBytes = 28_400_000,
        apkDownloadUrls = listOf("https://example.invalid/aurora.apk"),
        discoveredAt = Instant.parse("2026-08-19T12:00:00Z"),
    )

    private companion object {
        val ACCOUNT_ID = AccountId("qa-team")
    }
}
