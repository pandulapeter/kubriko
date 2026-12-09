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
 * The [PaletteTab] last chosen in the Block palette, by its key, held above the palette so that a palette that leaves the
 * composition for a while (a folded tab beside the Events) still shows it when it comes back.
 */
internal class PaletteTabChoice {
    var requested by mutableStateOf(PaletteTab.BuiltIn(BlockCategory.MOVEMENT).key)
}
