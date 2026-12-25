/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.withEventRemoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeleteInSavedGames
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.notingInSavedGames
import com.pandulapeter.kubrikoCreator.commands.savesGames
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RemoveEvent : WriteCommand<RemoveEvent.Input> {
    override val name: String = "remove_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)

    override fun followed(input: Input, type: FollowedType): Input? = type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val deleted = context.beatDeletedWith(input)?.let { DeleteInSavedGames.Input(listOf(it)) } ?: return context.removeEvent(input)
        return context.notingInSavedGames(note = deleted::noted, takeBack = deleted.reversed::noted, undone = Invocation(DeleteInSavedGames, deleted.reversed)) { context.removeEvent(input) }
    }

    private suspend fun CommandContext.removeEvent(input: Input): Applied = unchoosingGoneRoutines {
        keepingTypes { requireBlockTypes.put(requireType(input.actorType).withEventRemoved(input.eventIndex)) }
    }

    /**
     * The beat that is gone with the Event, being its only one, if saved games keep it.
     */
    private suspend fun CommandContext.beatDeletedWith(input: Input): DeleteInSavedGames.Thing? {
        val event = requireType(input.actorType).events[input.eventIndex]
        val beat = event.name?.takeIf { event.type == EventType.BEAT } ?: return null
        val isElsewhere = requireBlockTypes.types.value.any { type -> type.events.any { it !== event && it.type == EventType.BEAT && it.name == beat } }
        return if (isElsewhere || !savesGames()) null else DeleteInSavedGames.Thing(SavedNames.Kind.BEAT, beat)
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
    )
}
