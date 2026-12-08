/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.nextcloud.talk.data.network.dns

import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

@Suppress("TooManyFunctions")
class ServerAddressBookTest {

    private val pinnedAddress = address("192.0.2.10")
    private val otherAddress = address("192.0.2.20")
    private val systemAnswers = mutableListOf<List<InetAddress>>()
    private val requestedHosts = mutableListOf<String>()
    private var online = true
    private var time = 0L
    private val records = mutableMapOf<String, String>()

    private val learned = LearnedAddressStore(
        readValue = { records[it] },
        writeValue = { host, value -> if (value == null) records.remove(host) else records[host] = value },
        now = { time },
        versionCode = VERSION_CODE
    )

    private val systemDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            requestedHosts += hostname
            return systemAnswers.removeFirstOrNull() ?: throw UnknownHostException(hostname)
        }
    }

    private val book = ServerAddressBook(
        pins = ServerHostPins(true, mapOf(HOST to listOf(pinnedAddress))),
        learned = learned,
        isOnline = { online },
        systemDns = systemDns,
        now = { time }
    )

    @Test
    fun `the pinned address is used without the system resolver`() {
        assertEquals(listOf(pinnedAddress), book.resolve(HOST))

        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `a host without pins is resolved by the system`() {
        systemAnswers += listOf(otherAddress)

        assertEquals(listOf(otherAddress), book.resolve("other.test"))
        assertEquals(listOf("other.test"), requestedHosts)
    }

    @Test
    fun `a single failed connection keeps the address`() {
        failConnect()

        assertEquals(listOf(pinnedAddress), book.resolve(HOST))
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `two failed connections resolve the host once and adopt the new address`() {
        systemAnswers += listOf(otherAddress)
        failConnections()

        assertEquals(listOf(otherAddress), book.resolve(HOST))
        assertEquals(listOf(HOST), requestedHosts)

        assertEquals(listOf(otherAddress), book.resolve(HOST))
        assertEquals(1, requestedHosts.size)
    }

    @Test
    fun `the same answer keeps the pinned address`() {
        systemAnswers += listOf(pinnedAddress)
        failConnections()

        assertEquals(listOf(pinnedAddress), book.resolve(HOST))
        assertEquals(1, requestedHosts.size)

        assertEquals(listOf(pinnedAddress), book.resolve(HOST))
        assertEquals(1, requestedHosts.size)
    }

    @Test
    fun `a host that cannot be resolved keeps the address`() {
        failConnections()

        assertEquals(listOf(pinnedAddress), book.resolve(HOST))
        assertEquals(1, requestedHosts.size)
    }

    @Test
    fun `a failed resolution is not repeated before the cooldown is over`() {
        failConnections()
        book.resolve(HOST)

        book.resolve(HOST)
        assertEquals(1, requestedHosts.size)

        time += TimeUnit.MINUTES.toMillis(2)
        book.resolve(HOST)
        assertEquals(2, requestedHosts.size)
    }

    @Test
    fun `failures within a second count as one`() {
        failConnect()
        failConnect()

        book.resolve(HOST)
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `failures while the device is offline are not counted`() {
        online = false
        failConnections()

        book.resolve(HOST)
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `failures of another address are not counted`() {
        book.onConnectFailed(HOST, otherAddress, ConnectException("refused"))
        time += TimeUnit.SECONDS.toMillis(5)
        book.onConnectFailed(HOST, otherAddress, ConnectException("refused"))

        book.resolve(HOST)
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `TLS failures are not counted`() {
        book.onConnectFailed(HOST, pinnedAddress, SSLHandshakeException("bad certificate"))
        time += TimeUnit.SECONDS.toMillis(5)
        book.onConnectFailed(HOST, pinnedAddress, SSLHandshakeException("bad certificate"))

        book.resolve(HOST)
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `a successful connection resets the failures`() {
        failConnect()
        book.onConnectSucceeded(HOST, pinnedAddress)
        time += TimeUnit.SECONDS.toMillis(5)
        failConnect()

        book.resolve(HOST)
        assertTrue(requestedHosts.isEmpty())
    }

    @Test
    fun `learnt addresses are used before the pinned ones`() {
        learned.store(HOST, listOf(otherAddress))

        assertEquals(listOf(otherAddress, pinnedAddress), book.resolve(HOST))
        assertTrue(requestedHosts.isEmpty())
    }

    private fun failConnections() {
        failConnect()
        time += TimeUnit.SECONDS.toMillis(5)
        failConnect()
    }

    private fun failConnect() = book.onConnectFailed(HOST, pinnedAddress, ConnectException("refused"))

    private fun address(value: String) = InetAddress.getByName(value)

    private companion object {
        private const val HOST = "srv.test"
        private const val VERSION_CODE = 1
    }
}
