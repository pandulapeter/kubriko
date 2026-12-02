/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.EventType
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.event_custom_event_named
import org.jetbrains.compose.resources.stringResource

/**
 * An Event the Add an Event menu offers: one of a kind, or one receiving the custom Event [customEvent].
 */
internal data class AddableEvent(
    val type: EventType,
    val customEvent: String? = null,
) {
    val title: String
        @Composable get() = customEvent?.let { stringResource(Res.string.event_custom_event_named, it) } ?: stringResource(type.title)
}

/**
 * What the Add an Event menu offers for [eventTypes]: each kind as it is, except that receiving a custom Event is one entry
 * per custom Event among [customEvents], or a single one to choose later while there is none.
 */
internal fun addableEventsOf(eventTypes: List<EventType>, customEvents: Collection<String>): List<AddableEvent> = eventTypes.flatMap { type ->
    if (type == EventType.CUSTOM_EVENT && customEvents.isNotEmpty()) customEvents.sorted().map { AddableEvent(type, it) } else listOf(AddableEvent(type))
}
