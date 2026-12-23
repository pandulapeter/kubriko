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

import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * A project opens with the side panel it was closed with.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LastPanelTest {
    private val root = testDirectory()
    private val file = File(root, "${LocalProjectStore.FOLDER}/${LastPanel.FILE_NAME}")

    private fun TestScope.open() = LastPanel(root, backgroundScope, StandardTestDispatcher(testScheduler))

    @Test
    fun theLastOneKeptIsThereTheNextTimeAndSoIsNone() = runTest {
        open().run {
            keep("AI")
            keep("SEARCH")
            flush()
        }
        assertEquals("SEARCH", open().awaitKept())
        open().run {
            keep(null)
            flush()
        }
        assertNull(open().awaitKept())
    }

    @Test
    fun aProjectNoPanelWasOpenedInKeepsNoFile() = runTest {
        open().run {
            assertNull(awaitKept())
            keep(null)
            flush()
        }
        assertFalse(file.exists())
    }

    @Test
    fun aFileThatCantBeReadIsNoPanel() = runTest {
        file.parentFile.mkdirs()
        file.writeText("{")
        assertNull(open().awaitKept())
    }
}
