package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EarlierBuilds(
    val anchor: StoreAppBuildId,
    val range: LongRange,
    val searching: Boolean = false,
    val error: AppError? = null,
) {
    fun checked(code: Long): EarlierBuilds = copy(range = range.first until code)

    fun nextRange(): EarlierBuilds = copy(range = before(range.first, MANUAL_COUNT), searching = false)

    companion object {
        private const val AUTOMATIC_COUNT = 5L
        private const val MANUAL_COUNT = 50L

        fun start(anchor: StoreAppBuildId, automatic: Boolean): EarlierBuilds {
            val count = if (automatic) AUTOMATIC_COUNT else MANUAL_COUNT
            return EarlierBuilds(anchor, before(anchor.versionCode, count))
        }

        private fun before(code: Long, count: Long) = (code - count).coerceAtLeast(1L) until code
    }
}

internal class EarlierBuildSearch(
    private val observeHistory: ObserveBuildHistoryUseCase,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ApplicationDetailsUiState>,
) {
    private var job: Job? = null

    fun onHistory(history: BuildHistory) {
        val anchor = history.lane.firstOrNull()?.id
        if (state.value.earlier?.anchor == anchor) return
        job?.cancel()
        state.update { it.copy(earlier = null) }
        if (anchor == null || !history.canCheckEarlier) return

        val automatic = history.lane.size == 1 && history.hasNoEarlierLookups(anchor.versionCode)
        state.update { it.copy(earlier = EarlierBuilds.start(anchor, automatic)) }
        if (automatic) search()
    }

    fun search() {
        val current = state.value.earlier ?: return
        if (current.searching || current.range.isEmpty()) return
        val known = state.value.history.knownVersionCodes
        state.update { it.copy(earlier = current.copy(searching = true, error = null)) }
        job = scope.launch {
            val numbers = observeHistory.checkEarlierNumbers(current.anchor.storeAppPackageId, current.range, known)
            numbers.collect { result ->
                when (result) {
                    is AppResult.Failure -> {
                        result.recordFailure("reportedBuilds")
                        update { it.copy(searching = false, error = result.error) }
                    }
                    is AppResult.Success -> update { it.checked(result.value) }
                }
            }
            update { if (it.error == null) it.nextRange() else it }
        }
    }

    fun stop() {
        job?.cancel()
        update { it.copy(searching = false) }
    }

    private fun update(change: (EarlierBuilds) -> EarlierBuilds) {
        state.update { it.copy(earlier = it.earlier?.let(change)) }
    }
}
