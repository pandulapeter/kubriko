/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.removingFoldersMade
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation

/**
 * Adds [definition], a type the project doesn't have, whose undo takes it away again, leaving what names it, with the
 * folders made for it.
 *
 * @param isRestoring Whether it was there before, in a folder the user may have named as [removingFoldersMade] allows then.
 */
@EditorMutation
internal suspend fun CommandContext.putNewType(definition: BlockTypeDefinition, isRestoring: Boolean = false): Applied = removingFoldersMade(FolderGroup.of(definition.kind), definition.folder, isRestoring) {
    requireBlockTypes.put(definition)
    val deleting = if (definition is ActorTypeDefinition) {
        Invocation(DeleteActorType, DeleteActorType.Input(definition.name, keepsUsages = true))
    } else {
        Invocation(DeleteManagerType, DeleteManagerType.Input(definition.name, keepsUsages = true))
    }
    Applied(inverse = deleting)
}
