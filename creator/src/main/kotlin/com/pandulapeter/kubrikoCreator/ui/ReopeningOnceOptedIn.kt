/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.kubrikoCreator.workspace.OptInOffer
import kotlinx.coroutines.flow.first

/**
 * Opens the project again as soon as it can have types built from Blocks, whether the user took [offer] or its
 * `.kubriko/project.json` came from elsewhere (a git pull), since a workspace gets its types only as it opens.
 */
@Composable
internal fun ReopeningOnceOptedIn(
    offer: OptInOffer?,
    onReopen: () -> Unit,
) {
    val currentOnReopen by rememberUpdatedState(onReopen)
    LaunchedEffect(offer) {
        if (offer != null) {
            offer.isTaken.first { it }
            currentOnReopen()
        }
    }
}
