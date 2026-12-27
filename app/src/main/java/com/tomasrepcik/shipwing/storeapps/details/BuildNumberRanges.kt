package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.storeapps.StoreAppBuild

// A numbering pattern helps group history but cannot establish a Play track or signing policy.
internal class BuildNumberRanges(builds: List<StoreAppBuild>) {
    private val ranges = builds.filterNot(StoreAppBuild::isManualLookup)
        .groupBy(StoreAppBuild::track, StoreAppBuild::versionCode)
        .mapValues { (_, codes) -> codes.min()..codes.max() }

    fun possibleTracks(code: Long): Set<String> {
        if (ranges.size < 2 || code <= 0) return emptySet()
        if (ranges.values.none { it.isNear(code) }) return emptySet()

        val possible = ranges.filterValues { !it.isFarFrom(code) }.keys
        return if (possible.size == ranges.size) emptySet() else possible
    }

    private fun LongRange.isNear(code: Long): Boolean =
        code.toDouble() >= first.toDouble() / NEAR_FACTOR && code.toDouble() <= last.toDouble() * NEAR_FACTOR

    private fun LongRange.isFarFrom(code: Long): Boolean =
        code.toDouble() <= first.toDouble() / FAR_FACTOR || code.toDouble() >= last.toDouble() * FAR_FACTOR

    private companion object {
        const val NEAR_FACTOR = 10.0
        const val FAR_FACTOR = 100.0
    }
}
