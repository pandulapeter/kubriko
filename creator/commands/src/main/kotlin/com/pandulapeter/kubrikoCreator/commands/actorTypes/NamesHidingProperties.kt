/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * What the Events of [members], a type and its family, name besides Properties, each of which would hide a Property of its
 * name in its Blocks: the parameters of their custom Blocks, their local values, and the parameters of those of
 * [receivableEvents] they receive.
 */
internal class NamesHidingProperties(private val members: List<BlockTypeDefinition>, receivableEvents: List<CustomEventDefinition>) {
    private val parametersByEvent = receivableEvents.associate { it.name to it.parameters }

    /**
     * The members naming each name, in lowercase, by what is said of them.
     */
    private val namers: List<Pair<CommandProblem, Map<String, List<String>>>> = listOf(
        CommandProblem.PROPERTY_IS_PARAMETER to namersOf { type -> type.customBlocks.flatMap { it.parameters } },
        CommandProblem.PROPERTY_IS_LOCAL to namersOf { type -> type.events.flatMap { it.locals } },
        CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER to namersOf { type -> type.events.filter { it.type.isCustomEvent }.flatMap { parametersByEvent[it.customEvent].orEmpty() } },
    )

    private fun namersOf(valuesOf: (BlockTypeDefinition) -> List<PropertyDefinition>): Map<String, List<String>> =
        members.flatMap { type -> valuesOf(type).map { it.name.lowercase() to type.name } }.groupBy({ it.first }, { it.second })

    /**
     * Why a Property can't be called [name]: a member hides it, other than those of [exceptIn].
     */
    fun validate(name: String, exceptIn: Set<String> = emptySet()): Rejection? = namers.firstNotNullOfOrNull { (problem, membersByName) ->
        membersByName[name.lowercase()]?.firstOrNull { it !in exceptIn }?.let { Rejection(problem, it, name) }
    }
}
