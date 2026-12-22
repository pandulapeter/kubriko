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
 * Every place [this] Block takes, in the order its fields are declared.
 */
public val BlockDefinition.placeValues: List<PlaceValue>
    get() = values.places

/**
 * The Timer [this] Block starts or stops, if it is one of those.
 */
public val BlockDefinition.timerName: String?
    get() = (this as? TimerBlock)?.timer

/**
 * [this] Block starting or stopping [timer].
 */
internal fun TimerBlock.withTimer(timer: String): TimerBlock = when (this) {
    is BlockDefinition.StartTimer -> copy(timer = timer)
    is BlockDefinition.StopTimer -> copy(timer = timer)
}

/**
 * [this] Block with the Property of [manager] (the type's own one, if null) that it changes, reads as a value, checks, or
 * shows in a Log Block, renamed from [oldName] to [newName].
 */
internal fun BlockDefinition.withPropertyRenamed(oldName: String, newName: String, manager: String? = null): BlockDefinition =
    withNames(renaming(NamedKind.PROPERTY, oldName, newName) { it.owner == manager })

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
 * The sound or music file [this] Block plays by its path, if it is one of those and one is chosen (not the one a
 * Property holds).
 */
internal val BlockDefinition.audioFile: String?
    get() = values.let { it.sounds.firstNotNullOfOrNull(SoundValue::fixedPath) ?: it.music.firstNotNullOfOrNull(MusicValue::fixedPath) }
