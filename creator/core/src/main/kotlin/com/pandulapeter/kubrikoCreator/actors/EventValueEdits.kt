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
 * [this] Event with the value [oldName] of its own (a custom Block's parameter or a local value), which its Blocks read
 * and change as they do a Property, called [newName] by its Blocks and Kotlin.
 */
internal fun EventDefinition.withOwnValueRenamed(oldName: String, newName: String): EventDefinition = copy(
    blocks = blocks.map { block ->
        if (block is BlockDefinition.Kotlin) block.copy(code = KotlinIdentifiers.withRenamed(block.code, oldName, newName)) else block.withPropertyRenamed(oldName, newName)
    },
)

/**
 * [this] Event's Blocks without the value [removed] of its own, which is gone: those reading it read its starting value
 * instead, Log Blocks show it as text, and those setting it are gone. A condition checking it and Kotlin naming it
 * aren't changed, which the command removing it refuses ([isOwnValueCheckedOrNamedInKotlin]).
 */
internal fun EventDefinition.withOwnValueRemoved(removed: PropertyDefinition): EventDefinition {
    val fixed = startingValueOf(removed)
    return copy(
        blocks = blocks.mapNotNull { block ->
            when {
                block !is ConditionBlock && block.propertyReference?.let { it.manager == null && it.name == removed.name } == true -> null
                block is BlockDefinition.Log -> block.copy(message = PropertyPlaceholders.withPlaceholdersAsText(block.message) { it.manager == null && it.name == removed.name })
                else -> block.withValues(fixed)
            }
        },
    )
}

/**
 * Whether a Block of this Event changes its own value [name] (a parameter or a local value), or Kotlin, which may, names it.
 */
internal fun EventDefinition.changesOwnValue(name: String): Boolean = blocks.any { block ->
    when (block) {
        is ConditionBlock -> false
        is BlockDefinition.Kotlin -> KotlinIdentifiers.find(block.code).any { it.name == name && KotlinIdentifiers.isReachedThrough(it, receiver = null) }
        else -> block.propertyReference?.let { it.manager == null && it.name == name } == true
    }
}

/**
 * Whether a Block of [event] checks its own value [name] (a parameter or a local value) in a condition, or Kotlin names
 * it, which removing the value can't change for them.
 */
public fun isOwnValueCheckedOrNamedInKotlin(event: EventDefinition, name: String): Boolean = event.blocks.any { block ->
    when (block) {
        is ConditionBlock -> block.condition.propertyReferences.any { it.manager == null && it.name == name }
        is BlockDefinition.Kotlin -> KotlinIdentifiers.find(block.code).any { it.name == name && (it.receiver == null || it.receiver == "this") }
        else -> false
    }
}

/**
 * What every value reading the value [removed] of an Event's own becomes once it is gone: its starting value.
 */
private fun startingValueOf(removed: PropertyDefinition): ValueTransform = object : ValueTransform {
    fun isIt(reference: PropertyReference?) = reference != null && reference.manager == null && reference.name == removed.name && reference.fits(removed)

    override fun number(value: NumberValue, role: NumberRole) = if (isIt(value.propertyReference)) NumberValue.Fixed((removed as PropertyDefinition.Number).initialValue) else value

    override fun color(value: ColorValue) = if (isIt(value.propertyReference)) ColorValue.Fixed((removed as PropertyDefinition.Color).initialValue) else value

    override fun text(value: TextValue) = if (isIt(value.propertyReference)) TextValue.Fixed((removed as PropertyDefinition.Text).initialValue) else value

    override fun toggle(value: ToggleValue) = if (isIt(value.propertyReference)) ToggleValue.Fixed((removed as PropertyDefinition.Toggle).initialValue) else value

    override fun actorType(value: ActorTypeValue, role: NameRole) = if (isIt(value.propertyReference)) ActorTypeValue.Fixed((removed as PropertyDefinition.ActorType).initialValue) else value

    override fun sound(value: SoundValue, role: NameRole) = if (isIt(value.propertyReference)) SoundValue.Fixed((removed as PropertyDefinition.Sound).initialValue) else value

    override fun music(value: MusicValue, role: NameRole) = if (isIt(value.propertyReference)) MusicValue.Fixed((removed as PropertyDefinition.Music).initialValue) else value

    override fun scene(value: SceneValue, role: NameRole) = if (isIt(value.propertyReference)) SceneValue.Fixed((removed as PropertyDefinition.Scene).initialValue) else value

    override fun key(value: KeyValue) = if (isIt(value.propertyReference)) KeyValue.Fixed((removed as PropertyDefinition.Key).initialValue) else value
}
