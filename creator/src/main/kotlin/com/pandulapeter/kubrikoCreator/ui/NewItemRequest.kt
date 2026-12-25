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
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup

/**
 * A request for the sidebar to start naming a new item, as its New menu does, which stays pending until the sidebar takes
 * it ([consume]), so that a sidebar composed again later doesn't start it a second time.
 */
@Stable
internal class NewItemRequest {
    /**
     * The new item asked for, or null while nothing is asked.
     */
    var item: SidebarNewItem? by mutableStateOf(null)
        private set

    /**
     * The group the new item is asked for in, if it is an item of one.
     */
    val group: FolderGroup? get() = (item as? SidebarNewItem.GroupItem)?.group

    fun request(group: FolderGroup) {
        item = SidebarNewItem.GroupItem(group)
    }

    fun requestStoryline() {
        item = SidebarNewItem.Storyline
    }

    fun consume() {
        item = null
    }
}
