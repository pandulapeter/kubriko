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

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * Events and custom Events written as short lines rather than as their JSON: `When it collides with Brick`. Values left at
 * nothing read `(none)`. It is for the AI ([ProjectDigest]), so it stays in English.
 */
internal object EventNotation {

    fun of(event: EventDefinition): String = trigger(event) +
        (event.trigger.state?.takeIf { event.type.canBeLimitedToState }?.let { ", while $it" } ?: "") +
        (if (event.locals.isEmpty()) "" else event.locals.joinToString(prefix = ", with local values ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, from ${initialValue(it)})" })

    private fun trigger(event: EventDefinition): String = when (event.type) {
        EventType.GAME_STARTED -> "When the game starts"
        EventType.ADDED_TO_SCENE -> "When added to the Scene"
        EventType.EVERY_FRAME -> "Every frame"
        EventType.KEY_PRESSED -> "When ${event.key?.composeKeyName ?: NONE} is pressed"
        EventType.KEY_RELEASED -> "When ${event.key?.composeKeyName ?: NONE} is released"
        EventType.KEY_HELD -> "While ${event.key?.composeKeyName ?: NONE} is held"
        EventType.EDGE_TOUCHED -> "When it reaches an edge of the Scene"
        EventType.LEFT_SCENE -> "When it leaves the Scene"
        EventType.REMOVED_FROM_SCENE -> "When it is removed from the Scene"
        EventType.COLLISION -> "When it collides with ${event.otherActorType ?: NONE}"
        EventType.TIMER_FINISHED -> "When Timer ${event.timer ?: NONE} finishes"
        EventType.ACTOR_ADDED -> "When an Actor of ${event.otherActorType ?: NONE} is added"
        EventType.ACTOR_REMOVED -> "When an Actor of ${event.otherActorType ?: NONE} is removed"
        EventType.CUSTOM_BLOCK -> "Custom Block ${name(event.name.orEmpty())}" +
            (if (event.parameters.isEmpty()) "" else event.parameters.joinToString(prefix = " taking ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, ${initialValue(it)} if left out)" }) +
            (event.result?.let { ", working out a ${it.kind.name.lowercase()}" } ?: "") +
            (event.sentence?.let { ", reading ${text(it)}" } ?: "")
        EventType.CUSTOM_EVENT -> "When it receives ${event.customEvent?.let(::name) ?: NONE}"
        EventType.STATE_STARTED -> "When ${event.state ?: NONE} starts"
        EventType.STATE_ENDED -> "When ${event.state ?: NONE} ends"
        EventType.STATE_ROUTINE -> "While ${event.state ?: NONE}, as a routine"
        EventType.ROUTINE -> "Routine ${event.routine ?: NONE}"
        EventType.DECIDE_STATE -> "Decide the state" + (event.trigger.group?.let { ", group $it" } ?: "")
        EventType.OFFER_INTERACTION -> "Offer an interaction"
        EventType.IN_REACH -> "When it comes into reach"
        EventType.OUT_OF_REACH -> "When it leaves reach"
        EventType.INTERACTED_WITH -> "When it is interacted with"
    }

    /**
     * A custom Event: `Custom Event Hit, reaching its sender as other, taking damage (number, 1 if left out)`.
     */
    fun of(event: CustomEventDefinition): String = "Custom Event ${event.name}" +
        (if (event.hasSender) ", reaching its sender as other" else "") +
        (if (event.parameters.isEmpty()) "" else event.parameters.joinToString(prefix = ", taking ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, ${initialValue(it)} if left out)" }) +
        (event.description?.let { ": $it" } ?: "")

    private fun initialValue(parameter: PropertyDefinition) = when (parameter) {
        is PropertyDefinition.Number -> number(parameter.initialValue)
        is PropertyDefinition.Text -> text(parameter.initialValue)
        is PropertyDefinition.Toggle -> if (parameter.initialValue) "on" else "off"
        is PropertyDefinition.Color -> ColorHex.format(parameter.initialValue)
        is PropertyDefinition.ActorType -> name(parameter.initialValue)
        is PropertyDefinition.AudioFile -> name(parameter.initialValue)
        is PropertyDefinition.Scene -> name(parameter.initialValue)
        is PropertyDefinition.Key -> parameter.initialValue.composeKeyName
        is PropertyDefinition.NumberList, is PropertyDefinition.TextList -> items(parameter)
        is PropertyDefinition.Actor, is PropertyDefinition.Place -> NONE
    }

    /**
     * The items [property] starts with, if it is a list: `[1, 2.5]`, or `["key"]`.
     */
    fun items(property: PropertyDefinition): String = when (property) {
        is PropertyDefinition.NumberList -> property.initialValue.map(::number)
        is PropertyDefinition.TextList -> property.initialValue.map(::text)
        else -> emptyList()
    }.joinToString(prefix = "[", postfix = "]")

    /**
     * [value] without a fraction when it has none: `200`, not `200.0`.
     */
    fun number(value: Float) = if (value.isFinite() && value == value.toLong().toFloat()) value.toLong().toString() else value.toString()

    private fun name(value: String) = value.ifEmpty { NONE }

    private fun text(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    private const val NONE = "(none)"
}
