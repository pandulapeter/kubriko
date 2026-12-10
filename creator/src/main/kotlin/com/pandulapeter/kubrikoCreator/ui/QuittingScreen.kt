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
import com.pandulapeter.kubrikoCreator.ui.components.ProgressScreen
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.quitting
import org.jetbrains.compose.resources.stringResource

/**
 * What the window shows from when the app starts quitting until it is gone, with nothing to click.
 */
@Composable
internal fun QuittingScreen() = ProgressScreen(
    text = stringResource(Res.string.quitting),
)
