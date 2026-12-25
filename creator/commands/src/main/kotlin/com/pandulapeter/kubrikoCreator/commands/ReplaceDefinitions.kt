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
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Puts project-wide definitions as [Input.put] has them and deletes those [Input.delete] names, as one step: what the commands for custom
 * Events and the cast change, and what undoes a change of any kind. The project custom Blocks, whose order counts, are put back
 * through the type standing in for them instead ([ReplaceTypes]). Kubriko Creator's own building block; not a tool.
 */
@OptIn(EditorMutation::class)
internal object ReplaceDefinitions : WriteCommand<ReplaceDefinitions.Input> {
    override val name = "replace_definitions"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("ReplaceDefinitions")

    override fun target(context: CommandContext, input: Input) = input.targets.firstOrNull()

    override fun targets(context: CommandContext, input: Input) = input.targets

    override fun validate(context: CommandContext, input: Input): Rejection? {
        val blockTypes = context.blockTypes ?: return Rejection(CommandProblem.NO_ACTOR_TYPES)
        return input.returning.firstOrNull { blockTypes.isTakenSince(it, input) }?.let { Rejection(if (it.kind == DefinitionKinds.CAST) NameProblem.CAST_MEMBER_TAKEN else NameProblem.CUSTOM_EVENT_TAKEN) }
    }

    /**
     * Whether another definition of its kind than those [input] takes away is called as [returning] is, or something else has
     * been since.
     */
    private fun BlockTypes.isTakenSince(returning: ReturningDefinition, input: Input): Boolean {
        val others = namesOf(returning.kind) - input.delete[returning.kind].orEmpty().toSet()
        return others.any { it.equals(returning.name, ignoreCase = true) } || (!returning.wasNameTakenElsewhere && isNameTakenElsewhere(returning.kind, returning.name))
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val undo = Input(returning = context.requireBlockTypes.takenAwayBy(input))
        return Applied(inverse = Invocation(ReplaceDefinitions, DefinitionKinds.all.fold(undo) { undoing, kind -> context.replace(kind, input, undoing) }))
    }

    /**
     * The definitions sharing their names with the types that [input], about to be made, takes away, which undoing it brings
     * back.
     */
    private fun BlockTypes.takenAwayBy(input: Input): List<ReturningDefinition> = DefinitionKinds.sharingNamesWithTypes.flatMap { kind ->
        val putNames = input.put.namesOf(kind)
        val names = namesOf(kind)
        input.delete[kind].orEmpty().filter { it !in putNames && it in names }.map { ReturningDefinition(kind, it, isNameTakenElsewhere(kind, it)) }
    }

    /**
     * Whether something that isn't of [kind] is called [name], which only a definition whose file was written by hand may
     * share: a type, the file of one that can't be read, a type converted to code, or a definition of another kind.
     */
    private fun BlockTypes.isNameTakenElsewhere(kind: DefinitionKind<*>, name: String): Boolean {
        val ofOtherKinds = DefinitionKinds.sharingNamesWithTypes.filter { it != kind }.flatMap { namesOf(it) }
        return (types.value.map { it.name } + unreadableFiles.value.map { it.name } + convertedNames.value + ofOtherKinds).any { it.equals(name, ignoreCase = true) }
    }

    private fun <T : Any> BlockTypes.namesOf(kind: DefinitionKind<T>): List<String> = definitions(kind).value.mapNotNull(kind.nameOf)

    private fun <T : Any> DefinitionSets.namesOf(kind: DefinitionKind<T>): List<String> = get(kind).mapNotNull(kind.nameOf)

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
        return undo.copy(put = undo.put.with(kind, previous), delete = undo.delete + (kind to putNames - previous.mapNotNull(kind.nameOf).toSet()))
    }

    /**
     * @param wasNameTakenElsewhere Whether something that isn't of [kind] had the name [name] already when the definition lost
     *   it, which then doesn't stop it from coming back.
     */
    data class ReturningDefinition(
        val kind: DefinitionKind<*>,
        val name: String,
        val wasNameTakenElsewhere: Boolean,
    )

    /**
     * @param returning The definitions among [put] that an undo brings back, whose names nothing may have taken since.
     */
    data class Input(
        val put: DefinitionSets = DefinitionSets.EMPTY,
        val delete: Map<DefinitionKind<*>, List<String>> = emptyMap(),
        val returning: List<ReturningDefinition> = emptyList(),
    ) {
        val targets: Set<CommandTarget>
            get() = put.mapNames(::targetOf).toSet() + delete.flatMap { (kind, names) -> names.map { targetOf(kind, it) } }
    }
}
