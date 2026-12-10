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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The sidebar's filter, kept by whoever outlasts the sidebar's composition.
 */
@Stable
internal class SidebarFilterState {
    /**
     * What the filter field holds.
     */
    var query by mutableStateOf("")

    /**
     * Asks the filter field to take the focus (Cmd/Ctrl+F).
     */
    val focus = FocusRequest()
}
