package com.tomasrepcik.shipwing.downloads.installation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.ConcurrentHashMap
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Matches Android callbacks to the operation that created the one-use PendingIntent. */
class PackageInstallationCallbacks {
    private val pending = ConcurrentHashMap<String, (Intent) -> Unit>()

    fun register(key: String, receive: (Intent) -> Unit): Boolean =
        pending.putIfAbsent(key, receive) == null

    fun remove(key: String) {
        pending.keys.remove(key)
    }

    fun receive(intent: Intent) {
        val key = intent.getStringExtra(OPERATION_KEY_EXTRA) ?: return
        pending[key]?.invoke(intent)
    }
}

class PackageInstallationReceiver : BroadcastReceiver(), KoinComponent {
    private val callbacks: PackageInstallationCallbacks by inject()

    override fun onReceive(context: Context, intent: Intent) {
        callbacks.receive(intent)
    }
}

internal const val OPERATION_KEY_EXTRA = "operationKey"
