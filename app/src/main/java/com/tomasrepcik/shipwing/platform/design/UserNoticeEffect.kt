package com.tomasrepcik.shipwing.platform.design

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.DiagnosticIssue
import com.tomasrepcik.shipwing.platform.UserNotice
import com.tomasrepcik.shipwing.platform.resolve

@Composable
fun UserNoticeEffect(notice: UserNotice?, host: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val acknowledge by rememberUpdatedState(onShown)
    var openedIssue by remember { mutableStateOf<DiagnosticIssue?>(null) }
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        val outcome = host.showSnackbar(
            message = notice.message.resolve(resources),
            actionLabel = notice.issue?.let { resources.getString(R.string.diagnostics_view_error_details) },
            withDismissAction = notice.issue != null,
        )
        if (outcome == SnackbarResult.ActionPerformed) openedIssue = notice.issue
        acknowledge()
    }
    openedIssue?.let { issue -> ErrorDetailsDialog(issue) { openedIssue = null } }
}
