/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether Creator settings are open, and on which page, kept by the window, whose menus open them too.
 */
@Stable
internal class CreatorSettingsOpening : OpenCreatorSettings {
    var isOpen by mutableStateOf(false)
        private set

    /**
     * The page they open on, or null for the first one.
     */
    var page by mutableStateOf<CreatorSettingsPage?>(null)
        private set

    /**
     * Opens them on their first page.
     */
    fun open() {
        page = null
        isOpen = true
    }

    override fun open(page: CreatorSettingsPage) {
        this.page = page
        isOpen = true
    }

    fun close() {
        isOpen = false
    }
}
