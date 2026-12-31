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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.git.CommitSummary
import com.pandulapeter.kubrikoCreator.git.FileChange
import com.pandulapeter.kubrikoCreator.git.GitRepository
import com.pandulapeter.kubrikoCreator.git.RepositoryStatus
import com.pandulapeter.kubrikoCreator.git.SigningCommit
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Committing with a message written before, with a click right after typing: the button takes the focus as it is pressed, which
 * saves what is typed before the commit asks for its turn.
 */
@OptIn(ExperimentalTestApi::class)
class CommittingWhatIsTypedTest {
    private val root = testDirectory()
    private val committed = CopyOnWriteArrayList<String>()

    private fun write(path: String, text: String) = File(root, path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun committingRightAfter(file: File, type: ComposeUiTest.(ShownWorkspace) -> Unit) = uiTest(width = 1400, height = 800) {
        val before = file.readText()
        val repository = object : GitRepository {
            override fun status() = RepositoryStatus(branch = "main", changes = listOf(FileChange("notes.txt", ChangeKind.ADDED)))

            override fun commitAll(message: String): SigningCommit? {
                committed += file.readText()
                return null
            }

            override fun history(limit: Int) = emptyList<CommitSummary>()

            override fun discard(paths: Collection<String>) = Unit
        }
        showingWorkspace(
            directory = testDirectory(),
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = root, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    openGitRepository = { repository },
                )
            },
        ) { shown ->
            runOnIdle {
                shown.uiState.commitDraft.message = "Tell more."
                shown.uiState.togglePanel(SidePanel.VERSION_CONTROL)
            }
            awaitText("Commit the change")
            type(shown)
            assertEquals(before, file.readText(), "Saved before the commit, which then proves nothing.")
            onNodeWithText("Commit the change").performClick()
            waitUntil(timeoutMillis = 5_000) { committed.isNotEmpty() }
        }
    }

    @Test
    fun aCommitHoldsWhatWasJustTypedIntoAPage() {
        committingRightAfter(write("screenplay/hero.md", "# The hero\n\nA knight.\n")) { shown ->
            waitUntil(timeoutMillis = 5_000) { "hero" in shown.controller.commands.context.screenplay.names() }
            runOnIdle { shown.controller.selection.openPage("hero") }
            awaitText("A knight.")
            onNodeWithText("A knight.").performClick()
            waitForIdle()
            mainClock.autoAdvance = false
            onNode(hasSetTextAction() and hasText("A knight.")).performTextInput(" Jumps.")
        }
        assertEquals(listOf("# The hero\n\nA knight. Jumps.\n"), committed.toList())
    }

    @Test
    fun aCommitHoldsWhatWasJustTypedIntoAKotlinFile() {
        committingRightAfter(write(GAME, "class Game\n")) { shown ->
            runOnIdle { shown.controller.selection.openCode(GAME, line = 1, column = 11) }
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasSetTextAction() and hasText("class Game", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            mainClock.autoAdvance = false
            onNodeWithContentDescription(GAME).performTextInput("Loop")
        }
        assertEquals(listOf("class GameLoop\n"), committed.toList())
    }

    private companion object {
        const val GAME = "src/commonMain/kotlin/com/example/Game.kt"
    }
}
