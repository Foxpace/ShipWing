package com.tomasrepcik.shipwing.testing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsAction
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsUiState

internal class ApplicationsScenarioState(initial: ApplicationsUiState) {
    var uiState by mutableStateOf(initial)
        private set
    private val recorded = mutableListOf<ApplicationsAction>()
    val actions: List<ApplicationsAction> get() = recorded

    fun onAction(action: ApplicationsAction) {
        recorded += action
        if (action is ApplicationsAction.QueryChanged) uiState = uiState.copy(query = action.query)
    }
}
