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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceOpeningTest {
    private val rootDirectory = testDirectory()
    private val codeLocation = GeneratedCodeLocation("src/commonMain/kotlin", "com.example.game")
    private val scenePath = "src/commonMain/composeResources/files/scenes/level.json"
    private var settingsOpened = 0

    private fun TestScope.createSelection(): SelectionController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> mapOf(ResourceGroup.SCENES to listOf(ProjectResource(ResourceGroup.SCENES, File(rootDirectory, scenePath), scenePath))) },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"), ManagerTypeDefinition(name = "Score"))).apply {
                listOf("Farewell", "Greeting").forEach { storedDefinitions(DefinitionKinds.CONVERSATIONS)[it] = EventDefinition(EventType.CONVERSATION, name = it) }
            },
            openGitRepository = { null },
        ).also { runCurrent() }.selection
    }

    private fun SelectionController.opening() = PlaceOpening(this, codeLocation) { settingsOpened++ }

    private fun SelectionController.assertShows(selection: WorkspaceSelection, revealed: RevealedPlace? = null) {
        assertEquals(selection, current.value)
        assertEquals(revealed, this.revealed.value?.place)
    }

    @Test
    fun whatACommandWorkedOnIsShownLitUp() = runTest {
        val selection = createSelection()
        fun assertOpens(target: CommandTarget, shown: WorkspaceSelection, revealed: RevealedPlace? = null) {
            selection.clear()
            assertTrue(selection.opening().canOpen(target), "$target")
            assertTrue(selection.opening().open(target), "$target")
            selection.assertShows(shown, revealed)
        }
        assertOpens(CommandTarget.BlockType("Ball", 2, 1), WorkspaceSelection.BlockType("Ball"), RevealedPlace.InType("Ball", 2, 1))
        assertOpens(CommandTarget.BlockType("Score"), WorkspaceSelection.BlockType("Score"), RevealedPlace.InType("Score"))
        assertOpens(CommandTarget.Scene("level", listOf("a")), WorkspaceSelection.Scene("level"), RevealedPlace.InScene("level", listOf("a")))
        assertOpens(CommandTarget.SceneDescription("level"), WorkspaceSelection.Scene("level"))
        assertOpens(CommandTarget.Page("hero"), WorkspaceSelection.Page("hero"))
        assertOpens(CommandTarget.Document("docs/combat.md"), WorkspaceSelection.Document("docs/combat.md"))
        assertOpens(CommandTarget.CustomEvent("Hit"), WorkspaceSelection.CustomEvents, RevealedPlace.CustomEvent("Hit"))
        assertOpens(CommandTarget.CastMember("Smith"), WorkspaceSelection.Cast, RevealedPlace.CastMember("Smith"))
        assertOpens(CommandTarget.File("src/commonMain/composeResources/drawable/ball.png"), WorkspaceSelection.Sprite("drawable/ball.png"))
    }

    @Test
    fun whatIsGoneOrHasNoViewIsNowhereToGo() = runTest {
        val selection = createSelection()
        selection.openPage("hero")
        listOf(
            CommandTarget.BlockType("Paddle"),
            CommandTarget.Scene("gone"),
            CommandTarget.SceneDescription("gone"),
            CommandTarget.File("game.jar"),
            CommandTarget.VersionControl,
            CommandTarget.Game,
            CommandTarget.Project,
        ).forEach { target ->
            assertFalse(selection.opening().canOpen(target), "$target")
            assertFalse(selection.opening().open(target), "$target")
        }
        assertFalse(selection.opening().canOpen(null))
        assertFalse(selection.opening().open(RelationPlace.Type("Paddle", 0)))
        assertFalse(selection.opening().open(HealthFindingPlace.Type("Paddle")))
        selection.assertShows(WorkspaceSelection.Page("hero"))
    }

    @Test
    fun whereSomethingRefersToAnotherIsShown() = runTest {
        val selection = createSelection()
        fun assertOpens(place: RelationPlace, shown: WorkspaceSelection, revealed: RevealedPlace?) {
            selection.clear()
            assertTrue(selection.opening().open(place), "$place")
            selection.assertShows(shown, revealed)
        }
        assertOpens(RelationPlace.Type("Ball", 0, 3), WorkspaceSelection.BlockType("Ball"), RevealedPlace.InType("Ball", 0, 3))
        assertOpens(RelationPlace.Text("Score", 1), WorkspaceSelection.BlockType("Score"), RevealedPlace.InType("Score"))
        assertOpens(RelationPlace.KotlinUi("Score"), WorkspaceSelection.BlockType("Score"), RevealedPlace.InType("Score"))
        assertOpens(RelationPlace.CustomEvent("Hit"), WorkspaceSelection.CustomEvents, RevealedPlace.CustomEvent("Hit"))
        assertOpens(RelationPlace.CastMember("Smith"), WorkspaceSelection.Cast, RevealedPlace.CastMember("Smith"))
        assertOpens(RelationPlace.Scene("level"), WorkspaceSelection.Scene("level"), revealed = null)
    }

    @Test
    fun whereAFindingIsFixedIsShownAndTheGamesSettingsOpen() = runTest {
        val selection = createSelection()
        fun assertOpens(place: HealthFindingPlace, shown: WorkspaceSelection) {
            assertTrue(selection.opening().open(place), "$place")
            assertEquals(shown, selection.current.value)
        }
        assertOpens(HealthFindingPlace.Type("Ball"), WorkspaceSelection.BlockType("Ball"))
        assertOpens(HealthFindingPlace.Scene("level"), WorkspaceSelection.Scene("level"))
        assertOpens(HealthFindingPlace.CustomEvent("Hit"), WorkspaceSelection.CustomEvents)
        assertOpens(HealthFindingPlace.CastMember("Smith"), WorkspaceSelection.Cast)
        assertOpens(HealthFindingPlace.Page("hero"), WorkspaceSelection.Page("hero"))
        assertEquals(0, settingsOpened)
        assertOpens(HealthFindingPlace.GameSettings, WorkspaceSelection.Page("hero"))
        assertEquals(1, settingsOpened)
    }

    @Test
    fun aConversationsFindingOpensThatConversation() = runTest {
        val selection = createSelection()
        val conversations = WorkspaceSelection.BlockType(Conversations.TYPE_NAME)
        assertTrue(selection.opening().open(HealthFindingPlace.Conversation("Greeting")))
        selection.assertShows(conversations, RevealedPlace.InType(Conversations.TYPE_NAME, eventIndex = 1))
        assertTrue(selection.opening().open(HealthFindingPlace.Conversation("Gone")))
        selection.assertShows(conversations, RevealedPlace.InType(Conversations.TYPE_NAME))
    }

    @Test
    fun theCastIsOpenedAsAWhole() = runTest {
        val selection = createSelection()
        assertTrue(selection.opening().canOpenCast)
        assertTrue(selection.opening().openCast())
        selection.assertShows(WorkspaceSelection.Cast)
        assertFalse(PlaceOpening().canOpenCast)
        assertFalse(PlaceOpening().openCast())
    }

    @Test
    fun theStoryIsOpenedAsAWholeOrAtAStoryline() = runTest {
        val selection = createSelection()
        assertTrue(selection.opening().canOpenStory)
        assertTrue(selection.opening().openStory("Chronicle"))
        selection.assertShows(WorkspaceSelection.Story, RevealedPlace.Storyline("Chronicle"))
        assertTrue(selection.opening().openStory("Chronicle", "Opening"))
        selection.assertShows(WorkspaceSelection.Story, RevealedPlace.Storyline("Chronicle", "Opening"))
        assertTrue(selection.opening().openStory())
        selection.assertShows(WorkspaceSelection.Story)
        assertFalse(PlaceOpening().canOpenStory)
        assertFalse(PlaceOpening().openStory())
    }

    @Test
    fun aFindingIsShownWhereItIsOrElseWhereItIsFixed() = runTest {
        val selection = createSelection()
        fun missing(place: RelationPlace) = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, place.owner, usage = "Ghost", place = place)
        assertTrue(selection.opening().open(missing(RelationPlace.Type("Ball", 0, 3))))
        selection.assertShows(WorkspaceSelection.BlockType("Ball"), RevealedPlace.InType("Ball", 0, 3))
        assertTrue(selection.opening().open(HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Score", "lives"))))
        selection.assertShows(WorkspaceSelection.BlockType("Score"), RevealedPlace.InType("Score", property = "lives"))
        assertFalse(selection.opening().open(missing(RelationPlace.Type("Paddle", 0))))
        assertFalse(selection.opening().open(HealthFinding(HealthFinding.Kind.UNUSED_PAGE_IMAGE, RelationSubject.Image("screenplay/a.png"))))
        selection.assertShows(WorkspaceSelection.BlockType("Score"), RevealedPlace.InType("Score", property = "lives"))
    }

    @Test
    fun whatAFileHoldsIsShown() = runTest {
        val selection = createSelection()
        fun assertOpens(path: String, shown: WorkspaceSelection) {
            selection.clear()
            assertTrue(selection.opening().openPath(path), path)
            assertEquals(shown, selection.current.value, path)
        }
        assertOpens("src/commonMain/kotlin/com/example/game/generated/Ball.kt", WorkspaceSelection.BlockType("Ball"))
        assertOpens(DefinitionPaths.definitionPath(ActorTypeDefinition(name = "Ball")), WorkspaceSelection.BlockType("Ball"))
        assertOpens(DefinitionPaths.definitionPath(ManagerTypeDefinition(name = "Score")), WorkspaceSelection.BlockType("Score"))
        assertOpens(DefinitionKinds.PROJECT_BLOCKS.pathOf("bounce"), WorkspaceSelection.BlockType(ProjectCustomBlocks.TYPE_NAME))
        assertOpens(DefinitionPaths.customEventPath("Hit"), WorkspaceSelection.CustomEvents)
        assertOpens(DefinitionPaths.customEventPath("Hit", "combat/melee"), WorkspaceSelection.CustomEvents)
        assertEquals(RevealedPlace.CustomEvent("Hit"), selection.revealed.value?.place)
        assertOpens(scenePath, WorkspaceSelection.Scene("level"))
        assertOpens("screenplay/hero.md", WorkspaceSelection.Page("hero"))
        assertOpens("NOTES.md", WorkspaceSelection.Document("NOTES.md"))
        assertOpens("src/commonMain/composeResources/drawable/ball.png", WorkspaceSelection.Sprite("drawable/ball.png"))
        listOf(
            "src/commonMain/kotlin/com/example/game/generated/KubrikoWiring.kt",
            "src/commonMain/kotlin/com/example/game/ui/Ball.kt",
            "src/commonMain/composeResources/files/scenes/gone.json",
            "gradle.properties",
        ).forEach { path -> assertOpens(path, WorkspaceSelection.Code(path)) }
    }

    @Test
    fun aFileOfEachKindOfDefinitionIsOpened() = runTest {
        val selection = createSelection()
        DefinitionKinds.all.forEach { kind ->
            selection.clear()
            assertTrue(selection.opening().openPath(kind.pathOf(DefinitionKindSamples.nameOf(kind))), "$kind")
        }
    }

    @Test
    fun aFileTheEditorHasNoViewOfChangesNothing() = runTest {
        val selection = createSelection()
        selection.openPage("hero")
        listOf(
            "src/commonMain/composeResources/files/sounds/hit.wav",
            "game.jar",
        ).forEach { path -> assertFalse(selection.opening().openPath(path), path) }
        selection.assertShows(WorkspaceSelection.Page("hero"))
    }

    @Test
    fun withoutAWorkspaceNothingOpens() {
        val opening = PlaceOpening()
        assertFalse(opening.canOpen(CommandTarget.Page("hero")))
        assertFalse(opening.open(CommandTarget.Page("hero")))
        assertFalse(opening.open(RelationPlace.CustomEvent("Hit")))
        assertFalse(opening.open(HealthFindingPlace.GameSettings))
        assertFalse(opening.openPath("src/commonMain/composeResources/drawable/ball.png"))
    }
}
