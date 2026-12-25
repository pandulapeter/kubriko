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
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.foundation.englishWith

/**
 * The name of a Property, and the type it belongs to if it isn't the Blocks' own.
 */
internal data class OwnedName(val name: String, val owner: String? = null)

/**
 * Reads the values Blocks and conditions take, as [ValueWording] words them.
 */
internal class ValueForms(
    private val scope: BlockScope,
    private val keyName: (KeyChoice) -> String,
) {
    private val unchosen = NameRule(listOf(UNCHOSEN to ""))

    /**
     * A text in quotes, or while typing, any words not in quotes.
     */
    val quoted: SentenceRule<String> = token(SentenceToken.Kind.QUOTED).let { quoted ->
        SentenceRule { line, at ->
            line.read(quoted, at) + if (line.isTyped && !line.isAtEnd(at)) {
                (at + 1..line.tokens.size).map { end -> Reading(line.text.substring(line.tokens[at].start, line.tokens[end - 1].end), end, UNQUOTED_COST) }
            } else {
                emptyList()
            }
        }
    }
    private val fixedNumber: SentenceRule<Float> = token(SentenceToken.Kind.NUMBER).map { text -> text.toFloatOrNull()?.takeIf { it.isFinite() } }
    private val quotedName = token(SentenceToken.Kind.QUOTED)

    val typeName: SentenceRule<String> = anyOf(NameRule(scope.actorTypeNames.map { it to it }), unchosen)

    /**
     * A member of the cast, who is told by the name alone.
     */
    val castName: SentenceRule<String> = NameRule(scope.cast.keys.filter { it !in scope.actorTypeNames }.map { it to it })

    val castNameOrNone: SentenceRule<String> = anyOf(castName, unchosen)

    /**
     * What [rule] reads in a project with a cast, so that others are never offered what is about one.
     */
    fun <T> aboutCast(rule: SentenceRule<T>): SentenceRule<T> = if (scope.cast.isEmpty()) anyOf() else rule

    /**
     * A type the other Actor may be of.
     */
    val otherTypeName: SentenceRule<String> = anyOf(NameRule(scope.actorTypeNames.filter(scope::canOtherBe).map { it to it }), unchosen)

    /**
     * What [rule] reads where there is another Actor for it to be about.
     */
    fun <T> aboutOther(rule: SentenceRule<T>): SentenceRule<T> = if (scope.otherActor == null) anyOf() else rule

    private val propertyRules = HashMap<Set<PropertyKind>, SentenceRule<OwnedName>>()

    /**
     * A Property of one of [kinds]: the type's own, a Manager type's, or the other Actor's.
     */
    fun property(vararg kinds: PropertyKind): SentenceRule<OwnedName> = propertyRules.getOrPut(kinds.toSet()) {
        val own = scope.properties.filter { PropertyKind.of(it) in kinds }.map { it.name to OwnedName(it.name) }
        val managers = scope.managerTypes.flatMap { type -> type.properties.map { type.name to it } }
        val ofOther = scope.actorTypeNames.filter(scope::canOtherBe).flatMap { type -> scope.family?.propertiesOf(type).orEmpty().map { type to it } }
        val owned = (managers + scope.otherProperties + ofOther).filter { (_, property) -> PropertyKind.of(property) in kinds }
            .map { (owner, property) -> ValuePhrase.OF_OWNER.englishWith(listOf(property.name, owner)) to OwnedName(property.name, owner) }
        val unchosen = scope.managerTypes.map { ValuePhrase.OF_OWNER.englishWith(listOf(UNCHOSEN, it.name)) to OwnedName("", it.name) } + (UNCHOSEN to OwnedName(""))
        NameRule((own + owned).distinctBy { it.first } + unchosen)
    }

    /**
     * The Property a line that names none yet is about.
     */
    fun defaultProperty(vararg kinds: PropertyKind): OwnedName = OwnedName(scope.properties.firstOrNull { PropertyKind.of(it) in kinds }?.name.orEmpty())

    private val calls = CallForms(scope, this)

    fun <T : Any> resultOf(result: CustomBlockResult, make: (CustomBlockCallReading) -> T): SentenceRule<T> = calls.resultOf(result, make)

    val callBlock = calls.block

    fun <T> withArguments(base: SentenceRule<T>, parametersOf: (T) -> List<PropertyDefinition>, add: (T, List<BlockArgument>) -> T): SentenceRule<T> = calls.withArguments(base, parametersOf, add)

    private val edge: SentenceRule<NumberValue.Edge> = anyOf(
        form(ValuePhrase.LEFT_EDGE) { NumberValue.Edge(SceneEdge.LEFT) },
        form(ValuePhrase.RIGHT_EDGE) { NumberValue.Edge(SceneEdge.RIGHT) },
        form(ValuePhrase.TOP_EDGE) { NumberValue.Edge(SceneEdge.TOP) },
        form(ValuePhrase.BOTTOM_EDGE) { NumberValue.Edge(SceneEdge.BOTTOM) },
    ).let { bare ->
        anyOf(
            bare,
            form(ValuePhrase.PLUS, bare or NumberValue.Edge(), fixedNumber or 0f) { edge, offset -> edge.copy(offset = offset) },
            form(ValuePhrase.MINUS, bare or NumberValue.Edge(), fixedNumber or 0f) { edge, offset -> edge.copy(offset = -offset) },
        )
    }

    val listCount: SentenceRule<OwnedName> = property(PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST).let { list ->
        form(ValuePhrase.COUNT, list or defaultProperty(PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST)) { it }
    }

    val number: SentenceRule<NumberValue> = later { numbers }

    private val numbers: SentenceRule<NumberValue> by lazy {
        anyOf(
            fixedNumber.map { NumberValue.Fixed(it) },
            form(ValuePhrase.RANDOM, fixedNumber or 0f, fixedNumber or 1f) { from, to -> NumberValue.Random(from, to) },
            form(ValuePhrase.RANDOM_WHOLE, fixedNumber or 0f, fixedNumber or 1f) { from, to -> NumberValue.Random(from, to, isWhole = true) },
            form(ValuePhrase.RANDOM, edge or NumberValue.Edge(), edge or NumberValue.Edge(SceneEdge.RIGHT)) { from, to -> NumberValue.BetweenEdges(from.edge, from.offset, to.edge, to.offset) },
            edge,
            listCount.map { NumberValue.Count(it.name, it.owner) },
            form(ValuePhrase.ITEM, property(PropertyKind.NUMBER_LIST) or defaultProperty(PropertyKind.NUMBER_LIST), number or NumberValue.Fixed(0f)) { list, position -> NumberValue.Item(list.name, position, list.owner) },
            property(PropertyKind.NUMBER).map { NumberValue.Property(it.name, it.owner) },
            form(ValuePhrase.TIME_IN_STATE) { NumberValue.TimeInState() },
            aboutOther(form(ValuePhrase.TIME_IN_STATE_OF_OTHER, otherTypeName or "") { NumberValue.TimeInState(it) }),
            aboutCast(form(ValuePhrase.TIME_IN_STATE_OF, castName or "") { NumberValue.TimeInState(it) }),
            aboutCast(form(ValuePhrase.DISTANCE_TO, castName or "") { NumberValue.DistanceTo(it) }),
            aboutCast(form(ValuePhrase.DIRECTION_TO, castName or "") { NumberValue.DirectionTo(it) }),
            form(ValuePhrase.DISTANCE, typeName or "") { NumberValue.DistanceTo(it) },
            aboutOther(form(ValuePhrase.DISTANCE_TO_OTHER) { NumberValue.DistanceTo() }),
            form(ValuePhrase.DIRECTION, typeName or "") { NumberValue.DirectionTo(it) },
            aboutOther(form(ValuePhrase.DIRECTION_TO_OTHER) { NumberValue.DirectionTo() }),
            form(ValuePhrase.ACTORS_WITHIN, typeName or "", number or NumberValue.Fixed(100f)) { type, distance -> NumberValue.ActorsWithin(type, distance) },
            resultOf(CustomBlockResult.NUMBER) { NumberValue.Result(it.block, it.manager, it.arguments) },
        )
    }

    val direction: SentenceRule<NumberValue> = anyOf(form(ValuePhrase.DIRECTION_OF, number or NumberValue.Fixed(0f)) { it }, number.map { it as? NumberValue.DirectionTo })

    val seconds = counted(ValuePhrase.ONE_SECOND, ValuePhrase.SECONDS)
    val milliseconds = counted(ValuePhrase.ONE_MILLISECOND, ValuePhrase.MILLISECONDS)
    val units = counted(ValuePhrase.ONE_UNIT, ValuePhrase.UNITS)
    val times = counted(ValuePhrase.ONE_TIME, ValuePhrase.TIMES)
    val degrees = counted(ValuePhrase.ONE_DEGREE, ValuePhrase.DEGREES)

    private fun counted(one: ValuePhrase, many: ValuePhrase): SentenceRule<NumberValue> =
        anyOf(form(many, number or NumberValue.Fixed(1f)) { it }, form(one, number or NumberValue.Fixed(1f)) { it })

    val text: SentenceRule<TextValue> by lazy {
        anyOf(
            property(PropertyKind.TEXT).map { TextValue.Property(it.name, it.owner) },
            form(ValuePhrase.ITEM, property(PropertyKind.TEXT_LIST) or defaultProperty(PropertyKind.TEXT_LIST), number or NumberValue.Fixed(0f)) { list, position -> TextValue.Item(list.name, position, list.owner) },
            form(ValuePhrase.OFFERED) { TextValue.Offered },
            resultOf(CustomBlockResult.TEXT) { TextValue.Result(it.block, it.manager, it.arguments) },
            quoted.map { TextValue.Fixed(it) },
        )
    }

    val toggle: SentenceRule<ToggleValue> = anyOf(
        form(ValuePhrase.ON) { ToggleValue.Fixed(true) },
        form(ValuePhrase.OFF) { ToggleValue.Fixed(false) },
        property(PropertyKind.TOGGLE).map { ToggleValue.Property(it.name, it.owner) },
    )

    val color: SentenceRule<ColorValue> = anyOf(
        token(SentenceToken.Kind.COLOR).map { text -> ColorHex.parse(text)?.let { ColorValue.Fixed(it) } },
        property(PropertyKind.COLOR).map { ColorValue.Property(it.name, it.owner) },
    )

    val actorType: SentenceRule<ActorTypeValue> = anyOf(
        typeName.map { ActorTypeValue.Fixed(it) },
        castName.map { ActorTypeValue.Fixed(it) },
        property(PropertyKind.ACTOR_TYPE).map { property -> property.takeIf { it.name.isNotEmpty() }?.let { ActorTypeValue.Property(it.name, it.owner) } },
    )

    val sound: SentenceRule<SoundValue> = anyOf(
        fileAmong(scope.audioFiles?.sounds).map { SoundValue.Fixed(it) },
        property(PropertyKind.SOUND).map { property -> property.takeIf { it.name.isNotEmpty() }?.let { SoundValue.Property(it.name, it.owner) } },
    )

    val music: SentenceRule<MusicValue> = anyOf(
        fileAmong(scope.audioFiles?.music).map { MusicValue.Fixed(it) },
        property(PropertyKind.MUSIC).map { property -> property.takeIf { it.name.isNotEmpty() }?.let { MusicValue.Property(it.name, it.owner) } },
    )

    val scene: SentenceRule<SceneValue> = anyOf(
        choiceAmong(scope.sceneNames) { listOf(it) }.map { SceneValue.Fixed(it) },
        property(PropertyKind.SCENE).map { property -> property.takeIf { it.name.isNotEmpty() }?.let { SceneValue.Property(it.name, it.owner) } },
    )

    val keyChoice: SentenceRule<KeyChoice> by lazy { NameRule(KeyChoice.all.flatMap { key -> setOf(keyName(key), key.composeKeyName).map { it to key } }) }

    val key: SentenceRule<KeyValue> = anyOf(later { keyChoice }.map { KeyValue.Fixed(it) }, property(PropertyKind.KEY).map { property -> property.takeIf { it.name.isNotEmpty() }?.let { KeyValue.Property(it.name, it.owner) } })

    val place: SentenceRule<PlaceValue> by lazy {
        anyOf(
            form(ValuePhrase.POINT, number or NumberValue.Fixed(0f), number or NumberValue.Fixed(0f)) { x, y -> PlaceValue.Point(x, y) },
            form(ValuePhrase.WHERE_IT_STARTED) { PlaceValue.Start },
            aboutOther(form(ValuePhrase.THE_OTHER_ACTOR) { PlaceValue.Other }),
            form(ValuePhrase.OF_NEAREST, typeName or "") { PlaceValue.Nearest(it) },
            castName.map { PlaceValue.Nearest(it) },
            form(ValuePhrase.MARKER, text or TextValue.Fixed("")) { PlaceValue.Marker(it) },
        )
    }

    /**
     * What a call or a new Actor is given for [parameter].
     */
    fun argumentFor(parameter: PropertyDefinition): SentenceRule<BlockArgument> = parameter.name.let { name ->
        when (parameter) {
            is PropertyDefinition.Number -> number.map { BlockArgument.Number(name, it) }
            is PropertyDefinition.Text -> text.map { BlockArgument.Text(name, it) }
            is PropertyDefinition.Toggle -> toggle.map { BlockArgument.Toggle(name, it) }
            is PropertyDefinition.Color -> color.map { BlockArgument.Color(name, it) }
            is PropertyDefinition.ActorType -> actorType.map { BlockArgument.ActorType(name, it) }
            is PropertyDefinition.Sound -> sound.map { BlockArgument.Sound(name, it) }
            is PropertyDefinition.Music -> music.map { BlockArgument.Music(name, it) }
            is PropertyDefinition.Scene -> scene.map { BlockArgument.Scene(name, it) }
            is PropertyDefinition.Key -> key.map { BlockArgument.Key(name, it) }
            is PropertyDefinition.Actor -> anyOf(form(ValuePhrase.THIS_ACTOR) { BlockArgument.Actor(name, ActorValue.THIS) }, aboutOther(form(ValuePhrase.THE_OTHER_ACTOR) { BlockArgument.Actor(name, ActorValue.OTHER) }))
            is PropertyDefinition.Place -> place.map { BlockArgument.Place(name, it) }
            is PropertyDefinition.NumberList, is PropertyDefinition.TextList -> SentenceRule { _, _ -> emptyList() }
        }
    }

    /**
     * One of [paths] by its whole path or its file name, where no other has that.
     */
    private fun fileAmong(paths: List<String>?) = choiceAmong(paths) { path ->
        val name = path.substringAfterLast('/')
        if (paths.orEmpty().count { it.substringAfterLast('/') == name } == 1) listOf(path, name, name.substringBeforeLast('.')) else listOf(path)
    }

    /**
     * One of [choices] in quotes, as any of its [namesOf], or any at all where they aren't known; while typing, the quotes can
     * be left out.
     */
    private fun choiceAmong(choices: List<String>?, namesOf: (String) -> List<String>): SentenceRule<String> {
        if (choices == null) return anyOf(quotedName, unchosen)
        val names = choices.flatMap { choice -> namesOf(choice).map { it to choice } }
        return anyOf(quotedName.map { text -> names.firstOrNull { it.first.equals(text, ignoreCase = true) }?.second }, NameRule(names).whileTyping(cost = 1), unchosen)
    }

    private fun token(kind: SentenceToken.Kind): SentenceRule<String> =
        SentenceRule { line, at -> listOfNotNull(line.tokens.getOrNull(at)?.takeIf { it.kind == kind }?.let { Reading(it.text, at + 1) }) }

    private companion object {
        /**
         * What reading words without quotes as a text costs, so that anything they name comes first.
         */
        const val UNQUOTED_COST = 10
    }
}
