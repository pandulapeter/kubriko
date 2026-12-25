/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.conversations

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.withBlockReplaced

/**
 * Whether [changed] is the section [previous] by another name.
 */
internal fun isSectionRenamed(previous: BlockDefinition, changed: BlockDefinition): Boolean =
    previous is ConversationBlock.Section && changed is ConversationBlock.Section && previous.name != changed.name

/**
 * [this] with what goes to a section in the Event at [eventIndex] following it from [oldName] to [newName], once the section is
 * called that. Nothing follows a section to or from no name, since a Block going to none is one whose section isn't chosen yet, nor
 * one whose old name another section has too.
 */
internal fun BlockTypeDefinition.withSectionFollowed(eventIndex: Int, oldName: String, newName: String): BlockTypeDefinition {
    if (oldName.isEmpty() || newName.isEmpty() || oldName in Conversations.sectionsOf(events[eventIndex].blocks)) return this
    return events[eventIndex].blocks.foldIndexed(this) { index, type, block ->
        if (block is ConversationBlock.GoToSection && block.name == oldName) type.withBlockReplaced(eventIndex, index, block.copy(name = newName)) else type
    }
}
