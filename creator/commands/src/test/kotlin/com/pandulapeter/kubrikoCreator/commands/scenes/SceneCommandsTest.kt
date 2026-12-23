/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneChange
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SceneCommandsTest {
    private val ball = ActorTypeDefinition(name = "Ball", width = 30f, height = 40f)
    private val wall = SceneActorEntry("Wall", """{"body":{"position":{"x":1.0,"y":2.0}}}""", "wall")
    private val music = SceneActorEntry("Music", """{"volume":1.0}""", "music")

    @OptIn(EditorMutation::class)
    private fun TestScope.context(vararg actors: SceneActorEntry, audioFiles: AudioFiles? = null) = commandContext(ball, audioFiles = audioFiles).apply {
        scenes.write("main", SceneDocument.format(actors.toList()))
        scenes.takeChanges()
    }

    private fun CommandContext.main() = scenes.read("main")?.let(SceneDocument::parse)

    @Test
    fun scenesAreCreatedAndDeleted() = runTest {
        val context = context()
        context.assertRoundTrip(Invocation(CreateScene, CreateScene.Input("level-1"))) { context.scenes.names() }
        assertEquals(listOf("level-1", "main"), context.scenes.names())
        assertEquals("[]", context.scenes.read("level-1"))
        assertEquals(listOf("main"), context.assertRoundTrip(Invocation(DeleteScene, DeleteScene.Input("level-1"))) { context.scenes.names() })
        val created = SceneChange.Written("level-1", isNew = true)
        val deleted = SceneChange.Deleted("level-1")
        assertEquals(listOf(created, deleted, created, deleted, created, deleted), context.scenes.takeChanges())
    }

    @Test
    fun deletingASceneIsUndoneWithItsContent() = runTest {
        val context = context(wall, music)
        val before = context.scenes.read("main")
        DeleteScene.apply(context, DeleteScene.Input("main")).inverse!!.apply(context)
        assertEquals(before, context.scenes.read("main"))
    }

    @Test
    fun aSceneThatCantBeReadIsNotDeleted() = runTest {
        var isReadable = true
        val context = commandContext(ball, sceneReadText = { file -> if (isReadable) file.readText() else throw IOException("Locked.") })
        @OptIn(EditorMutation::class)
        context.scenes.write("main", "[]")
        val file = context.scenes.fileOf("main")
        file.setLastModified(file.lastModified() + 2_000)
        isReadable = false
        assertEquals(Rejection(CommandProblem.DOCUMENT_UNREADABLE, "main"), DeleteScene.apply(context, DeleteScene.Input("main", keepsUsages = true)).failure)
        assertTrue(file.isFile)
        assertEquals(listOf("main"), context.scenes.names())
    }

    @Test
    fun newScenesNeedAFreeValidNameAndValidContent() = runTest {
        val context = context()
        assertEquals(Rejection(NameProblem.SCENE_CHARACTERS), CreateScene.validate(context, CreateScene.Input("my level")))
        assertEquals(Rejection(CommandProblem.SCENE_NAME_TAKEN), CreateScene.validate(context, CreateScene.Input("MAIN")))
        assertEquals(Rejection(CommandProblem.SCENE_FOLDER_RESERVED, "build"), CreateScene.validate(context, CreateScene.Input("levels/build/1")))
        assertEquals(null, CreateScene.validate(context, CreateScene.Input("build")))
        assertEquals(null, CreateScene.validate(context, CreateScene.Input("builds/1")))
        assertEquals(Rejection(CommandProblem.SCENE_CONTENT_INVALID), CreateScene.validate(context, CreateScene.Input("other", "{}")))
        assertEquals(Rejection(LookupProblem.SCENE_MISSING, "other"), DeleteScene.validate(context, DeleteScene.Input("other")))
    }

    @Test
    fun createSceneDoesntOverwriteASceneMadeSinceTheRefresh() = runTest {
        val context = context()
        context.scenes.refresh()
        val main = context.scenes.read("main")
        val handMade = File(context.scenes.fileOf("main").parentFile, "level.json").apply { writeText("[{}]") }
        val executor = CommandExecutor(context, testScope())
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.SCENE_NAME_TAKEN)), executor.execute(Invocation(CreateScene, CreateScene.Input("level"))))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.SCENE_NAME_TAKEN)), executor.execute(Invocation(RenameScene, RenameScene.Input("main", "LEVEL"))))
        assertEquals("[{}]", handMade.readText())
        assertEquals(main, context.scenes.read("main"))
    }

    @Test
    fun blockBuiltActorsArePlacedAtTheirActorTypesSize() = runTest {
        val context = context(wall)
        val actors = context.assertRoundTrip(Invocation(PlaceActor, PlaceActor.Input("main", "Ball", 5f, 6f, actorId = "ball"))) { context.main() }!!
        assertEquals(listOf(wall, SceneActorEntry("Ball", SceneDocument.blockBuiltState(5f, 6f, 30f, 40f), "ball")), actors)
        val newId = PlaceActor.apply(context, PlaceActor.Input("main", "Ball", 0f, 0f)).result.jsonObject.getValue("actorId").jsonPrimitive.content
        assertEquals(listOf("wall", "ball", newId), context.main()!!.map { it.id })
        assertEquals(Rejection(CommandProblem.ACTOR_ID_TAKEN, "wall"), PlaceActor.validate(context, PlaceActor.Input("main", "Ball", 0f, 0f, actorId = "wall")))
        assertEquals(Rejection(CommandProblem.ACTOR_ID_INVALID, "a b"), PlaceActor.validate(context, PlaceActor.Input("main", "Ball", 0f, 0f, actorId = "a b")))
        assertEquals(Rejection(CommandProblem.ACTOR_ID_LETTER_BEYOND_A_TO_Z, "labda-1á"), PlaceActor.validate(context, PlaceActor.Input("main", "Ball", 0f, 0f, actorId = "labda-1á")))
        assertEquals(Rejection(CommandProblem.ACTOR_ID_EMPTY), PlaceActor.validate(context, PlaceActor.Input("main", "Ball", 0f, 0f, actorId = "")))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wall"), PlaceActor.validate(context, PlaceActor.Input("main", "Wall", 0f, 0f)))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), PlaceActor.validate(context, PlaceActor.Input("main", "Ball", Float.NaN, 0f)))
        assertEquals(Rejection(LookupProblem.SCENE_MISSING, "other"), PlaceActor.validate(context, PlaceActor.Input("other", "Ball", 0f, 0f)))
    }

    @Test
    fun actorsAreMovedAndRemovedAndComeBackWithTheirWholeState() = runTest {
        val context = context(wall, music)
        val moved = context.assertRoundTrip(Invocation(MoveActor, MoveActor.Input("main", "wall", 10f, 20f))) { context.main() }!!
        assertEquals(10f to 20f, SceneDocument.positionOf(moved[0].state))
        assertEquals(listOf(moved[0]), context.assertRoundTrip(Invocation(RemoveActor, RemoveActor.Input("main", "music"))) { context.main() })
        assertEquals(listOf(music, moved[0]), context.assertRoundTrip(Invocation(RestoreActor, RestoreActor.Input("main", 0, music.typeId, music.state, "music"))) { context.main() })
    }

    @Test
    fun actorsAreReorderedAndPutBackInTheirPlace() = runTest {
        val context = context(wall, music)
        assertEquals(listOf(music, wall), context.assertRoundTrip(Invocation(MoveActorOrder, MoveActorOrder.Input("main", "wall", 1))) { context.main() })
        assertEquals(listOf(wall, music), context.assertRoundTrip(Invocation(MoveActorOrder, MoveActorOrder.Input("main", "music", 1))) { context.main() })
        assertEquals(Rejection(LookupProblem.INDEX_INVALID, "2", "1"), MoveActorOrder.validate(context, MoveActorOrder.Input("main", "wall", 2)))
        assertEquals(Rejection(LookupProblem.INDEX_INVALID, "-1", "1"), MoveActorOrder.validate(context, MoveActorOrder.Input("main", "wall", -1)))
        assertEquals(Rejection(LookupProblem.SCENE_ACTOR_MISSING, "main", "ghost"), MoveActorOrder.validate(context, MoveActorOrder.Input("main", "ghost", 0)))
    }

    @Test
    fun whatGoesLastGoesAfterTheActorsAddedOrRemovedWhileItWaits() = runTest {
        val context = context(wall, music)
        val refused = mutableListOf<Rejection>()
        val executor = CommandExecutor(context, testScope(), onRejected = { refused += it })
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(gatedChange(gate))
        executor.dispatch(Invocation(RestoreActor, RestoreActor.Input("main", 2, "Wall", "{}", "late")))
        executor.dispatch(Invocation(MoveActorOrder, MoveActorOrder.Input("main", "wall")))
        executor.dispatch(Invocation(RemoveActors, RemoveActors.Input("main", listOf("music", "late"))))
        executor.dispatch(Invocation(RestoreActors, RestoreActors.Input("main", listOf("copy", "other").map { RestoreActors.Restored(typeId = "Wall", state = "{}", actorId = it) })))
        assertEquals(listOf(wall, music), context.main())
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(emptyList(), refused)
        assertEquals(listOf("wall", "copy", "other"), context.main()?.map { it.id })
        repeat(2) { executor.undo() }
        assertEquals(listOf("music", "late", "wall"), context.main()?.map { it.id })
    }

    @Test
    fun actorChangesAreValidated() = runTest {
        val context = context(wall, music)
        assertEquals(Rejection(LookupProblem.SCENE_ACTOR_MISSING, "main", "ghost"), RemoveActor.validate(context, RemoveActor.Input("main", "ghost")))
        assertEquals(Rejection(CommandProblem.SCENE_ACTOR_WITHOUT_POSITION, "music"), MoveActor.validate(context, MoveActor.Input("main", "music", 0f, 0f)))
        assertEquals(Rejection(CommandProblem.ACTOR_ID_TAKEN, "wall"), RestoreActor.validate(context, RestoreActor.Input("main", 0, "Wall", "{}", "wall")))
        assertEquals(Rejection(LookupProblem.INDEX_INVALID, "3", "2"), RestoreActor.validate(context, RestoreActor.Input("main", 3, "Wall", "{}")))
        assertEquals(Rejection(CommandProblem.SCENE_CONTENT_INVALID), RestoreActor.validate(context, RestoreActor.Input("main", 0, "Wall", "[]")))
        @OptIn(EditorMutation::class)
        context.scenes.write("main", "broken")
        assertEquals(Rejection(CommandProblem.SCENE_INVALID, "main"), RemoveActor.validate(context, RemoveActor.Input("main", "wall")))
    }

    @Test
    fun sceneSettingsAreAddedAtTheEndWhenTheSceneHasNone() = runTest {
        val context = context(wall)
        val actors = context.assertRoundTrip(Invocation(SetSceneSettings, SetSceneSettings.Input("main", width = 800f, backgroundColor = 0xFF000000L))) { context.main() }!!
        assertEquals(listOf("Wall", "SceneSettings"), actors.map { it.typeId })
        assertEquals(SceneSettingsState.Values(width = 800f, backgroundColor = 0xFF000000L), SceneSettingsState.read(actors[1].state))
    }

    @Test
    fun existingSceneSettingsChangeInPlaceAndOnlyWhatIsGiven() = runTest {
        val settings = SceneActorEntry("SceneSettings", SceneSettingsState.withChanges(x = 1f, cameraX = 2f))
        val context = context(settings, wall)
        val actors = context.assertRoundTrip(Invocation(SetSceneSettings, SetSceneSettings.Input("main", y = 5f, height = 100f, cameraY = -3f, fitsView = true))) { context.main() }!!
        assertEquals(listOf("SceneSettings", "Wall"), actors.map { it.typeId })
        assertEquals(SceneSettingsState.Values(x = 1f, y = 5f, height = 100f, cameraX = 2f, cameraY = -3f, fitsView = true), SceneSettingsState.read(actors[0].state))
    }

    @Test
    fun sceneSettingsAreValidated() = runTest {
        val context = context()
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), SetSceneSettings.validate(context, SetSceneSettings.Input("main", cameraX = Float.POSITIVE_INFINITY)))
        assertEquals(Rejection(CommandProblem.SIZE_INVALID), SetSceneSettings.validate(context, SetSceneSettings.Input("main", width = 0f)))
        assertEquals(Rejection(LookupProblem.SCENE_MISSING, "other"), SetSceneSettings.validate(context, SetSceneSettings.Input("other")))
    }

    @Test
    fun aScenesMusicIsSetAndClearedAndMustExist() = runTest {
        val context = context(wall, audioFiles = AudioFiles(music = listOf("files/music/theme.mp3")))
        val actors = context.assertRoundTrip(Invocation(SetSceneSettings, SetSceneSettings.Input("main", music = "files/music/theme.mp3"))) { context.main() }!!
        assertEquals("files/music/theme.mp3", SceneSettingsState.read(actors[1].state).music)
        val cleared = context.assertRoundTrip(Invocation(SetSceneSettings, SetSceneSettings.Input("main", music = ""))) { context.main() }!!
        assertEquals("", SceneSettingsState.read(cleared[1].state).music)
        assertEquals(
            Rejection(LookupProblem.MUSIC_MISSING, "files/music/ghost.mp3"),
            SetSceneSettings.validate(context, SetSceneSettings.Input("main", music = "files/music/ghost.mp3")),
        )
    }

    @Test
    fun renamingAnActorTypeRenamesItsActorsInEveryScene() = runTest {
        val context = context(SceneActorEntry("Ball", "{}"), wall)
        val actors = context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Ball", "Puck"))) { context.main() }!!
        assertEquals(listOf("Puck", "Wall"), actors.map { it.typeId })
        assertEquals(List(3) { SceneChange.Written("main", isNew = false) }, context.scenes.takeChanges())
        assertNull(context.blockTypes!!["Ball"])
    }

    @Test
    @OptIn(EditorMutation::class)
    fun sceneSettingsWrittenByHandComeBackAsTheyWere() = runTest {
        val written = """{"body":{"position":{"x":"left","y":2.0},"size":{"width":-5.0,"height":100.0}},"music":"files/music/gone.mp3","fitsView":false}"""
        val context = context(SceneActorEntry("SceneSettings", written), wall, audioFiles = AudioFiles(music = listOf("files/music/theme.mp3")))
        val inputs = listOf(
            SetSceneSettings.Input("main", x = 5f),
            SetSceneSettings.Input("main", width = 800f),
            SetSceneSettings.Input("main", backgroundColor = 0xFF000000L, cameraY = 3f),
            SetSceneSettings.Input("main", music = "files/music/theme.mp3"),
            SetSceneSettings.Input("main", fitsView = true),
        )
        inputs.forEach { input ->
            context.assertRoundTrip(Invocation(SetSceneSettings, input)) { context.main()!!.map { it.state } }
            context.scenes.write("main", listOf(SceneActorEntry("SceneSettings", written), wall))
        }
    }
}
