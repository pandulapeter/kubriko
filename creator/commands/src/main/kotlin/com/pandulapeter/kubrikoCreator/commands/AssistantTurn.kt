/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.context.ProjectMistake
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.FileCheckpoints
import com.pandulapeter.kubrikoCreator.project.keepOnly
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * One turn that [AssistantTurns] keeps.
 *
 * @param before The files as they were before it.
 * @param mistakes The mistakes in them then, or null if they couldn't be read.
 * @param unapproved The files that waited for the user's approval already when the turn began
 *   ([RunApprovals.onTurnBegun]), or null if that couldn't be told.
 */
internal class AssistantTurn(before: FileCheckpoint, val mistakes: List<ProjectMistake>?, val unapproved: Set<String>?) {
    /**
     * The files as they were before the turn and as it left them, those it changed alone once it ended, since a project
     * has many more ([keepOnlyChanged]).
     */
    var before = before
        private set
    var after: FileCheckpoint? = null
    var isRunning = true

    /**
     * Whether it is being undone, which reads its checkpoints, so only the undo releases them then, though the turn may be
     * forgotten meanwhile.
     */
    var isBeingUndone = false

    /**
     * The files as the last check for the turn's mistakes found them, when it found none, and the change log's revision
     * then: the turn's [after] if nothing changed before it ended.
     */
    var lastLook: FileCheckpoint? = null
    var lastLookRevision = 0

    /**
     * The files the agent said it edits, as it named them.
     */
    val editedPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * The [editedPaths] of each turn of another conversation that ran at any time during this one.
     */
    val editedMeanwhile: MutableList<Set<String>> = CopyOnWriteArrayList()

    /**
     * What someone else changed during the turn, and what the turn changed itself and wasn't undone yet, once it ended.
     */
    var othersFiles = emptySet<String>()
    var changes = emptyList<ChangeRecord>()

    /**
     * The project's revision once the turn ended, which tells its undo steps from a later turn's.
     */
    var endRevision = 0

    /**
     * Lets go of what [before] and [after] hold of the files that aren't among [changed].
     */
    fun keepOnlyChanged(changed: Set<String>, checkpoints: FileCheckpoints) {
        val left = checkNotNull(after)
        before = checkpoints.keepOnly(before, changed)
        after = checkpoints.keepOnly(left, changed)
        if (lastLook === left) lastLook = null
    }
}
