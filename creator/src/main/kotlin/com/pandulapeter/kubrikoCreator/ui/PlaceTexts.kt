/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.EventTrigger
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.ui.actorTypes.text
import com.pandulapeter.kubrikoCreator.ui.actorTypes.title
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.event_collision_choose
import kubriko.creator.generated.resources.event_detail_while_state
import kubriko.creator.generated.resources.place_block_numbered
import kubriko.creator.generated.resources.place_event_block
import kubriko.creator.generated.resources.place_event_detail
import kubriko.creator.generated.resources.place_type_event
import kubriko.creator.generated.resources.place_type_event_block
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.state_choose
import kubriko.creator.generated.resources.usage_place_block
import kubriko.creator.generated.resources.usage_place_event
import org.jetbrains.compose.resources.stringResource

/**
 * Where a place of the type [typeName] is, for people: the type, its Event at [eventIndex], or that Event's Block at
 * [blockIndex], each by its title. An Event or a Block that isn't there any more is counted from 1 instead, as the editor
 * lists them.
 */
@Composable
internal fun typePlaceText(typeName: String, eventIndex: Int? = null, blockIndex: Int? = null): String {
    val name = if (typeName == ProjectCustomBlocks.TYPE_NAME) stringResource(Res.string.project_custom_blocks) else typeName
    if (eventIndex == null) return name
    val parts = rememberTypePlaceParts(typeName, eventIndex, blockIndex)
    return when {
        parts == null -> if (blockIndex == null) {
            stringResource(Res.string.usage_place_event, name, eventIndex + 1)
        } else {
            stringResource(Res.string.usage_place_block, name, eventIndex + 1, blockIndex + 1)
        }
        parts.block == null -> stringResource(Res.string.place_type_event, name, parts.trigger.placeTitle())
        else -> stringResource(Res.string.place_type_event_block, name, parts.trigger.placeTitle(), parts.block.placeTitle())
    }
}

/**
 * Where the Event at [eventIndex] of [typeName] is, or that Event's Block at [blockIndex], under the type's name, which it
 * leaves out; null when it isn't there any more.
 */
@Composable
internal fun eventPlaceText(typeName: String, eventIndex: Int, blockIndex: Int?): String? {
    val parts = rememberTypePlaceParts(typeName, eventIndex, blockIndex) ?: return null
    val event = parts.trigger.placeTitle()
    return parts.block?.let { stringResource(Res.string.place_event_block, event, it.placeTitle()) } ?: event
}

/**
 * What an Event of [this] trigger is called with what tells it apart from others of its kind, away from its type's editor:
 * an Event of a hand-written parent, whose sentence only that editor knows, is called by the name of its function.
 */
@Composable
private fun EventTrigger.placeTitle(): String {
    val title = customBlock ?: stringResource(type.title)
    val limit = state?.takeIf { type.canBeLimitedToState }?.let { stringResource(Res.string.event_detail_while_state, it) }
    val detail = listOfNotNull(placeSubject(), limit).joinToString(" ")
    return if (detail.isEmpty()) title else stringResource(Res.string.place_event_detail, title, detail)
}

@Composable
private fun EventTrigger.placeSubject(): String? = when {
    type.takesKey -> key?.text()
    type.takesActorType -> otherActorType ?: stringResource(Res.string.event_collision_choose)
    type == EventType.TIMER_FINISHED -> timer
    type == EventType.ROUTINE -> routine
    type.isAboutState -> state ?: stringResource(Res.string.state_choose)
    type == EventType.DECIDE_STATE -> group
    type.isCustomEvent -> customEvent?.substringAfterLast('.') ?: stringResource(Res.string.custom_event_choose)
    else -> null
}

@Composable
private fun BlockPlace.placeTitle() = stringResource(kind.title).let { title -> number?.let { stringResource(Res.string.place_block_numbered, title, it) } ?: title }
