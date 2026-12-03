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
import org.jetbrains.compose.resources.stringResource

/**
 * What an Event of the type [scope] is about reacts to: what its kind is called, or the sentence of a hand-written parent's.
 */
@Composable
internal fun EventDefinition.titleIn(scope: BlockScope): String = scope.kotlinEventOf(this)?.title ?: stringResource(type.title)

/**
 * What tells apart Events of the same type: the key, the other Actor type, the Timer, or the custom Event received,
 * which a hand-written parent's title already says.
 */
@Composable
internal fun EventDefinition.detailIn(scope: BlockScope): String? = when (type) {
    EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> key?.text()
    EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> otherActorType ?: stringResource(Res.string.event_collision_choose)
    EventType.TIMER_FINISHED -> timer
    EventType.CUSTOM_EVENT -> if (scope.kotlinEventOf(this) != null) null else customEvent ?: stringResource(Res.string.custom_event_choose)
    EventType.CUSTOM_BLOCK -> name?.let { name -> parameters.joinToString(prefix = "$name(", postfix = ")") { it.name } }
    else -> null
}
