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

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Builds with [runTask], given a task's name or path and its properties, one hold at a time, as [CreatorTaskRunner] does.
 */
internal class FakeProjectBuilds(
    private val runTask: suspend (task: String, properties: Map<String, String>) -> Boolean = { _, _ -> true },
) : ProjectBuilds {
    private val lock = Mutex()

    /**
     * How many holds there were so far.
     */
    var holdCount = 0
        private set

    /**
     * Whether the last one said that everything is built.
     */
    var isBuilt = false
        private set

    val isHeld get() = lock.isLocked

    /**
     * What [BuildHold.reportBuildChanges] does once a build that read the build files is over.
     */
    var whenReporting: () -> Boolean = { false }

    private val hold = object : BuildHold {
        override suspend fun runTask(taskName: String, properties: Map<String, String>) = this@FakeProjectBuilds.runTask(taskName, properties)

        override suspend fun runTaskAt(taskPath: String) = this@FakeProjectBuilds.runTask(taskPath, emptyMap())

        override suspend fun gameModulePath() = ":"

        override fun onBuilt() {
            isBuilt = true
        }

        override suspend fun reportBuildChanges() = whenReporting()
    }

    override suspend fun <T> holding(block: suspend (BuildHold) -> T): T = lock.withLock {
        holdCount++
        isBuilt = false
        block(hold)
    }
}
