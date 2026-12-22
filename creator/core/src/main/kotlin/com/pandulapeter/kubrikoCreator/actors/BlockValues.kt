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
 * What a field names by itself (an Actor type, a Scene, a sound, or music) comes with what it names it for.
 */
public interface ValueTransform {
    public fun number(value: NumberValue): NumberValue = value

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
 * position of the item it reads, or the distance it counts Actors within.
 */
internal fun ValueTransform.numberOf(value: NumberValue): NumberValue = number(
    when (value) {
        is NumberValue.Result -> value.withCall(call(value.call.withArgumentValues(this), CustomBlockResult.NUMBER))
        is NumberValue.Item -> value.copy(position = positionOf(value.position))
        is NumberValue.ActorsWithin -> value.copy(distance = numberOf(value.distance))
        else -> value
    },
)

private fun ValueTransform.placeOf(value: PlaceValue): PlaceValue = place(
    when (value) {
        is PlaceValue.Point -> value.copy(x = numberOf(value.x), y = numberOf(value.y))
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
private fun ValueTransform.positionOf(position: NumberValue): NumberValue = numberOf(position).let {
    if (it is NumberValue.Fixed && it.value.isFinite()) NumberValue.Fixed(it.value.roundToLong().toFloat()) else it
}

private fun CustomBlockCall.withArgumentValues(transform: ValueTransform) = copy(arguments = arguments.map { it.withValues(transform) })

/**
 * [this] Block with each value it takes, in the order its fields are declared, replaced by what [transform] makes of it.
 */
public fun BlockDefinition.withValues(transform: ValueTransform): BlockDefinition = when (this) {
    is BlockDefinition.SetVelocity -> copy(x = transform.numberOf(x), y = transform.numberOf(y))
    is BlockDefinition.AddToVelocity -> copy(x = transform.numberOf(x), y = transform.numberOf(y))
    is BlockDefinition.MoveInDirection -> copy(direction = transform.numberOf(direction), speed = transform.numberOf(speed))
    is BlockDefinition.MoveWithKeys -> copy(speed = transform.numberOf(speed))
    is BlockDefinition.JumpTo -> copy(x = transform.numberOf(x), y = transform.numberOf(y))
    is BlockDefinition.SetNumber -> copy(value = transform.numberOf(value))
    is BlockDefinition.ChangeNumber -> copy(by = transform.numberOf(by))
    is BlockDefinition.SetText -> copy(value = transform.textOf(value))
    is BlockDefinition.SetToggle -> copy(value = transform.toggle(value))
    is BlockDefinition.SetColorProperty -> copy(value = transform.color(value))
    is ListBlock.ChangeNumberList -> copy(value = transform.numberOf(value))
    is ListBlock.ChangeTextList -> copy(value = transform.textOf(value))
    is BlockDefinition.AddActor -> copy(actorType = transform.actorType(actorType, NameRole.ADDS), x = transform.numberOf(x), y = transform.numberOf(y), arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.MoveTowardsNearest -> copy(actorType = transform.actorType(actorType, NameRole.MOVES_TOWARDS), speed = transform.numberOf(speed))
    is BlockDefinition.MoveTowardsOther -> copy(speed = transform.numberOf(speed))
    is BlockDefinition.StartTimer -> copy(seconds = transform.numberOf(seconds))
    is BlockDefinition.SetFrame -> copy(frame = transform.numberOf(frame))
    is BlockDefinition.SetAnimation -> copy(speed = transform.numberOf(speed))
    is BlockDefinition.SetColor -> copy(colors = colors.map(transform::color))
    is BlockDefinition.SetOpacity -> copy(percent = transform.numberOf(percent))
    is BlockDefinition.ChangeOpacity -> copy(by = transform.numberOf(by))
    is BlockDefinition.SetSize -> copy(width = transform.numberOf(width), height = transform.numberOf(height))
    is BlockDefinition.SetScale -> copy(scale = transform.numberOf(scale))
    is BlockDefinition.ChangeScale -> copy(by = transform.numberOf(by))
    is BlockDefinition.Animate -> copy(value = value.withValues(transform), seconds = transform.numberOf(seconds))
    is BlockDefinition.Repeat -> copy(times = transform.numberOf(times))
    is TimeBlock.Wait -> copy(seconds = transform.numberOf(seconds))
    is MovingBlock.WalkTo -> copy(place = transform.placeOf(place), speed = transform.numberOf(speed))
    is MovingBlock.TurnTowards -> copy(place = transform.placeOf(place), speed = transform.numberOf(speed))
    is MovingBlock.Patrol -> copy(places = places.map { transform.placeOf(it) }, speed = transform.numberOf(speed))
    is MovingBlock.SlowToStop -> copy(speed = transform.numberOf(speed))
    is MovingBlock.Follow -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance), speed = transform.numberOf(speed))
    is MovingBlock.KeepAway -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance), speed = transform.numberOf(speed))
    is MovingBlock.Wander -> copy(place = transform.placeOf(place), distance = transform.numberOf(distance), speed = transform.numberOf(speed), pauseSeconds = transform.numberOf(pauseSeconds))
    is TimeBlock.WaitUntil -> copy(condition = condition.withValues(transform))
    is BlockDefinition.WithActors -> copy(name = name?.let(transform::textOf))
    is BlockDefinition.PlaySound -> copy(sound = transform.sound(sound, NameRole.PLAYS), volume = transform.numberOf(volume))
    is BlockDefinition.PlayMusic -> copy(music = transform.music(music, NameRole.PLAYS), volume = transform.numberOf(volume))
    is BlockDefinition.GoToScene -> copy(scene = transform.scene(scene, NameRole.GOES_TO))
    is CameraBlock.MoveCamera -> copy(x = transform.numberOf(x), y = transform.numberOf(y))
    is CameraBlock.ShakeCamera -> copy(strength = transform.numberOf(strength), durationInMilliseconds = transform.numberOf(durationInMilliseconds))
    is CameraBlock.ZoomCamera -> copy(zoom = transform.numberOf(zoom))
    is BlockDefinition.If -> copy(condition = condition.withValues(transform), checkedEvery = checkedEvery?.let(transform::numberOf))
    is BlockDefinition.SwitchState -> copy(minimumSeconds = minimumSeconds?.let(transform::numberOf))
    is OfferInteraction -> copy(prompt = transform.textOf(prompt), reach = transform.numberOf(reach))
    is BlockDefinition.CallBlock -> copy(arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.SendEvent -> copy(arguments = arguments.map { it.withValues(transform) })
    is BlockDefinition.ResultNumber -> copy(value = transform.numberOf(value))
    is BlockDefinition.ResultText -> copy(value = transform.textOf(value))
    is BlockDefinition.ResultToggle -> copy(value = transform.toggle(value))
    is BlockDefinition.Stop, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf,
    BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther, is BlockDefinition.StopTimer, is RoutineBlock, BlockDefinition.RestartScene, is BlockDefinition.PauseGame,
    BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, BlockDefinition.Else,
    BlockDefinition.End, is BlockDefinition.Log, is BlockDefinition.Kotlin, TimeBlock.RepeatForever,
    -> this
}

/**
 * [this] condition with each value it takes, those of the conditions it combines too, replaced by what [transform] makes
 * of it.
 */
public fun ConditionDefinition.withValues(transform: ValueTransform): ConditionDefinition = transform.condition(
    when (this) {
    is ConditionDefinition.Number -> copy(value = transform.numberOf(value))
    is ConditionDefinition.Velocity -> copy(value = transform.numberOf(value))
    is ConditionDefinition.ActorCount -> copy(value = transform.numberOf(value))
    is ConditionDefinition.Distance -> copy(actorType = transform.actorType(actorType, NameRole.MEASURES), value = transform.numberOf(value))
    is ConditionDefinition.Compare -> copy(value = transform.numberOf(value), to = transform.numberOf(to))
    is ConditionDefinition.CanSee -> copy(distance = transform.numberOf(distance), angle = transform.numberOf(angle), facing = transform.numberOf(facing))
    is ConditionDefinition.Chance -> copy(percent = transform.numberOf(percent))
    is ConditionDefinition.Text -> copy(value = transform.textOf(value))
    is ConditionDefinition.NumberList -> copy(value = transform.numberOf(value))
    is ConditionDefinition.TextList -> copy(value = transform.textOf(value))
    is ConditionDefinition.ListCount -> copy(value = transform.numberOf(value))
    is ConditionDefinition.Toggle -> copy(isOn = transform.toggle(isOn))
    is ConditionDefinition.Combined -> copy(conditions = conditions.map { it.withValues(transform) })
    is ConditionDefinition.Result -> withCall(transform.call(call.withArgumentValues(transform), CustomBlockResult.TOGGLE))
    is ConditionDefinition.KeyHeld -> copy(key = transform.key(key))
    is ConditionDefinition.Paused, is ConditionDefinition.LostActor, is ConditionDefinition.InState -> this
    },
)

internal fun BlockArgument.withValues(transform: ValueTransform) = when (this) {
    is BlockArgument.Number -> copy(value = transform.numberOf(value))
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
    is AnimatedValue.Scale -> copy(from = transform.numberOf(from), to = transform.numberOf(to))
    is AnimatedValue.Opacity -> copy(from = transform.numberOf(from), to = transform.numberOf(to))
    is AnimatedValue.Position -> copy(x = transform.numberOf(x), y = transform.numberOf(y))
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

    override fun number(value: NumberValue) = value.also(numbers::add)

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
 * The sound files [this] Block names by their paths in any of its values, those it gives a custom Block too.
 */
public val BlockDefinition.fixedSoundPaths: List<String>
    get() = values.sounds.mapNotNull { it.fixedPath }

/**
 * The music files [this] Block names by their paths in any of its values, those it gives a custom Block too.
 */
public val BlockDefinition.fixedMusicPaths: List<String>
    get() = values.music.mapNotNull { it.fixedPath }

/**
 * The Scenes [this] Block names by their names in any of its values, those it gives a custom Block too.
 */
public val BlockDefinition.fixedSceneNames: List<String>
    get() = values.scenes.mapNotNull { it.fixedName }

/**
 * The keys [this] Block names in any of its values, those it gives a custom Block too.
 */
public val BlockDefinition.fixedKeys: List<KeyChoice>
    get() = values.keys.mapNotNull { it.fixedKey }

/**
 * Every number [this] Block takes, in the order its fields are declared.
 */
public val BlockDefinition.numberValues: List<NumberValue>
    get() = values.numbers

/**
 * Every number [this] condition takes, those of the conditions it combines too.
 */
public val ConditionDefinition.numberValues: List<NumberValue>
    get() = values.numbers

/**
 * The numbers of [this] animated value, in the order its fields are declared.
 */
public val AnimatedValue.numberValues: List<NumberValue>
    get() = CollectedValues().also { withValues(it) }.numbers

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

/**
 * What every value a Block or condition takes becomes once the Property [oldName] of [manager] (the type's own one, if
 * null) is called [newName].
 */
internal fun propertyRenaming(oldName: String, newName: String, manager: String?): ValueTransform = object : ValueTransform {
    override fun number(value: NumberValue) = value.withPropertyRenamed(oldName, newName, manager)

    override fun color(value: ColorValue) = value.withPropertyRenamed(oldName, newName, manager)

    override fun actorType(value: ActorTypeValue, role: NameRole) = value.withPropertyRenamed(oldName, newName, manager)

    override fun text(value: TextValue) = value.withPropertyRenamed(oldName, newName, manager)

    override fun toggle(value: ToggleValue) = value.withPropertyRenamed(oldName, newName, manager)

    override fun sound(value: SoundValue, role: NameRole) = value.withPropertyRenamed(oldName, newName, manager)

    override fun music(value: MusicValue, role: NameRole) = value.withPropertyRenamed(oldName, newName, manager)

    override fun scene(value: SceneValue, role: NameRole) = value.withPropertyRenamed(oldName, newName, manager)

    override fun key(value: KeyValue) = value.withPropertyRenamed(oldName, newName, manager)
}

/**
 * What every value a Block or condition takes becomes once the type [oldName] whose Properties it reads is called [newName].
 */
internal fun managerRenaming(oldName: String, newName: String): ValueTransform = object : ValueTransform {
    override fun number(value: NumberValue) = value.withManagerRenamed(oldName, newName)

    override fun color(value: ColorValue) = value.withManagerRenamed(oldName, newName)

    override fun actorType(value: ActorTypeValue, role: NameRole) = value.withManagerRenamed(oldName, newName)

    override fun text(value: TextValue) = value.withManagerRenamed(oldName, newName)

    override fun toggle(value: ToggleValue) = value.withManagerRenamed(oldName, newName)

    override fun sound(value: SoundValue, role: NameRole) = value.withManagerRenamed(oldName, newName)

    override fun music(value: MusicValue, role: NameRole) = value.withManagerRenamed(oldName, newName)

    override fun scene(value: SceneValue, role: NameRole) = value.withManagerRenamed(oldName, newName)

    override fun key(value: KeyValue) = value.withManagerRenamed(oldName, newName)

    override fun call(call: CustomBlockCall, result: CustomBlockResult?) = if (call.manager == oldName) call.copy(manager = newName) else call
}
