package com.tomasrepcik.shipwing.platform.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

interface NetworkPolicy {
    fun isCellular(): Boolean
}

class AndroidNetworkPolicy(context: Context) : NetworkPolicy {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    override fun isCellular(): Boolean {
        val network = connectivity.activeNetwork ?: return false
        return connectivity.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    }
}
