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
import com.pandulapeter.kubrikoCreator.actors.EventType

/**
 * What the Block palette shows, held above it so that a palette that leaves the composition for a while (a folded tab
 * beside the Events) still shows it when it comes back: the [PaletteTab] last chosen, by its key, or null until one is, and,
 * while [query] holds text, the Blocks of every tab matching that instead.
 */
internal class PaletteState {
    var query by mutableStateOf("")
    var requested by mutableStateOf<String?>(null)

    /**
     * Which of [tabs] is shown in an Event of [eventType]: the one last chosen, or, until one is and where that one isn't there,
     * the one its Blocks are most likely in.
     */
    fun shownOf(tabs: List<PaletteTab>, eventType: EventType): PaletteTab {
        val home = if (eventType == EventType.CONVERSATION || eventType == EventType.BEAT) BlockCategory.STORY else BlockCategory.MOVEMENT
        return tabs.firstOrNull { it.key == requested } ?: tabs.firstOrNull { it == PaletteTab.BuiltIn(home) } ?: tabs.first()
    }
}
