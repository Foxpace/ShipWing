package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

internal class InstallationApprovals(
    private val show: (StoreAppPackageId, AppInstallationState) -> Unit,
) {
    private val pending = ConcurrentHashMap<InstallationPrompt, CompletableDeferred<Boolean>>()

    suspend fun await(prompt: InstallationPrompt): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pending[prompt] = answer
        try {
            return showAndAwaitAnswer(prompt, answer)
        } finally {
            pending.remove(prompt)
        }
    }

    private suspend fun showAndAwaitAnswer(prompt: InstallationPrompt, answer: CompletableDeferred<Boolean>): Boolean {
        show(prompt.build.storeAppPackageId, prompt)
        return answer.await()
    }

    suspend fun requireApproval(prompt: InstallationPrompt) {
        if (!await(prompt)) throw CancellationException("User dismissed installation")
    }

    fun answer(answer: InstallationAnswer) {
        pending[answer.prompt]?.complete(answer.approved)
    }
}
