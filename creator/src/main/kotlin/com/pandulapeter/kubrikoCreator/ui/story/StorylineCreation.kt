/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.ui.SidebarKeys
import com.pandulapeter.kubrikoCreator.ui.SidebarListScope
import com.pandulapeter.kubrikoCreator.ui.SidebarNameField
import com.pandulapeter.kubrikoCreator.ui.SidebarNamingState
import com.pandulapeter.kubrikoCreator.ui.newItemKey
import com.pandulapeter.kubrikoCreator.ui.sidebarItemMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.new_storyline_hint

/**
 * How a storyline is made: named in the sidebar, among the Manager types it is one of, as every new thing is.
 *
 * @param ask Asks for the name of a new one.
 * @param create Makes the one of the given name, or returns why the name can't be used.
 */
internal class StorylineCreation(
    val ask: () -> Unit,
    val create: (name: String) -> Rejection?,
)

/**
 * Makes storylines, where the workspace provides it.
 */
internal val LocalStorylineCreation = staticCompositionLocalOf<StorylineCreation?> { null }

/**
 * The name of a new storyline being typed in the Manager types' group [groupKey], where the row it becomes will be.
 */
internal fun SidebarListScope.newStorylineRow(groupKey: String, indent: Int, naming: SidebarNamingState) = passedOver(key = newItemKey(groupKey)) {
    val creation = LocalStorylineCreation.current
    SidebarNameField(
        modifier = sidebarItemMotion(),
        group = FolderGroup.MANAGER_TYPES,
        isFolder = false,
        depth = indent,
        rowKeyOf = { name -> SidebarKeys.itemRow(groupKey, name) },
        onName = { name -> creation?.create(name) },
        naming = naming,
        placeholder = Res.string.new_storyline_hint,
    )
}
