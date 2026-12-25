/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.storylines

import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Says what a beat is about, or what the player's journal says once it starts, leaving what isn't given as it is.
 */
@OptIn(EditorMutation::class)
public object SetBeatTexts : WriteCommand<SetBeatTexts.Input> {
    override val name: String = "set_beat_texts"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = context.targetOfBeat(input.beat)

    override fun mergeKey(input: Input): Any = Triple(input.beat, input.description != null, input.journal != null)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateBeat(input.beat)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val storyline = context.requireType(checkNotNull(Storylines.storylineOf(input.beat, context.model.managerTypes)))
        val changed = storyline.events.map { event ->
            if (event.trigger.beat != input.beat) return@map event
            event.copy(
                description = if (input.description == null) event.description else input.description.ifBlank { null },
                journal = if (input.journal == null) event.journal else input.journal.ifBlank { null },
            )
        }
        context.requireBlockTypes.put(storyline.withEvents(changed))
    }

    @Serializable
    public data class Input(
        @SerialName("beat") val beat: String,
        @SerialName("description") val description: String? = null,
        @SerialName("journal") val journal: String? = null,
    )
}
