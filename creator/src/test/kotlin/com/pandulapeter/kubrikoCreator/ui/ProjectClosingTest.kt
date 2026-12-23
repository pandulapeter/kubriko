/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.AppController
import com.pandulapeter.kubrikoCreator.AppScreen
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditPage
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.recent.RecentProjectsStore
import com.pandulapeter.kubrikoCreator.template.ProjectCreator
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceOpener
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import java.io.File
import kotlin.test.Test

/**
 * Closing the project while its page is being typed into, by [AppController.closeProject] itself, which opening another
 * project, making one, and quitting go through too.
 */
@OptIn(ExperimentalTestApi::class)
class ProjectClosingTest {
    private val root = testDirectory()
    private val hero = File(root, "screenplay/hero.md").apply {
        parentFile.mkdirs()
        writeText("# The hero\n\nA knight.\n")
    }

    private fun typingIntoAPage(block: ComposeUiTest.(AppController, ShownWorkspace) -> Unit) = uiTest(width = 1400, height = 800) {
        lateinit var app: AppController
        showingWorkspace(
            directory = testDirectory(),
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = root, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    openGitRepository = { null },
                ).also { controller ->
                    app = AppController(
                        parentScope = scope,
                        workspaceOpener = WorkspaceOpener { _, _ -> controller },
                        projectCreator = ProjectCreator { request, _ -> request.directory },
                        ioDispatcher = Dispatchers.IO,
                        recentProjectsStore = RecentProjectsStore(File(testDirectory(), "recent.json")),
                    )
                }
            },
        ) { shown ->
            runOnIdle { app.openProject(root) }
            waitUntil(timeoutMillis = 5_000) { app.screen.value is AppScreen.Workspace }
            waitUntil(timeoutMillis = 5_000) { "hero" in shown.controller.commands.context.screenplay.names() }
            runOnIdle { shown.controller.selection.openPage("hero") }
            awaitText("A knight.")
            onNodeWithText("A knight.").performClick()
            waitForIdle()
            mainClock.autoAdvance = false
            onNode(hasSetTextAction() and hasText("A knight.")).performTextInput(" Jumps.")
            block(app, shown)
        }
    }

    private fun ComposeUiTest.closeAndAwait(app: AppController, text: String) {
        runOnUiThread { app.closeProject() }
        waitUntil(timeoutMillis = 5_000) { hero.readText() == text }
    }

    @Test
    fun whatWasJustTypedIsSaved() = typingIntoAPage { app, _ -> closeAndAwait(app, "# The hero\n\nA knight. Jumps.\n") }

    @Test
    fun aConflictIsSavedWithBoth() = typingIntoAPage { app, shown ->
        runOnUiThread { shown.controller.commands.dispatch(Invocation(EditPage, EditPage.Input("hero", "# The hero\n\nA squire.\n"))) }
        val deadline = System.currentTimeMillis() + 6_000
        while (onAllNodesWithText("This part was changed elsewhere while you typed").fetchSemanticsNodes().isEmpty()) {
            check(System.currentTimeMillis() < deadline) { "The change elsewhere never showed." }
            // The page is read on a real thread, while the clock may not reach the next save.
            Thread.sleep(200)
            mainClock.advanceTimeByFrame()
        }
        closeAndAwait(app, "# The hero\n\nA squire.\n\nA knight. Jumps.\n")
    }
}
