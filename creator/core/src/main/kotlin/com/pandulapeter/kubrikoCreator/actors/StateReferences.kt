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
 * [this] type with the state [oldName] of the family of [members] called [newName]: in one of [members], where it declares it
 * and what it carries, the Events about or limited to it, the Blocks switching to or checking it, and the Kotlin using its
 * generated members ([StateNaming.generatedNamesOf], and the functions of the Events limited to it), and in any type the
 * checks of it on an Actor called one of [owners], which are [members] and the members of the cast of them.
 */
public fun BlockTypeDefinition.withStateRenamed(oldName: String, newName: String, members: Set<String> = setOf(name), owners: Set<String> = members): BlockTypeDefinition {
    val isMember = name in members
    val renamed = withNames(renaming(NamedKind.STATE, oldName, newName) { if (it.owner == null) isMember else it.owner in owners })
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
