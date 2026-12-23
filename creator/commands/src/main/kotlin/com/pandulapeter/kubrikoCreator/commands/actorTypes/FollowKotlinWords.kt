/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Makes the Blocks call the hand-written functions that were renamed outside Kubriko Creator what they are called now. It can't be
 * undone: the Blocks would call functions that are gone. Its writes are Creator's own and it names no target, so a type an AI turn
 * changed stays that turn's to undo, after which the Blocks follow whatever the functions are called then.
 */
@OptIn(EditorMutation::class)
public object FollowKotlinWords : WriteCommand<NoInput> {
    override val name: String = "follow_kotlin_words"
    override val keepsUndoSteps: Boolean get() = true
    override val inputSerializer: KSerializer<NoInput> = NoInput.serializer()

    /**
     * Whether any Block calls a function by a name it no longer has.
     */
    public fun isNeeded(context: CommandContext): Boolean = outdated(context).isNotEmpty()

    override fun targets(context: CommandContext, input: NoInput): Set<CommandTarget> = outdated(context).mapTo(LinkedHashSet()) { CommandTarget.BlockType(it.name) }

    override fun validate(context: CommandContext, input: NoInput): Rejection? = null

    override fun retainedBytes(input: NoInput): Long = 0

    override suspend fun apply(context: CommandContext, input: NoInput): Applied {
        context.scenes.ownWrites.writingAs(writers = emptySet()) { context.requireBlockTypes.putAll(outdated(context)) }
        return Applied(inverse = null)
    }

    /**
     * The types with such Blocks, as they are once they call the functions by their new names.
     */
    private fun outdated(context: CommandContext): List<BlockTypeDefinition> {
        val project = context.model
        return project.typesWithProjectBlocks.zip(project.withWordsFollowed().typesWithProjectBlocks).filter { (type, followed) -> type != followed }.map { it.second }
    }
}
