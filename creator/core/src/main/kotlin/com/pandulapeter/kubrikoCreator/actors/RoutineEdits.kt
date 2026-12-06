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
 * The routines its routine Events name ([EventType.ROUTINE]), which exist while those do, unlike a Timer, which a Block
 * naming it is enough for.
 */
public val BlockTypeDefinition.routineNames: List<String>
    get() = events.mapNotNull { it.trigger.routine?.takeIf(RoutineNaming::isValid) }.distinct()

/**
 * The Actor types whose routines a Block of [typeName] may start or stop: its own, its ancestors', whose its Actors run,
 * and its descendants', which run on theirs; never a sibling's, which none of its Actors has.
 */
public fun ActorTypeFamily.routineHoldersOf(typeName: String): Set<String> = (listOf(typeName) + ancestorsOf(typeName) + descendantsOf(typeName)).toSet()

/**
 * The routine a Block starts or stops, if it is one of those.
 */
public val BlockDefinition.routineName: String?
    get() = (this as? RoutineBlock)?.routine

/**
 * Every Start or Stop routine Block naming [routine] naming none instead, once no routine Event of its family is left.
 */
public fun BlockTypeDefinition.withRoutineUnchosen(routine: String): BlockTypeDefinition = withEvents(
    events.map { event -> event.copy(blocks = event.blocks.map { if (it is RoutineBlock && it.routine == routine) it.withRoutine("") else it }) },
)

/**
 * Every routine Event and Start or Stop routine Block that names the routine [oldName] names [newName] instead, and so does
 * the Kotlin using its generated members ([RoutineNaming.generatedNamesOf]). An [oldName] that isn't a routine's name (a
 * file edited by hand, or "" for a routine Event naming none) only names its Events, since no Block or Kotlin can use it.
 */
public fun BlockTypeDefinition.withRoutineRenamed(oldName: String, newName: String): BlockTypeDefinition {
    val isName = RoutineNaming.validate(oldName) == null
    val renamed = withEvents(
        events.map { event ->
            event.copy(
                routine = if (event.type == EventType.ROUTINE && event.routine.orEmpty() == oldName) newName else event.routine,
                blocks = if (isName) event.blocks.map { if (it is RoutineBlock && it.routine == oldName) it.withRoutine(newName) else it } else event.blocks,
            )
        },
    )
    return if (!isName) renamed else renamed.withKotlinCode { code ->
        RoutineNaming.generatedNamesOf(oldName).zip(RoutineNaming.generatedNamesOf(newName)).fold(code) { renamed, (old, new) -> KotlinIdentifiers.withRenamed(renamed, old, new) }
    }
}
