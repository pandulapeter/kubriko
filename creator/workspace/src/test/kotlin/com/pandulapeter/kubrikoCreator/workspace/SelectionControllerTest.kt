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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SelectionControllerTest {
    private val rootDirectory = testDirectory()
    private val build = FakeProjectBuild()
    private val scene = ProjectResource(
        group = ResourceGroup.SCENES,
        file = File(rootDirectory, "src/commonMain/composeResources/files/scenes/level.json"),
        relativePath = "src/commonMain/composeResources/files/scenes/level.json",
    )

    private fun TestScope.createController(dispatcher: TestDispatcher = UnconfinedTestDispatcher(testScheduler)): WorkspaceController = workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            build = build,
            sessionChannel = FakeSessionChannel(),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> mapOf(ResourceGroup.SCENES to listOf(scene)) },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Player"))),
            openGitRepository = { null },
        ).also { runCurrent() }

    @Test
    fun selectingATypeClosesTheShownScene() = runTest {
        val controller = createController()
        controller.selection.openScene("level")
        assertTrue(controller.selection.selectType("Player"))
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
    }

    @Test
    fun aPlaceAskedForIsRevealedUntilSomethingElseIsShown() = runTest {
        val controller = createController()
        val selection = controller.selection
        assertTrue(selection.selectType("Player", RevealedPlace.InType("Player", eventIndex = 1, blockIndex = 2)))
        assertEquals(RevealedPlace.InType("Player", eventIndex = 1, blockIndex = 2), selection.revealed.value?.place)
        assertTrue(selection.openScene("level", actorIds = listOf("3")))
        assertEquals(RevealedPlace.InScene("level", listOf("3")), selection.revealed.value?.place)
        val first = selection.revealed.value
        selection.openScene("level", actorIds = listOf("3"))
        assertTrue(first !== selection.revealed.value, "going to the same place again lights it up again")
        selection.openPage("story")
        assertNull(selection.revealed.value)
    }

    @Test
    fun aPlaceIsForgottenOnceItsTypeIsNoLongerShownHoweverThatHappened() = runTest {
        val controller = createController()
        controller.selection.selectType("Player", RevealedPlace.InType("Player", property = "speed"))
        controller.selection.selectType("Player")
        assertNull(controller.selection.revealed.value, "selecting without a place reveals nothing")
        controller.selection.selectType("Player", RevealedPlace.InType("Player", property = "speed"))
        controller.blockTypes!!.select(null)
        runCurrent()
        assertNull(controller.selection.revealed.value)
    }

    @Test
    fun aPlaceStaysRevealedWhileWhatWasLeftForItIsStillToldOf() = runTest {
        val selection = createController(StandardTestDispatcher(testScheduler)).selection
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            selection.current.first { it == WorkspaceSelection.BlockType("Player") }
            selection.openCast("Smith")
        }
        selection.selectType("Player")
        runCurrent()
        assertEquals(WorkspaceSelection.Cast, selection.current.value)
        assertEquals(RevealedPlace.CastMember("Smith"), selection.revealed.value?.place)
    }

    @Test
    fun aPlaceInAnotherTypeIsNotRevealed() = runTest {
        val controller = createController()
        controller.selection.selectType("Player", RevealedPlace.InType("Enemy", eventIndex = 0))
        assertNull(controller.selection.revealed.value)
    }

    @Test
    fun theCastOpensWithTheMemberAskedForRevealed() = runTest {
        val selection = createController().selection
        selection.openCustomEvents("Hit")
        selection.openCast("Smith")
        assertEquals(WorkspaceSelection.Cast, selection.current.value)
        assertEquals(RevealedPlace.CastMember("Smith"), selection.revealed.value?.place)
        selection.openCast()
        assertNull(selection.revealed.value)
        assertEquals(WorkspaceSelection.Cast, selection.current.value)
    }

    @Test
    fun theStoryOpensWithTheStorylineAskedForRevealed() = runTest {
        val selection = createController().selection
        selection.openStory("Chronicle")
        assertEquals(WorkspaceSelection.Story, selection.current.value)
        assertEquals(RevealedPlace.Storyline("Chronicle"), selection.revealed.value?.place)
        selection.openStory("Chronicle", "Opening")
        assertEquals(RevealedPlace.Storyline("Chronicle", "Opening"), selection.revealed.value?.place)
        selection.openStory()
        assertNull(selection.revealed.value)
        assertEquals(WorkspaceSelection.Story, selection.current.value)
    }

    @Test
    fun theCustomEventsOpenInPlaceOfTheTypeWithTheOneAskedForRevealedEachTime() = runTest {
        val controller = createController()
        val selection = controller.selection
        selection.openScene("level")
        selection.selectType("Player")
        selection.openCustomEvents("Hit")
        assertEquals(WorkspaceSelection.CustomEvents, selection.current.value)
        assertNull(controller.blockTypes!!.selectedName.value)
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals(RevealedPlace.CustomEvent("Hit"), selection.revealed.value?.place)
        val first = selection.revealed.value
        selection.openCustomEvents("Hit")
        assertTrue(first !== selection.revealed.value, "going to the same custom Event again reveals it again")
        selection.openCustomEvents()
        assertNull(selection.revealed.value)
        assertEquals(WorkspaceSelection.CustomEvents, selection.current.value)
        selection.openCustomEvents("Hit")
        assertTrue(selection.selectType("Player"))
        assertEquals(WorkspaceSelection.BlockType("Player"), selection.current.value)
        assertNull(selection.revealed.value)
    }

    @Test
    fun theGameMapOpensInPlaceOfTheTypeUntilAnythingElseIsShown() = runTest {
        val controller = createController()
        val selection = controller.selection
        selection.selectType("Player")
        selection.openGameMap()
        assertEquals(WorkspaceSelection.GameMap, selection.current.value)
        assertNull(controller.blockTypes!!.selectedName.value)
        assertTrue(selection.openScene("level"))
        assertEquals(WorkspaceSelection.Scene("level"), selection.current.value)
        selection.openGameMap()
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.GameMap, selection.current.value)
        selection.selectType("Player")
        assertEquals(WorkspaceSelection.BlockType("Player"), selection.current.value)
    }

    @Test
    fun openingASceneDeselectsTheType() = runTest {
        val controller = createController()
        controller.selection.selectType("Player")
        assertTrue(controller.selection.openScene("level"))
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
        assertNull(controller.blockTypes!!.selectedName.value)
    }

    @Test
    fun openingAPageClosesTheSceneAndDeselectsTheTypeAndEitherClosesThePage() = runTest {
        val controller = createController()
        controller.selection.openScene("level")
        controller.selection.openPage("hero")
        assertEquals(WorkspaceSelection.Page("hero"), controller.selection.current.value)
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertTrue(controller.selection.selectType("Player"))
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
        controller.selection.openPage("hero")
        assertNull(controller.blockTypes!!.selectedName.value)
        assertTrue(controller.selection.openScene("level"))
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
        controller.selection.openPage("hero")
        controller.selection.clear()
        assertEquals(WorkspaceSelection.None, controller.selection.current.value)
    }

    @Test
    fun openingADocumentTakesThePagesPlaceAndClosesTheScene() = runTest {
        val controller = createController()
        controller.selection.openPage("hero")
        controller.selection.openDocument("docs/combat.md")
        assertEquals(WorkspaceSelection.Document("docs/combat.md"), controller.selection.current.value)
        controller.selection.openScene("level")
        controller.selection.openDocument("docs/combat.md")
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.Document("docs/combat.md"), controller.selection.current.value)
        assertTrue(controller.selection.selectType("Player"))
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
    }

    @Test
    fun openingASpriteTakesThePagesPlaceAndClosesTheScene() = runTest {
        val controller = createController()
        controller.selection.openPage("hero")
        controller.selection.openSprite("drawable/ship.png")
        assertEquals(WorkspaceSelection.Sprite("drawable/ship.png"), controller.selection.current.value)
        controller.sceneEditing.open(scene)
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
        controller.selection.openSprite("drawable/ship.png")
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.Sprite("drawable/ship.png"), controller.selection.current.value)
    }

    @Test
    fun anUnknownTypeOrSceneChangesNothing() = runTest {
        val controller = createController()
        controller.selection.selectType("Player")
        assertFalse(controller.selection.selectType("Missing"))
        assertFalse(controller.selection.openScene("missing"))
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
    }

    @Test
    fun openingTheSceneShownAlreadyDoesNotOpenItAgain() = runTest {
        val controller = createController()
        val states = mutableListOf<SceneEditingState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { controller.sceneEditing.state.collect { states += it } }
        controller.selection.openScene("level")
        assertTrue(controller.selection.openScene("level"))
        assertEquals(1, states.count { it is SceneEditingState.Preparing })
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
    }

    @Test
    fun aPreparingOrFailedSceneIsTheSelection() = runTest {
        val controller = createController()
        controller.selection.openScene("level")
        assertIs<SceneEditingState.Preparing>(controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
        build.runs.first().finish(isSuccessful = false)
        assertIs<SceneEditingState.Failed>(controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.Scene("level"), controller.selection.current.value)
    }

    @Test
    fun deletingTheSelectedTypeSelectsNothing() = runTest {
        val controller = createController()
        controller.selection.selectType("Player")
        controller.commands.dispatch(Invocation(DeleteActorType, DeleteActorType.Input("Player")))
        assertEquals(WorkspaceSelection.None, controller.selection.current.value)
    }

    @Test
    fun renamingTheSelectedTypeFollowsIt() = runTest {
        val controller = createController()
        controller.selection.selectType("Player")
        controller.commands.dispatch(Invocation(RenameActorType, RenameActorType.Input("Player", "Hero")))
        assertEquals(WorkspaceSelection.BlockType("Hero"), controller.selection.current.value)
    }

    @Test
    fun clearSelectsNothing() = runTest {
        val controller = createController()
        controller.selection.openScene("level")
        controller.selection.clear()
        assertEquals(WorkspaceSelection.None, controller.selection.current.value)
        controller.selection.selectType("Player")
        controller.selection.clear()
        assertEquals(WorkspaceSelection.None, controller.selection.current.value)
        assertNull(controller.blockTypes!!.selectedName.value)
    }

    @Test
    fun aLeaveGuardDecidesWhetherTheCenterShowsSomethingElse() = runTest {
        val controller = createController()
        controller.selection.openSprite("drawable/hero.png")
        var asked: (() -> Unit)? = null
        controller.selection.leaveGuard = { proceed -> asked = proceed }
        assertTrue(controller.selection.isLeaveGuarded)
        controller.selection.openSprite("drawable/hero.png")
        assertNull(asked, "showing what is shown asks nothing")
        controller.selection.selectType("Player")
        assertEquals(WorkspaceSelection.Sprite("drawable/hero.png"), controller.selection.current.value, "nothing changes while it asks")
        asked!!()
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
        controller.selection.leaveGuard = null
        assertFalse(controller.selection.isLeaveGuarded)
        controller.selection.clear()
        assertEquals(WorkspaceSelection.None, controller.selection.current.value)
    }

    @Test
    fun followingASpriteKeepsItShownWithoutAsking() = runTest {
        val selection = createController().selection
        selection.openSprite("drawable/hero.png")
        var questions = 0
        selection.leaveGuard = { questions++ }
        selection.followSprite("drawable/hero.png", "drawable/knight.png")
        assertEquals(WorkspaceSelection.Sprite("drawable/knight.png"), selection.current.value)
        assertEquals(0, questions)
        assertTrue(selection.isLeaveGuarded, "its changes still ask when it is left")
    }

    @Test
    fun followingOrClosingASpriteThatIsNotShownChangesNothing() = runTest {
        val selection = createController().selection
        selection.openSprite("drawable/hero.png")
        selection.leaveGuard = {}
        selection.followSprite("drawable/ship.png", "drawable/boat.png")
        selection.closeGoneSprite("drawable/ship.png")
        assertEquals(WorkspaceSelection.Sprite("drawable/hero.png"), selection.current.value)
        assertTrue(selection.isLeaveGuarded)
        selection.leaveGuard = null
        selection.selectType("Player")
        selection.followSprite("drawable/hero.png", "drawable/knight.png")
        assertEquals(WorkspaceSelection.BlockType("Player"), selection.current.value)
    }

    @Test
    fun aGoneSpriteIsClosedWithoutAsking() = runTest {
        val selection = createController().selection
        selection.openSprite("drawable/hero.png")
        var questions = 0
        selection.leaveGuard = { questions++ }
        selection.closeGoneSprite("drawable/hero.png")
        assertEquals(WorkspaceSelection.None, selection.current.value)
        assertEquals(0, questions)
        assertFalse(selection.isLeaveGuarded)
    }

    @Test
    fun whatIsBeingChangedIsAppliedBeforeSomethingElseIsShownOrTheProjectCloses() = runTest {
        val controller = createController()
        var name = "Player"
        val registration = controller.selection.openEdits.register {
            controller.commands.dispatch(Invocation(RenameActorType, RenameActorType.Input(name, name + "2")))
            name += "2"
        }
        controller.selection.openGameMap()
        assertEquals(listOf("Player2"), controller.blockTypes!!.actorTypes.value.map { it.name })
        controller.close()
        runCurrent()
        assertEquals(listOf("Player22"), controller.blockTypes!!.actorTypes.value.map { it.name })
        registration.close()
        controller.selection.openEdits.commitAll()
        assertEquals("Player22", name)
    }

    @Test
    fun leavingWaitsForAnEditThatIsStillBeingApplied() = runTest {
        val selection = createController().selection
        selection.openPage("hero")
        var proceeding: (() -> Unit)? = null
        var asks = false
        val edit = object : OpenEdit {
            override val asksBeforeLeaving get() = asks

            override fun commit() = Unit

            override fun leave(proceed: () -> Unit) {
                proceeding = proceed
            }
        }
        selection.openEdits.register(edit)
        selection.openGameMap()
        assertEquals(WorkspaceSelection.Page("hero"), selection.current.value)
        proceeding!!()
        assertEquals(WorkspaceSelection.GameMap, selection.current.value)
        assertFalse(selection.isLeaveGuarded)
        asks = true
        assertTrue(selection.isLeaveGuarded)
    }

    @Test
    fun aBuildWaitsForWhatItCompilesAndForNothingElse() = runTest {
        val edits = OpenEdits()
        var commits = 0
        var proceeding: (() -> Unit)? = null
        edits.register { commits++ }
        edits.register(
            object : OpenEdit {
                override fun commit() {
                    commits++
                }

                override fun saveForBuild(proceed: () -> Unit) {
                    proceeding = proceed
                }
            },
        )
        val saving = launch(UnconfinedTestDispatcher(testScheduler)) { edits.saveForBuild() }
        assertFalse(saving.isCompleted)
        proceeding!!()
        assertTrue(saving.isCompleted)
        assertEquals(0, commits)
    }

    @Test
    fun aMovedPageIsFollowedWithoutLeavingItAndAGoneOneClosesUnlessItHoldsSomethingUnsaved() = runTest {
        val selection = createController().selection
        selection.openPage("hero")
        var asks = true
        var commits = 0
        selection.openEdits.register(
            object : OpenEdit {
                override val asksBeforeLeaving get() = asks

                override fun commit() {
                    commits++
                }
            },
        )
        selection.followMoved(WorkspaceSelection.Page("villain"), WorkspaceSelection.Page("cast/villain"))
        assertEquals(WorkspaceSelection.Page("hero"), selection.current.value)
        selection.followMoved(WorkspaceSelection.Page("hero"), WorkspaceSelection.Document("docs/hero.md"))
        assertEquals(WorkspaceSelection.Document("docs/hero.md"), selection.current.value)
        assertEquals(0, commits)
        selection.closeGone(WorkspaceSelection.Document("docs/hero.md"))
        assertEquals(WorkspaceSelection.Document("docs/hero.md"), selection.current.value)
        asks = false
        selection.closeGone(WorkspaceSelection.Page("hero"))
        assertEquals(WorkspaceSelection.Document("docs/hero.md"), selection.current.value)
        selection.closeGone(WorkspaceSelection.Document("docs/hero.md"))
        assertEquals(WorkspaceSelection.None, selection.current.value)
    }
}
