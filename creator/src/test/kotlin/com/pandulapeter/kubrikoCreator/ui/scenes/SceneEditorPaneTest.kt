/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.ActorsBroughtBack
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActorOrder
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActors
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneValues
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.project.AspectRatio
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.HealthHints
import com.pandulapeter.kubrikoCreator.ui.LocalGameSettings
import com.pandulapeter.kubrikoCreator.ui.LocalHealthHints
import com.pandulapeter.kubrikoCreator.ui.LocalOpenEdits
import com.pandulapeter.kubrikoCreator.ui.SidebarDragState
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.healthHintsOf
import com.pandulapeter.kubrikoCreator.ui.otherModifierKey
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorTheme
import com.pandulapeter.kubrikoCreator.ui.theme.ProvideInterfaceScale
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.window.LocalTrackpadPinches
import com.pandulapeter.kubrikoCreator.workspace.OpenEdits
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SceneEditorPaneTest {
    private val ball = SceneActorEntry("Ball", SceneDocument.blockBuiltState(1f, 2f, 3f, 4f), "ball")
    private val ballBack = ActorsBroughtBack("level", listOf(ball))

    @Test
    fun undoingAnActorsRemovalSelectsItAgain() = uiTest(width = 900, height = 600) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        val commands = mutableListOf<Invocation<*>>()
        showPane(broughtBack, onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        broughtBack.tryEmit(ballBack.copy(scene = "other"))
        waitForIdle()
        onNodeWithText(INSPECTOR_HINT).assertExists()
        broughtBack.tryEmit(ballBack)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription(REMOVE).performClick()
        assertEquals(listOf<Invocation<*>>(Invocation(RemoveActor, RemoveActor.Input("level", "ball"))), commands)
        onNodeWithText(INSPECTOR_HINT).assertExists()
        broughtBack.tryEmit(ballBack)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(INSPECTOR_HINT).assertDoesNotExist()
        saveSnapshot("scene-editor-removal-undone")
    }

    @Test
    fun theActorsTheAiChangedLightUp() = uiTest(width = 900, height = 600) {
        var highlight by mutableStateOf<SceneHighlight?>(null)
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), highlight = { highlight })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        mainClock.autoAdvance = false
        val before = ballColor()
        highlight = SceneHighlight(key = 1, actorIds = setOf("ball"))
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        saveSnapshot("scene-editor-ai-highlight")
        assertNotEquals(before, ballColor())
        highlight = null
        mainClock.advanceTimeByFrame()
        assertNotEquals(before, ballColor(), "The flash ended at once rather than fading out.")
        mainClock.advanceTimeBy(3_000)
        assertEquals(before, ballColor())
    }

    @Test
    fun actorsThatLitUpBeforeTheSceneWasOpenedAgainDontLightUpAnew() = uiTest(width = 900, height = 600) {
        var highlight by mutableStateOf<SceneHighlight?>(null)
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), highlight = { highlight })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        mainClock.autoAdvance = false
        val before = ballColor()
        highlight = SceneHighlight(key = 1, actorIds = setOf("ball"), startedAt = System.currentTimeMillis() - 10_000)
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertEquals(before, ballColor())
    }

    private val bigBall = ball.copy(state = SceneDocument.blockBuiltState(0f, 0f, 160f, 100f))
    private val blue = ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 120f, height = 80f)

    /**
     * The color at the middle of the Ball, which the Scene's camera centers.
     */
    private fun ComposeUiTest.ballColor(offset: Int = 0) = onRoot().captureToImage().toPixelMap().let { pixels -> pixels[BALL_X + offset, BALL_Y + offset] }

    @Test
    fun theSelectedActorsHandlesResizeAndRotateIt() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-handles")
        onNodeWithText("100%").assertExists()
        onRoot().performMouseInput { dragBy(Offset(BALL_X + 80f, BALL_Y.toFloat()), Offset(40f, 0f)) }
        waitForIdle()
        val resize = (commands.single().input as SetActorsValues.Input).actors.single()
        assertEquals(200f, resize.width!!, absoluteTolerance = 1f)
        assertEquals(100f, resize.height!!, absoluteTolerance = 0.01f)
        assertEquals(20f, resize.x!!, absoluteTolerance = 1f)
        commands.clear()
        // The commands aren't applied, so the Ball stays as the drag left it: 40 pixels wider, its middle 20 to the right.
        onRoot().performMouseInput { dragBy(Offset(BALL_X + 20f, BALL_Y - 50f - 24f), Offset(74f, 74f)) }
        waitForIdle()
        assertEquals(90, (commands.single().input as SetActorsValues.Input).actors.single().rotation?.let(Math::round))
    }

    @Test
    fun movingSnapsToTheGridWhileSnappingIsOnAndAltTurnsItOff() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), onCommand = { commands += it }, grid = SceneGrid(16f, isSnappingByDefault = true))
        waitUntil(timeoutMillis = 5_000) { ballColor(offset = 5) == Color(blue.color) }
        saveSnapshot("scene-editor-grid")
        onRoot().performMouseInput { dragBy(Offset(BALL_X.toFloat(), BALL_Y.toFloat()), Offset(37f, 5f)) }
        waitForIdle()
        assertEquals(listOf<Invocation<*>>(Invocation(MoveActor, MoveActor.Input("level", "ball", 32f, 0f))), commands)
        commands.clear()
        onRoot().performKeyInput { keyDown(Key.AltLeft) }
        onRoot().performMouseInput { dragBy(Offset(BALL_X + 32f, BALL_Y.toFloat()), Offset(21f, 19f)) }
        onRoot().performKeyInput { keyUp(Key.AltLeft) }
        waitForIdle()
        assertEquals(listOf<Invocation<*>>(Invocation(MoveActor, MoveActor.Input("level", "ball", 53f, 19f))), commands)
    }

    @Test
    fun severalSelectedActorsAreMovedNudgedDuplicatedAndRemovedTogether() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        val wall = ball.copy(id = "wall", state = SceneDocument.blockBuiltState(200f, 0f, 60f, 60f))
        var actors by mutableStateOf(listOf(bigBall, wall))
        showPane(MutableSharedFlow(), actors = { actors }, previews = mapOf("Ball" to blue), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        onRoot().performKeyInput { keyDown(Key.ShiftLeft) }
        onRoot().performMouseInput { click(Offset(BALL_X + 200f, BALL_Y.toFloat())) }
        onRoot().performKeyInput { keyUp(Key.ShiftLeft) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-several-selected")
        onRoot().performMouseInput { dragBy(Offset(BALL_X.toFloat(), BALL_Y.toFloat()), Offset(30f, 20f)) }
        waitForIdle()
        assertEquals(listOf(30f to 20f, 230f to 20f), (commands.single().input as SetActorsValues.Input).actors.map { it.x!! to it.y!! })
        actors = listOf(bigBall.copy(state = SceneDocument.blockBuiltState(30f, 20f, 160f, 100f)), wall.copy(state = SceneDocument.blockBuiltState(230f, 20f, 60f, 60f)))
        waitForIdle()
        commands.clear()
        onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        assertEquals(emptyList(), commands, "A held arrow key reported its move before it was let go.")
        onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        assertEquals(listOf(31f, 231f), (commands.single().input as SetActorsValues.Input).actors.map { it.x!! })
        commands.clear()
        onRoot().performKeyInput { withKeyDown(otherModifierKey) { pressKey(Key.D) } }
        assertEquals(emptyList(), commands, "The key that isn't the system's shortcut key duplicated the Actors.")
        onRoot().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.D) } }
        val copies = (commands.single().input as RestoreActors.Input).actors
        assertEquals(listOf(2, 3), copies.map { it.actorIndex })
        actors = actors + copies.map { SceneActorEntry(it.typeId, it.state, it.actorId!!) }
        waitForIdle()
        commands.clear()
        onRoot().performKeyInput { pressKey(Key.Delete) }
        assertEquals(copies.map { it.actorId }, (commands.single().input as RemoveActors.Input).actorIds)
    }

    @Test
    fun aHeldArrowKeysMoveIsReportedBeforeAnotherKeyActsAndFollowsTheSceneLoadedAgain() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        var actors by mutableStateOf(listOf(bigBall))
        showPane(MutableSharedFlow(), actors = { actors }, previews = mapOf("Ball" to blue), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        actors = listOf(ball.copy(state = SceneDocument.blockBuiltState(50f, 7f, 160f, 100f)))
        waitForIdle()
        onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        assertEquals(listOf<Invocation<*>>(Invocation(MoveActor, MoveActor.Input("level", "ball", 51f, 7f))), commands)
        commands.clear()
        onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        onRoot().performKeyInput { pressKey(Key.Delete) }
        onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        assertEquals(listOf(MoveActor, RemoveActor), commands.map { it.command })
    }

    @Test
    fun aHeldArrowKeysMoveIsReportedWhenTheProjectCloses() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        val openEdits = OpenEdits()
        showing {
            CompositionLocalProvider(LocalOpenEdits provides openEdits) {
                ShownPane(MutableSharedFlow(), PlainEntryPoint, { listOf(bigBall) }, { commands += it }, mapOf("Ball" to blue), null, emptyList(), emptyList(), "level", false, false, {})
            }
        }
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        assertEquals(emptyList(), commands)
        runOnIdle(openEdits::commitAll)
        assertEquals(listOf<Any>(MoveActor), commands.map { it.command })
    }

    @Test
    fun selectedActorsTheSceneNoLongerHasAreLeftOutOfTheInspectorAndTheRemoval() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        val wall = ball.copy(id = "wall", state = SceneDocument.blockBuiltState(200f, 0f, 60f, 60f))
        var actors by mutableStateOf(listOf(bigBall, wall))
        showPane(MutableSharedFlow(), actors = { actors }, previews = mapOf("Ball" to blue), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        onRoot().performKeyInput { keyDown(Key.ShiftLeft) }
        onRoot().performMouseInput { click(Offset(BALL_X + 200f, BALL_Y.toFloat())) }
        onRoot().performKeyInput { keyUp(Key.ShiftLeft) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isNotEmpty() }
        actors = listOf(wall)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isEmpty() }
        onNodeWithContentDescription(REMOVE).assertExists()
        onRoot().performKeyInput { pressKey(Key.Delete) }
        assertEquals(listOf<Invocation<*>>(Invocation(RemoveActor, RemoveActor.Input("level", "wall"))), commands)
    }

    @Test
    fun draggingWithShiftSelectsTheActorsItsBoxTouchesWhereverItStarts() = uiTest(width = 900, height = 600) {
        val wall = ball.copy(id = "wall", state = SceneDocument.blockBuiltState(200f, 0f, 60f, 60f))
        showPane(MutableSharedFlow(), actors = { listOf(bigBall, wall) }, previews = mapOf("Ball" to blue))
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performKeyInput { keyDown(Key.ShiftLeft) }
        onRoot().performMouseInput { dragBy(Offset(BALL_X - 120f, BALL_Y - 80f), Offset(360f, 100f)) }
        onRoot().performKeyInput { keyUp(Key.ShiftLeft) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isNotEmpty() }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        onRoot().performKeyInput { keyDown(Key.ShiftLeft) }
        onRoot().performMouseInput { dragBy(Offset(BALL_X.toFloat(), BALL_Y.toFloat()), Offset(230f, 10f)) }
        onRoot().performKeyInput { keyUp(Key.ShiftLeft) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun panningFromEmptySpaceKeepsTheSelectionAndAClickThereClearsIt() = uiTest(width = 900, height = 600) {
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue))
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onRoot().performMouseInput { dragBy(Offset(BALL_X - 120f, BALL_Y - 80f), Offset(60f, 40f)) }
        waitForIdle()
        onNodeWithContentDescription(REMOVE).assertExists()
        onRoot().performMouseInput { click(Offset(BALL_X - 120f, BALL_Y - 80f)) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun theSceneIsTitledByItsNameWhichAClickRenames() = uiTest(width = 900, height = 400) {
        val names = mutableListOf<String>()
        showPane(MutableSharedFlow(), sceneName = { "castle/level" }, onRename = { name -> names.add(name).let { if (name == "taken") Rejection(CommandProblem.SCENE_NAME_TAKEN) else null } })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(CLOSE)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("castle/level").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and hasText("level")).performTextReplacement("taken")
        onNode(hasSetTextAction() and hasText("taken")).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNode(hasSetTextAction() and hasText("taken")).performTextReplacement("cellar")
        saveSnapshot("scene-editor-header-renaming")
        onNode(hasSetTextAction() and hasText("cellar")).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("taken", "cellar"), names)
        onNodeWithText("castle/level").assertExists()
    }

    @Test
    fun aLongSceneNameAndTheOutdatedNoteAreCutShortBeforeTheHeadersButtons() = uiTest(width = 700, height = 400) {
        showPane(MutableSharedFlow(), sceneName = { "the_very_long_name_of_a_level_somewhere_deep_in_the_castle" }, isOutdated = { true })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(CLOSE)).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-header-cut-short")
        val close = onNodeWithContentDescription(CLOSE).fetchSemanticsNode().boundsInRoot
        assertTrue(close.width > 0f && close.right <= onRoot().fetchSemanticsNode().boundsInRoot.right, "the Close button is pushed out of the header")
        onNodeWithContentDescription("The project doesn't build, so this Scene shows it as it last built.").assertExists()
        onNodeWithText("Reload").assertExists()
    }

    @Test
    fun aSceneWaitingForTheUserToAllowChangedCodeSaysSoWithoutSayingWhoChangedItAndOffersReload() = uiTest(width = 900, height = 400) {
        showPane(MutableSharedFlow(), isOutdated = { true }, isWaitingForApproval = true)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(CLOSE)).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-header-waiting")
        onNodeWithText("The project's code changed since you last ran it", substring = true).assertExists()
        onNodeWithText("assistant", substring = true).assertDoesNotExist()
        onNodeWithText("Reload").assertExists()
    }

    @Test
    fun sceneSettingsAndDeletingTheSceneAreInTheHeadersMoreOptions() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        showPane(MutableSharedFlow(), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(MORE_OPTIONS)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Delete Scene").assertDoesNotExist()
        onNodeWithContentDescription(MORE_OPTIONS).performClick()
        saveSnapshot("scene-editor-more-options")
        onNodeWithText("Delete Scene").performClick()
        assertEquals(listOf<Invocation<*>>(Invocation(DeleteScene, DeleteScene.Input("level"))), commands)
        onNodeWithContentDescription(MORE_OPTIONS).performClick()
        onNode(hasText("Scene settings") and hasAnyAncestor(isPopup())).performClick()
        waitForIdle()
        onNodeWithText("Bounds").assertExists()
    }

    @Test
    fun anOutdatedScenesHeaderOffersReloadOnceAndItsMenuAlways() = uiTest(width = 900, height = 600) {
        var reloads = 0
        var isOutdated by mutableStateOf(true)
        showPane(MutableSharedFlow(), isOutdated = { isOutdated }, onReload = { reloads++ })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(MORE_OPTIONS)).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasText("Reload") or hasContentDescription("Reload")).assertCountEquals(1)
        onNodeWithText("Reload").performClick()
        isOutdated = false
        waitForIdle()
        onAllNodes(hasText("Reload") or hasContentDescription("Reload")).assertCountEquals(0)
        onNodeWithContentDescription(MORE_OPTIONS).performClick()
        onNodeWithText("Reload").performClick()
        assertEquals(2, reloads)
    }

    @Test
    fun aRightClickOnAnActorSelectsItAndOffersWhatCanBeDoneWithIt() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        val wall = ball.copy(id = "wall", state = SceneDocument.blockBuiltState(200f, 0f, 60f, 60f))
        showPane(MutableSharedFlow(), actors = { listOf(bigBall, wall) }, previews = mapOf("Ball" to blue), onCommand = { commands += it })
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { rightClick(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitForIdle()
        onNodeWithContentDescription(REMOVE).assertExists()
        saveSnapshot("scene-editor-actor-menu")
        onNodeWithText("Add last, in front of", substring = true).performClick()
        assertEquals(listOf<Invocation<*>>(Invocation(MoveActorOrder, MoveActorOrder.Input("level", "ball", 1))), commands)
        onRoot().performMouseInput { rightClick(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitForIdle()
        onNodeWithText("Select every Ball").performClick()
        waitForIdle()
        onNodeWithText("2 Actors").assertExists()
        commands.clear()
        onRoot().performMouseInput { rightClick(Offset(BALL_X + 200f, BALL_Y.toFloat())) }
        waitForIdle()
        onNodeWithText("Remove them from the Scene").performClick()
        assertEquals(listOf<Invocation<*>>(Invocation(RemoveActors, RemoveActors.Input("level", listOf("ball", "wall")))), commands)
    }

    @Test
    fun aRightClickOnEmptySpaceOffersToPlaceAnActorThere() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), onCommand = { commands += it }, actorTypes = listOf(ActorTypeDefinition("Ball"), ActorTypeDefinition("Wall")), grid = SceneGrid(16f, isSnappingByDefault = true))
        waitUntil(timeoutMillis = 5_000) { ballColor(offset = 5) == Color(blue.color) }
        onRoot().performMouseInput { rightClick(Offset(BALL_X - 150f, BALL_Y + 100f)) }
        waitForIdle()
        onNodeWithText("Add an Actor here").performClick()
        waitForIdle()
        saveSnapshot("scene-editor-space-menu")
        onNodeWithText("Wall").performClick()
        val placed = commands.single().input as PlaceActor.Input
        assertEquals(Triple("Wall", -144f, 96f), Triple(placed.actorType, placed.x, placed.y))
    }

    @Test
    fun pinchingATrackpadOverTheSceneZoomsIt() = uiTest(width = 900, height = 600) {
        val pinches = MutableSharedFlow<Double>(extraBufferCapacity = 4)
        showPane(MutableSharedFlow(), actors = { listOf(bigBall) }, previews = mapOf("Ball" to blue), pinches = pinches)
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { moveTo(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        waitForIdle()
        pinches.tryEmit(0.5)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("150%")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun typingAWidthForActorsOfDifferentOnesSetsItForAllInOneStep() = uiTest(width = 900, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        val wall = ball.copy(id = "wall", state = SceneDocument.blockBuiltState(200f, 0f, 60f, 60f))
        showPane(MutableSharedFlow(), actors = { listOf(bigBall, wall) }, previews = mapOf("Ball" to blue), onCommand = { commands += it }, actorTypes = listOf(ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Text("maker")))))
        waitUntil(timeoutMillis = 5_000) { ballColor() == Color(blue.color) }
        onRoot().performMouseInput { click(Offset(BALL_X.toFloat(), BALL_Y.toFloat())) }
        onRoot().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.A) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("2 Actors")).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-shared-values")
        onNodeWithText("maker", substring = true).assertExists()
        onNode(hasSetTextAction() and hasText("Width", substring = true)).performTextReplacement("45")
        waitForIdle()
        val expected = SetActorsValues.Input("level", listOf(ActorValueChanges("ball", width = 45f), ActorValueChanges("wall", width = 45f)), isTyped = true)
        assertEquals(listOf<Invocation<*>>(Invocation(SetActorsValues, expected)), commands)
    }

    private fun MouseInjectionScope.dragBy(start: Offset, by: Offset) {
        moveTo(start)
        press()
        repeat(DRAG_STEPS) { step -> moveTo(start + by * ((step + 1f) / DRAG_STEPS)) }
        release()
    }

    @Test
    fun whatAboutTheSceneIsWorthALookShowsUnderItsHeader() = uiTest(width = 900, height = 600) {
        val unreached = HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("level"), "main")
        showPane(emptyFlow(), hints = healthHintsOf(listOf(unreached, HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus"), "main")), emptyList()))
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("level: nothing goes to it, and the game starts with main.").assertExists()
        onNodeWithText("bonus", substring = true).assertDoesNotExist()
        saveSnapshot("scene-editor-health-hints")
    }

    @Test
    fun everyActorBroughtBackIntoThisSceneIsSelected() {
        assertEquals(listOf("ball"), restoredSelectionOf(ballBack, "level"))
        assertEquals(emptyList(), restoredSelectionOf(ballBack, "other"))
        assertEquals(listOf("ball", "wall"), restoredSelectionOf(ballBack.copy(actors = listOf(ball, ball.copy(id = "wall"))), "level"))
    }

    @Test
    fun anActorBroughtBackIsSelectedOnlyOnceTheSceneShowsIt() = uiTest(width = 900, height = 600) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        var actors by mutableStateOf(emptyList<SceneActorEntry>())
        showPane(broughtBack, actors = { actors })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        broughtBack.tryEmit(ballBack)
        waitForIdle()
        onNodeWithText(INSPECTOR_HINT).assertExists()
        actors = listOf(ball)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun anActorTheUserWentToIsSelectedButOneTheAiChangedIsNot() = uiTest(width = 900, height = 600) {
        var highlight by mutableStateOf<SceneHighlight?>(SceneHighlight(key = Any(), actorIds = setOf("ball")))
        showPane(emptyFlow(), highlight = { highlight })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNodeWithText(INSPECTOR_HINT).assertExists()
        highlight = SceneHighlight(key = Any(), actorIds = setOf("ball"), isSelecting = true)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun anActorBroughtBackThatTheNextLoadDoesntShowIsDroppedRatherThanSelectedLater() = uiTest(width = 900, height = 600) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        val wall = ball.copy(id = "wall")
        var actors by mutableStateOf(emptyList<SceneActorEntry>())
        showPane(broughtBack, actors = { actors })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        broughtBack.tryEmit(ballBack)
        waitForIdle()
        actors = listOf(wall)
        waitForIdle()
        actors = listOf(wall, ball)
        waitForIdle()
        onNodeWithText(INSPECTOR_HINT).assertExists()
    }

    @Test
    fun selectingAnActorCancelsARestoredOneButClearingTheSelectionDoesnt() {
        val selection = SceneSelection()
        selection.restore(listOf("ball"))
        selection.select(null)
        assertEquals(listOf("ball"), selection.restoredIds)
        selection.select("wall")
        assertEquals(emptyList(), selection.restoredIds)
        assertEquals("wall", selection.selectedId)
        selection.toggle("ball")
        assertEquals(listOf("wall", "ball"), selection.selectedIds)
        assertNull(selection.selectedId)
        selection.toggle("wall")
        assertEquals("ball", selection.selectedId)
    }

    @Test
    fun theSceneSettingsBroughtBackAreNeverSelected() = uiTest(width = 900, height = 600) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        val settings = SceneActorEntry(SceneSettingsCodeGenerator.SETTINGS_NAME, "{}", "settings")
        showPane(broughtBack, actors = { listOf(ball, settings) })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        broughtBack.tryEmit(ActorsBroughtBack("level", listOf(settings)))
        waitForIdle()
        onNodeWithText(INSPECTOR_HINT).assertExists()
        onAllNodes(hasContentDescription(REMOVE)).assertCountEquals(0)
    }

    @Test
    fun theValuesTheSceneGivesEachManagerTypeAreShownAndSetBesideTheScene() = uiTest(width = 900, height = 700) {
        val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("lives", initialValue = 3f), PropertyDefinition.Text("title")))
        val commands = mutableListOf<Invocation<*>>()
        showPane(
            emptyFlow(),
            actors = { listOf(ball, SceneActorEntry("Game", """{"lives":5.0}""", "values")) },
            onCommand = { commands += it },
            managerTypes = listOf(game, ManagerTypeDefinition("Empty")),
        )
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("title (keeps its value)").assertExists()
        onNodeWithText("Empty").assertDoesNotExist()
        saveSnapshot("scene-editor-manager-values")
        onNodeWithContentDescription("Keep the Manager's value").performClick()
        waitForIdle()
        assertEquals(listOf<Invocation<*>>(Invocation(SetSceneValues, SetSceneValues.Input("level", "Game", cleared = listOf("lives")))), commands)
    }

    @Test
    fun aSelectedActorShowsThePropertiesItsTypeInherits() = uiTest(width = 900, height = 900) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        showPane(
            broughtBack,
            previews = mapOf("Ball" to blue),
            actorTypes = listOf(ActorTypeDefinition("Toy", properties = listOf(PropertyDefinition.Text("maker"))), ActorTypeDefinition("Ball", parent = "Toy")),
        )
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        broughtBack.tryEmit(ballBack)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("maker", substring = true).assertExists()
    }

    @Test
    fun anActorBroughtBackWhileTheSceneIsStillPreparedIsSelectedOnceItShows() = uiTest(width = 900, height = 600) {
        val broughtBack = MutableSharedFlow<ActorsBroughtBack>(extraBufferCapacity = 4)
        val entryPoint = SlowEntryPoint()
        showPane(broughtBack, entryPoint = entryPoint)
        waitUntil(timeoutMillis = 5_000) { broughtBack.subscriptionCount.value > 0 }
        broughtBack.tryEmit(ballBack)
        entryPoint.isReady.complete(Unit)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription(REMOVE)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun theEdgesAndWhatTheGameShowsFirstAreDrawnUntilTheyAreHidden() {
        listOf(false, true).forEach { isDark ->
            uiTest(width = 1100, height = 700) {
                var isShown by mutableStateOf(true)
                setContent {
                    ProvideInterfaceScale {
                        CreatorTheme(if (isDark) ThemeChoice.DARK else ThemeChoice.LIGHT) {
                            Surface {
                                CompositionLocalProvider(
                                    LocalSceneEdgesSetting provides SceneEdgesSetting(isShown) { isShown = it },
                                    LocalGameSettings provides GameSettings(aspectRatio = AspectRatio.FIXED, viewportWidth = 640f, viewportHeight = 360f),
                                ) {
                                    ShownPane(emptyFlow(), PlainEntryPoint, { listOf(bigBall, settingsOf(1600f, 900f)) }, {}, mapOf("Ball" to blue), null, emptyList(), emptyList(), "level", false, false, {})
                                }
                            }
                        }
                    }
                }
                waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
                repeat(5) { onNodeWithContentDescription("Zoom out").performClick() }
                mainClock.advanceTimeBy(1_000)
                waitForIdle()
                saveSnapshot("scene-editor-edges-" + if (isDark) "dark" else "light")
                val shown = onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()
                onNodeWithContentDescription("Hide the Scene's edges and what the game shows first").performClick()
                waitForIdle()
                saveSnapshot("scene-editor-edges-hidden")
                assertFalse(isShown)
                val hidden = onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()
                // The canvas alone, left of the inspector and under the header, whose button and tooltip change too.
                val changed = (0 until 870).sumOf { x -> (100 until shown.height).count { y -> shown[x, y] != hidden[x, y] } }
                assertTrue(changed > 1_000, "only $changed pixels of the lines are drawn")
            }
        }
    }

    @Test
    fun anEmptySceneOpensShowingWhatTheGameShowsFirst() = uiTest(width = 900, height = 600) {
        setContentOfAnEmptyScene()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("32%")).fetchSemanticsNodes().isNotEmpty() }
        saveSnapshot("scene-editor-edges-empty")
    }

    private fun ComposeUiTest.setContentOfAnEmptyScene() = showing {
        CompositionLocalProvider(LocalGameSettings provides GameSettings(aspectRatio = AspectRatio.FIXED)) {
            ShownPane(emptyFlow(), PlainEntryPoint, { emptyList() }, {}, emptyMap(), null, emptyList(), emptyList(), "level", false, false, {})
        }
    }

    private fun settingsOf(width: Float, height: Float) = SceneActorEntry(SceneSettingsCodeGenerator.SETTINGS_NAME, SceneSettingsState.withChanges(width = width, height = height, cameraX = -300f), "settings")

    @Test
    fun aMarkerIsDrawnByTheEditorWithItsName() = uiTest(width = 900, height = 600) {
        val marker = SceneActorEntry(SceneMarkerCode.NAME, SceneDocument.withStateChanged(SceneDocument.markerState(0f, 0f)) { JsonObject(it + ("actorName" to JsonPrimitive("exit"))) }!!, "m")
        showPane(MutableSharedFlow(), entryPoint = MarkerEntryPoint, actors = { listOf(marker) })
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(INSPECTOR_HINT)).fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(1_000)
        saveSnapshot("scene-editor-marker")
    }

    private fun ComposeUiTest.showPane(
        broughtBack: Flow<ActorsBroughtBack>,
        entryPoint: CreatorEntryPoint = PlainEntryPoint,
        actors: () -> List<SceneActorEntry> = { listOf(ball) },
        onCommand: (Invocation<*>) -> Unit = {},
        hints: HealthHints = HealthHints(),
        previews: Map<String, ActorTypeLook> = emptyMap(),
        highlight: () -> SceneHighlight? = { null },
        managerTypes: List<ManagerTypeDefinition> = emptyList(),
        actorTypes: List<ActorTypeDefinition> = emptyList(),
        grid: SceneGrid = SceneGrid(size = 16f, isSnappingByDefault = false),
        sceneName: () -> String = { "level" },
        isOutdated: () -> Boolean = { false },
        isWaitingForApproval: Boolean = false,
        onReload: () -> Unit = {},
        pinches: MutableSharedFlow<Double> = MutableSharedFlow(),
        onRename: (String) -> Rejection? = { null },
    ) = showing {
        CompositionLocalProvider(LocalHealthHints provides hints, LocalSceneGrid provides grid, LocalTrackpadPinches provides pinches) {
            ShownPane(broughtBack, entryPoint, actors, onCommand, previews, highlight(), managerTypes, actorTypes, sceneName(), isOutdated(), isWaitingForApproval, onReload, onRename)
        }
    }

    @Composable
    private fun ShownPane(
        broughtBack: Flow<ActorsBroughtBack>,
        entryPoint: CreatorEntryPoint,
        actors: () -> List<SceneActorEntry>,
        onCommand: (Invocation<*>) -> Unit,
        previews: Map<String, ActorTypeLook>,
        highlight: SceneHighlight?,
        managerTypes: List<ManagerTypeDefinition>,
        actorTypes: List<ActorTypeDefinition>,
        sceneName: String,
        isOutdated: Boolean,
        isWaitingForApproval: Boolean,
        onReload: () -> Unit,
        onRename: (String) -> Rejection? = { null },
    ) {
        SceneEditorPane(
            state = SceneEditingState.Open(
                scene = ProjectResource(ResourceGroup.SCENES, File("/game/src/commonMain/composeResources/files/scenes/$sceneName.json"), "src/commonMain/composeResources/files/scenes/$sceneName.json"),
                entryPoint = entryPoint,
                classes = remember { testSceneClasses() },
                actors = actors(),
                revision = 1,
                previews = previews,
                isOutdated = isOutdated,
                isWaitingForApproval = isWaitingForApproval,
            ),
            onCommand = onCommand,
            actorTypeDragState = SidebarDragState(),
            panelLayout = PanelLayout(emptyMap(), onSizeChange = { _, _ -> }, onSizeReset = {}),
            actorTypes = actorTypes,
            managerTypes = managerTypes,
            audioFiles = null,
            description = null,
            broughtBack = broughtBack,
            onPlay = {},
            onReload = onReload,
            onClose = {},
            onRename = onRename,
            onViewFailed = { _, _ -> },
            highlight = highlight,
        )
    }

    private class SlowEntryPoint : CreatorEntryPoint {
        val isReady = CompletableDeferred<Unit>()

        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> {
            runBlocking { isReady.await() }
            return EditableMetadata.newSerializationManagerInstance()
        }
    }

    private object MarkerEntryPoint : CreatorEntryPoint {
        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance(
            EditableMetadata(typeId = SceneMarkerCode.NAME, deserializeState = { MarkerState(it) }, instantiate = { MarkerState(SceneDocument.markerState(it.x.raw, it.y.raw)) }),
        )
    }

    /**
     * Stands in for the generated Marker, which only a project has.
     */
    private class Marker(override val body: PointBody, private val json: String) : Editable<Marker> {
        override fun save() = MarkerState(json)
    }

    private class MarkerState(private val json: String) : Serializable.State<Marker> {
        override fun restore() = Marker(PointBody(SceneDocument.positionOf(json)!!.let { (x, y) -> SceneOffset(x.sceneUnit, y.sceneUnit) }), json)

        override fun serialize() = json
    }

    private object PlainEntryPoint : CreatorEntryPoint {
        override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()
    }

    private companion object {
        const val DRAG_STEPS = 10
        const val BALL_X = 339
        const val BALL_Y = 335
        const val INSPECTOR_HINT = "Drag an Actor type from the sidebar into the Scene to place it there, and click an Actor to change it. Drag it to move it, its handles to resize or rotate it (Shift keeps its proportions or turns in steps), or press Delete to remove it. Shift-click or drag with Shift to select several, move them with the arrow keys, and duplicate them with Ctrl or Cmd + D."
        const val REMOVE = "Remove from the Scene"
        const val MORE_OPTIONS = "More options"
        const val CLOSE = "Close the Scene"
    }
}
