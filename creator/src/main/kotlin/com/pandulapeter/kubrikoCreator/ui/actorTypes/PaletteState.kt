/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the Block palette shows, held above it so that a palette that leaves the composition for a while (a folded tab
 * beside the Events) still shows it when it comes back: the [PaletteTab] last chosen, by its key, and, while [query] holds
 * text, the Blocks of every tab matching that instead.
 */
internal class PaletteState {
    var query by mutableStateOf("")
    var requested by mutableStateOf(PaletteTab.BuiltIn(BlockCategory.MOVEMENT).key)
}
