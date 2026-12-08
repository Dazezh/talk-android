/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import android.content.Context
import com.nextcloud.talk.BuildConfig
import java.net.InetAddress

/**
 * Addresses that were resolved for a pinned host after its pinned address stopped answering.
 *
 * Keeping them across launches spares a resolution on every start. They are dropped when the app is updated, since a
 * new build may ship corrected pins in `setup.xml`.
 */
class LearnedAddressStore(
    private val readValue: (String) -> String?,
    private val writeValue: (String, String?) -> Unit,
    private val now: () -> Long,
    private val versionCode: Int
) {
    constructor(context: Context) : this(
        readValue = { preferences(context).getString(it, null) },
        writeValue = { host, value -> preferences(context).edit().putString(host, value).apply() },
        now = System::currentTimeMillis,
        versionCode = BuildConfig.VERSION_CODE
    )

    fun addressesFor(host: String): List<InetAddress> {
        val fields = readValue(host)?.let(::fieldsOf) ?: return emptyList()
        val targets = fields[IPS].orEmpty().split(ADDRESS_SEPARATOR).mapNotNull(ServerHostPins::parseAddress)
        return if (isFresh(fields)) targets else emptyList()
    }

    fun store(host: String, addresses: List<InetAddress>) {
        val targets = addresses.joinToString(ADDRESS_SEPARATOR) { it.hostAddress.orEmpty() }
        writeValue(host, "$LEARNED_AT=${now()}$FIELD_BREAK$VERSION=$versionCode$FIELD_BREAK$IPS=$targets")
    }

    private fun isFresh(fields: Map<String, String>): Boolean {
        val learnedAt = fields[LEARNED_AT]?.toLongOrNull() ?: return false
        return fields[VERSION]?.toIntOrNull() == versionCode && now() - learnedAt <= TTL_MILLIS
    }

    private companion object {
        private const val PREFERENCES_NAME = "ralk_server_addresses"
        private const val TTL_MILLIS = 7L * 24 * 60 * 60 * 1000
        private const val LEARNED_AT = "at"
        private const val VERSION = "vc"
        private const val IPS = "ips"
        private const val FIELD_BREAK = ";"
        private const val VALUE_BREAK = "="
        private const val ADDRESS_SEPARATOR = ","

        private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

        private fun fieldsOf(record: String): Map<String, String> =
            record.split(FIELD_BREAK)
                .filter { it.contains(VALUE_BREAK) }
                .associate { it.substringBefore(VALUE_BREAK) to it.substringAfter(VALUE_BREAK) }
    }
}
