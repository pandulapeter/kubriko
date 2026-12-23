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

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption

/**
 * Keeps a project open in one Kubriko Creator at a time, since two would each write its types and generated code from
 * their own memory and take the other's writes for changes outside Creator. It locks `creator.lock` in
 * [LocalProjectStore.FOLDER], which the system releases when the process ends, so a crashed Creator leaves no stale lock.
 * [close] releases it, never throwing, and keeps the file.
 */
public class ProjectLock private constructor(
    private val channel: FileChannel?,
) : AutoCloseable {

    /**
     * Whether the lock could be taken, so that no other Kubriko Creator has the project open, until [close].
     */
    public val isHeld: Boolean get() = channel != null

    override fun close() {
        try {
            channel?.close()
        } catch (_: IOException) {
            // The system releases the lock with the process at the latest, and a failed opening's reason matters more.
        }
    }

    public companion object {
        private const val FILE_NAME = "creator.lock"

        /**
         * Locks the project in [rootDirectory], or returns null when another Kubriko Creator has it open (or this one still
         * does, from a workspace that hasn't finished closing). Where no lock can be taken at all (a read-only folder, or
         * a file system without locks), the project opens unlocked rather than not at all. Blocks.
         */
        public fun acquire(rootDirectory: File): ProjectLock? {
            val channel = try {
                val folder = LocalProjectStore.prepareFolder(rootDirectory)
                FileChannel.open(File(folder, FILE_NAME).toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
            } catch (_: IOException) {
                return ProjectLock(null)
            }
            val lock = try {
                channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            } catch (_: IOException) {
                channel.close()
                return ProjectLock(null)
            }
            if (lock == null) {
                channel.close()
                return null
            }
            return ProjectLock(channel)
        }
    }
}
