/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.ShownWorkspace
import com.pandulapeter.kubrikoCreator.ui.showingWorkspace
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The sprite editor in the whole workspace, on a project whose resource scans a test can hold back, as the file of the
 * sprite shown is renamed or deleted.
 */
@OptIn(ExperimentalTestApi::class)
class OpenSpriteFollowingTest {
    private val red = 0xFFFF0000.toInt()
    private val root = testDirectory()
    private val drawable = File(root, "src/commonMain/composeResources/drawable").apply { mkdirs() }

    /**
     * What the scans that start wait for, if they are held back.
     */
    @Volatile
    private var heldScans: CountDownLatch? = null

    private fun showingTheBall(block: ComposeUiTest.(ShownWorkspace) -> Unit) = uiTest(width = 1400, height = 800) {
        File(drawable, "ball.png").writeBytes(PixelImage(4, 4).toPng())
        File(drawable, "wall.png").writeBytes(PixelImage(4, 4).toPng())
        showingWorkspace(
            directory = testDirectory(),
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = root, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    blockTypeRepository = FakeBlockTypeRepository(),
                    openGitRepository = { null },
                    scanResources = { directory, snapshot ->
                        heldScans?.await(10, TimeUnit.SECONDS)
                        ResourceScanner.scan(directory, snapshot = snapshot)
                    },
                )
            },
        ) { shown ->
            try {
                waitUntil(timeoutMillis = 5_000) { shown.knows("ball.png") }
                runOnIdle { shown.controller.selection.openSprite(BALL) }
                waitUntil(timeoutMillis = 5_000) { shown.uiState.spriteEditor.draft != null }
                waitForIdle()
                block(shown)
            } finally {
                heldScans?.countDown()
            }
        }
    }

    private fun ShownWorkspace.knows(name: String) = controller.resources.value[ResourceGroup.SPRITES].orEmpty().any { it.file.name == name }

    private val ShownWorkspace.selection get() = controller.selection.current.value

    private fun ShownWorkspace.dropped() = controller.console.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.text == WorkspaceStatus.SPRITE_CHANGES_DROPPED }

    /**
     * Waits for [condition], failing as soon as a frame shows that the sprite can't be read.
     */
    private fun ComposeUiTest.awaitWithoutANotice(condition: () -> Boolean) = waitUntil(timeoutMillis = 5_000) {
        assertEquals(0, onAllNodesWithText("can't be read", substring = true).fetchSemanticsNodes().size, "The sprite is there, under another name.")
        condition()
    }

    private fun holdScans() {
        heldScans = CountDownLatch(1)
    }

    private fun releaseScans() {
        heldScans!!.countDown()
        heldScans = null
    }

    @Test
    fun aRenamedSpriteStaysShownUnderItsNewNameWithItsViewAndUnsavedChanges() = showingTheBall { shown ->
        val state = shown.uiState.spriteEditor
        val identity = state.identity
        runOnIdle {
            state.draw(0, listOf(Pixel(1, 2, red)))
            state.zoomOut()
        }
        val zoom = state.zoom
        waitForIdle()
        holdScans()
        runOnIdle { shown.controller.commands.dispatch(Invocation(RenameResource, RenameResource.Input(BALL, ORB))) }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.Sprite(ORB) }
        awaitWithoutANotice { onAllNodesWithText("orb.png").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(!shown.knows("orb.png"), "followed before the scan knows the new name")
        releaseScans()
        awaitWithoutANotice { shown.knows("orb.png") }
        waitForIdle()
        saveSnapshot("sprite-editor-renamed")
        onNode(hasText("orb.png") and isSelected()).assertExists()
        assertSame(identity, state.identity)
        assertEquals(zoom, state.zoom)
        assertEquals(red, state.draft!!.current.frames.single()[1, 2])
        assertNull(state.outsideChange, "the file moved as it was")
        assertEquals(emptyList(), shown.dropped())
        onNodeWithText("Save").performClick()
        awaitWithoutANotice { PixelImage.of(File(drawable, "orb.png").readBytes())?.get(1, 2) == red }
        waitUntil(timeoutMillis = 5_000) { !state.hasChanges }
    }

    @Test
    fun aSpriteJustMadeShowsProgressUntilTheScanFoundIt() = showingTheBall { shown ->
        val state = shown.uiState.spriteEditor
        val scope = CoroutineScope(Dispatchers.Main)
        holdScans()
        runOnIdle {
            assertNull(shown.controller.commands.makeSprite(Invocation(CreateSprite, CreateSprite.Input(ORB, 6, 5)), ORB, shown.controller.selection, state, scope))
        }
        awaitWithoutANotice { File(drawable, "orb.png").isFile }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.Sprite(ORB) }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        awaitWithoutANotice { !shown.knows("orb.png") && state.isAwaited(ORB) }
        releaseScans()
        awaitWithoutANotice { state.draft?.current?.frames?.single()?.width == 6 && !state.isAwaited(ORB) }
    }

    @Test
    fun aSpriteIsNoLongerAwaitedOnceWhatMadeItIsGone() = showingTheBall { shown ->
        val state = shown.uiState.spriteEditor
        val gone = CoroutineScope(Dispatchers.Main).apply { cancel() }
        runOnIdle { shown.controller.commands.makeSprite(Invocation(CreateSprite, CreateSprite.Input(ORB, 6, 5)), ORB, shown.controller.selection, state, gone) }
        waitUntil(timeoutMillis = 5_000) { shown.knows("orb.png") }
        waitUntil(timeoutMillis = 5_000) { !state.isAwaited(ORB) }
    }

    @Test
    fun aSpriteThatCouldntBeMadeIsNoLongerAwaited() = showingTheBall { shown ->
        val state = shown.uiState.spriteEditor
        val taken = CreateSprite.Input("drawable/wall.png", 4, 4)
        runOnIdle { assertNotNull(shown.controller.commands.makeSprite(Invocation(CreateSprite, taken), taken.path, shown.controller.selection, state, CoroutineScope(Dispatchers.Main))) }
        assertFalse(state.isAwaited(taken.path))
        assertEquals(WorkspaceSelection.Sprite(BALL), shown.selection)
    }

    @Test
    fun undoingARenameIsFollowedBack() = showingTheBall { shown ->
        runOnIdle { shown.controller.commands.dispatch(Invocation(RenameResource, RenameResource.Input(BALL, ORB))) }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.Sprite(ORB) && shown.knows("orb.png") }
        runOnIdle { shown.controller.commands.undo() }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.Sprite(BALL) && shown.knows("ball.png") }
    }

    @Test
    fun aRenameChangingOnlyTheCaseKeepsTheFramesOfASheet() {
        File(drawable, "strip.png").writeBytes(PixelImage(8, 4).toPng())
        showingTheBall { shown ->
            val state = shown.uiState.spriteEditor
            runOnIdle { shown.controller.selection.openSprite("drawable/strip.png") }
            runOnIdle { shown.controller.commands.dispatch(Invocation(SetSpriteSheet, SetSpriteSheet.Input("drawable/strip.png", SpriteSheet(frameWidth = 4, frameHeight = 4, frameCount = 2, framesPerRow = 2)))) }
            waitUntil(timeoutMillis = 5_000) { state.draft?.current?.frames?.size == 2 }
            runOnIdle { state.draw(1, listOf(Pixel(0, 0, red))) }
            runOnIdle { shown.controller.commands.dispatch(Invocation(RenameResource, RenameResource.Input("drawable/strip.png", "drawable/Strip.png"))) }
            awaitWithoutANotice { shown.selection == WorkspaceSelection.Sprite("drawable/Strip.png") && shown.knows("Strip.png") }
            waitForIdle()
            assertEquals(red, state.draft!!.current.frames[1][0, 0])
        }
    }

    @Test
    fun aDeletedSpriteIsClosedWithoutAWord() = showingTheBall { shown ->
        runOnIdle { shown.controller.commands.dispatch(Invocation(DeleteResource, DeleteResource.Input(BALL))) }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.None }
        assertEquals(emptyList(), shown.dropped())
        runOnIdle { shown.controller.selection.openSprite("drawable/wall.png") }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("wall.png").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aDeletedSpriteWithUnsavedChangesIsClosedWithoutAskingAndTheConsoleSaysTheyAreGone() = showingTheBall { shown ->
        val state = shown.uiState.spriteEditor
        runOnIdle { state.draw(0, listOf(Pixel(1, 2, red))) }
        waitForIdle()
        assertTrue(shown.controller.selection.isLeaveGuarded)
        runOnIdle { shown.controller.commands.dispatch(Invocation(DeleteResource, DeleteResource.Input(BALL))) }
        awaitWithoutANotice { shown.selection == WorkspaceSelection.None }
        waitForIdle()
        onNodeWithText("Save the changes to ball.png?").assertDoesNotExist()
        assertEquals(listOf(listOf("ball.png")), shown.dropped().map { it.arguments })
        assertTrue(!state.hasChanges && !shown.controller.selection.isLeaveGuarded)
    }

    @Test
    fun theFramesReadStayWhileTheFileIsNotThereUntilItIsFoundAgain() = uiTest {
        val ball = File(drawable, "ball.png").apply { writeBytes(PixelImage(4, 4).toPng()) }
        val orb = File(drawable, "orb.png")
        var file by mutableStateOf<File?>(ball)
        var revision by mutableStateOf(0)
        val reads = ArrayList<SpriteFramesRead>()
        showing {
            val read = rememberSpriteFrames(file, sheet = null, revision)
            SideEffect { if (reads.lastOrNull() != read) reads += read }
        }
        waitUntil(timeoutMillis = 5_000) { reads.last() is SpriteFramesRead.Read }
        ball.renameTo(orb)
        for (next in listOf<File?>(ball, null, ball)) {
            runOnIdle {
                file = next
                revision++
            }
            waitForIdle()
        }
        orb.writeBytes(PixelImage(2, 2).toPng())
        runOnIdle { file = orb }
        waitUntil(timeoutMillis = 5_000) { (reads.last() as? SpriteFramesRead.Read)?.frames?.frames?.single()?.width == 2 }
        assertEquals(listOf(4, 2), reads.filterIsInstance<SpriteFramesRead.Read>().map { it.frames.frames.single().width })
        assertEquals(0, reads.count { it == SpriteFramesRead.Unreadable })
        orb.writeText("no image")
        runOnIdle { revision++ }
        waitUntil(timeoutMillis = 5_000) { reads.last() == SpriteFramesRead.Unreadable }
    }

    @Test
    fun theEditorStartsOverForAnotherSpriteOnly() {
        val state = SpriteEditorState()
        state.showSprite(BALL)
        val identity = state.identity
        state.followSprite("drawable/wall.png", "drawable/brick.png")
        state.followSprite(BALL, ORB)
        state.showSprite(ORB)
        assertSame(identity, state.identity)
        state.showSprite(BALL)
        assertNotSame(identity, state.identity)
    }

    @Test
    fun whatBecameOfAFileIsReadFromTheDiskBeforeTheMoves() {
        val moved = MovedFiles()
        val ball = File(drawable, "ball.png")
        val orb = File(drawable, "orb.png")
        assertEquals(SpriteWhereabouts.Missing, whereaboutsOf(ball, root, moved))
        moved.record("src/commonMain/composeResources/drawable/ball.png", "src/commonMain/composeResources/drawable/orb.png")
        assertEquals(SpriteWhereabouts.Missing, whereaboutsOf(ball, root, moved), "what it was moved to is gone too")
        orb.writeBytes(PixelImage(1, 1).toPng())
        assertEquals(SpriteWhereabouts.Moved(ORB, orb), whereaboutsOf(ball, root, moved))
        ball.writeBytes(PixelImage(1, 1).toPng())
        assertEquals(SpriteWhereabouts.There, whereaboutsOf(ball, root, moved), "another file is there now")
        val unplugged = File(root, "unplugged")
        assertEquals(SpriteWhereabouts.There, whereaboutsOf(File(unplugged, "drawable/ball.png"), unplugged, moved), "the whole project may come back")
    }

    private companion object {
        const val BALL = "drawable/ball.png"
        const val ORB = "drawable/orb.png"
    }
}
