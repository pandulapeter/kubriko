/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.managerTypes

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateContents
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateNewTypeName
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateRestoredTypeName
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

@OptIn(EditorMutation::class)
public object CreateManagerType : WriteCommand<ManagerTypeDefinition> {
    override val name: String = "create_manager_type"
    override val inputSerializer: KSerializer<ManagerTypeDefinition> = ManagerTypeDefinition.serializer()

    override fun target(context: CommandContext, input: ManagerTypeDefinition): CommandTarget? = CommandTarget.BlockType(input.name)

    override fun validate(context: CommandContext, input: ManagerTypeDefinition): Rejection? = context.validateNewTypeName(input.name, BlockTypeKind.MANAGER)
        ?: context.validateContents(input)

    override fun validateRestoring(context: CommandContext, input: ManagerTypeDefinition): Rejection? = context.validateRestoredTypeName(input.name)

    override fun retainedBytes(input: ManagerTypeDefinition): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: ManagerTypeDefinition): Applied {
        context.requireBlockTypes.put(input)
        return Applied(inverse = Invocation(DeleteManagerType, DeleteManagerType.Input(input.name, keepsUsages = true)))
    }
}
