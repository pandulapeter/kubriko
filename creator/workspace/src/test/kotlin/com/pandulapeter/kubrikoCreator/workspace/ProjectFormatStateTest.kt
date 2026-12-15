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

import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectFormatStateTest {
    private val root = testDirectory()
    private val settingsFile = File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }

    @Test
    fun twoChangesInARowEndWithTheLatestStatus() {
        val main = NewestFirstDispatcher()
        val io = NewestFirstDispatcher()
        val runAll = { while (io.runNewest() || main.runNewest()) Unit }
        val changes = mutableListOf<ProjectFormatStatus>()
        val state = ProjectFormatState(ProjectFormatStatus.Writable, ProjectFormat(root, "1.0.0"), CoroutineScope(Job() + main), io, report = {}, onChanged = changes::add)
        runAll()
        settingsFile.writeText("""{ "formatVersion": 99 }""")
        state.refresh()
        main.runNewest()
        io.runNewest()
        settingsFile.writeText("""{ "formatVersion": ${ProjectFormat.CURRENT_VERSION} }""")
        state.refresh()
        runAll()
        assertEquals(ProjectFormatStatus.Writable, state.status.value)
        assertEquals(listOf(ProjectFormatStatus.ReadOnly(99, null), ProjectFormatStatus.Writable), changes)
    }

    /**
     * Runs what was dispatched last first, as when a read of the files that started earlier hands its result back later.
     */
    private class NewestFirstDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) = tasks.addLast(block)

        /**
         * Runs the newest task, returning whether there was one.
         */
        fun runNewest(): Boolean = tasks.removeLastOrNull()?.run() != null
    }
}
