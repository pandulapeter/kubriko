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
 * The routines each of [types]' Blocks may start, by its name: those of an Actor type's line ([routineHoldersOf]), or a
 * Manager type's own.
 */
public fun routinesReachedBy(types: List<BlockTypeDefinition>, family: ActorTypeFamily = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())): Map<String, Set<String>> {
    val byName = types.associateBy { it.name }
    return types.associate { type ->
        type.name to if (type is ActorTypeDefinition) family.routineHoldersOf(type.name).flatMapTo(HashSet()) { byName[it]?.routineNames.orEmpty() } else type.routineNames.toSet()
    }
}

/**
 * The routine a Block starts or stops, if it is one of those.
 */
public val BlockDefinition.routineName: String?
    get() = (this as? RoutineBlock)?.routine

/**
 * Every routine Event and Start or Stop routine Block that names the routine [oldName] names [newName] instead, and so does
 * the Kotlin using its generated members ([RoutineNaming.generatedNamesOf]). An [oldName] that isn't a routine's name (a
 * file edited by hand, or "" for a routine Event naming none) only names its Events, since no Block or Kotlin can use it.
 */
public fun BlockTypeDefinition.withRoutineRenamed(oldName: String, newName: String): BlockTypeDefinition = if (RoutineNaming.validate(oldName) == null) {
    withNames(renaming(NamedKind.ROUTINE, oldName, newName)).withKotlinCode { code ->
        RoutineNaming.generatedNamesOf(oldName).zip(RoutineNaming.generatedNamesOf(newName)).fold(code) { renamed, (old, new) -> KotlinIdentifiers.withRenamed(renamed, old, new) }
    }
} else {
    withEvents(events.map { event -> if (event.type == EventType.ROUTINE && event.routine.orEmpty() == oldName) event.copy(routine = newName) else event })
}
