package com.tomasrepcik.shipwing.testing

import android.app.Instrumentation
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.details.EarlierBuilds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

internal class LiveBuildHistoryTest {
    @Test
    fun givenAConnectedAccountWhenRequestingBuildHistoryThenPlayAcceptsTheQuery() = runBlocking {
        // GIVEN
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveBuildHistory") == "true")
        val packageName = checkNotNull(args.getString("targetPackage"))
        val graph = GlobalContext.get()
        val apps = graph.get<StoreAppRepository>().observeStoreAppPackages().first()
        check(apps is AppResult.Success)
        val account = args.getString("accountLabel")?.takeIf(String::isNotBlank)
        val app = apps.value.filter { it.storeAppPackageId.packageName == packageName }
            .singleOrNull { account == null || it.accountLabel == account }
        checkNotNull(app) { "Choose one connected account with the target app" }
        val known = graph.get<StoreAppRepository>().observeStoreAppDetails(app.storeAppPackageId).first()
        check(known is AppResult.Success)

        // WHEN
        val reports = graph.get<ReportedBuildsRepository>()
        val result = reports.versionCodes(app.storeAppPackageId).requireSuccess()

        // THEN
        check(result.all { it > 0 })
        val numbers = known.value.builds.mapTo(mutableSetOf()) { it.versionCode }
        val additional = result - numbers
        val latest = known.value.latestBuild
        var matches = 0
        var checked = 0
        if (latest != null && additional.isEmpty()) {
            val range = EarlierBuilds.start(latest.id, automatic = true).range
            for (number in range.reversed().filterNot(numbers::contains)) {
                checked++
                if (reports.hasGeneratedApks(app.storeAppPackageId, number).requireSuccess()) matches++
            }
        }
        val counts = "Reports added ${additional.size} numbers. Found APKs for $matches of $checked earlier numbers."
        val status = Bundle().apply { putString(Instrumentation.REPORT_KEY_STREAMRESULT, counts) }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
    }

    private fun <T> AppResult<T>.requireSuccess(): T = when (this) {
        is AppResult.Success -> value
        is AppResult.Failure -> error(error.toDiagnosticIssue().context.toString())
    }
}
