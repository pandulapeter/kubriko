/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.foundation.ATOMIC_WRITE_SUFFIX
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.foundation.nameBeforeInterruptedRename
import java.io.File

/**
 * What a Kubriko Creator that was killed, or lost its power, in the middle of a write left in a project: nothing else shows
 * or deletes these files, and a commit would take them.
 */
public object InterruptedWrites {

    /**
     * Gives the files and folders under [rootDirectory] caught halfway through a change of their name's case their name
     * back, and deletes the unfinished temporary files of writes. Blocks.
     *
     * @param isAlone Whether no other Kubriko Creator can have the project open ([ProjectLock.isHeld]): files younger than a
     *   minute stay otherwise, since one may be writing them now.
     */
    public fun cleanUp(rootDirectory: File, isAlone: Boolean, nowInMilliseconds: Long = System.currentTimeMillis()) {
        ProjectTree.walk(rootDirectory).filter { it.name.endsWith(ATOMIC_WRITE_SUFFIX) }.toList().forEach { leftover ->
            val name = nameBeforeInterruptedRename(leftover.name)
            when {
                name != null -> leftover.moveWithoutReplacing(File(leftover.parentFile, name))
                leftover.isFile && (isAlone || nowInMilliseconds - leftover.lastModified() > MINIMUM_AGE_IN_MILLISECONDS) -> leftover.delete()
            }
        }
    }

    private const val MINIMUM_AGE_IN_MILLISECONDS = 60_000L
}
