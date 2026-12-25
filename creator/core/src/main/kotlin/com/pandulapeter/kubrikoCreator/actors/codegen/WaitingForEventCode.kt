/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.TimeBlock

/**
 * The Blocks waiting for a custom Event ([TimeBlock.WaitForEvent]). The class whose routine waits receives the Event as if it had an
 * Event for it, which counts how often it came, so a routine waits for that count to change.
 */
internal object WaitingForEventCode {

    /**
     * The field counting how often [event] came.
     */
    fun fieldOf(event: String) = "_times$event"

    /**
     * [this] type with an Event counting each custom Event of [names] its routines wait for, which first runs its parent's Event of
     * it, if a type it inherits from (in [family]) has one, since it would take its place otherwise. An Event of its own takes
     * the place of a parent's counting too, so what the routines it inherits wait for is counted beside it.
     */
    fun BlockTypeDefinition.receivingAwaited(names: Collection<String>, family: ActorTypeFamily): BlockTypeDefinition {
        val ancestors = ancestorsOf(this, family)
        val received = receivedBy(this)
        val inherited = ancestors.flatMapTo(HashSet(), ::awaitedBy)
        val counted = (awaitedBy(this) + inherited).distinct().filter { it in names && (it in received || it !in inherited) }
        if (counted.isEmpty()) return this
        return withEvents(
            events + counted.map { event ->
                val isInherited = event !in received && ancestors.any { event in receivedBy(it) || event in awaitedBy(it) }
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = event, blocks = listOfNotNull(BlockDefinition.RunParentEvent.takeIf { isInherited }, countingBlockOf(event)))
            },
        )
    }

    private fun ancestorsOf(type: BlockTypeDefinition, family: ActorTypeFamily) = if (type is ActorTypeDefinition) family.ancestorsOf(type.name).mapNotNull(family::definitionOf) else emptyList()

    private fun receivedBy(type: BlockTypeDefinition) = type.events.mapNotNullTo(HashSet()) { it.trigger.customEvent }

    /**
     * The custom Events the Blocks of [type] wait for.
     */
    fun awaitedBy(type: BlockTypeDefinition): List<String> = type.events.flatMap { event -> event.blocks.mapNotNull { (it as? TimeBlock.WaitForEvent)?.event } }.filter { it.isNotEmpty() }.distinct()

    private fun countingBlockOf(event: String) = BlockDefinition.Kotlin("${fieldOf(event)}++")

    /**
     * The field that the function running [events] in the class [scope] is about counts in, if they count anything it doesn't
     * inherit the field of.
     */
    fun fieldsOf(events: List<EventDefinition>, scope: BlockScope): List<String> {
        val family = scope.family
        val inherited = family?.definitionOf(scope.typeName)?.let { type -> ancestorsOf(type, family).flatMapTo(HashSet(), ::awaitedBy) }.orEmpty()
        val visibility = if (family?.hasChildren(scope.typeName) == true) "protected" else "private"
        return events.mapNotNull { event ->
            event.trigger.customEvent?.takeIf { name -> countingBlockOf(name) in event.blocks && name !in inherited }?.let { "$visibility var ${fieldOf(it)} = 0" }
        }.distinct()
    }
}
