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

import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.familyCustomBlockNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A project custom Block copied into the user's own Blocks, with those it calls, or put in place of the one there it is a copy
 * of, whose content the user was shown. The project's then says which of them it is, so that a newer one is offered.
 */
@OptIn(EditorMutation::class)
public object AddToMyBlocks : WriteCommand<AddToMyBlocks.Input> {
    override val name: String = "add_to_my_blocks"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = when (val adding = addingIn(context, input)) {
        is MyBlockAdding.Refused -> adding.rejection
        is MyBlockAdding.Ready -> adding.replaced.firstOrNull { it.name !in input.replacing }?.let { Rejection(MyBlockProblem.DIFFERS, it.name) }
            ?: adding.replaced.firstOrNull { input.replacing[it.name]?.there != it.version }?.let { Rejection(MyBlockProblem.CHANGED_MEANWHILE, it.name) }
            ?: adding.added.firstOrNull { block -> input.replacing[block.name]?.let { it.here != block.version } == true }?.let { Rejection(MyBlockProblem.CHANGED_HERE, it.name) }
    }

    /**
     * What it does, refused too for a custom Block no project could use as it is, which a file written by hand may hold.
     */
    private fun addingIn(context: CommandContext, input: Input): MyBlockAdding {
        context.validateType(ProjectCustomBlocks.TYPE_NAME, allowsProject = true)?.let { return MyBlockAdding.Refused(it) }
        val adding = context.model.addingToMyBlocks(input.customBlock, context.myBlocks.state.value, input.isNew)
        if (adding !is MyBlockAdding.Ready) return adding
        val scope = context.scopeOf(context.requireType(ProjectCustomBlocks.TYPE_NAME))
        val names = context.familyCustomBlockNames(ProjectCustomBlocks.TYPE_NAME)
        return adding.reached.firstNotNullOfOrNull { block -> Rejection(CommandProblem.PROJECT_BLOCK_KOTLIN_BODY).takeIf { block.kotlinBody } ?: validateEvent(block, scope, names - block.name.orEmpty()) }?.let(MyBlockAdding::Refused) ?: adding
    }

    /**
     * What it would do, for the editor to show before it is asked to.
     */
    public fun preview(context: CommandContext, customBlock: String): Preview = when (val adding = addingIn(context, Input(customBlock))) {
        is MyBlockAdding.Refused -> Preview(adding.rejection)
        is MyBlockAdding.Ready -> Preview(rejection = null, adding.added, adding.replaced, hasNothingToDo = adding.added.isEmpty() && adding.definitions.isEmpty())
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.refreshMyBlocks()
        validate(context, input)?.let { return Applied.failed(it) }
        val adding = addingIn(context, input) as MyBlockAdding.Ready
        withContext(context.ioDispatcher) { context.handWrittenNameIn(adding.added.map { it.definition }) }?.let { return Applied.failed(it) }
        val restoring = if (adding.added.isEmpty()) {
            null
        } else {
            val outcome = context.changeMyBlocks(MyBlocksLibrary.Change(put = adding.added, expected = adding.replaced.associate { it.name to it.version }))
            outcome.rejection?.let { return Applied.failed(it) }
            Invocation(ChangeMyBlocks, (outcome as MyBlocksLibrary.Outcome.Made).inverse)
        }
        val saying = adding.definitions.associateBy { it.name }
        val applied = context.keepingTypes {
            val shared = context.requireType(ProjectCustomBlocks.TYPE_NAME)
            context.requireBlockTypes.put(shared.withEvents(shared.events.map { saying[it.name] ?: it }))
        }
        if (restoring == null) return applied
        // The library first, since it may refuse, which leaves the project as it is.
        val inverse = applied.inverse?.let { Invocation(CompositeCommand, CompositeCommand.Input(listOf(restoring, it.copy(isRestoring = true)))) } ?: restoring
        return Applied(inverse = inverse)
    }

    /**
     * @param rejection Why it can't be added, or null if it can.
     * @param added What would go into the library, itself last.
     * @param replaced What is there now that would be replaced, which [Input.replacing] has to name.
     * @param hasNothingToDo Whether it is there already, just as it is here.
     */
    public data class Preview(
        val rejection: Rejection?,
        val added: List<MyBlock> = emptyList(),
        val replaced: List<MyBlock> = emptyList(),
        val hasNothingToDo: Boolean = false,
    ) {
        /**
         * What [Input.replacing] is once the user agreed to all of this.
         */
        val agreed: Map<String, Replacement>
            get() = replaced.mapNotNull { there -> added.firstOrNull { it.name == there.name }?.let { there.name to Replacement(there = there.version, here = it.version) } }.toMap()
    }

    /**
     * What the user was shown of a Block of the library to be replaced: its version there, and that of the project's taking its
     * place.
     */
    @Serializable
    public data class Replacement(
        @SerialName("there") val there: String,
        @SerialName("here") val here: String,
    )

    /**
     * @param replacing What the user agreed to of each Block of the library that is replaced, by its name there.
     * @param isNew Whether it goes beside the one it is a copy of, as a Block of its own called what it is here.
     */
    @Serializable
    public data class Input(
        @SerialName("customBlock") val customBlock: String,
        @SerialName("replacing") val replacing: Map<String, Replacement> = emptyMap(),
        @SerialName("isNew") val isNew: Boolean = false,
    )
}
