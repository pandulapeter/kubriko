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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventGraph
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers

/**
 * What about the project's custom Events is worth a look: one nothing receives, one nothing sends (Kotlin calling its
 * generated send or queue function counts as sending it), and one that leads back to itself.
 */
internal object CustomEventChecks {

    fun of(types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, kotlin: List<String>): List<HealthFinding> {
        if (customEvents.isEmpty()) return emptyList()
        val namedInKotlin = kotlin.flatMapTo(HashSet()) { code -> KotlinIdentifiers.find(code).map { it.name } }
        val loop = CustomEventGraph(types, CustomBlockCalls(types)).firstLoop()
        return customEvents.sortedBy { it.name }.flatMap { customEvent ->
            val subject = RelationSubject.CustomEvent(customEvent.name)
            val isSentInKotlin = CustomEventNaming.senderOf(customEvent.name) in namedInKotlin || CustomEventNaming.queuerOf(customEvent.name) in namedInKotlin
            listOfNotNull(
                HealthFinding(HealthFinding.Kind.UNRECEIVED_CUSTOM_EVENT, subject).takeIf { CustomEvents.receiversOf(customEvent.name, types).isEmpty() },
                HealthFinding(HealthFinding.Kind.UNSENT_CUSTOM_EVENT, subject).takeIf { CustomEvents.sendersOf(customEvent.name, types).isEmpty() && !isSentInKotlin },
                HealthFinding(HealthFinding.Kind.CUSTOM_EVENT_LOOP, subject).takeIf { customEvent.name == loop },
            )
        }
    }
}
