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

import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.timerNames
import com.pandulapeter.kubrikoCreator.actors.withTimerRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameTimer : WriteCommand<RenameTimer.Input> {
    override val name: String = "rename_timer"
    override val description: String = "Renames a Timer of a block-built Actor type or Manager type in every timerFinished Event and Timer Block that names it. " +
        "An Actor type shares its Timers with its whole family (its ancestors and their descendants), so they are renamed in all of them."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: run {
        val timerNames = context.timerNamesOf(input.actorType)
        when {
            input.oldName !in timerNames ->
                SimilarNames.rejection(LookupProblem.TIMER_UNKNOWN, LookupProblem.TIMER_UNKNOWN_SIMILAR, input.oldName, timerNames, input.actorType, input.oldName)
            else -> validateRenamed(input.oldName, input.newName) ?: TimerNaming.validate(input.newName)?.let(::Rejection) ?: if (input.newName in timerNames) Rejection(CommandProblem.TIMER_TAKEN) else null
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.timerSharersOf(input.actorType).map(context::requireType).filter { input.oldName in it.timerNames }.forEach { context.requireBlockTypes.put(it.withTimerRenamed(input.oldName, input.newName)) }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The Timer's current name.")
        @SerialName("oldName") val oldName: String,
        @Description("The Timer's new name, like spawnEnemy: a letter, then letters and digits, starting lowercase. No other Timer of the type (or its family) may have it.")
        @SerialName("newName") val newName: String,
    )
}
