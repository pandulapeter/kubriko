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
 * The Property [this] Block changes (or checks, in its condition), if it uses one.
 */
public val BlockDefinition.propertyReference: PropertyReference?
    get() = when (this) {
        is PropertyBlock -> PropertyReference(property, propertyKind, manager)
        is ConditionBlock -> condition.propertyReference
        else -> null
    }

/**
 * Every Actor type [this] Block names by its name, of those chosen: the one it adds, moves towards, sends a custom
 * Event to, or runs a section for, those its condition (and every condition it combines) counts, measures the distance
 * to, looks for or past, or checks the state of, those whose time in their state it reads or whose Actors it senses,
 * those whose nearest Actor is a place it takes, and those any of its values names, as an argument of a custom Block too.
 */
public val BlockDefinition.actorTypeReferences: List<String>
    get() = when (this) {
        is ConditionBlock -> condition.actorTypeReferences.filter { it.isNotEmpty() } + condition.stateCheckedActorTypes + condition.seenActorTypes + condition.sightBlockingActorTypes + values.actorTypes.mapNotNull { it.fixedName }
        is BlockDefinition.WithActors -> listOfNotNull(actorType.ifEmpty { null }) + values.actorTypes.mapNotNull { it.fixedName }
        is BlockDefinition.SendEvent -> listOfNotNull(actorType?.takeIf { to == EventReceivers.ACTORS_OF_TYPE && it.isNotEmpty() }) + values.actorTypes.mapNotNull { it.fixedName }
        else -> values.actorTypes.mapNotNull { it.fixedName }
    } + timedActorTypes + sensedActorTypes + placeActorTypes

/**
 * [this] Block with the Actor type it adds, moves towards, runs a section for, counts, measures the distance to, checks
 * the state of, reads the time in the state of, or names in any of its values renamed from [oldName] to [newName], if it
 * is that one.
 */
internal fun BlockDefinition.withActorTypeRenamed(oldName: String, newName: String): BlockDefinition = when (this) {
    is ConditionBlock -> withCondition(condition.withActorTypeRenamed(oldName, newName)).withCheckedEvery(actorTypeRenaming(oldName, newName))
    is BlockDefinition.WithActors -> (if (actorType == oldName) copy(actorType = newName) else this).withValues(actorTypeRenaming(oldName, newName))
    is BlockDefinition.SendEvent -> (if (actorType == oldName) copy(actorType = newName) else this).withValues(actorTypeRenaming(oldName, newName))
    else -> withValues(actorTypeRenaming(oldName, newName))
}

/**
 * What renames the Actor type [oldName] to [newName] in the values naming it: an Actor type value, the time in its
 * state ([NumberValue.TimeInState]), what an Actor senses of its Actors ([NumberValue.Sensing]), and a place that is its
 * nearest Actor ([PlaceValue.Nearest]).
 */
internal fun actorTypeRenaming(oldName: String, newName: String): ValueTransform = object : ValueTransform {
    override fun actorType(value: ActorTypeValue, role: NameRole) = value.withActorTypeRenamed(oldName, newName)

    override fun place(value: PlaceValue) = value.withActorTypeRenamed(oldName, newName)

    override fun number(value: NumberValue) = if (value is NumberValue.TimeInState && value.actorType == oldName) value.copy(actorType = newName) else value.withSensedTypeRenamed(oldName, newName)
}

/**
 * [this] value sensing the Actors of [newName] instead, if it senses those of [oldName].
 */
public fun NumberValue.withSensedTypeRenamed(oldName: String, newName: String): NumberValue = when {
    this !is NumberValue.Sensing || sensedType != oldName -> this
    this is NumberValue.DistanceTo -> copy(actorType = newName)
    this is NumberValue.DirectionTo -> copy(actorType = newName)
    this is NumberValue.ActorsWithin -> copy(actorType = newName)
    else -> this
}

/**
 * Every Actor type the other Actor has to be of for [this] Block to read its time in its state ([NumberValue.TimeInState]),
 * in its own values and in those of its condition, of those chosen.
 */
public val BlockDefinition.timedActorTypes: List<String>
    get() = numberValues.mapNotNull { (it as? NumberValue.TimeInState)?.actorType?.ifEmpty { null } }

/**
 * Every Actor type whose Actors [this] Block senses ([NumberValue.Sensing]), in its own values and in those of its
 * condition, of those chosen.
 */
public val BlockDefinition.sensedActorTypes: List<String>
    get() = numberValues.sensedActorTypes

/**
 * Every Actor type whose Actors [this] list of values senses, of those chosen.
 */
internal val List<NumberValue>.sensedActorTypes: List<String>
    get() = mapNotNull { (it as? NumberValue.Sensing)?.sensedType?.ifEmpty { null } }

/**
 * Every place [this] Block takes, in the order its fields are declared.
 */
public val BlockDefinition.placeValues: List<PlaceValue>
    get() = values.places

/**
 * Every Actor type whose nearest Actor is a place [this] Block takes ([PlaceValue.Nearest]), of those chosen.
 */
public val BlockDefinition.placeActorTypes: List<String>
    get() = placeValues.mapNotNull { (it as? PlaceValue.Nearest)?.actorType?.ifEmpty { null } }

/**
 * The Timer [this] Block starts or stops, if it is one of those.
 */
public val BlockDefinition.timerName: String?
    get() = (this as? TimerBlock)?.timer

/**
 * [this] Block with the Timer it starts or stops renamed from [oldName] to [newName], if it is that one.
 */
public fun BlockDefinition.withTimerRenamed(oldName: String, newName: String): BlockDefinition = when {
    this !is TimerBlock || timer != oldName -> this
    this is BlockDefinition.StartTimer -> copy(timer = newName)
    this is BlockDefinition.StopTimer -> copy(timer = newName)
    else -> this
}

/**
 * [this] Block with the Property of [manager] (the type's own one, if null) that it changes, reads as a value, or shows
 * in a Log Block, renamed from [oldName] to [newName].
 */
internal fun BlockDefinition.withPropertyRenamed(oldName: String, newName: String, manager: String? = null): BlockDefinition = when {
    // The condition renames its own values, so the Block doesn't walk it again.
    this is ConditionBlock -> withCondition(condition.withPropertyRenamed(oldName, newName, manager)).withCheckedEvery(propertyRenaming(oldName, newName, manager))
    propertyReference?.let { it.manager == manager && it.name == oldName } == true -> withPropertyReference(manager, newName).withValues(propertyRenaming(oldName, newName, manager))
    this is BlockDefinition.Log -> copy(message = PropertyPlaceholders.withPropertyRenamed(message, manager, oldName, newName))
    this is BlockDefinition.AddActor && manager != null && actorType.fixedName == manager ->
        copy(arguments = arguments.map { if (it.parameter == oldName) it.withParameter(newName) else it }).withValues(propertyRenaming(oldName, newName, manager))
    else -> withValues(propertyRenaming(oldName, newName, manager))
}

/**
 * [this] Block with the Properties of the type [oldName] (a Manager type, or the other Actor's) it uses (or shows, in a Log
 * Block) taken from [newName] instead.
 */
internal fun BlockDefinition.withManagerRenamed(oldName: String, newName: String): BlockDefinition = when {
    this is ConditionBlock -> withCondition(condition.withManagerRenamed(oldName, newName)).withCheckedEvery(managerRenaming(oldName, newName))
    propertyReference?.manager == oldName -> withPropertyReference(newName, propertyReference!!.name).withValues(managerRenaming(oldName, newName))
    this is BlockDefinition.CallBlock && manager == oldName -> copy(manager = newName).withValues(managerRenaming(oldName, newName))
    this is BlockDefinition.Log -> copy(message = PropertyPlaceholders.withManagerRenamed(message, oldName, newName))
    else -> withValues(managerRenaming(oldName, newName))
}

/**
 * [this] Block using the Property called [name] of [manager] (the type's own one, if null) instead, if it is one that
 * uses a Property.
 */
public fun BlockDefinition.withPropertyReference(manager: String?, name: String): BlockDefinition = when (this) {
    is PropertyBlock -> changing(manager, name)
    is ConditionBlock -> withCondition(condition.withPropertyReference(manager, name))
    else -> this
}

/**
 * [this] Block with the time between an if Block's checks changed by [transform], which only an if Block has.
 */
private fun ConditionBlock.withCheckedEvery(transform: ValueTransform): ConditionBlock = if (this is BlockDefinition.If) copy(checkedEvery = checkedEvery?.let(transform::numberOf)) else this

/**
 * The sound or music file [this] Block plays by its path, if it is one of those and one is chosen (not the one a
 * Property holds).
 */
internal val BlockDefinition.audioFile: String?
    get() = values.let { it.sounds.firstNotNullOfOrNull(SoundValue::fixedPath) ?: it.music.firstNotNullOfOrNull(MusicValue::fixedPath) }
