/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import java.io.File
import java.io.IOException

/**
 * Moves files to names differing from theirs only in capital letters, all or none: a disk ignoring case takes the two
 * names for one file, so writing the new one and deleting the old would delete what was just written.
 */
internal object CaseRenames {

    /**
     * Moves each file of [moves] to its target, noting both through [record], and puts back the ones moved when one can't
     * be.
     *
     * @throws IOException If one of them can't be moved.
     */
    fun move(moves: List<Pair<File, File>>, record: (File) -> Unit) {
        val moved = ArrayList<Pair<File, File>>(moves.size)
        moves.forEach { (source, target) ->
            if (!source.moveWithoutReplacing(target)) {
                val failure = IOException("${source.path} couldn't be renamed to ${target.name}.")
                moved.asReversed().forEach { (movedSource, movedTarget) ->
                    if (!movedTarget.moveWithoutReplacing(movedSource)) failure.addSuppressed(IOException("${movedTarget.path} couldn't be renamed back to ${movedSource.name}."))
                }
                throw failure
            }
            record(source)
            record(target)
            moved += source to target
        }
    }
}
