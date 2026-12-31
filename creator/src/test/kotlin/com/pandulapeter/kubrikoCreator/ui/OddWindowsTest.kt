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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBlockNames
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.context.BreakoutFixture
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteSheetDialog
import com.pandulapeter.kubrikoCreator.ui.code.KotlinCodeDialog
import com.pandulapeter.kubrikoCreator.ui.components.ColorPickerDialog
import com.pandulapeter.kubrikoCreator.ui.scenes.SceneSettingsDialog
import com.pandulapeter.kubrikoCreator.ui.settings.CreatorSettingsDialog
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteCanvas
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditing
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditor
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditorState
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteImageAction
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteOperationDialog
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import com.pandulapeter.kubrikoCreator.workspace.StartPhase
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import com.pandulapeter.kubrikoCreator.workspace.desktopEntryPoints
import com.pandulapeter.kubrikoCreator.workspace.entryPointsOf
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the user is doing goes on, and every control stays within reach, whatever happens to the window meanwhile.
 */
@OptIn(ExperimentalTestApi::class)
class OddWindowsTest {
    private val repository = FakeBlockTypeRepository(BreakoutFixture.types)
    private val roomy = OddWindow(1600, 1000)

    /**
     * The smallest window at the default and at the largest interface size.
     */
    private val smallest = listOf(OddWindow(960, 600), OddWindow(960, 600, interfaceScale = 1.3f))

    private fun showingWorkspace(type: String, window: OddWindow, block: ComposeUiTest.() -> Unit) = uiTest(1600, 1000) {
        val directory = testDirectory()
        showingWorkspace(
            directory = directory,
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = directory, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    blockTypeRepository = repository,
                    openGitRepository = { null },
                    startWatching = { _, _ -> AutoCloseable {} },
                )
            },
        ) {
            awaitText(type)
            onNode(hasText(type) and isSelectable()).performClick()
            awaitText("Every frame")
            resize(window)
            waitForIdle()
            block()
        }
    }

    private fun ComposeUiTest.showDetails() {
        val tab = onAllNodes(hasText("Details") and isSelectable())
        if (tab.fetchSemanticsNodes().isNotEmpty()) tab.onFirst().performClick()
        waitForIdle()
    }

    private fun kotlinTypedStaysWhen(from: OddWindow, to: OddWindow) = showingWorkspace("Game", from) {
        showDetails()
        bringIntoView(hasContentDescription("Edit the Kotlin UI"))
        onNodeWithContentDescription("Edit the Kotlin UI").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and isFocused()).performTextInput(TYPED)
        waitForIdle()
        saveSnapshot("odd-window-kotlin-typed")
        resize(to)
        waitForIdle()
        saveSnapshot("odd-window-kotlin-resized")
        val saved = (repository.stored.getValue("Game") as ManagerTypeDefinition).kotlinUi
        assertEquals(1, onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().size, "What was typed is no longer shown (saved: $saved).")
    }

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowGrowsPastWhereTheDetailsUnfold() = kotlinTypedStaysWhen(from = OddWindow(960, 600), to = roomy)

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowShrinksToWhereTheDetailsFold() = kotlinTypedStaysWhen(from = roomy, to = OddWindow(960, 600))

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowIsResizedWithoutFolding() = kotlinTypedStaysWhen(from = roomy, to = OddWindow(1500, 700))

    @Test
    fun theEventsShowWhenTheColumnsFoldWhileTheBlocksAreWorkedIn() = showingWorkspace("Ball", roomy) {
        onNode(hasSetTextAction() and hasText("speed")).performClick()
        onAllNodesWithContentDescription("Drag to move").onLast().performClick()
        resize(OddWindow(960, 600))
        waitForIdle()
        onNode(hasText("Events") and isSelectable()).assertIsSelected()
    }

    @Test
    fun aColorBeingPickedStaysOpenWhenTheDetailsFold() = showingWorkspace("Ball", roomy) {
        onAllNodes(hasContentDescription("Choose a color") and hasClickAction()).onFirst().performClick()
        waitForIdle()
        onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("#123456")
        waitForIdle()
        assertEquals(1, onAllNodesWithText("#123456").fetchSemanticsNodes().size, "typed")
        resize(OddWindow(960, 600))
        waitForIdle()
        assertEquals(1, onAllNodesWithText("#123456").fetchSemanticsNodes().size, "resized")
    }

    @Test
    fun aPropertysNameBeingTypedIsKeptWhenTheDetailsFold() = showingWorkspace("Ball", roomy) {
        onNode(hasSetTextAction() and hasText("speed")).performClick()
        onNode(hasSetTextAction() and hasText("speed")).performTextReplacement("pace")
        resize(OddWindow(960, 600))
        waitForIdle()
        // Saved or not, it is still there to go on with, rather than in a tab that isn't shown.
        onNode(hasSetTextAction() and hasText("pace")).assertExists().performClick()
        onNode(hasSetTextAction() and hasText("pace")).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { "pace" in repository.stored.getValue("Ball").properties.map { it.name } }
    }

    @Test
    fun theWorkspacesControlsAreWithinReachInTheSmallestWindow() {
        val found = mutableListOf<String>()
        for (window in smallest) for (isConsoleOpen in listOf(false, true)) showingWorkspace("Ball", window) {
            if (isConsoleOpen) onNodeWithContentDescription("Show the console").performClick()
            waitForIdle()
            listOf("Events", "Details", "Blocks").forEach { title ->
                val tab = onAllNodes(hasText(title) and isSelectable())
                if (tab.fetchSemanticsNodes().isNotEmpty()) tab.onFirst().performClick()
                waitForIdle()
                saveSnapshot("odd-window-workspace-${window.interfaceScale}-$isConsoleOpen-$title")
                found += controlsOutOfReach().map { "at ${window.interfaceScale}, console open $isConsoleOpen, $title: $it" }
            }
        }
        assertEquals("", found.distinct().joinToString("\n"))
    }

    private fun outOfReachIn(height: Int = 600, content: @Composable () -> Unit): List<String> {
        val found = mutableListOf<String>()
        smallest.forEach { window ->
            uiTest(960, height) {
                showing(content = content)
                resize(window.copy(height = height))
                waitForIdle()
                saveSnapshot("odd-window-reach-${++snapshots}")
                found += controlsOutOfReach().map { "at ${window.interfaceScale}, snapshot $snapshots: $it" }
            }
        }
        return found
    }

    @Test
    fun everyDialogsControlsAreWithinReachInTheSmallestWindow() {
        val palette = List(24) { 0xFF000000 + it * 9_999 }
        val dialogs = mapOf<String, @Composable () -> Unit>(
            "color" to { ColorPickerDialog(initialColor = 0xFF123456, onColorSelected = {}, onDismiss = {}) },
            "color with a palette" to { ColorPickerDialog(initialColor = 0xFF123456, onColorSelected = {}, onDismiss = {}, palette = palette) },
            "sprite sheet" to {
                SpriteSheetDialog(
                    path = "drawable/hero.png",
                    bitmap = ImageBitmap(64, 64),
                    initialSheet = SpriteSheet(frameWidth = 16, frameHeight = 16, frameCount = 4, framesPerRow = 4, originX = 3, originY = 3),
                    onSave = {},
                    onDismiss = {},
                )
            },
            "new sprite" to { NewSpriteDialog(onCreate = { _, _, _ -> null }, onDismiss = {}) },
            "canvas size" to { SpriteOperationDialog(SpriteImageAction.RESIZE_CANVAS, frameWidth = 16, frameHeight = 16, isEveryFrame = true, onApply = {}, onDismiss = {}) },
            "Scene settings" to { SceneSettingsDialog(settings = null, music = List(20) { "files/music/$it.mp3" }, onChange = {}, onRestoreDefaults = {}, onDismiss = {}) },
            "Kotlin" to {
                val names = List(12) { KotlinBlockNames.Name("aNameOfAProperty$it", "Float") }
                KotlinCodeDialog(title = "Kotlin Block of Ball", hint = "Runs where the Block is.", code = "stop()", onCodeChange = {}, onDismiss = {}, names = names)
            },
            "Creator settings" to {
                CreatorSettingsDialog(
                    settings = CreatorSettings(),
                    homeFolder = File("/Users/me"),
                    onAiEnabledChange = {},
                    onThemeChange = {},
                    onInterfaceScaleChange = {},
                    onDefaultProjectFolderChange = {},
                    onFollowingAiChange = {},
                    onAiFollowDelayChange = {},
                    onTurnReviewShownChange = {},
                    onConversationProjectsKeptChange = {},
                    onSceneGridSizeChange = {},
                    onSnappingToGridChange = {},
                    onDismiss = {},
                )
            },
        )
        val found = dialogs.flatMap { (name, dialog) -> outOfReachIn { dialog() }.map { "$name $it" } }
        assertEquals("", found.joinToString("\n"))
    }

    @Test
    fun theToolbarsButtonsAreWithinReachWithTheLongestNames() {
        val branch = "feature/" + "a-very-long-branch-name-".repeat(8)
        val target = PlayTarget(id = "android-emulator:Tablet", kind = PlayTarget.Kind.ANDROID, name = "A very long name of an emulator someone made for a tablet")
        val modules = entryPointsOf(desktopEntryPoints(":games:the-first-of-the-games:desktop", ":games:the-second-of-the-games:desktop", ":tools:model-editor"))
        val phone = PlayTarget(id = "android-emulator:Phone", kind = PlayTarget.Kind.ANDROID, name = "Medium Phone")
        val few = entryPointsOf(desktopEntryPoints(":app:desktop", ":app:demo", ":tools:model-editor"))
        val sessions = mapOf<String, (PlayTarget) -> SessionState>(
            "idle" to { SessionState.Idle },
            "starting" to { SessionState.Starting(SessionMode.PLAY, it, StartPhase(WorkspaceStatus.ANDROID_EMULATOR_STARTING, listOf(it.name ?: "Desktop")), isFirstBuild = true) },
            "playing" to { SessionState.Running(SessionMode.PLAY, it) },
        )
        val found = sessions.flatMap { (session, sessionOn) ->
            outOfReachIn(height = 80) { Toolbar(PlayTarget.DESKTOP, null, "main", sessionOn(PlayTarget.DESKTOP)) }.map { "$session, short names $it" } +
                outOfReachIn(height = 80) { Toolbar(phone, few, "level-editor", sessionOn(phone)) }.map { "$session, ordinary names $it" } +
                outOfReachIn(height = 80) { Toolbar(target, modules, branch, sessionOn(target)) }.map { "$session, long names $it" }
        }
        assertEquals("", found.joinToString("\n"))
    }

    @Composable
    private fun Toolbar(target: PlayTarget, entryPoints: EntryPoints?, branch: String, sessionState: SessionState) = WorkspaceToolbar(
        sessionState = sessionState,
        isBuilding = false,
        history = MutableStateFlow(CommandHistory()),
        onUndo = {},
        onRedo = {},
        gitState = MutableStateFlow(GitState.Ready(branch = branch, changes = emptyList(), history = emptyList())),
        isAiConnected = false,
        openPanel = null,
        onPanelToggled = {},
        playTargets = PlayTargets(listOf(target), target),
        onPlayTargetsOpened = {},
        onPlayTargetChosen = {},
        entryPoints = entryPoints,
        onEntryPointChosen = {},
        runningTools = emptyList(),
        onRunTool = {},
        onStopTool = {},
        onPlay = {},
        onStop = {},
        onOpenProjectSettings = {},
        onOpenTargets = {},
        onSetUpMoreDevices = {},
        statesSetting = StatesSetting(),
        onOpenSettings = {},
    )

    @Test
    fun theSpriteEditorsControlsAreWithinReachInTheSmallestWindow() {
        val file = File(testDirectory(), "hero.png").apply { writeBytes(PixelImage(16, 4).toPng()) }
        val sheet = SpriteSheet(frameWidth = 4, frameHeight = 4, frameCount = 4, framesPerRow = 4)
        val found = mutableListOf<String>()
        // The toolbar and the title bar are above the editor, and then the console, at its default height, under it as well.
        for ((room, height) in mapOf("alone" to 520, "above the console" to 350)) {
            smallest.forEach { window ->
                uiTest(960, 600) {
                    val state = SpriteEditorState()
                    showing { SpriteEditor(path = "drawable/hero.png", file = file, sheet = sheet, revision = 0, state = state, editing = SpriteEditing(), modifier = Modifier.fillMaxSize()) }
                    waitUntil(timeoutMillis = 5_000) { state.draft != null }
                    resize(OddWindow(720, height, window.interfaceScale))
                    waitForIdle()
                    saveSnapshot("odd-window-sprite-$height-${window.interfaceScale}")
                    found += controlsOutOfReach().map { "$room at ${window.interfaceScale}: $it" }
                }
            }
        }
        assertEquals("", found.joinToString("\n"))
    }

    @Test
    fun aStrokeDrawsOnlyWhereThePointerWentWhenTheCanvasIsResizedMeanwhile() = uiTest(400, 400) {
        val drawn = mutableListOf<List<Pixel>>()
        val state = SpriteEditorState().apply { primaryColor = 0xFF0000FF.toInt() }
        showing { SpriteCanvas(frame = PixelImage(16, 16), state = state, onDraw = { drawn += it }, modifier = Modifier.testTag("canvas").fillMaxSize()) }
        onNodeWithTag("canvas").performMouseInput {
            moveTo(center + Offset(4f, 4f))
            press()
        }
        // As the console opening under the canvas does, or a notice above it.
        resize(OddWindow(400, 300))
        waitForIdle()
        onNodeWithTag("canvas").performMouseInput { release() }
        waitForIdle()
        assertEquals(1, drawn.single().size, "The pointer never moved, yet these were drawn: $drawn")
    }

    @Test
    fun aStrokeGoesOnWhereThePointerIsWhenANoticePushesTheCanvasDown() = uiTest(400, 400) {
        var isNoticeShown by mutableStateOf(false)
        val drawn = mutableListOf<List<Pixel>>()
        val state = SpriteEditorState().apply { primaryColor = 0xFF0000FF.toInt() }
        showing {
            Column {
                if (isNoticeShown) Spacer(Modifier.height(60.dp))
                SpriteCanvas(frame = PixelImage(16, 16), state = state, onDraw = { drawn += it }, modifier = Modifier.weight(1f).fillMaxWidth())
            }
        }
        val window = onAllNodes(isRoot()).onFirst()
        window.performMouseInput {
            moveTo(center + Offset(4f, 4f))
            press()
        }
        isNoticeShown = true
        waitForIdle()
        window.performMouseInput {
            moveBy(Offset(0f, 1f))
            release()
        }
        waitForIdle()
        assertEquals(1, drawn.single().size, "The pointer stayed on one pixel, yet these were drawn: $drawn")
    }

    @Test
    fun theFrameIsMovedAsFarAsThePointerAndNoFurtherWhenTheCanvasMovesMeanwhile() = uiTest(400, 400) {
        var isNoticeShown by mutableStateOf(false)
        val state = SpriteEditorState()
        showing {
            Column {
                if (isNoticeShown) Spacer(Modifier.height(60.dp))
                SpriteCanvas(frame = PixelImage(16, 16), state = state, onDraw = {}, modifier = Modifier.weight(1f).fillMaxWidth())
            }
        }
        val window = onAllNodes(isRoot()).onFirst()
        window.performMouseInput {
            moveTo(center)
            press(MouseButton.Tertiary)
            moveBy(Offset(4f, 2f))
        }
        isNoticeShown = true
        waitForIdle()
        window.performMouseInput { moveBy(Offset(11f, 8f)) }
        resize(OddWindow(400, 300))
        waitForIdle()
        window.performMouseInput {
            moveBy(Offset(5f, 0f))
            release(MouseButton.Tertiary)
        }
        waitForIdle()
        assertEquals(Offset(20f, 10f), state.pan)
    }

    private companion object {
        const val TYPED = "Text(typedByTheUser)"
        var snapshots = 0
    }
}
