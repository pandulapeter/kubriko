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

import androidx.compose.runtime.compositionLocalOf

/**
 * Plays the game from the beat of its name, asking about the facts it starts with first, or null where the game can't be played.
 */
internal val LocalBeatPlaying = compositionLocalOf<((String) -> Unit)?> { null }
