package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class DownloadExecutionCoordinator(
    private val networkPolicy: NetworkPolicy,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
) {
    private val slots = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    fun cellularApprovalRequired(cellularApproved: Boolean): Boolean =
        networkPolicy.isCellular() && !cellularApproved

    fun schedule(block: suspend () -> Unit) {
        applicationScope.launch(dispatchers.io) { slots.withPermit { block() } }
    }

    suspend fun <T> onIo(block: suspend () -> T): T = withContext(dispatchers.io) { block() }
}

private const val MAX_CONCURRENT_DOWNLOADS = 3
