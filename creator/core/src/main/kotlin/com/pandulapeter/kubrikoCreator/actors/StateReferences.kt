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
 * [this] Block switching to or checking the state [newName] wherever it named [oldName] of an Actor type [isRenamedFor]
 * picks, null standing for its own.
 */
public fun BlockDefinition.withStateRenamed(oldName: String, newName: String, isRenamedFor: (actorType: String?) -> Boolean): BlockDefinition =
    (if (this is BlockDefinition.SwitchState && state == oldName && isRenamedFor(null)) copy(state = newName) else this).withValues(
        object : ValueTransform {
            override fun condition(condition: ConditionDefinition) =
                if (condition is ConditionDefinition.InState && condition.state == oldName && isRenamedFor(condition.actorType)) condition.copy(state = newName) else condition
        },
    )

/**
 * [this] type outside the family of [members] checking the state [newName] of the other Actor wherever it checked [oldName]
 * of one of them.
 */
public fun BlockTypeDefinition.withOtherStateRenamed(oldName: String, newName: String, members: Set<String>): BlockTypeDefinition = withEvents(
    events.map { event -> event.copy(blocks = event.blocks.map { block -> block.withStateRenamed(oldName, newName) { it != null && it in members } }) },
)

/**
 * Every state of its own family [this] type's Events are about or limited to, and its Blocks switch to or check.
 */
public val BlockTypeDefinition.usedStateNames: List<String>
    get() = events.flatMap { event -> listOfNotNull(event.trigger.state) + event.blocks.flatMap { it.stateNames } }.distinct()

/**
 * [this] type with the state [oldName] of its family of [members] called [newName]: where it declares it and what it carries, in the Events
 * about or limited to it, the Blocks switching to or checking it (on the other Actor too, when it is one of [members]), and the Kotlin using its generated members ([StateNaming.generatedNamesOf], and the
 * functions of the Events limited to it).
 */
public fun BlockTypeDefinition.withStateRenamed(oldName: String, newName: String, members: Set<String> = setOf(name)): BlockTypeDefinition = withEvents(
    events.map { event ->
        event.copy(
            state = if (event.trigger.state == oldName) newName else event.state,
            blocks = event.blocks.map { block -> block.withStateRenamed(oldName, newName) { it == null || it in members } },
        )
    },
).withKotlinCode { code ->
    val limitedFunctions = KotlinIdentifiers.find(code).map { it.name }.filter { StateNaming.isLimitedFunctionOf(it, oldName) }.distinct()
    val renames = StateNaming.generatedNamesOf(oldName).zip(StateNaming.generatedNamesOf(newName)) + limitedFunctions.map { it to StateNaming.limitedFunctionRenamed(it, oldName, newName) }
    renames.fold(code) { renamed, (old, new) -> KotlinIdentifiers.withRenamed(renamed, old, new) }
}.let { renamed ->
    if (renamed is ActorTypeDefinition) {
        renamed.copy(
            states = renamed.states.map { if (it == oldName) newName else it },
            carriedActors = renamed.carriedActors.map { if (it.state == oldName) it.copy(state = newName) else it },
        )
    } else {
        renamed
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
