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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withArgumentsRemoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CustomBlockTarget
import com.pandulapeter.kubrikoCreator.commands.actorTypes.customBlockTarget
import com.pandulapeter.kubrikoCreator.commands.actorTypes.kotlinCallerOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.resultReaderOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The project's copy of one of the user's own Blocks replaced by what it is in the library now, which the user was shown. It
 * keeps its name, and its calls what they give the parameters it still has.
 */
@OptIn(EditorMutation::class)
public object UpdateFromMyBlocks : WriteCommand<UpdateFromMyBlocks.Input> {
    override val name: String = "update_from_my_blocks"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> =
        if (context.blockTypes == null) setOf(target(context, input)) else context.customBlockTarget(ProjectCustomBlocks.TYPE_NAME, input.customBlock).callerTypes.mapTo(LinkedHashSet()) { CommandTarget.BlockType(it) } + target(context, input)

    override fun validate(context: CommandContext, input: Input): Rejection? = (updatingIn(context, input) as? Updating.Refused)?.rejection

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.refreshMyBlocks()
        return when (val updating = updatingIn(context, input)) {
            is Updating.Refused -> Applied.failed(updating.rejection)
            is Updating.Ready -> context.keepingTypes { context.requireBlockTypes.putAll(updating.changed) }
        }
    }

    private sealed interface Updating {
        class Refused(val rejection: Rejection) : Updating

        class Ready(val changed: List<BlockTypeDefinition>) : Updating
    }

    private fun updatingIn(context: CommandContext, input: Input): Updating {
        context.validateType(ProjectCustomBlocks.TYPE_NAME, allowsProject = true)?.let { return Updating.Refused(it) }
        val copy = context.requireType(ProjectCustomBlocks.TYPE_NAME).events.firstOrNull { it.name == input.customBlock }
        val origin = copy?.origin ?: return Updating.Refused(Rejection(MyBlockProblem.NOT_A_COPY, input.customBlock))
        val library = context.myBlocks.state.value
        val block = library[origin.name] ?: return Updating.Refused(library.missing(origin.name))
        if (block.version != input.version) return Updating.Refused(Rejection(MyBlockProblem.CHANGED_MEANWHILE, origin.name))
        if (MyBlock.of(copy, context.model.namesInMyBlocks).version != input.replaced) return Updating.Refused(Rejection(MyBlockProblem.CHANGED_HERE, input.customBlock))
        val target = context.customBlockTarget(ProjectCustomBlocks.TYPE_NAME, input.customBlock)
        if (!block.isCalledLike(copy)) context.validateCallers(target, block)?.let { return Updating.Refused(it) }
        val copying = when (val copying = context.copyingMyBlock(origin.name, updated = copy)) {
            is MyBlockCopying.Refused -> return Updating.Refused(copying.rejection)
            is MyBlockCopying.Ready -> copying
        }
        val gone = copy.parameters.filter { parameter -> block.definition.parameters.none { it.name == parameter.name && PropertyKind.of(it) == PropertyKind.of(parameter) } }
        val changed = target.callerTypes.mapNotNull { name ->
            val caller = if (name == ProjectCustomBlocks.TYPE_NAME) copying.shared else context.requireType(name)
            gone.fold(caller) { type, parameter -> type.withArgumentsRemoved(target.callers, parameter.name) }.takeIf { it != caller || name == ProjectCustomBlocks.TYPE_NAME }
        }
        return Updating.Ready(changed)
    }

    /**
     * Why what calls [target] can't call [block] instead, which takes or gives something else.
     */
    private fun CommandContext.validateCallers(target: CustomBlockTarget, block: MyBlock): Rejection? {
        if (requireType(ProjectCustomBlocks.TYPE_NAME).events.first { it.name == target.name }.result != block.definition.result) {
            resultReaderOf(target)?.let { return Rejection(CommandProblem.RESULT_STILL_READ, it, target.name) }
        }
        return kotlinCallerOf(target)?.let { Rejection(MyBlockProblem.CALLED_IN_KOTLIN, it, target.name) }
    }

    /**
     * @param version The version in the library that the user was shown.
     * @param replaced The version of the project's copy they were shown beside it ([MyBlockStatus.here]).
     */
    @Serializable
    public data class Input(
        @SerialName("customBlock") val customBlock: String,
        @SerialName("version") val version: String,
        @SerialName("replaced") val replaced: String,
    )
}
