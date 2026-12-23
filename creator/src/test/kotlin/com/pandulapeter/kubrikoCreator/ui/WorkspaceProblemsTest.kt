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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.context.BreakoutFixture
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What the whole workspace does with the build problems its console shows.
 */
@OptIn(ExperimentalTestApi::class)
class WorkspaceProblemsTest {
    private val directory = testDirectory()
    private val build = FakeProjectBuild()
    private val codeLocation = GeneratedCodeLocation("src/commonMain/kotlin", "com.example.game")

    private fun showingAProblemOfTheBall(block: ComposeUiTest.(ShownWorkspace) -> Unit) = uiTest(1600, 1000) {
        showingWorkspace(
            directory = directory,
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = directory, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    build = build,
                    blockTypeRepository = FakeBlockTypeRepository(BreakoutFixture.types, codeLocation = codeLocation),
                    openGitRepository = { null },
                )
            },
        ) { workspace ->
            awaitText("Ball")
            runOnIdle { workspace.controller.playing.play() }
            waitUntil(timeoutMillis = 5_000) { build.runs.isNotEmpty() }
            build.currentRun.onEvent(GradleBuildEvent.Problem("Unresolved reference: speed", File(directory, codeLocation.directoryOf("generated") + "/Ball.kt"), line = 3, column = 5))
            awaitText(PROBLEM, substring = true)
            block(workspace)
        }
    }

    @Test
    fun theLocationOfAProblemInGeneratedCodeLeadsToItsType() = showingAProblemOfTheBall { workspace ->
        onNodeWithText(PROBLEM, substring = true).performFirstLinkClick()
        waitUntil(timeoutMillis = 5_000) { workspace.controller.selection.current.value == WorkspaceSelection.BlockType("Ball") }
    }

    @Test
    fun askingTheAssistantToFixAProblemOpensItsPanelWithTheProblemUntilTheConsoleIsCleared() = showingAProblemOfTheBall { workspace ->
        onNodeWithText(PROBLEM, substring = true).performMouseInput { rightClick() }
        onNodeWithText("Ask the assistant to fix this").performClick()
        waitForIdle()
        assertEquals(SidePanel.AI, workspace.uiState.openPanel)
        assertEquals("Unresolved reference: speed", workspace.uiState.assistantDrafts.chosenProblem?.message)
        onNodeWithContentDescription("Clear").performClick()
        waitForIdle()
        assertNull(workspace.uiState.assistantDrafts.chosenProblem)
    }

    @Test
    fun askingAboutEveryProblemOfTheBuildChoosesTheFirst() = showingAProblemOfTheBall { workspace ->
        build.currentRun.onEvent(GradleBuildEvent.Problem("Type mismatch", File(directory, codeLocation.directoryOf("generated") + "/Ball.kt"), line = 9, column = 1))
        awaitText("Ask the assistant to fix them")
        onNodeWithText("Ask the assistant to fix them").performClick()
        waitUntil(timeoutMillis = 5_000) { workspace.uiState.openPanel == SidePanel.AI }
        assertEquals("Unresolved reference: speed", workspace.uiState.assistantDrafts.chosenProblem?.message)
    }

    private companion object {
        const val PROBLEM = "generated/Ball.kt:3:5: Unresolved reference: speed"
    }
}
