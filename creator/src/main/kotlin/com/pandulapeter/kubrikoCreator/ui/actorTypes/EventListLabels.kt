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

import com.pandulapeter.kubrikoCreator.actors.StandIn
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_conversation
import kubriko.creator.generated.resources.action_add_event
import kubriko.creator.generated.resources.action_new_shared_custom_block
import kubriko.creator.generated.resources.actor_type_events
import kubriko.creator.generated.resources.actor_type_events_empty
import kubriko.creator.generated.resources.block_category_custom
import kubriko.creator.generated.resources.conversations
import kubriko.creator.generated.resources.conversations_empty
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.ic_event
import kubriko.creator.generated.resources.project_custom_blocks_empty
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * What the Event list says: its [title] with its [icon], its [emptyText] while it has no Events, and what its + does ([addLabel]),
 * which adds at once where only one kind of Event can be added.
 */
internal enum class EventListLabels(
    val title: StringResource,
    val emptyText: StringResource,
    val addLabel: StringResource,
    val icon: DrawableResource = Res.drawable.ic_event,
) {
    TYPE(Res.string.actor_type_events, Res.string.actor_type_events_empty, Res.string.action_add_event),
    SHARED_CUSTOM_BLOCKS(Res.string.block_category_custom, Res.string.project_custom_blocks_empty, Res.string.action_new_shared_custom_block),
    CONVERSATIONS(Res.string.conversations, Res.string.conversations_empty, Res.string.action_add_conversation, Res.drawable.ic_conversation),
    ;

    companion object {
        fun of(standIn: StandIn?) = when (standIn) {
            StandIn.PROJECT_BLOCKS -> SHARED_CUSTOM_BLOCKS
            StandIn.CONVERSATIONS -> CONVERSATIONS
            null -> TYPE
        }
    }
}
