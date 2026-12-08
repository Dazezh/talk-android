/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.nextcloud.talk.data.network.dns

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class PinnedConnectTimeoutInterceptorTest {

    private val server = MockWebServer()
    private var seenConnectTimeout = -1

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `a pinned host gets the shorter connect timeout`() {
        val client = clientWith(pinsFor("pinned.test"))
        server.enqueue(MockResponse())

        execute(client, "pinned.test")

        assertEquals(PinnedConnectTimeoutInterceptor.PINNED_CONNECT_TIMEOUT_MILLIS, seenConnectTimeout)
    }

    @Test
    fun `a host that is not pinned keeps the client timeout`() {
        val client = clientWith(ServerHostPins(true, emptyMap()))
        server.enqueue(MockResponse())

        execute(client, "plain.test")

        assertEquals(client.connectTimeoutMillis, seenConnectTimeout)
    }

    private fun clientWith(pins: ServerHostPins) =
        OkHttpClient.Builder()
            .dns(
                object : Dns {
                    override fun lookup(hostname: String) = listOf(InetAddress.getByName("127.0.0.1"))
                }
            )
            .addInterceptor(PinnedConnectTimeoutInterceptor(pins))
            .addInterceptor(
                Interceptor { chain ->
                    seenConnectTimeout = chain.connectTimeoutMillis()
                    chain.proceed(chain.request())
                }
            )
            .build()

    private fun execute(client: OkHttpClient, host: String) {
        val url = "http://$host:${server.port}/".toHttpUrl()
        client.newCall(Request.Builder().url(url).build()).execute().close()
    }

    private fun pinsFor(host: String) = ServerHostPins(true, mapOf(host to listOf(InetAddress.getByName("127.0.0.1"))))
}
