/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.ActionCommand
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandRunPermission
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.game.PlayTargetLookup
import com.pandulapeter.kubrikoCreator.commands.game.startUnlessRejected
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object Play : ActionCommand<Play.Input> {
    override val name: String = "play"
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val runsProjectCode: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Game

    override suspend fun run(context: CommandContext, input: Input): CommandOutcome = run(context, input, origin = null, CommandRunPermission.given())

    override suspend fun run(context: CommandContext, input: Input, origin: AiStepOrigin?, permission: CommandRunPermission): CommandOutcome {
        if (input.seconds !in 1..MAXIMUM_SECONDS) return CommandOutcome.Rejected(Rejection(CommandProblem.PLAY_DURATION_INVALID, MAXIMUM_SECONDS.toString()))
        val found = when (val lookup = PlayTargetLookup.of(context, input.target, input.entryPoint)) {
            is PlayTargetLookup.Found -> lookup
            is PlayTargetLookup.Missing -> return lookup.outcome
        }
        return startUnlessRejected(permission) { context.runner.play(input.seconds * 1000L, found.target, permission, found.entryPoint) }
    }

    private const val MAXIMUM_SECONDS = 60

    @Serializable
    public data class Input(
        @SerialName("seconds") val seconds: Int = 5,
        @SerialName("target") val target: String? = null,
        @SerialName("entryPoint") val entryPoint: String? = null,
    )
}
