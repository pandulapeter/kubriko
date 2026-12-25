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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.foundation.english

/**
 * Events and custom Events written as short lines rather than as their JSON: `When it collides with Brick`. Values left at
 * nothing read `(none)`, and what an Event hasn't chosen `…`. It is for the AI ([ProjectDigest]), so it stays in English.
 */
internal object EventNotation {

    /**
     * What the project has isn't needed to say when an Event happens.
     */
    private val sentences = SentenceWriter(BlockScope(typeName = ""))

    fun of(event: EventDefinition): String = sentences.headingOf(event).english +
        (if (event.type == EventType.CUSTOM_BLOCK) signature(event) else "") +
        (if (event.locals.isEmpty()) "" else event.locals.joinToString(prefix = ", with local values ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, from ${initialValue(it)})" })

    private fun signature(customBlock: EventDefinition): String =
        (if (customBlock.parameters.isEmpty()) "" else customBlock.parameters.joinToString(prefix = " taking ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, ${initialValue(it)} if left out)" }) +
            (customBlock.result?.let { ", working out a ${it.kind.name.lowercase()}" } ?: "") +
            (customBlock.sentence?.let { ", reading ${text(it)}" } ?: "")

    /**
     * A custom Event, with its folder: `Custom Event combat/Hit, reaching its sender as other, taking damage (number, 1 if left out)`.
     */
    fun of(event: CustomEventDefinition): String = "Custom Event ${FolderPaths.child(event.folder, event.name)}" +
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
