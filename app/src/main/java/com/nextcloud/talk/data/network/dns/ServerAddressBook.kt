/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import android.util.Log
import com.nextcloud.talk.data.network.NetworkMonitor
import okhttp3.Dns
import java.io.IOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Which address the client uses for a pinned host, learned from the outcome of the connections it makes.
 *
 * A pinned address is used without any lookup. Only after it failed twice without a connection in between, the host is
 * resolved once: a different answer means the address changed and is adopted, the same answer means the server rather
 * than its address is unreachable and the pins are kept.
 */
class ServerAddressBook(
    private val pins: ServerHostPins,
    private val learned: LearnedAddressStore,
    private val isOnline: () -> Boolean,
    private val systemDns: Dns,
    private val now: () -> Long
) {
    constructor(pins: ServerHostPins, learned: LearnedAddressStore, networkMonitor: NetworkMonitor) : this(
        pins,
        learned,
        { networkMonitor.isOnline.value },
        Dns.SYSTEM,
        System::currentTimeMillis
    )

    private val hosts = ConcurrentHashMap<String, HostState>()

    /** The addresses to connect to for [host], resolving it only if it is pinned and its addresses failed. */
    fun resolve(host: String): List<InetAddress> {
        val pinned = pins.pinsFor(host)
        if (pinned.isEmpty()) {
            return systemDns.lookup(host)
        }
        val state = hosts.computeIfAbsent(host) { HostState((learned.addressesFor(host) + pinned).distinct()) }
        recoverIfNeeded(host, state)
        return state.addresses
    }

    fun onConnectSucceeded(host: String, address: InetAddress?) {
        val state = hosts[host] ?: return
        if (address != null) {
            synchronized(state) {
                state.failures.remove(address)
                state.suspects.remove(address)
            }
        }
    }

    fun onConnectFailed(host: String, address: InetAddress?, error: IOException) {
        val state = hosts[host] ?: return
        if (address != null && isConnectFailure(error)) {
            synchronized(state) { handleFailure(state, address) }
        }
    }

    private fun handleFailure(state: HostState, address: InetAddress) {
        if (isOnline()) {
            countFailure(state, address)
        } else {
            state.failures.clear()
            state.lastFailureAt.clear()
        }
    }

    private fun recoverIfNeeded(host: String, state: HostState) {
        synchronized(state) {
            val time = now()
            if (state.suspects.isEmpty() || time - state.lastRecoveryAt < RECOVERY_COOLDOWN_MILLIS) return
            state.lastRecoveryAt = time
            adopt(host, state, systemLookup(host))
        }
    }

    private fun adopt(host: String, state: HostState, addresses: List<InetAddress>?) {
        when {
            addresses == null -> Log.w(TAG, "Could not resolve $host, keeping the pinned addresses")

            addresses.none { it in state.suspects } -> {
                Log.i(TAG, "Address of $host changed to $addresses")
                learned.store(host, addresses)
                state.addresses = addresses
            }

            else -> Log.i(TAG, "Address of $host still resolves, so the server is unreachable")
        }
        if (addresses != null) {
            state.suspects.clear()
            state.failures.clear()
            state.lastFailureAt.clear()
        }
    }

    private fun countFailure(state: HostState, address: InetAddress) {
        if (address !in state.addresses) return
        val time = now()
        val previous = state.lastFailureAt[address]
        val isNextFailure = previous != null && time - previous in MIN_FAILURE_GAP_MILLIS..MAX_FAILURE_GAP_MILLIS
        val count = if (isNextFailure) state.failures.getOrElse(address) { 0 } + 1 else 1
        state.failures[address] = count
        state.lastFailureAt[address] = time
        if (count >= FAILURES_BEFORE_RECOVERY) {
            state.suspects.add(address)
            Log.w(TAG, "Pinned address $address does not accept connections")
        }
    }

    private fun isConnectFailure(error: IOException) =
        error is ConnectException || error is NoRouteToHostException || error is SocketTimeoutException

    /** Resolves [host] in the background, so a resolver that hangs cannot hold the call for longer than its timeout. */
    private fun systemLookup(host: String): List<InetAddress>? {
        val result = AtomicReference<List<InetAddress>?>()
        val lookup = Thread({ result.set(runCatching { systemDns.lookup(host) }.getOrNull()) }, "dns-$host")
        lookup.isDaemon = true
        lookup.start()
        lookup.join(SYSTEM_LOOKUP_TIMEOUT_MILLIS)
        return result.get()
    }

    private class HostState(addresses: List<InetAddress>) {
        @Volatile
        var addresses: List<InetAddress> = addresses

        val failures = mutableMapOf<InetAddress, Int>()
        val lastFailureAt = mutableMapOf<InetAddress, Long>()
        val suspects = mutableSetOf<InetAddress>()

        @Volatile
        var lastRecoveryAt = 0L
    }

    private companion object {
        private val TAG = ServerAddressBook::class.java.simpleName
        private const val FAILURES_BEFORE_RECOVERY = 2
        private const val MIN_FAILURE_GAP_MILLIS = 1_000L
        private const val MAX_FAILURE_GAP_MILLIS = 600_000L
        private const val RECOVERY_COOLDOWN_MILLIS = 60_000L
        private const val SYSTEM_LOOKUP_TIMEOUT_MILLIS = 4_000L
    }
}
