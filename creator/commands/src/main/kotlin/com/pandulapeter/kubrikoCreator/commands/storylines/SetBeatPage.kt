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
import com.pandulapeter.kubrikoCreator.commands.screenplay.validatePage
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Says which page of the screenplay describes a beat, or, without one, that none does.
 */
@OptIn(EditorMutation::class)
public object SetBeatPage : WriteCommand<SetBeatPage.Input> {
    override val name: String = "set_beat_page"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = context.targetOfBeat(input.beat)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateBeat(input.beat) ?: input.page?.let(context::validatePage)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val storyline = context.requireType(checkNotNull(Storylines.storylineOf(input.beat, context.model.managerTypes)))
        context.requireBlockTypes.put(storyline.withEvents(storyline.events.map { if (it.trigger.beat == input.beat) it.copy(page = input.page) else it }))
    }

    @Serializable
    public data class Input(
        @SerialName("beat") val beat: String,
        @SerialName("page") val page: String? = null,
    )
}
