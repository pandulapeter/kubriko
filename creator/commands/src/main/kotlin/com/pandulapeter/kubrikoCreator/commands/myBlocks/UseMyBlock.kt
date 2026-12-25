/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * One of the user's own Blocks copied into the project, for an agent, which calls it by editing files.
 */
@OptIn(EditorMutation::class)
public object UseMyBlock : WriteCommand<UseMyBlock.Input> {
    override val name: String = "use_my_block"
    override val description: String = "Copies one of the user's My Blocks into the project, with those it calls, as shared custom Blocks, and says its name there."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)

    /**
     * The user may have added it from another window since the library was last read.
     */
    override suspend fun validateCall(context: CommandContext, input: Input): Rejection? {
        context.refreshMyBlocks()
        return null
    }

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(ProjectCustomBlocks.TYPE_NAME, allowsProject = true) ?: when (val copying = context.copyingMyBlock(input.name)) {
        is MyBlockCopying.Refused -> copying.rejection
        is MyBlockCopying.Ready -> if (copying.copied.isEmpty()) Rejection(MyBlockProblem.ALREADY_HERE, copying.name) else null
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.refreshMyBlocks()
        validate(context, input)?.let { return Applied.failed(it) }
        val copying = context.copyingMyBlock(input.name) as MyBlockCopying.Ready
        return context.keepingTypes { context.requireBlockTypes.put(copying.shared) }.copy(
            result = buildJsonObject {
                put("callBlock", copying.name)
                put("file", "${DefinitionPaths.PROJECT_BLOCKS_DIRECTORY}/${copying.name}.json")
            },
        )
    }

    @Serializable
    public data class Input(
        @Description("Its name in My Blocks.")
        @SerialName("name") val name: String,
    )
}
