/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * How much of the map's findings is shown, held by the map, whose lazy rows forget what they hold once scrolled away.
 */
@Stable
internal class HealthSectionExpansion {
    private val expandedGroups = mutableStateMapOf<String, Boolean>()

    /**
     * Whether everything with a hint is listed, rather than the first few.
     */
    var isShowingAllHints by mutableStateOf(false)

    /**
     * Whether the group of [key] lists all its findings, rather than the first few.
     */
    fun isExpanded(key: String): Boolean = expandedGroups[key] == true

    fun toggle(key: String) {
        expandedGroups[key] = !isExpanded(key)
    }
}
