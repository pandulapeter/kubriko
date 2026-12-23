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
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Where the workspace's own runs of the project's code (the Scene editor's classes, and the changes the game playing is
 * updated with, [HeldGameChange]) meet
 * [RunApprovals], which exists only once the commands do, after the parts that ask it.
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
     * What an agent changed since the user last allowed code to run. Reads the disk.
     */
    suspend fun unapprovedChanges(): UnapprovedChanges = approvals?.unapprovedChanges() ?: UnapprovedChanges.NONE

    /**
     * Starts following [approvals].
     */
    fun attach(approvals: RunApprovals) {
        this.approvals = approvals
        scope.launch { approvals.needsApproval.drop(1).filter { !it }.collect { onApproved() } }
    }

    /**
     * Runs [run], which runs the project's code because the user asked to (Play, Reload), once the files as they are now
     * are approved, so that an agent still writing can't slip code in between.
     */
    fun approvingCurrent(run: () -> Unit) {
        val approvals = approvals?.takeIf { it.needsApproval.value } ?: return run()
        scope.launch {
            approvals.approveCurrent()
            run()
        }
    }
}
