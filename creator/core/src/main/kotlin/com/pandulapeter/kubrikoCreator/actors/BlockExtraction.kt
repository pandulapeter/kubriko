/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The custom Block called [name] made of [run], one of an Event's: the values of [parameters] (by their [RunValue.index]) are
 * parameters of those names, as the Event's own values its Blocks use are. Values given one name are one parameter.
 */
public class BlockExtraction(
    public val name: String,
    private val run: BlockRun,
    private val parameters: Map<Int, String>,
) {
    private val taken = run.blocks.runValues().filter { it.index in parameters }.map { it.value.withParameter(parameters.getValue(it.index)) }
    private val blocks = run.blocks.withFixedValues { parameters[it.index] }

    /**
     * The name of a parameter that was given to values which differ, or null if each is of one value.
     */
    public val clashingParameter: String? = taken.groupBy { it.parameter }.entries.firstOrNull { it.value.distinct().size > 1 }?.key

    /**
     * The name of a parameter that would hide a Property the Blocks use, or null if none does.
     */
    public val hidingParameter: String? = parameters.values.firstOrNull(run::usesOfType)

    /**
     * The custom Block, each parameter starting as the value it has in [run].
     */
    public val customBlock: EventDefinition = EventDefinition(
        type = EventType.CUSTOM_BLOCK,
        name = name,
        parameters = taken.distinctBy { it.parameter }.mapNotNull { it.asFixedParameter() } + run.captured,
        locals = run.moved,
        otherActorType = run.otherActorType,
        blocks = blocks,
    )

    /**
     * The call of the custom Block that does what [other] does, or null if the custom Block does something else.
     */
    public fun callFor(other: BlockRun): BlockDefinition.CallBlock? {
        if (other.blocks.size != blocks.size || (other.otherActorType == null) != (run.otherActorType == null) || other.moved != run.moved || !haveSameSignature(other.captured, run.captured)) return null
        // What it reads from its type would be read from the parameter.
        if (parameters.values.any(other::usesOfType)) return null
        val arguments = LinkedHashMap<String, BlockArgument>()
        var isSame = true
        val masked = other.blocks.withFixedValues { value ->
            parameters[value.index]?.also { parameter ->
                val argument = value.value.withParameter(parameter)
                if (arguments.getOrPut(parameter) { argument } != argument) isSame = false
            }
        }
        return if (isSame && masked == blocks) BlockDefinition.CallBlock(name, arguments = arguments.values.toList() + other.captured.map { it.asArgument() }) else null
    }

    /**
     * Where the Blocks of [event] do what the custom Block does, in order and none in another, with the call that does it instead,
     * but for those at [skipped], in the [scope] of its type.
     */
    public fun matchesIn(event: EventDefinition, scope: BlockScope, skipped: IntRange? = null): List<Match> = buildList {
        var index = 0
        while (index + blocks.size <= event.blocks.size) {
            val indexes = index until index + blocks.size
            val isSkipped = skipped != null && indexes.first <= skipped.last && skipped.first <= indexes.last
            val call = if (isSkipped || event.blocks[index]::class != blocks[0]::class) null else (BlockRun.of(event, indexes, scope) as? BlockRun.Outcome.Found)?.run?.let(::callFor)
            if (call != null) add(Match(indexes, call))
            index = if (call == null) index + 1 else indexes.last + 1
        }
    }

    /**
     * Blocks at [indexes] of an Event that [call] can stand for.
     */
    public data class Match(
        val indexes: IntRange,
        val call: BlockDefinition.CallBlock,
    )
}

/**
 * [this] type with the Blocks of its Event at [eventIndex] at each of [matches] replaced by its call, without the local values
 * [moved] into the custom Block.
 */
public fun BlockTypeDefinition.withRunsReplaced(eventIndex: Int, matches: List<BlockExtraction.Match>, moved: List<PropertyDefinition>): BlockTypeDefinition =
    matches.sortedByDescending { it.indexes.first }.fold(this) { type, match -> type.withBlocksReplaced(eventIndex, match.indexes.first, match.indexes.count(), listOf(match.call)) }
        .withEvent(eventIndex) { event -> if (moved.isEmpty() || matches.isEmpty()) event else event.copy(locals = event.locals - moved.toSet()) }

/**
 * The parameter [this] argument is of, starting as its value, or null if that isn't a fixed one.
 */
internal fun BlockArgument.asFixedParameter(): PropertyDefinition? = when (this) {
    is BlockArgument.Number -> (value as? NumberValue.Fixed)?.let { PropertyDefinition.Number(parameter, it.value) }
    is BlockArgument.Text -> (value as? TextValue.Fixed)?.let { PropertyDefinition.Text(parameter, it.text) }
    is BlockArgument.Toggle -> (value as? ToggleValue.Fixed)?.let { PropertyDefinition.Toggle(parameter, it.isOn) }
    is BlockArgument.Color -> (value as? ColorValue.Fixed)?.let { PropertyDefinition.Color(parameter, it.argb) }
    is BlockArgument.ActorType -> (value as? ActorTypeValue.Fixed)?.let { PropertyDefinition.ActorType(parameter, it.name) }
    is BlockArgument.Sound -> (value as? SoundValue.Fixed)?.let { PropertyDefinition.Sound(parameter, it.path) }
    is BlockArgument.Music -> (value as? MusicValue.Fixed)?.let { PropertyDefinition.Music(parameter, it.path) }
    is BlockArgument.Scene -> (value as? SceneValue.Fixed)?.let { PropertyDefinition.Scene(parameter, it.name) }
    is BlockArgument.Key -> (value as? KeyValue.Fixed)?.let { PropertyDefinition.Key(parameter, it.key) }
    is BlockArgument.Actor, is BlockArgument.Place -> null
}

/**
 * The argument giving a parameter of [this] value's name the value itself.
 */
private fun PropertyDefinition.asArgument(): BlockArgument = when (this) {
    is PropertyDefinition.Number -> BlockArgument.Number(name, NumberValue.Property(name))
    is PropertyDefinition.Text -> BlockArgument.Text(name, TextValue.Property(name))
    is PropertyDefinition.Toggle -> BlockArgument.Toggle(name, ToggleValue.Property(name))
    is PropertyDefinition.Color -> BlockArgument.Color(name, ColorValue.Property(name))
    is PropertyDefinition.ActorType -> BlockArgument.ActorType(name, ActorTypeValue.Property(name))
    is PropertyDefinition.Sound -> BlockArgument.Sound(name, SoundValue.Property(name))
    is PropertyDefinition.Music -> BlockArgument.Music(name, MusicValue.Property(name))
    is PropertyDefinition.Scene -> BlockArgument.Scene(name, SceneValue.Property(name))
    is PropertyDefinition.Key -> BlockArgument.Key(name, KeyValue.Property(name))
    is PropertyDefinition.NumberList, is PropertyDefinition.TextList, is PropertyDefinition.Actor, is PropertyDefinition.Place -> error("$name is of a kind no parameter can be.")
}
