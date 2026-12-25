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

import com.pandulapeter.kubrikoCreator.commands.RunApprovals
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Where the workspace's own runs of the project's code (the user's Play, the Scene editor's classes, and the changes the
 * game playing is updated with, [HeldGameChange]) meet [RunApprovals], which exists only once the commands do, after the
 * parts that ask it.
 *
 * @param onApproved Called each time code that waited may run.
 */
internal class RunGate(
    private val scope: CoroutineScope,
    private val onApproved: () -> Unit,
) {
    private var approvals: RunApprovals? = null

    /**
     * Whether code built from the sources as they are now may run without the user allowing it.
     */
    fun mayLoadChangedCode() = approvals?.needsApproval?.value != true

    /**
     * What an agent changed since the user last allowed code to run. Reads the disk, unless no agent may have changed
     * anything ([RunApprovals.mustCompare]).
     */
    suspend fun unapprovedChanges(): UnapprovedChanges = comparing()?.unapprovedChanges() ?: UnapprovedChanges.NONE

    /**
     * Whether an agent changed the build files since the user last allowed code to run ([RunApprovals.areBuildFilesChanged]).
     */
    suspend fun areBuildFilesChanged(): Boolean = comparing()?.areBuildFilesChanged() == true

    /**
     * Follows whether code an agent changed may wait for the user to allow it ([RunApprovals.needsApproval]).
     */
    fun needsApproval(): Flow<Boolean> = approvals?.needsApproval ?: flowOf(false)

    /**
     * Follows whether an agent works ([RunApprovals.isAgentAtWork]).
     */
    fun isAgentAtWork(): Flow<Boolean> = approvals?.isAgentAtWork ?: flowOf(false)

    /**
     * Approves the files as they are now, those the user changed on their own included.
     */
    suspend fun approveCurrent() {
        approvals?.approveCurrent()
    }

    private fun comparing() = approvals?.takeIf { it.mustCompare }

    /**
     * What the classes built for the Scene editor are loaded with, which says itself what it waits for.
     */
    val scenePermission: RunPermission = object : RunPermission {
        override suspend fun isGiven() = unapprovedChanges() == UnapprovedChanges.NONE

        override suspend fun ask() = false
    }

    /**
     * What something the user just asked for runs with, which allows the files to run as they are once its turn to build comes.
     * If an agent changes them while it is built, it doesn't run, as [onRefused] says: asking for it again allows them.
     */
    fun permissionOnce(onRefused: () -> Unit): RunPermission = object : RunPermission {
        private var isAsked = false

        override suspend fun isGiven(): Boolean {
            if (isAsked) return unapprovedChanges() == UnapprovedChanges.NONE
            isAsked = true
            approveCurrent()
            return true
        }

        override suspend fun ask(): Boolean {
            onRefused()
            return false
        }
    }

    /**
     * Starts following [approvals].
     */
    fun attach(approvals: RunApprovals) {
        this.approvals = approvals
        scope.launch { approvals.needsApproval.drop(1).filter { !it }.collect { onApproved() } }
    }

    /**
     * Runs [run], which runs the project's code because the user asked to (the Scene's Reload, the game's update), once the
     * files as they are now are approved ([approveCurrent]). What an agent changes from then on is compared with them before
     * and after the project is built ([buildAndRun]).
     */
    fun approvingCurrent(run: () -> Unit) {
        val approvals = approvals?.takeIf { it.hasAgentWorked } ?: return run()
        scope.launch {
            approvals.approveCurrent()
            run()
        }
    }
}
