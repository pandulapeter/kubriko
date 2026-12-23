/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The user's start of the game, or a restart that takes a change in, held while something an agent changed since keeps it from
 * running: it never fails for that, but waits until the user allows it, or nothing is left to allow. One start waits at a
 * time, since the next one replaces it. Used from the main thread only.
 */
internal class HeldGameStart(
    private val gate: RunGate,
    private val console: ConsoleLog,
) {
    private enum class Choice { NONE, NOW, ONCE_ASSISTANT_IS_DONE }

    private val _waiting = MutableStateFlow<GameStartWait?>(null)

    /**
     * What the start waits for, or null if none waits.
     */
    val waiting: StateFlow<GameStartWait?> = _waiting.asStateFlow()

    /**
     * What the user chooses for the start that waits, or null if none does.
     */
    private var choice: MutableStateFlow<Choice>? = null

    /**
     * What a game starts with.
     *
     * @param isAllowed Whether the user asked for it, which allows the files to run as they are once its turn to build comes,
     *   rather than for a change they allowed already.
     */
    fun permission(isAllowed: Boolean): RunPermission = StartPermission(isAllowed)

    /**
     * Lets the start that waits go on, allowing the files to run as they are once its turn to build comes.
     *
     * @return False if none waits.
     */
    fun allow(): Boolean = choose(Choice.NOW)

    /**
     * Lets the start that waits go on, as [allow] does, once no agent works any more.
     */
    fun allowOnceAssistantIsDone() {
        choose(Choice.ONCE_ASSISTANT_IS_DONE)
    }

    private fun choose(chosen: Choice): Boolean {
        val choice = choice ?: return false
        choice.value = chosen
        return true
    }

    private inner class StartPermission(private var isAllowed: Boolean) : RunPermission {
        private var changes = UnapprovedChanges.NONE

        override suspend fun isGiven(): Boolean {
            if (isAllowed) {
                isAllowed = false
                gate.approveCurrent()
                return true
            }
            changes = gate.unapprovedChanges()
            return changes == UnapprovedChanges.NONE
        }

        override suspend fun ask(): Boolean {
            val isUncompared = changes == UnapprovedChanges.UNKNOWN
            console.append(ConsoleEntry.Status(if (isUncompared) WorkspaceStatus.GAME_START_WAITING_UNCOMPARED else WorkspaceStatus.GAME_START_WAITING))
            val ownChoice = MutableStateFlow(Choice.NONE)
            choice = ownChoice
            try {
                isAllowed = combine(ownChoice, gate.isAgentAtWork(), gate.needsApproval()) { chosen, isAtWork, needsApproval ->
                    _waiting.value = GameStartWait(isUncompared, isAtWork, startsOnceAssistantIsDone = chosen == Choice.ONCE_ASSISTANT_IS_DONE)
                    when {
                        chosen == Choice.NOW || (chosen == Choice.ONCE_ASSISTANT_IS_DONE && !isAtWork) -> true
                        needsApproval -> null
                        else -> false
                    }
                }.filterNotNull().first()
                return true
            } finally {
                if (choice === ownChoice) {
                    choice = null
                    _waiting.value = null
                }
            }
        }
    }
}
