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
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.event_custom_event_named
import org.jetbrains.compose.resources.stringResource

/**
 * An Event the Add an Event menu offers: one of a kind, or one receiving the custom Event [customEvent], which a hand-written
 * parent's says in a [sentence] of its own.
 */
internal data class AddableEvent(
    val type: EventType,
    val customEvent: String? = null,
    private val sentence: String? = null,
) {
    val title: String
        @Composable get() = sentence ?: customEvent?.let { stringResource(Res.string.event_custom_event_named, it) } ?: stringResource(type.title)
}

/**
 * What the Add an Event menu offers for [eventTypes]: each kind as it is, except that receiving a custom Event is one entry
 * per custom Event among [customEvents], or a single one to choose later while there is none, and one per Event of the type's
 * hand-written parent among [kotlinEvents].
 */
internal fun addableEventsOf(eventTypes: List<EventType>, customEvents: Collection<String>, kotlinEvents: List<KotlinWord> = emptyList()): List<AddableEvent> = eventTypes.flatMap { type ->
    when {
        type != EventType.CUSTOM_EVENT -> listOf(AddableEvent(type))
        else -> customEvents.sorted().map { AddableEvent(type, it) }.ifEmpty { listOf(AddableEvent(type)) } + kotlinEvents.map { AddableEvent(type, it.qualifiedName, it.title) }
    }
}
