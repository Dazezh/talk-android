/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Protocol
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * Reports the outcome of every connection attempt to [ServerAddressBook], which is what tells a working pinned address
 * from one that stopped answering.
 */
class PinnedAddressEventListener(private val book: ServerAddressBook) : EventListener() {

    override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
        book.onConnectSucceeded(call.request().url.host, inetSocketAddress.address)
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException
    ) {
        book.onConnectFailed(call.request().url.host, inetSocketAddress.address, ioe)
    }

    companion object {
        fun factory(book: ServerAddressBook): EventListener.Factory =
            object : EventListener.Factory {
                override fun create(call: Call): EventListener = PinnedAddressEventListener(book)
            }
    }
}
