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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryFacts
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.scenes.validateScene
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Says what the facts of a storyline are when the game is played from one of its beats, and in which Scene it starts then.
 */
@OptIn(EditorMutation::class)
public object SetBeatFacts : WriteCommand<SetBeatFacts.Input> {
    override val name: String = "set_beat_facts"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = context.targetOfBeat(input.beat)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateBeat(input.beat) ?: input.scene?.let(context::validateScene) ?: run {
        val storyline = context.storylineOf(input.beat)
        validateStartingFacts(storyline.events.first { it.trigger.beat == input.beat }.copy(startingFacts = input.facts), storyline) { fact ->
            context.validateProperty(fact, emptyList(), BlockTypeKind.MANAGER)
        }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val storyline = context.storylineOf(input.beat)
        val facts = input.facts?.filter { it !in storyline.properties }
        context.requireBlockTypes.put(storyline.withEvents(storyline.events.map { if (it.trigger.beat == input.beat) it.copy(startingFacts = facts, startingScene = input.scene) else it }))
    }

    private fun CommandContext.storylineOf(beat: String) = requireType(checkNotNull(Storylines.storylineOf(beat, model.managerTypes))) as ManagerTypeDefinition

    /**
     * @param facts The Properties of the storyline, each starting as its value then, those as they start left out or not, or null for
     *   what follows from the beats before it ([StoryFacts]).
     * @param scene The Scene the game starts in, or null for its first one.
     */
    @Serializable
    public data class Input(
        @SerialName("beat") val beat: String,
        @SerialName("facts") val facts: List<PropertyDefinition>? = null,
        @SerialName("scene") val scene: String? = null,
    )
}
