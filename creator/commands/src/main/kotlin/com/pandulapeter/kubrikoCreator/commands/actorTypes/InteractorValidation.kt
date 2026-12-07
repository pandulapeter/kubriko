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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.reachesItsOther
import com.pandulapeter.kubrikoCreator.actors.readsOffered
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [definition] can't interact as it says among [actorTypes]: another type interacts already, since a game has one
 * that does (its children inheriting it), or its key isn't one Compose knows.
 */
internal fun validateInteractor(definition: ActorTypeDefinition, actorTypes: List<ActorTypeDefinition>): Rejection? {
    val interactor = definition.interacts ?: return null
    return actorTypes.firstOrNull { it.name != definition.name && it.interacts != null }?.let { Rejection(CommandProblem.INTERACTOR_TAKEN, it.name, definition.name) }
        ?: unknownKey(interactor.key).takeIf { !interactor.key.isKnown }
}

/**
 * Why [typeName] can't stop interacting ([validateInteractionKept]).
 */
internal fun CommandContext.validateInteractorUnused(typeName: String): Rejection? =
    validateInteractionKept(requireBlockTypes.actorTypes.value.map { if (it.name == typeName) it.copy(interacts = null) else it })

/**
 * Why the Actor types can't become [after] (a change of who interacts, a parent, or a type deleted, with the Events of each
 * type that stays as they would be): a Block of a type that interacts now and wouldn't then reads what it is offered, or, with
 * no type interacting any more, an interaction Event of a type (named first) reaches the Actor that interacts.
 */
internal fun CommandContext.validateInteractionKept(after: List<ActorTypeDefinition>): Rejection? {
    val before = actorTypeFamily()
    val interactor = before.interactorType ?: return null
    val familyAfter = ActorTypeFamily(after)
    after.firstOrNull { type -> before.interacts(type.name) && !familyAfter.interacts(type.name) && type.events.any { event -> event.blocks.any { it.readsOffered } } }
        ?.let { return Rejection(CommandProblem.INTERACTOR_OFFER_READ, it.name, interactor) }
    if (familyAfter.interactorType != null) return null
    val actorTypeNames = requireBlockTypes.actorTypes.value.map { it.name }
    return after.firstNotNullOfOrNull { type ->
        val scope = scopeOf(type)
        type.events.firstOrNull { it.type.isAboutInteraction && it.reachesItsOther(actorTypeNames, scope.forEvent(it)) }
            ?.let { Rejection(CommandProblem.INTERACTOR_USED, type.name, interactor) }
    }
}
