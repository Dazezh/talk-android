/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.nextcloud.talk.data.network.dns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class ServerHostPinsTest {

    @Test
    fun `addresses are parsed per host`() {
        val pins = ServerHostPins(true, ServerHostPins.parse(arrayOf("plain.test=192.0.2.1, 192.0.2.2")))

        assertEquals(listOf(address("192.0.2.1"), address("192.0.2.2")), pins.pinsFor("plain.test"))
    }

    @Test
    fun `a host is matched regardless of case and a trailing dot`() {
        val pins = ServerHostPins(true, ServerHostPins.parse(arrayOf("Plain.Test=192.0.2.1")))

        assertTrue(pins.isPinned("PLAIN.test."))
        assertEquals(listOf(address("192.0.2.1")), pins.pinsFor("plain.test"))
    }

    @Test
    fun `entries without an address are ignored`() {
        val parsed = ServerHostPins.parse(
            arrayOf("empty.test=", "hostname.test=other.test", "no separator", "=192.0.2.1")
        )

        assertTrue(parsed.isEmpty())
    }

    @Test
    fun `only four addresses per host are kept`() {
        val pins = ServerHostPins(
            true,
            ServerHostPins.parse(arrayOf("plain.test=192.0.2.1,192.0.2.2,192.0.2.3,192.0.2.4,192.0.2.5"))
        )

        assertEquals(4, pins.pinsFor("plain.test").size)
    }

    @Test
    fun `disabled pinning ignores the configured addresses`() {
        val pins = ServerHostPins(false, ServerHostPins.parse(arrayOf("plain.test=192.0.2.1")))

        assertFalse(pins.isPinned("plain.test"))
        assertTrue(pins.pinsFor("plain.test").isEmpty())
        assertTrue(pins.hosts.isEmpty())
    }

    @Test
    fun `a host that is not configured is not pinned`() {
        val pins = ServerHostPins(true, ServerHostPins.parse(arrayOf("plain.test=192.0.2.1")))

        assertFalse(pins.isPinned("other.test"))
        assertTrue(pins.pinsFor("other.test").isEmpty())
    }

    private fun address(value: String) = InetAddress.getByName(value)
}
