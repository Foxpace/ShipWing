package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.createUiText
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.toUserMessage
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

internal class BuildSearch(
    private val storeAppRepository: StoreAppRepository,
    private val storeAppPackageId: StoreAppPackageId,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ApplicationDetailsUiState>,
) {
    private var lookupJob: Job? = null

    fun onAction(action: ApplicationDetailsAction.BuildSearch) {
        when (action) {
            ApplicationDetailsAction.OpenBuildSearch -> setBuildSearchVisible(true)
            ApplicationDetailsAction.CloseBuildSearch -> setBuildSearchVisible(false)
            is ApplicationDetailsAction.VersionLookupChanged -> changeVersionLookup(action.versionCodeInput)
            ApplicationDetailsAction.LookupClicked -> lookupStoreAppBuild()
        }
    }

    private fun setBuildSearchVisible(visible: Boolean) {
        lookupJob?.cancel()
        state.update { currentState ->
            currentState.copy(showBuildSearch = visible, isLookingUp = false, lookupMessage = null)
        }
    }

    private fun changeVersionLookup(versionCodeInput: String) {
        lookupJob?.cancel()
        state.update { currentState ->
            currentState.copy(versionLookup = versionCodeInput, lookupMessage = null, isLookingUp = false)
        }
    }

    private fun lookupStoreAppBuild() {
        if (state.value.isLookingUp) return
        val input = state.value.versionLookup.trim()
        val versionCode = input.toLongOrNull()
        if (versionCode == null || versionCode <= 0) {
            showNumericVersionRequired()
            return
        }

        state.update { it.copy(isLookingUp = true, lookupMessage = null) }
        lookupJob = scope.launch { lookupStoreAppBuild(versionCode) }
    }

    private suspend fun lookupStoreAppBuild(versionCode: Long) {
        val result = storeAppRepository.lookupStoreAppBuild(storeAppPackageId, versionCode).recordFailure("lookupBuild")
        when (result) {
            is AppResult.Success -> showVersionLookupResult(versionCode, result.value)
            is AppResult.Failure -> showVersionLookupFailure(result)
        }
    }

    private fun showNumericVersionRequired() {
        state.update { currentState ->
            currentState.copy(lookupMessage = createUiText(R.string.details_numeric_version_required))
        }
    }

    private fun showVersionLookupResult(versionCode: Long, foundBuild: StoreAppBuild?) {
        state.update { currentState ->
            currentState.copy(
                isLookingUp = false,
                showBuildSearch = foundBuild == null,
                foundBuild = foundBuild,
                lookupMessage = if (foundBuild == null) {
                    createUiText(R.string.details_version_unavailable, versionCode)
                } else null,
            )
        }
    }

    private fun showVersionLookupFailure(failure: AppResult.Failure) {
        state.update { currentState ->
            currentState.copy(isLookingUp = false, lookupMessage = failure.error.toUserMessage())
        }
    }
}
