/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.foundation.Phrase
import kotlin.math.absoluteValue

/**
 * Words the values Blocks and conditions take, for [SentenceWriter].
 */
internal class ValueWording(
    private val scope: BlockScope,
    private val keyName: (KeyChoice) -> String,
) {
    /**
     * Whether [name] is a member of the cast's, who is told by it alone, rather than a type's.
     */
    fun isMember(name: String?): Boolean = name in scope.cast && name !in scope.actorTypeNames

    fun isMember(value: ActorTypeValue): Boolean = isMember(value.fixedName)

    fun of(value: NumberValue): Phrase = when (value) {
        is NumberValue.Fixed -> number(value.value)
        is NumberValue.Random -> Phrase.Of(if (value.isWhole) ValuePhrase.RANDOM_WHOLE else ValuePhrase.RANDOM, number(value.from), number(value.to))
        is NumberValue.Property -> named(value.property, value.manager)
        is NumberValue.Item -> Phrase.Of(ValuePhrase.ITEM, named(value.property, value.manager), of(value.position))
        is NumberValue.Count -> Phrase.Of(ValuePhrase.COUNT, named(value.property, value.manager))
        is NumberValue.Edge -> edge(value.edge, value.offset)
        is NumberValue.BetweenEdges -> Phrase.Of(ValuePhrase.RANDOM, edge(value.from, value.fromOffset), edge(value.to, value.toOffset))
        is NumberValue.Result -> resultOf(value)
        is NumberValue.TimeInState -> value.actorType?.let { Phrase.Of(if (isMember(it)) ValuePhrase.TIME_IN_STATE_OF else ValuePhrase.TIME_IN_STATE_OF_OTHER, named(it)) } ?: Phrase.Of(ValuePhrase.TIME_IN_STATE)
        is NumberValue.DistanceTo -> value.actorType?.let { Phrase.Of(if (isMember(it)) ValuePhrase.DISTANCE_TO else ValuePhrase.DISTANCE, named(it)) } ?: Phrase.Of(ValuePhrase.DISTANCE_TO_OTHER)
        is NumberValue.DirectionTo -> value.actorType?.let { Phrase.Of(if (isMember(it)) ValuePhrase.DIRECTION_TO else ValuePhrase.DIRECTION, named(it)) } ?: Phrase.Of(ValuePhrase.DIRECTION_TO_OTHER)
        is NumberValue.ActorsWithin -> Phrase.Of(ValuePhrase.ACTORS_WITHIN, named(value.actorType), of(value.distance))
    }

    /**
     * [value] as a direction, which one towards something already reads as.
     */
    fun direction(value: NumberValue): Phrase = of(value).let { if (value is NumberValue.DirectionTo) it else Phrase.Of(ValuePhrase.DIRECTION_OF, it) }

    /**
     * [value] with what it counts: [one], or [many] unless it is 1.
     */
    fun counted(value: NumberValue, one: ValuePhrase, many: ValuePhrase): Phrase = Phrase.Of(if (value == NumberValue.Fixed(1f)) one else many, of(value))

    fun seconds(value: NumberValue): Phrase = counted(value, ValuePhrase.ONE_SECOND, ValuePhrase.SECONDS)

    fun units(value: NumberValue): Phrase = counted(value, ValuePhrase.ONE_UNIT, ValuePhrase.UNITS)

    fun of(value: TextValue): Phrase = when (value) {
        is TextValue.Fixed -> quoted(value.text)
        is TextValue.Property -> named(value.property, value.manager)
        is TextValue.Item -> Phrase.Of(ValuePhrase.ITEM, named(value.property, value.manager), of(value.position))
        is TextValue.Result -> resultOf(value)
        TextValue.Offered -> Phrase.Of(ValuePhrase.OFFERED)
    }

    fun of(value: ToggleValue): Phrase = when (value) {
        is ToggleValue.Fixed -> Phrase.Of(if (value.isOn) ValuePhrase.ON else ValuePhrase.OFF)
        is ToggleValue.Property -> named(value.property, value.manager)
    }

    fun of(value: ColorValue): Phrase = when (value) {
        is ColorValue.Fixed -> Phrase.Name(ColorHex.format(value.argb))
        is ColorValue.Property -> named(value.property, value.manager)
    }

    fun of(value: ActorTypeValue): Phrase = when (value) {
        is ActorTypeValue.Fixed -> named(value.name)
        is ActorTypeValue.Property -> named(value.property, value.manager)
    }

    fun of(value: SoundValue): Phrase = when (value) {
        is SoundValue.Fixed -> file(value.path, scope.audioFiles?.sounds)
        is SoundValue.Property -> named(value.property, value.manager)
    }

    fun of(value: MusicValue): Phrase = when (value) {
        is MusicValue.Fixed -> file(value.path, scope.audioFiles?.music)
        is MusicValue.Property -> named(value.property, value.manager)
    }

    fun of(value: SceneValue): Phrase = when (value) {
        is SceneValue.Fixed -> if (value.name.isEmpty()) named("") else quoted(value.name)
        is SceneValue.Property -> named(value.property, value.manager)
    }

    fun of(value: KeyValue): Phrase = when (value) {
        is KeyValue.Fixed -> of(value.key)
        is KeyValue.Property -> named(value.property, value.manager)
    }

    fun of(key: KeyChoice): Phrase = Phrase.Name(keyName(key))

    fun of(place: PlaceValue): Phrase = when (place) {
        is PlaceValue.Point -> Phrase.Of(ValuePhrase.POINT, of(place.x), of(place.y))
        PlaceValue.Start -> Phrase.Of(ValuePhrase.WHERE_IT_STARTED)
        PlaceValue.Other -> Phrase.Of(ValuePhrase.THE_OTHER_ACTOR)
        is PlaceValue.Nearest -> named(place.actorType).let { if (isMember(place.actorType)) it else Phrase.Of(ValuePhrase.OF_NEAREST, it) }
        is PlaceValue.Marker -> Phrase.Of(ValuePhrase.MARKER, of(place.name))
    }

    fun of(argument: BlockArgument): Phrase = when (argument) {
        is BlockArgument.Number -> of(argument.value)
        is BlockArgument.Text -> of(argument.value)
        is BlockArgument.Toggle -> of(argument.value)
        is BlockArgument.Color -> of(argument.value)
        is BlockArgument.ActorType -> of(argument.value)
        is BlockArgument.Sound -> of(argument.value)
        is BlockArgument.Music -> of(argument.value)
        is BlockArgument.Scene -> of(argument.value)
        is BlockArgument.Key -> of(argument.value)
        is BlockArgument.Actor -> Phrase.Of(if (argument.value == ActorValue.THIS) ValuePhrase.THIS_ACTOR else ValuePhrase.THE_OTHER_ACTOR)
        is BlockArgument.Place -> of(argument.value)
    }

    /**
     * The name of one of the project's things, and whose it is, or `…` until one is chosen.
     */
    fun named(name: String, owner: String? = null): Phrase = Phrase.Name(name.ifEmpty { UNCHOSEN }).let { if (owner == null) it else Phrase.Of(ValuePhrase.OF_OWNER, it, named(owner)) }

    fun quoted(text: String): Phrase = Phrase.Of(ValuePhrase.QUOTED, Phrase.Name(QuotedText.escape(text)))

    /**
     * What the custom Block [call] runs reads as with what the call gives it: its sentence, or null if it has none or is gone.
     * One whose result is read is a part of another sentence, so it doesn't start with a capital letter.
     */
    fun sentenceOf(call: CallsCustomBlock): Phrase? {
        val signature = scope.customBlockCalledBy(call) ?: return null
        val sentence = signature.sentence?.let { if (call.readsResult == null) it else it.replaceFirstChar(Char::lowercase) } ?: return null
        val parts = CustomBlockSentence.partsOf(sentence, signature.parameters).map { part ->
            when (part) {
                is CustomBlockSentence.Part.Words -> Phrase.Name(part.text)
                is CustomBlockSentence.Part.Parameter -> givenTo(part.parameter, call, hasOwnDefault = signature.word?.hasOwnDefaultFor(part.parameter.name) == true)
            }
        }
        val after = CustomBlockSentence.parametersAfter(sentence, signature.parameters).map { it.name }
        return withArguments(Phrase.Joined(parts).ownedBy(call.manager), call.arguments.filter { it.parameter in after })
    }

    /**
     * The custom Block [call] runs by its name, a hand-written one by its own rather than its full one, with what the call gives it.
     */
    fun nameOf(call: CallsCustomBlock): Phrase = withArguments(named(call.block.substringAfterLast('.'), call.manager), call.arguments)

    fun withArguments(phrase: Phrase, arguments: List<BlockArgument>): Phrase =
        if (arguments.isEmpty()) phrase else Phrase.Of(BlockPhrase.WITH_ARGUMENTS, phrase, joined(arguments.map { Phrase.Of(ValuePhrase.ARGUMENT, named(it.parameter), of(it)) }, isAll = true))

    private fun Phrase.ownedBy(manager: String?) = if (manager == null) this else Phrase.Of(ValuePhrase.OF_OWNER, this, named(manager))

    private fun givenTo(parameter: PropertyDefinition, call: CallsCustomBlock, hasOwnDefault: Boolean): Phrase =
        (call.arguments.firstOrNull { it.parameter == parameter.name } ?: if (hasOwnDefault) null else BlockArgument.defaultOf(parameter))?.let(::of)
            ?: Phrase.Of(ValuePhrase.USUAL, Phrase.Name(parameter.name))

    private fun resultOf(call: CallsCustomBlock): Phrase = sentenceOf(call) ?: Phrase.Of(ValuePhrase.RESULT, nameOf(call))

    private fun edge(edge: SceneEdge, offset: Float): Phrase {
        val phrase = Phrase.Of(
            when (edge) {
                SceneEdge.LEFT -> ValuePhrase.LEFT_EDGE
                SceneEdge.RIGHT -> ValuePhrase.RIGHT_EDGE
                SceneEdge.TOP -> ValuePhrase.TOP_EDGE
                SceneEdge.BOTTOM -> ValuePhrase.BOTTOM_EDGE
            },
        )
        return if (offset == 0f) phrase else Phrase.Of(if (offset > 0f) ValuePhrase.PLUS else ValuePhrase.MINUS, phrase, number(offset.absoluteValue))
    }

    /**
     * The file at [path] by its name alone where no other of [files] has it.
     */
    private fun file(path: String, files: List<String>?): Phrase {
        if (path.isEmpty()) return named("")
        val name = path.substringAfterLast('/')
        return quoted(if (files?.singleOrNull { it.substringAfterLast('/') == name } == path) name else path)
    }

    private fun number(value: Float): Phrase = Phrase.Name(if (value == value.toLong().toFloat()) value.toLong().toString() else value.toString())
}

/**
 * [phrases] listed with an "and" before the last ([isAll]), or an "or".
 */
internal fun joined(phrases: List<Phrase>, isAll: Boolean): Phrase = when (phrases.size) {
    0 -> Phrase.Of(ConditionPhrase.NOTHING)
    1 -> phrases.single()
    2 -> Phrase.Of(if (isAll) ConditionPhrase.AND else ConditionPhrase.OR, phrases)
    else -> Phrase.Of(
        if (isAll) ConditionPhrase.LAST_AND else ConditionPhrase.LAST_OR,
        phrases.dropLast(1).reduce { listed, next -> Phrase.Of(ConditionPhrase.LISTED, listed, next) },
        phrases.last(),
    )
}

/**
 * What stands for something not chosen yet.
 */
internal const val UNCHOSEN = "…"
