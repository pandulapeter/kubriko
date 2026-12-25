/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.game

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.ActionCommand
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandRunPermission
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.scenes.missingScene
import com.pandulapeter.kubrikoCreator.commands.storylines.validateBeat
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

public object StartGame : ActionCommand<StartGame.Input> {
    override val name: String = "start_game"
    override val description: String = "Builds the project and starts the game in a window of its own, and leaves it running, for press_keys, wait, and " +
        "take_screenshot to play it like a player would. Returns whether it started, with what the console showed " +
        "(compiler problems, the game's logs). Stop it with stop_game. A running game goes on until " +
        "the new one is built, and plays on if that can't start."
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val runsProjectCode: Boolean = true

    @Serializable
    public data class Input(
        @Description("The Scene to start the game in, by its name (levels/1-1), or none for the game's first Scene.")
        val scene: String? = null,
        @Description("The beat to start the story at, or none for its beginning.")
        val beat: String? = null,
        @Description("Where to start it, from list_play_targets, or none for the desktop.")
        val target: String? = null,
        @Description("What to start, an entryPoints id from list_play_targets, or none for the one the user plays.")
        val entryPoint: String? = null,
    )

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Game

    override suspend fun run(context: CommandContext, input: Input): CommandOutcome = run(context, input, origin = null, CommandRunPermission.given())

    override suspend fun run(context: CommandContext, input: Input, origin: AiStepOrigin?, permission: CommandRunPermission): CommandOutcome {
        if (input.scene != null && !context.scenes.exists(input.scene)) {
            return CommandOutcome.Rejected(context.missingScene(input.scene))
        }
        input.beat?.let { beat -> context.validateBeat(beat)?.let { return CommandOutcome.Rejected(it) } }
        val found = when (val lookup = PlayTargetLookup.of(context, input.target, input.entryPoint)) {
            is PlayTargetLookup.Found -> lookup
            is PlayTargetLookup.Missing -> return lookup.outcome
        }
        return startUnlessRejected(permission) { context.runner.startGame(GameStart(input.scene, input.beat), found.target, permission, found.entryPoint) }
    }
}
