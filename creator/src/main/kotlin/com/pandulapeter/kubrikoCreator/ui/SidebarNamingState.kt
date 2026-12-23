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
 * What is being named in the sidebar, if anything.
 *
 * @param onFinished Told when a naming is over, with the key of the row of what was named, or null when it named nothing.
 */
@Stable
internal class SidebarNamingState(
    private val onFinished: (rowKey: String?) -> Unit = {},
) {
    var current: SidebarNaming? by mutableStateOf(null)
        private set

    fun start(naming: SidebarNaming) {
        current = naming
    }

    fun finish(rowKey: String?) {
        current = null
        onFinished(rowKey)
    }
}
