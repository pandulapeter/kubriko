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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Puts project-wide definitions as [Input.put] has them and deletes those [Input.delete] names, as one step: what the custom
 * Event commands change, and what undoes a change of any kind. The project custom Blocks, whose order counts, are put back
 * through the type standing in for them instead ([ReplaceTypes]). Kubriko Creator's own building block; not a tool.
 */
@OptIn(EditorMutation::class)
internal object ReplaceDefinitions : WriteCommand<ReplaceDefinitions.Input> {
    override val name = "replace_definitions"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("ReplaceDefinitions")

    override fun target(context: CommandContext, input: Input) = input.targets.firstOrNull()

    override fun targets(context: CommandContext, input: Input) = input.targets

    override fun validate(context: CommandContext, input: Input) = Rejection(CommandProblem.NO_ACTOR_TYPES).takeIf { context.blockTypes == null }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        Applied(inverse = Invocation(ReplaceDefinitions, DefinitionKinds.all.fold(Input()) { undo, kind -> context.replace(kind, input, undo) }))

    /**
     * Makes the changes [input] holds of [kind].
     *
     * @return [undo] with what puts them back.
     */
    private fun <T : Any> CommandContext.replace(kind: DefinitionKind<T>, input: Input, undo: Input): Input {
        val put = input.put[kind]
        val delete = input.delete[kind].orEmpty()
        if (put.isEmpty() && delete.isEmpty()) return undo
        val putNames = put.mapNotNull(kind.nameOf)
        val previous = requireBlockTypes.definitions(kind).value.filter { kind.nameOf(it) in putNames || kind.nameOf(it) in delete }
        requireBlockTypes.replaceDefinitions(kind, put, delete)
        return Input(put = undo.put.with(kind, previous), delete = undo.delete + (kind to putNames - previous.mapNotNull(kind.nameOf).toSet()))
    }

    data class Input(
        val put: DefinitionSets = DefinitionSets.EMPTY,
        val delete: Map<DefinitionKind<*>, List<String>> = emptyMap(),
    ) {
        val targets: Set<CommandTarget>
            get() = put.mapNames(::targetOf).toSet() + delete.flatMap { (kind, names) -> names.map { targetOf(kind, it) } }
    }
}
