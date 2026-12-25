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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.event_collision_choose
import kubriko.creator.generated.resources.event_detail_while_state
import kubriko.creator.generated.resources.state_choose
import org.jetbrains.compose.resources.stringResource

/**
 * What an Event of the type [scope] is about reacts to: what its kind is called, the sentence of a hand-written parent's,
 * or the name of a custom Block, a conversation, or a beat.
 */
@Composable
internal fun EventDefinition.titleIn(scope: BlockScope): String = scope.kotlinEventOf(this)?.title ?: name?.takeIf { type == EventType.CUSTOM_BLOCK || type == EventType.CONVERSATION || type == EventType.BEAT } ?: stringResource(type.title)

/**
 * What tells apart Events of the same type: the key, the other Actor type, the Timer, the state, the group of rules, or
 * the custom Event received, which a hand-written parent's title already says, and the state an Event is limited to.
 */
@Composable
internal fun EventDefinition.detailIn(scope: BlockScope): String? {
    val limit = state?.takeIf { type.canBeLimitedToState }?.let { stringResource(Res.string.event_detail_while_state, it) }
    return listOfNotNull(subjectIn(scope), limit).joinToString(" ").ifEmpty { null }
}

/**
 * What tells this Event apart from others of its type: its key, other Actor type, Timer, state, group of rules, or custom
 * Event, or what a custom Block, which its name already tells apart, takes.
 */
@Composable
internal fun EventDefinition.subjectIn(scope: BlockScope): String? = when (type) {
    EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> key?.text()
    EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> otherActorType ?: stringResource(Res.string.event_collision_choose)
    EventType.TIMER_FINISHED -> timer
    EventType.ROUTINE -> routine
    EventType.STATE_STARTED, EventType.STATE_ENDED, EventType.STATE_ROUTINE -> state ?: stringResource(Res.string.state_choose)
    EventType.DECIDE_STATE -> group
    EventType.CUSTOM_EVENT -> if (scope.kotlinEventOf(this) != null) null else customEvent ?: stringResource(Res.string.custom_event_choose)
    EventType.CUSTOM_BLOCK -> parameters.joinToString { it.name }.ifEmpty { null }
    EventType.CONVERSATION -> otherActorType
    else -> null
}
