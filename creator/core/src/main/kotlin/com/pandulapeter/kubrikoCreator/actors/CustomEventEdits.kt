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
 * [this] type with its Events receiving the custom Event [oldName] receiving [newName], its Send Blocks sending it
 * sending [newName], and its Kotlin calling the functions generated for it ([CustomEventNaming.generatedNamesOf]),
 * through whatever receiver, calling those of [newName].
 */
public fun BlockTypeDefinition.withCustomEventRenamed(oldName: String, newName: String): BlockTypeDefinition = withEvents(
    events.map { event ->
        event.copy(
            customEvent = if (event.type.isCustomEvent && event.customEvent == oldName) newName else event.customEvent,
            blocks = event.blocks.map { block -> if (block is BlockDefinition.SendEvent && block.event == oldName) block.copy(event = newName) else block },
        )
    },
).withKotlinCode { code ->
    CustomEventNaming.generatedNamesOf(oldName).zip(CustomEventNaming.generatedNamesOf(newName)).fold(code) { renamed, (old, new) ->
        if (old !in renamed) {
            renamed
        } else {
            KotlinIdentifiers.find(renamed).filter { it.name == old && KotlinIdentifiers.isCall(renamed, it) }.foldRight(renamed) { occurrence, result -> result.replaceRange(occurrence.range, new) }
        }
    }
}

/**
 * [this] type with the parameter [oldName] of the custom Event [customEvent] called [newName]: the Blocks (and Kotlin) of
 * its Events receiving it reading and changing it follow, and its Send Blocks give [newName] what they gave [oldName].
 */
public fun BlockTypeDefinition.withCustomEventParameterRenamed(customEvent: String, oldName: String, newName: String): BlockTypeDefinition = withEvents(
    events.map { event ->
        val received = if (event.receives(customEvent)) event.withOwnValueRenamed(oldName, newName) else event
        received.copy(
            blocks = received.blocks.map { block ->
                if (block is BlockDefinition.SendEvent && block.event == customEvent) {
                    block.copy(arguments = block.arguments.map { if (it.parameter == oldName) it.withParameter(newName) else it })
                } else {
                    block
                }
            },
        )
    },
)

/**
 * [this] type without the parameter [removed] of the custom Event [customEvent]: the Blocks of its Events receiving it
 * reading it read its starting value instead, show it as text in a Log Block, and those setting it are gone, while its
 * Send Blocks give it nothing. A condition checking it and Kotlin naming it aren't changed, which the command removing it
 * refuses.
 */
public fun BlockTypeDefinition.withCustomEventParameterRemoved(customEvent: String, removed: PropertyDefinition): BlockTypeDefinition = withEvents(
    events.map { event ->
        val received = if (event.receives(customEvent)) event.withOwnValueRemoved(removed) else event
        received.copy(
            blocks = received.blocks.map { block ->
                if (block is BlockDefinition.SendEvent && block.event == customEvent) block.copy(arguments = block.arguments.filter { it.parameter != removed.name }) else block
            },
        )
    },
)

/**
 * Whether [this] Event receives the custom Event [customEvent].
 */
public fun EventDefinition.receives(customEvent: String): Boolean = type.isCustomEvent && this.customEvent == customEvent

/**
 * [this] type with its Event at [eventIndex] receiving the custom Event [customEvent], or none.
 */
public fun BlockTypeDefinition.withEventCustomEvent(eventIndex: Int, customEvent: String?): BlockTypeDefinition = withEvent(eventIndex) { it.copy(customEvent = customEvent) }
