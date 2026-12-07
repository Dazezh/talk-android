/*
 * Nextcloud Talk - Android Client
 *
 * SPDX-FileCopyrightText: 2026 Nextcloud GmbH and Nextcloud contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.nextcloud.talk.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nextcloud.talk.R
import com.nextcloud.talk.data.network.ServerConnectionStatus

/**
 * Warns that the server can't be used, for any [status] other than [ServerConnectionStatus.CONNECTED]. Meant for the
 * top of a screen: while shown, it pads itself for the status bar. Tapping the warning explains what the state means.
 */
@Composable
fun StatusBanner(status: ServerConnectionStatus) {
    val isShown = status != ServerConnectionStatus.CONNECTED
    var explainedStatus by rememberSaveable { mutableStateOf<ServerConnectionStatus?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .then(if (isShown) Modifier.statusBarsPadding() else Modifier)
    ) {
        StatusBannerText(
            isVisible = status == ServerConnectionStatus.SERVER_UNREACHABLE,
            textRes = R.string.connection_lost,
            onClick = { explainedStatus = ServerConnectionStatus.SERVER_UNREACHABLE }
        )
        StatusBannerText(
            isVisible = status == ServerConnectionStatus.MAINTENANCE_MODE,
            textRes = R.string.nc_status_banner_maintenance,
            onClick = { explainedStatus = ServerConnectionStatus.MAINTENANCE_MODE }
        )
    }

    explainedStatus?.let { explained ->
        StatusBannerExplanationDialog(status = explained, onDismiss = { explainedStatus = null })
    }
}

@Composable
private fun StatusBannerText(isVisible: Boolean, @StringRes textRes: Int, onClick: () -> Unit) {
    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(),
        exit = shrinkVertically()
    ) {
        Text(
            text = stringResource(textRes),
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(R.color.nc_darkRed))
                .clickable(onClick = onClick)
                .padding(4.dp),
            color = Color.White,
            textAlign = TextAlign.Center
        )
    }
}

/** Explains the [status] the banner warns about, in the app's own words rather than the raw server state. */
@Composable
private fun StatusBannerExplanationDialog(status: ServerConnectionStatus, onDismiss: () -> Unit) {
    val title = when (status) {
        ServerConnectionStatus.MAINTENANCE_MODE -> R.string.nc_status_banner_maintenance
        else -> R.string.connection_lost
    }
    val explanation = when (status) {
        ServerConnectionStatus.MAINTENANCE_MODE -> R.string.nc_status_banner_maintenance_explanation
        else -> R.string.nc_status_banner_unreachable_explanation
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(explanation)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nc_got_it)) }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun StatusBannerServerUnreachablePreview() {
    StatusBanner(ServerConnectionStatus.SERVER_UNREACHABLE)
}

@Preview(showBackground = true)
@Composable
fun StatusBannerMaintenancePreview() {
    StatusBanner(ServerConnectionStatus.MAINTENANCE_MODE)
}

@Preview(showBackground = true)
@Composable
fun StatusBannerConnectedPreview() {
    StatusBanner(ServerConnectionStatus.CONNECTED)
}
