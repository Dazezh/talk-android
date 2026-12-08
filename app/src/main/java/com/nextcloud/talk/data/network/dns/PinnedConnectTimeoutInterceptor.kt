/*
 * Ralk - Android client for Nextcloud Talk
 *
 * SPDX-FileCopyrightText: 2026 Roman Balchonok
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.data.network.dns

import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * Bounds how long a call waits for an address that the client pinned itself.
 *
 * A pinned address that was reassigned may drop connection attempts silently, which would hold a call for the shared
 * 45 second connect timeout. Requests to hosts that are not pinned keep that timeout.
 */
class PinnedConnectTimeoutInterceptor(private val pins: ServerHostPins) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val isPinned = pins.isPinned(request.url.host)
        return if (isPinned && chain.connectTimeoutMillis() > PINNED_CONNECT_TIMEOUT_MILLIS) {
            chain.withConnectTimeout(PINNED_CONNECT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS).proceed(request)
        } else {
            chain.proceed(request)
        }
    }

    companion object {
        const val PINNED_CONNECT_TIMEOUT_MILLIS = 15_000
    }
}
