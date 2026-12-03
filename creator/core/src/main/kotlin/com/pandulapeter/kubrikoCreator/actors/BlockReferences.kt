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
 * The Property [this] Block changes (or checks, in an if Block), if it uses one.
 */
public val BlockDefinition.propertyReference: PropertyReference?
    get() = when (this) {
        is BlockDefinition.SetNumber -> PropertyReference(property, PropertyKind.NUMBER, manager)
        is BlockDefinition.ChangeNumber -> PropertyReference(property, PropertyKind.NUMBER, manager)
        is BlockDefinition.SetText -> PropertyReference(property, PropertyKind.TEXT, manager)
        is BlockDefinition.SetToggle -> PropertyReference(property, PropertyKind.TOGGLE, manager)
        is BlockDefinition.SetColorProperty -> PropertyReference(property, PropertyKind.COLOR, manager)
        is ListBlock.ChangeNumberList -> PropertyReference(property, PropertyKind.NUMBER_LIST, manager)
        is ListBlock.ChangeTextList -> PropertyReference(property, PropertyKind.TEXT_LIST, manager)
        is BlockDefinition.If -> condition.propertyReference
        is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.Stop, BlockDefinition.RunParentEvent,
        is BlockDefinition.JumpTo, is BlockDefinition.MoveTowardsOther, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther,
        BlockDefinition.RemoveOther, is BlockDefinition.AddActor, is BlockDefinition.MoveTowardsNearest,
        is BlockDefinition.StartTimer, is BlockDefinition.StopTimer, is BlockDefinition.GoToScene, BlockDefinition.RestartScene,
        is BlockDefinition.PauseGame, is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera, is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation,
        is BlockDefinition.SetColor, is BlockDefinition.SetOpacity, is BlockDefinition.ChangeOpacity, is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.Animate,
        BlockDefinition.Else, is BlockDefinition.Repeat, is BlockDefinition.WithActors, BlockDefinition.End, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is BlockDefinition.Log, is BlockDefinition.Kotlin,
        -> null
    }

/**
 * Every Actor type [this] Block names by its name, of those chosen: the one it adds, moves towards, sends a custom
 * Event to, or runs a section for, or those its condition (and every condition it combines) counts or measures the distance to.
 */
public val BlockDefinition.actorTypeReferences: List<String>
    get() = when (this) {
        is BlockDefinition.If -> condition.actorTypeReferences.filter { it.isNotEmpty() } + condition.measuredActorTypes
        is BlockDefinition.WithActors -> listOfNotNull(actorType.ifEmpty { null })
        is BlockDefinition.SendEvent -> listOfNotNull(actorType?.takeIf { to == EventReceivers.ACTORS_OF_TYPE && it.isNotEmpty() }) + values.actorTypes.mapNotNull { it.fixedName }
        else -> values.actorTypes.mapNotNull { it.fixedName }
    }

/**
 * [this] Block with the Actor type it adds, moves towards, counts, or measures the distance to renamed from [oldName] to
 * [newName], if it is that one.
 */
internal fun BlockDefinition.withActorTypeRenamed(oldName: String, newName: String): BlockDefinition = when (this) {
    is BlockDefinition.If -> copy(condition = condition.withActorTypeRenamed(oldName, newName))
    is BlockDefinition.WithActors -> if (actorType == oldName) copy(actorType = newName) else this
    is BlockDefinition.SendEvent -> (if (actorType == oldName) copy(actorType = newName) else this).withValues(
        object : ValueTransform {
            override fun actorType(value: ActorTypeValue) = value.withActorTypeRenamed(oldName, newName)
        },
    )
    else -> withValues(
        object : ValueTransform {
            override fun actorType(value: ActorTypeValue) = value.withActorTypeRenamed(oldName, newName)
        },
    )
}

/**
 * The Timer [this] Block starts or stops, if it is one of those.
 */
public val BlockDefinition.timerName: String?
    get() = when (this) {
        is BlockDefinition.StartTimer -> timer
        is BlockDefinition.StopTimer -> timer
        is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.Stop, BlockDefinition.RunParentEvent,
        is BlockDefinition.JumpTo, is BlockDefinition.MoveTowardsOther, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther,
        BlockDefinition.RemoveOther, is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetText,
        is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock, is BlockDefinition.AddActor, is BlockDefinition.MoveTowardsNearest,
        is BlockDefinition.GoToScene, BlockDefinition.RestartScene, is BlockDefinition.PauseGame, is BlockDefinition.PlaySound,
        is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera, is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity, is BlockDefinition.ChangeOpacity, is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.Animate, is BlockDefinition.If, BlockDefinition.Else,
        is BlockDefinition.Repeat, is BlockDefinition.WithActors, BlockDefinition.End, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is BlockDefinition.Log, is BlockDefinition.Kotlin,
        -> null
    }

/**
 * [this] Block with the Timer it starts or stops renamed from [oldName] to [newName], if it is that one.
 */
public fun BlockDefinition.withTimerRenamed(oldName: String, newName: String): BlockDefinition = when (this) {
    is BlockDefinition.StartTimer -> if (timer == oldName) copy(timer = newName) else this
    is BlockDefinition.StopTimer -> if (timer == oldName) copy(timer = newName) else this
    is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.Stop, BlockDefinition.RunParentEvent,
    is BlockDefinition.JumpTo, is BlockDefinition.MoveTowardsOther, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther,
    BlockDefinition.RemoveOther, is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetText,
    is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock, is BlockDefinition.AddActor, is BlockDefinition.MoveTowardsNearest, is BlockDefinition.GoToScene,
    BlockDefinition.RestartScene, is BlockDefinition.PauseGame, is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic,
    BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera, is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity, is BlockDefinition.ChangeOpacity, is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.Animate, is BlockDefinition.If, BlockDefinition.Else, is BlockDefinition.Repeat, is BlockDefinition.WithActors, BlockDefinition.End,
    is BlockDefinition.CallBlock, is BlockDefinition.SendEvent, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is BlockDefinition.Log, is BlockDefinition.Kotlin,
    -> this
}

/**
 * [this] Block with the Property of [manager] (the type's own one, if null) that it changes, reads as a value, or shows
 * in a Log Block, renamed from [oldName] to [newName].
 */
internal fun BlockDefinition.withPropertyRenamed(oldName: String, newName: String, manager: String? = null): BlockDefinition = when {
    // The condition renames its own values, so the Block doesn't walk it again.
    this is BlockDefinition.If -> copy(condition = condition.withPropertyRenamed(oldName, newName, manager))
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
    this is BlockDefinition.If -> copy(condition = condition.withManagerRenamed(oldName, newName))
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
    is BlockDefinition.SetNumber -> copy(manager = manager, property = name)
    is BlockDefinition.ChangeNumber -> copy(manager = manager, property = name)
    is BlockDefinition.SetText -> copy(manager = manager, property = name)
    is BlockDefinition.SetToggle -> copy(manager = manager, property = name)
    is BlockDefinition.SetColorProperty -> copy(manager = manager, property = name)
    is ListBlock.ChangeNumberList -> copy(manager = manager, property = name)
    is ListBlock.ChangeTextList -> copy(manager = manager, property = name)
    is BlockDefinition.If -> copy(condition = condition.withPropertyReference(manager, name))
    is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.Stop, BlockDefinition.RunParentEvent,
    is BlockDefinition.JumpTo, is BlockDefinition.MoveTowardsOther, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther,
    BlockDefinition.RemoveOther, is BlockDefinition.AddActor, is BlockDefinition.MoveTowardsNearest, is BlockDefinition.StartTimer,
    is BlockDefinition.StopTimer, is BlockDefinition.GoToScene, BlockDefinition.RestartScene, is BlockDefinition.PauseGame,
    is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera, is BlockDefinition.SetFrame, is BlockDefinition.SetAnimation, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity, is BlockDefinition.ChangeOpacity, is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.Animate, BlockDefinition.Else,
    is BlockDefinition.Repeat, is BlockDefinition.WithActors, BlockDefinition.End, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent, is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle, is BlockDefinition.Log, is BlockDefinition.Kotlin,
    -> this
}

/**
 * The sound or music file [this] Block plays by its path, if it is one of those and one is chosen (not the one a
 * Property holds).
 */
internal val BlockDefinition.audioFile: String?
    get() = values.let { it.sounds.firstNotNullOfOrNull(SoundValue::fixedPath) ?: it.music.firstNotNullOfOrNull(MusicValue::fixedPath) }
