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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier

/**
 * [content] to be shown at one place or another by the room there is, which keeps everything it remembers when it moves: an open
 * dialog, a name being typed, a menu, and the scrolling. Composed anew at the other place, it would lose them all.
 */
@Composable
internal fun rememberMovable(content: @Composable (Modifier) -> Unit): @Composable (Modifier) -> Unit {
    val currentContent by rememberUpdatedState(content)
    return remember { movableContentOf<Modifier> { modifier -> currentContent(modifier) } }
}
