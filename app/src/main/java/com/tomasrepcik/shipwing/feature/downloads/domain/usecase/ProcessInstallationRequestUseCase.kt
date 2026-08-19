package com.tomasrepcik.shipwing.feature.downloads.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRequest
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationWorkflow

class ProcessInstallationRequestUseCase(
    private val workflow: InstallationWorkflow,
) {
    suspend operator fun invoke(request: InstallationRequest) {
        val verification = workflow.verify(request)
        val installation = when {
            verification is AppResult.Failure -> verification
            request.action == InstallAction.DOWNGRADE -> workflow.uninstall(request.packageName)
                .then { workflow.install(request.downloadId) }
            else -> workflow.install(request.downloadId)
        }
        val result = installation.then { workflow.complete(request) }
        workflow.record(request, result)
    }
}

private suspend inline fun AppResult<Unit>.then(
    crossinline next: suspend () -> AppResult<Unit>,
): AppResult<Unit> = when (this) {
    is AppResult.Success -> next()
    is AppResult.Failure -> this
}
