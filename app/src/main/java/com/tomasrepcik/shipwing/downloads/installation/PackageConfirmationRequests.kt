package com.tomasrepcik.shipwing.downloads.installation

import android.content.Intent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** Confirmation activities are launched by the visible activity, not a background receiver. */
class PackageConfirmationRequests {
    private val pending = Channel<PackageConfirmationRequest>(Channel.UNLIMITED)
    val requests = pending.receiveAsFlow()

    fun show(intent: Intent, onFailure: () -> Unit, isActive: () -> Boolean = { true }) {
        if (pending.trySend(PackageConfirmationRequest(intent, onFailure, isActive)).isFailure) onFailure()
    }
}

class PackageConfirmationRequest(
    val intent: Intent,
    val onFailure: () -> Unit,
    val isActive: () -> Boolean,
)
