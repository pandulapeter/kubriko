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

/**
 * The change the game playing now isn't updated with yet, since code an agent changed waits for the user to allow
 * running it. One game plays at a time, so its player ([GameReloader] or [WebPlayer]) is the only one asking.
 *
 * @param unapprovedChanges What an agent changed since the user last allowed code to run.
 * @param unapprovedBuildChanges As [unapprovedChanges], of the build files alone.
 * @param mayLoadChangedCode Whether the project's code as it is now may run without the user allowing it ([RunGate]).
 */
internal class HeldGameChange(
    private val console: ConsoleLog,
    private val unapprovedChanges: suspend () -> UnapprovedChanges = { UnapprovedChanges.NONE },
    private val unapprovedBuildChanges: suspend () -> UnapprovedChanges = { UnapprovedChanges.NONE },
    private val mayLoadChangedCode: () -> Boolean = { true },
) {
    private val _isWaiting = MutableStateFlow(false)

    /**
     * Whether a change is held, which [applyApproved] applies.
     */
    val isWaiting: StateFlow<Boolean> = _isWaiting.asStateFlow()
    private var isApproved = false
    private var apply: () -> Unit = {}

    /**
     * How many games ended, so that what is asked about one of them isn't held for the next.
     */
    private var endedGameCount = 0

    /**
     * Whether the game may be updated with the project's code as it is now: code the user allowed to run as it was then
     * may still be asked about, once an agent changed something since. If not, the change is held until it may, when
     * [retry] is called, and the console says so with [waitingStatus], once however many changes follow, and once more
     * each time the user allowed it in vain; where that can't be told, it says that instead.
     *
     * @param isAllowed Whether the change was allowed already, unless an agent changed something since: it was made while the
     *   game was starting, which the user allowed too, or is built by now, which took a while.
     */
    suspend fun mayApply(waitingStatus: WorkspaceStatus, isAllowed: Boolean = false, retry: () -> Unit): Boolean {
        val wasApproved = isApproved
        isApproved = false
        val gameCount = endedGameCount
        val isSaid = wasApproved || !_isWaiting.value
        val changes = if (isAllowed || wasApproved || (isSaid && !mayLoadChangedCode())) unapprovedChanges() else UnapprovedChanges.NONE
        // Asked after comparing, which took a while, since nothing calls this once the code may run in the meantime.
        val mayApply = mayLoadChangedCode() || ((wasApproved || isAllowed) && changes == UnapprovedChanges.NONE)
        if (gameCount != endedGameCount) return false
        if (!mayApply && isSaid) {
            apply = retry
            console.append(ConsoleEntry.Status(if (changes == UnapprovedChanges.UNKNOWN) WorkspaceStatus.GAME_WAITING_UNCOMPARED else waitingStatus))
        }
        _isWaiting.value = !mayApply
        return mayApply
    }

    /**
     * What the game is updated with once an allowed change is built, which holds it instead if an agent changed something
     * meanwhile ([mayApply]).
     */
    fun permissionToApply(waitingStatus: WorkspaceStatus, retry: () -> Unit): RunPermission = object : RunPermission {
        override suspend fun isGiven() = mayApply(waitingStatus, isAllowed = true, retry)

        override suspend fun ask() = false
    }

    /**
     * What a game that starts again to take a change in starts with.
     */
    val permissionToRestart: RunPermission =
        UsersRunPermission(unapprovedChanges, console, WorkspaceStatus.GAME_NOT_RESTARTED, WorkspaceStatus.GAME_NOT_RESTARTED_UNCOMPARED)

    /**
     * Says so if an agent changed the project's build files since the user last allowed code to run, right after a reload,
     * whose run of Gradle reads them again once nothing can be asked about any more.
     */
    suspend fun reportBuildChanges() {
        if (unapprovedBuildChanges() == UnapprovedChanges.FOUND) console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_RELOADED_WITH_CHANGED_BUILD))
    }

    /**
     * Applies the change held, if any, which the user allowed to run as the project's files are now, or which may run now.
     */
    fun applyApproved() {
        if (!_isWaiting.value) return
        isApproved = true
        apply()
    }

    /**
     * Forgets the change held, as the game it was for ended.
     */
    fun clear() {
        endedGameCount++
        _isWaiting.value = false
        isApproved = false
        apply = {}
    }
}
