package com.cashflow.app.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reports whether the device has *usable* internet, based on Android's own validation
 * (NET_CAPABILITY_VALIDATED) — not on whether a single request failed.
 *
 * Going online is reported immediately; going offline only after [OFFLINE_GRACE_MS], so a
 * Wi-Fi ↔ mobile-data hand-over doesn't flash an offline banner.
 */
@Singleton
class ConnectivityMonitor @Inject constructor(
    @ApplicationContext context: Context,
    appScope: CoroutineScope,
) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    @OptIn(ExperimentalCoroutinesApi::class)
    val isOnline: StateFlow<Boolean> = callbackFlow {
        val validated = mutableMapOf<Network, Boolean>()
        fun emitState() { trySend(validated.values.any { it }) }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                validated[network] = caps.isUsable()
                emitState()
            }
            override fun onLost(network: Network) {
                validated.remove(network)
                emitState()
            }
        }
        trySend(currentlyOnline())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }
        .distinctUntilChanged()
        .transformLatest { online ->
            if (!online) delay(OFFLINE_GRACE_MS)
            emit(online)
        }
        .stateIn(appScope, SharingStarted.Eagerly, currentlyOnline())

    fun currentlyOnline(): Boolean =
        cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.isUsable() == true

    private fun NetworkCapabilities.isUsable() =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private companion object {
        const val OFFLINE_GRACE_MS = 2_000L
    }
}
