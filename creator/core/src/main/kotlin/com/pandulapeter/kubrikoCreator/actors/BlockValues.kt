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

import kotlin.math.roundToLong

/**
 * What [withValues] makes of each value a Block, a condition, or an animated value takes, by its kind; each kind is left
 * as it is unless overridden. Every value field of every Block is reached through the one exhaustive `when` of
 * [withValues], so a new field, or a new kind of value, is added in one place and every reader and replacer follows.
 * What a field names by itself (an Actor type, a Scene, a sound, or music) comes with what it names it for, and a number
 * with what it is for, so no number field can be added without saying which numbers it takes.
 */
public interface ValueTransform {
    public fun number(value: NumberValue, role: NumberRole): NumberValue = value

    public fun color(value: ColorValue): ColorValue = value

    public fun actorType(value: ActorTypeValue, role: NameRole): ActorTypeValue = value

    public fun text(value: TextValue): TextValue = value

    public fun toggle(value: ToggleValue): ToggleValue = value

    public fun sound(value: SoundValue, role: NameRole): SoundValue = value

    public fun music(value: MusicValue, role: NameRole): MusicValue = value

    public fun scene(value: SceneValue, role: NameRole): SceneValue = value

    public fun key(value: KeyValue): KeyValue = value

    /**
     * A place, once the numbers inside it are transformed.
     */
    public fun place(value: PlaceValue): PlaceValue = value

    /**
     * A call of a custom Block that a value or a condition makes for its [result], with its arguments already transformed.
     */
    public fun call(call: CustomBlockCall, result: CustomBlockResult?): CustomBlockCall = call

    /**
     * Each condition, once its values and the conditions it combines are transformed.
     */
    public fun condition(condition: ConditionDefinition): ConditionDefinition = condition
}

/**
 * [value] transformed by [this], after the values inside it: those its custom Block's call gives the parameters, the
 * position of the item it reads, or the distance it counts Actors within, in a field for [role].
 */
internal fun ValueTransform.numberOf(value: NumberValue, role: NumberRole): NumberValue = number(
    when (value) {
        is NumberValue.Result -> value.withCall(call(value.call.withArgumentValues(this), CustomBlockResult.NUMBER))
        is NumberValue.Item -> value.copy(position = positionOf(value.position))
        is NumberValue.ActorsWithin -> value.copy(distance = numberOf(value.distance, NumberRole.DISTANCE))
        else -> value
    },
    role,
)

private fun ValueTransform.placeOf(value: PlaceValue): PlaceValue = place(
    when (value) {
        is PlaceValue.Point -> value.copy(x = numberOf(value.x, NumberRole.X), y = numberOf(value.y, NumberRole.Y))
        is PlaceValue.Marker -> value.copy(name = textOf(value.name))
        PlaceValue.Start, PlaceValue.Other, is PlaceValue.Nearest -> value
    },
)

private fun ValueTransform.textOf(value: TextValue): TextValue = text(
    when (value) {
        is TextValue.Result -> value.withCall(call(value.call.withArgumentValues(this), CustomBlockResult.TEXT))
        is TextValue.Item -> value.copy(position = positionOf(value.position))
        else -> value
    },
)

/**
 * [position] transformed as [numberOf] does, and whole, as it is saved, when what it became is a fixed number.
 */
private fun ValueTransform.positionOf(position: NumberValue): NumberValue = numberOf(position, NumberRole.COUNT).let {
    if (it is NumberValue.Fixed && it.value.isFinite()) NumberValue.Fixed(it.value.roundToLong().toFloat()) else it
}

private fun CustomBlockCall.withArgumentValues(transform: ValueTransform) = copy(arguments = arguments.map { it.withValues(transform) })

/**
 * [this] Block with each value it takes, in the order its fields are declared, replaced by what [transform] makes of it.
 */
public fun BlockDefinition.withValues(transform: ValueTransform): BlockDefinition = when (this) {
    is BlockDefinition.SetVelocity -> copy(x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y))
    is BlockDefinition.AddToVelocity -> copy(x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y))
    is BlockDefinition.MoveInDirection -> copy(direction = transform.numberOf(direction, NumberRole.DIRECTION), speed = transform.numberOf(speed, NumberRole.SPEED))
    is BlockDefinition.MoveWithKeys -> copy(speed = transform.numberOf(speed, NumberRole.SPEED))
    is BlockDefinition.JumpTo -> copy(x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y))
    is BlockDefinition.SetNumber -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is BlockDefinition.ChangeNumber -> copy(by = transform.numberOf(by, NumberRole.VALUE))
    is BlockDefinition.SetText -> copy(value = transform.textOf(value))
    is BlockDefinition.SetToggle -> copy(value = transform.toggle(value))
    is BlockDefinition.SetColorProperty -> copy(value = transform.color(value))
    is ListBlock.ChangeNumberList -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is ListBlock.ChangeTextList -> copy(value = transform.textOf(value))
    is BlockDefinition.AddActor -> copy(actorType = transform.actorType(actorType, NameRole.ADDS), x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y), arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.MoveTowardsNearest -> copy(actorType = transform.actorType(actorType, NameRole.MOVES_TOWARDS), speed = transform.numberOf(speed, NumberRole.SPEED))
    is BlockDefinition.MoveTowardsOther -> copy(speed = transform.numberOf(speed, NumberRole.SPEED))
    is BlockDefinition.StartTimer -> copy(seconds = transform.numberOf(seconds, NumberRole.TIME))
    is BlockDefinition.SetFrame -> copy(frame = transform.numberOf(frame, NumberRole.COUNT))
    is BlockDefinition.SetAnimation -> copy(speed = transform.numberOf(speed, NumberRole.SPEED))
    is BlockDefinition.SetColor -> copy(colors = colors.map(transform::color))
    is BlockDefinition.SetOpacity -> copy(percent = transform.numberOf(percent, NumberRole.OPACITY))
    is BlockDefinition.ChangeOpacity -> copy(by = transform.numberOf(by, NumberRole.CHANGE))
    is BlockDefinition.SetSize -> copy(width = transform.numberOf(width, NumberRole.SIZE), height = transform.numberOf(height, NumberRole.SIZE))
    is BlockDefinition.SetScale -> copy(scale = transform.numberOf(scale, NumberRole.SCALE))
    is BlockDefinition.ChangeScale -> copy(by = transform.numberOf(by, NumberRole.CHANGE))
    is BlockDefinition.Animate -> copy(value = value.withValues(transform), seconds = transform.numberOf(seconds, NumberRole.TIME))
    is BlockDefinition.Repeat -> copy(times = transform.numberOf(times, NumberRole.COUNT))
    is TimeBlock.Wait -> copy(seconds = transform.numberOf(seconds, NumberRole.TIME))
    is MovingBlock.WalkTo -> copy(place = transform.placeOf(place), speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.TurnTowards -> copy(place = transform.placeOf(place), speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.Patrol -> copy(places = places.map { transform.placeOf(it) }, speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.SlowToStop -> copy(speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.Follow -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance, NumberRole.DISTANCE), speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.KeepAway -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance, NumberRole.DISTANCE), speed = transform.numberOf(speed, NumberRole.PACE))
    is MovingBlock.Wander -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance, NumberRole.DISTANCE), speed = transform.numberOf(speed, NumberRole.PACE), pauseSeconds = transform.numberOf(pauseSeconds, NumberRole.TIME))
    is TimeBlock.WaitUntil -> copy(condition = condition.withValues(transform))
    is BlockDefinition.WithActors -> copy(name = name?.let(transform::textOf))
    is BlockDefinition.PlaySound -> copy(sound = transform.sound(sound, NameRole.PLAYS), volume = transform.numberOf(volume, NumberRole.VOLUME))
    is BlockDefinition.PlayMusic -> copy(music = transform.music(music, NameRole.PLAYS), volume = transform.numberOf(volume, NumberRole.VOLUME))
    is BlockDefinition.GoToScene -> copy(scene = transform.scene(scene, NameRole.GOES_TO))
    is SavingBlock.StartNewGame -> copy(scene = transform.scene(scene, NameRole.GOES_TO))
    is CameraBlock.MoveCamera -> copy(x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y))
    is CameraBlock.ShakeCamera -> copy(strength = transform.numberOf(strength, NumberRole.SHAKE), durationInMilliseconds = transform.numberOf(durationInMilliseconds, NumberRole.SHAKE))
    is CameraBlock.ZoomCamera -> copy(zoom = transform.numberOf(zoom, NumberRole.ZOOM))
    is BlockDefinition.If -> copy(condition = condition.withValues(transform), checkedEvery = checkedEvery?.let { transform.numberOf(it, NumberRole.TIME) })
    is BlockDefinition.SwitchState -> copy(minimumSeconds = minimumSeconds?.let { transform.numberOf(it, NumberRole.TIME) })
    is OfferInteraction -> copy(prompt = transform.textOf(prompt), reach = transform.numberOf(reach, NumberRole.DISTANCE))
    is ConversationBlock.Say -> copy(seconds = seconds?.let { transform.numberOf(it, NumberRole.TIME) })
    is ConversationBlock.SayAloud -> copy(seconds = transform.numberOf(seconds, NumberRole.TIME))
    is ConversationBlock.HighlightChoice -> copy(by = transform.numberOf(by, NumberRole.COUNT))
    is BlockDefinition.CallBlock -> copy(arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.SendEvent -> copy(arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.ResultNumber -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is BlockDefinition.ResultText -> copy(value = transform.textOf(value))
    is BlockDefinition.ResultToggle -> copy(value = transform.toggle(value))
    is BlockDefinition.Stop, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf,
    BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther, is BlockDefinition.StopTimer, is RoutineBlock, BlockDefinition.RestartScene, is BlockDefinition.PauseGame, SavingBlock.SaveGame, SavingBlock.LoadGame,
    BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, BlockDefinition.Else,
    BlockDefinition.End, is NoteBlock, is BlockDefinition.Log, is BlockDefinition.Kotlin, TimeBlock.RepeatForever, is TimeBlock.WaitForEvent, is StoryBlock, is ConversationBlock.Choice, is ConversationBlock.Section, is ConversationBlock.GoToSection,
    is ConversationBlock.StartConversation, ConversationBlock.EndConversation, ConversationBlock.AdvanceConversation,
    -> this
}

/**
 * [this] condition with each value it takes, those of the conditions it combines too, replaced by what [transform] makes
 * of it.
 */
public fun ConditionDefinition.withValues(transform: ValueTransform): ConditionDefinition = transform.condition(
    when (this) {
    is ConditionDefinition.Number -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is ConditionDefinition.Velocity -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is ConditionDefinition.ActorCount -> copy(value = transform.numberOf(value, NumberRole.MEASURE))
    is ConditionDefinition.Distance -> copy(actorType = transform.actorType(actorType, NameRole.MEASURES), value = transform.numberOf(value, NumberRole.MEASURE))
    is ConditionDefinition.Compare -> copy(value = transform.numberOf(value, NumberRole.VALUE), to = transform.numberOf(to, NumberRole.VALUE))
    is ConditionDefinition.CanSee -> copy(distance = transform.numberOf(distance, NumberRole.DISTANCE), angle = transform.numberOf(angle, NumberRole.ANGLE), facing = transform.numberOf(facing, NumberRole.DIRECTION))
    is ConditionDefinition.Chance -> copy(percent = transform.numberOf(percent, NumberRole.CHANCE))
    is ConditionDefinition.Text -> copy(value = transform.textOf(value))
    is ConditionDefinition.NumberList -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is ConditionDefinition.TextList -> copy(value = transform.textOf(value))
    is ConditionDefinition.ListCount -> copy(value = transform.numberOf(value, NumberRole.MEASURE))
    is ConditionDefinition.Toggle -> copy(isOn = transform.toggle(isOn))
    is ConditionDefinition.Combined -> copy(conditions = conditions.map { it.withValues(transform) })
    is ConditionDefinition.Result -> withCall(transform.call(call.withArgumentValues(transform), CustomBlockResult.TOGGLE))
    is ConditionDefinition.KeyHeld -> copy(key = transform.key(key))
    is ConditionDefinition.Paused, is ConditionDefinition.LostActor, is ConditionDefinition.InState, is ConditionDefinition.CastMember, is ConditionDefinition.Beat, is ConditionDefinition.Conversation, is ConditionDefinition.SavedGame -> this
    },
)

internal fun BlockArgument.withValues(transform: ValueTransform) = when (this) {
    is BlockArgument.Number -> copy(value = transform.numberOf(value, NumberRole.VALUE))
    is BlockArgument.Text -> copy(value = transform.textOf(value))
    is BlockArgument.Toggle -> copy(value = transform.toggle(value))
    is BlockArgument.Color -> copy(value = transform.color(value))
    is BlockArgument.ActorType -> copy(value = transform.actorType(value, NameRole.GIVES))
    is BlockArgument.Sound -> copy(value = transform.sound(value, NameRole.GIVES))
    is BlockArgument.Music -> copy(value = transform.music(value, NameRole.GIVES))
    is BlockArgument.Scene -> copy(value = transform.scene(value, NameRole.GIVES))
    is BlockArgument.Key -> copy(value = transform.key(value))
    is BlockArgument.Actor -> this
    is BlockArgument.Place -> copy(value = transform.placeOf(value))
}

private fun AnimatedValue.withValues(transform: ValueTransform) = when (this) {
    is AnimatedValue.Scale -> copy(from = transform.numberOf(from, NumberRole.SCALE), to = transform.numberOf(to, NumberRole.SCALE))
    is AnimatedValue.Opacity -> copy(from = transform.numberOf(from, NumberRole.OPACITY), to = transform.numberOf(to, NumberRole.OPACITY))
    is AnimatedValue.Position -> copy(x = transform.numberOf(x, NumberRole.X), y = transform.numberOf(y, NumberRole.Y))
    is AnimatedValue.Color -> copy(from = transform.color(from), to = transform.color(to))
}

/**
 * Every value [withValues] reaches in a Block or a condition, by kind, in the order its fields are declared, collected in
 * one pass, so what reads several kinds of one Block ([BlockDefinition.values]) reads it once.
 */
internal class CollectedValues : ValueTransform {
    val numbers = ArrayList<NumberValue>()
    val colors = ArrayList<ColorValue>()
    val actorTypes = ArrayList<ActorTypeValue>()
    val texts = ArrayList<TextValue>()
    val toggles = ArrayList<ToggleValue>()
    val sounds = ArrayList<SoundValue>()
    val music = ArrayList<MusicValue>()
    val scenes = ArrayList<SceneValue>()
    val keys = ArrayList<KeyValue>()
    val places = ArrayList<PlaceValue>()

    override fun number(value: NumberValue, role: NumberRole) = value.also(numbers::add)

    override fun color(value: ColorValue) = value.also(colors::add)

    override fun actorType(value: ActorTypeValue, role: NameRole) = value.also(actorTypes::add)

    override fun text(value: TextValue) = value.also(texts::add)

    override fun toggle(value: ToggleValue) = value.also(toggles::add)

    override fun sound(value: SoundValue, role: NameRole) = value.also(sounds::add)

    override fun music(value: MusicValue, role: NameRole) = value.also(music::add)

    override fun scene(value: SceneValue, role: NameRole) = value.also(scenes::add)

    override fun key(value: KeyValue) = value.also(keys::add)

    override fun place(value: PlaceValue) = value.also(places::add)

    /**
     * The Properties the values read, of every kind, with or without a name chosen yet, in order by kind.
     */
    val propertyReferences: List<PropertyReference>
        get() = buildList {
            numbers.mapNotNullTo(this) { it.propertyReference }
            colors.mapNotNullTo(this) { it.propertyReference }
            actorTypes.mapNotNullTo(this) { it.propertyReference }
            texts.mapNotNullTo(this) { it.propertyReference }
            toggles.mapNotNullTo(this) { it.propertyReference }
            sounds.mapNotNullTo(this) { it.propertyReference }
            music.mapNotNullTo(this) { it.propertyReference }
            scenes.mapNotNullTo(this) { it.propertyReference }
            keys.mapNotNullTo(this) { it.propertyReference }
        }
}

/**
 * Every value [this] Block takes ([withValues]), by kind.
 */
internal val BlockDefinition.values: CollectedValues
    get() = CollectedValues().also { withValues(it) }

/**
 * Every value [this] condition takes, those of the conditions it combines too ([withValues]), by kind.
 */
internal val ConditionDefinition.values: CollectedValues
    get() = CollectedValues().also { withValues(it) }

/**
 * The keys [this] Block names in any of its values, those it gives a custom Block too.
 */
public val BlockDefinition.fixedKeys: List<KeyChoice>
    get() = values.keys.mapNotNull { it.fixedKey }

/**
 * The texts written in [this] Block: the fixed ones among its values, those it gives a custom Block too, a note, what a Log Block
 * writes or a conversation says, and Kotlin code. The name a with-actors Block keeps while it doesn't look for one isn't among them, since it isn't shown.
 */
public val BlockDefinition.fixedTexts: List<String>
    get() = when {
        this is NoteBlock -> listOf(text)
        this is TemplateBlock -> listOf(template)
        this is BlockDefinition.Kotlin -> listOf(code)
        this is BlockDefinition.WithActors && which != WhichActors.NAMED -> emptyList()
        else -> values.texts.mapNotNull { (it as? TextValue.Fixed)?.text }
    }

/**
 * Every number [this] Block takes, in the order its fields are declared.
 */
public val BlockDefinition.numberValues: List<NumberValue>
    get() = values.numbers

/**
 * Every number [this] Block takes, as [numberValues] has them, with what each is for.
 */
public val BlockDefinition.numberUses: List<NumberUse>
    get() = buildList {
        withValues(
            object : ValueTransform {
                override fun number(value: NumberValue, role: NumberRole) = value.also { add(NumberUse(it, role)) }
            },
        )
    }

/**
 * Every number [this] condition takes, those of the conditions it combines too.
 */
public val ConditionDefinition.numberValues: List<NumberValue>
    get() = values.numbers

/**
 * The Properties [this] Block reads as values of any kind, with or without a name chosen yet.
 */
public val BlockDefinition.valuePropertyReferences: List<PropertyReference>
    get() = values.propertyReferences

/**
 * The Properties [this] condition, or a condition it combines, reads as values of any kind, with or without a name chosen
 * yet: not those it checks ([propertyReferences]).
 */
public val ConditionDefinition.valuePropertyReferences: List<PropertyReference>
    get() = values.propertyReferences
