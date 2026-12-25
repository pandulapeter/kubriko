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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.GameEntryPoint
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * What a tool that plays the game found for the place and the entry point its input named.
 */
internal sealed interface PlayTargetLookup {
    /**
     * @param entryPoint The ID of what is started there, or null for the one the user plays.
     */
    data class Found(val target: PlayTarget, val entryPoint: String?) : PlayTargetLookup

    data class Missing(val outcome: CommandOutcome.Rejected) : PlayTargetLookup

    companion object {
        /**
         * The place [id] names among those the game can be played on now, and what [entryPoint] names of what is started there,
         * or why it can't be played so, naming what can be. Without a place it is the desktop, or the first one the entry point
         * is for.
         */
        suspend fun of(context: CommandContext, id: String?, entryPoint: String?): PlayTargetLookup {
            val started = entryPoint?.let { name ->
                val entryPoints = context.runner.gameEntryPoints() ?: return missing(CommandProblem.TOOLS_UNKNOWN)
                entryPoints.firstOrNull { it.id == name } ?: return missing(CommandProblem.GAME_ENTRY_POINT_MISSING, name, entryPoints.joinToString { it.id })
            }
            if (id == PlayTarget.DESKTOP.id || (id == null && (started == null || started.kind == PlayTarget.Kind.DESKTOP))) return found(PlayTarget.DESKTOP, started)
            val available = context.runner.playTargets().available
            val target = available.firstOrNull { if (id == null) it.kind == started?.kind else it.id == id }
            return target?.let { found(it, started) } ?: missing(CommandProblem.PLAY_TARGET_MISSING, id ?: entryPoint.orEmpty(), available.joinToString { it.id })
        }

        private fun found(target: PlayTarget, entryPoint: GameEntryPoint?) =
            if (entryPoint == null || entryPoint.kind == target.kind) Found(target, entryPoint?.id) else missing(CommandProblem.GAME_ENTRY_POINT_ELSEWHERE, entryPoint.id, target.id)

        private fun missing(problem: CommandProblem, vararg arguments: String) = Missing(CommandOutcome.Rejected(Rejection(problem, *arguments)))
    }
}
