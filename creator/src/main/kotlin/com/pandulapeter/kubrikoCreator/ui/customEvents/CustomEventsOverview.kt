/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEvents

/**
 * What the custom Events editor shows of one custom Event besides its own fields: the types sending it and those
 * receiving it, by name.
 */
internal data class CustomEventUse(
    val senders: List<BlockTypeDefinition>,
    val receivers: List<BlockTypeDefinition>,
)

/**
 * Who sends and who receives [customEvent] among [types], the stand-in of the shared custom Blocks among them.
 */
internal fun useOf(customEvent: CustomEventDefinition, types: List<BlockTypeDefinition>) = CustomEventUse(
    senders = CustomEvents.sendersOf(customEvent.name, types),
    receivers = CustomEvents.receiversOf(customEvent.name, types),
)

/**
 * The custom Event the editor shows: [selected] while it exists, otherwise the first of [customEvents] by name.
 */
internal fun shownCustomEvent(customEvents: List<CustomEventDefinition>, selected: String?) =
    customEvents.firstOrNull { it.name == selected } ?: customEvents.minByOrNull { it.name }

/**
 * A name a new custom Event can take: [base], or [base] with the lowest number after it that no name in [taken] has,
 * ignoring case as names are compared.
 */
internal fun freeCustomEventName(taken: Collection<String>, base: String = "NewEvent"): String {
    val lowercase = taken.mapTo(HashSet()) { it.lowercase() }
    return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base$it" }.first { it.lowercase() !in lowercase }
}
