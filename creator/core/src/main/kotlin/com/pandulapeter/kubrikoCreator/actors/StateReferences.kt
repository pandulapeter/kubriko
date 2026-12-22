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
 * The states of its own family [this] Block switches to or checks, in its own conditions and in those of the values it takes.
 */
public val BlockDefinition.stateNames: List<String>
    get() = buildList {
        if (this@stateNames is BlockDefinition.SwitchState) add(state)
        forEachStateCheck { if (it.actorType == null) add(it.state) }
    }

/**
 * The checks of the other Actor's state [this] Block makes, in its own conditions and in those of the values it takes.
 */
public val BlockDefinition.otherStateChecks: List<ConditionDefinition.InState>
    get() = buildList { forEachStateCheck { if (it.actorType != null) add(it) } }

private fun BlockDefinition.forEachStateCheck(action: (ConditionDefinition.InState) -> Unit) {
    withValues(
        object : ValueTransform {
            override fun condition(condition: ConditionDefinition) = condition.also { if (it is ConditionDefinition.InState) action(it) }
        },
    )
}

/**
 * Every state of its own family [this] type's Events are about or limited to, and its Blocks switch to or check.
 */
public val BlockTypeDefinition.usedStateNames: List<String>
    get() = events.flatMap { event -> listOfNotNull(event.trigger.state) + event.blocks.flatMap { it.stateNames } }.distinct()

/**
 * [this] type with the state [oldName] of the family of [members] called [newName]: in one of [members], where it declares it
 * and what it carries, the Events about or limited to it, the Blocks switching to or checking it, and the Kotlin using its
 * generated members ([StateNaming.generatedNamesOf], and the functions of the Events limited to it), and in any type the
 * checks of it on the other Actor.
 */
public fun BlockTypeDefinition.withStateRenamed(oldName: String, newName: String, members: Set<String> = setOf(name)): BlockTypeDefinition {
    val isMember = name in members
    val renamed = withNames(renaming(NamedKind.STATE, oldName, newName) { if (it.owner == null) isMember else it.owner in members })
    return if (!isMember) {
        renamed
    } else {
        renamed.withKotlinCode { code ->
            val limitedFunctions = KotlinIdentifiers.find(code).map { it.name }.filter { StateNaming.isLimitedFunctionOf(it, oldName) }.distinct()
            val renames = StateNaming.generatedNamesOf(oldName).zip(StateNaming.generatedNamesOf(newName)) + limitedFunctions.map { it to StateNaming.limitedFunctionRenamed(it, oldName, newName) }
            renames.fold(code) { changed, (old, new) -> KotlinIdentifiers.withRenamed(changed, old, new) }
        }
    }
}

/**
 * The Event at [eventIndex] about or limited to [state], or, for null, to none.
 */
public fun BlockTypeDefinition.withEventState(eventIndex: Int, state: String?): BlockTypeDefinition = withEvent(eventIndex) { it.copy(state = state) }

/**
 * This type with the group of rules ([EventDefinition.group]) of its Event at [eventIndex] set to [group].
 */
public fun BlockTypeDefinition.withRuleGroup(eventIndex: Int, group: String?): BlockTypeDefinition = withEvent(eventIndex) { it.copy(group = group) }
