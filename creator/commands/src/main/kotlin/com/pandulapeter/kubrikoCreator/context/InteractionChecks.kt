/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction

/**
 * Interaction Events that never run: any, while no Actor type interacts, and those hearing about reach or being interacted
 * with, of a type none of whose Actors, its children's included, ever offer an interaction.
 */
internal object InteractionChecks {

    fun of(types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<HealthFinding> = types.filterIsInstance<ActorTypeDefinition>().mapNotNull { type ->
        val subject = RelationSubject.Type(type.name)
        when {
            type.events.none { it.type.isAboutInteraction } -> null
            family.interactorType == null -> HealthFinding(HealthFinding.Kind.INTERACTION_WITHOUT_INTERACTOR, subject)
            type.events.any { it.type.isAboutInteraction && it.type != EventType.OFFER_INTERACTION } && !offers(type.name, family) ->
                HealthFinding(HealthFinding.Kind.INTERACTION_NEVER_OFFERED, subject)
            else -> null
        }
    }

    /**
     * Whether the Actors [typeName]'s Events run for, its own and its descendants', may offer an interaction.
     */
    private fun offers(typeName: String, family: ActorTypeFamily) = (listOf(typeName) + family.descendantsOf(typeName)).any { name ->
        family.eventsOf(name).any { event -> event.type == EventType.OFFER_INTERACTION && event.blocks.any { it is OfferInteraction } }
    }
}
