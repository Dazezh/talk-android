/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import okhttp3.Dns
import java.net.InetAddress

/** The [Dns] of the app: pinned addresses for the configured hosts, the system resolver for every other host. */
class PinnedDns(private val book: ServerAddressBook, private val pins: ServerHostPins) : Dns {

    /** The hosts that this build reaches without DNS. */
    val hosts: Set<String>
        get() = pins.hosts

    override fun lookup(hostname: String): List<InetAddress> = book.resolve(hostname)
}
