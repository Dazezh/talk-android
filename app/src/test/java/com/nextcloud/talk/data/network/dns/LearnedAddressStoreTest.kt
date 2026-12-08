/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.nextcloud.talk.data.network.dns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class LearnedAddressStoreTest {

    private val records = mutableMapOf<String, String>()
    private var time = 0L
    private val store = storeWithVersion(VERSION_CODE)

    @Test
    fun `addresses survive a restart`() {
        store.store(HOST, listOf(address("192.0.2.7")))

        assertEquals(listOf(address("192.0.2.7")), storeWithVersion(VERSION_CODE).addressesFor(HOST))
    }

    @Test
    fun `addresses of another version are ignored`() {
        store.store(HOST, listOf(address("192.0.2.7")))

        assertTrue(storeWithVersion(VERSION_CODE + 1).addressesFor(HOST).isEmpty())
    }

    @Test
    fun `expired addresses are ignored`() {
        store.store(HOST, listOf(address("192.0.2.7")))
        time += TimeUnit.DAYS.toMillis(8)

        assertTrue(storeWithVersion(VERSION_CODE).addressesFor(HOST).isEmpty())
    }

    @Test
    fun `a malformed record is ignored`() {
        records[HOST] = "at=nope;vc=$VERSION_CODE;ips=192.0.2.7"

        assertTrue(storeWithVersion(VERSION_CODE).addressesFor(HOST).isEmpty())
    }

    @Test
    fun `storing replaces the previous record`() {
        store.store(HOST, listOf(address("192.0.2.7")))
        store.store(HOST, listOf(address("192.0.2.8")))

        assertEquals(listOf(address("192.0.2.8")), storeWithVersion(VERSION_CODE).addressesFor(HOST))
    }

    private fun storeWithVersion(versionCode: Int) =
        LearnedAddressStore(
            readValue = { records[it] },
            writeValue = { host, value -> if (value == null) records.remove(host) else records[host] = value },
            now = { time },
            versionCode = versionCode
        )

    private fun address(value: String) = InetAddress.getByName(value)

    private companion object {
        private const val HOST = "srv.test"
        private const val VERSION_CODE = 250020052
    }
}
