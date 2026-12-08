/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import android.content.Context
import android.util.Log
import com.nextcloud.talk.R
import java.net.InetAddress
import java.util.Locale

/**
 * Addresses of the infrastructure hosts that the client reaches without DNS, from `setup.xml`.
 *
 * An entry of `nc_server_host_pins` has the form `host=address[,address]`. Entries that name a host instead of an
 * address are left out, as resolving them here would need the DNS that this class avoids.
 */
class ServerHostPins(val isEnabled: Boolean, private val pins: Map<String, List<InetAddress>>) {

    constructor(context: Context) : this(
        context.resources.getBoolean(R.bool.nc_dns_pinning_enabled),
        parse(context.resources.getStringArray(R.array.nc_server_host_pins))
    )

    /** The hosts reached without DNS, empty while pinning is disabled. */
    val hosts: Set<String>
        get() = if (isEnabled) pins.keys else emptySet()

    fun isPinned(host: String): Boolean = isEnabled && pins.containsKey(normalize(host))

    fun pinsFor(host: String): List<InetAddress> = if (isEnabled) pins[normalize(host)].orEmpty() else emptyList()

    companion object {
        private val TAG = ServerHostPins::class.java.simpleName
        private const val ENTRY_SEPARATOR = "="
        private const val ADDRESS_SEPARATOR = ","
        private const val MAX_ADDRESSES_PER_HOST = 4
        private val IPV4 = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
        private val IPV6 = Regex("""^[0-9a-fA-F:.]+$""")

        /** The pins in [entries], in the form `host=address[,address]`, with malformed entries left out. */
        fun parse(entries: Array<String>): Map<String, List<InetAddress>> =
            entries.mapNotNull { entry ->
                val host = normalize(entry.substringBefore(ENTRY_SEPARATOR))
                val addresses = entry.substringAfter(ENTRY_SEPARATOR, "")
                    .split(ADDRESS_SEPARATOR)
                    .mapNotNull { parseAddress(it.trim()) }
                    .distinct()
                    .take(MAX_ADDRESSES_PER_HOST)
                if (host.isEmpty() || addresses.isEmpty()) {
                    Log.w(TAG, "Ignoring a server address pin that has no host or no address")
                    null
                } else {
                    host to addresses
                }
            }.toMap()

        private fun normalize(host: String) = host.trim().lowercase(Locale.ROOT).trimEnd('.')

        /** The address in [value], or null unless it is an IPv4 or IPv6 literal. */
        internal fun parseAddress(value: String): InetAddress? {
            val isLiteral = IPV4.matches(value) || (value.contains(':') && IPV6.matches(value))
            return if (isLiteral) runCatching { InetAddress.getByName(value) }.getOrNull() else null
        }
    }
}
