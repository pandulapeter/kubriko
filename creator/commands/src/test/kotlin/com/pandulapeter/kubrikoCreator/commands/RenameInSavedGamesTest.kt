/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Each rename and delete of something a saved game holds, noted in `.kubriko/saves.json` for the games saved before it.
 */
@OptIn(EditorMutation::class)
class RenameInSavedGamesTest {

    @Test
    fun everyRenameIsNotedAndUndoingItForgetsIt() = runTest {
        listOf<Pair<Invocation<*>, String>>(
            Invocation(RenameActorType, RenameActorType.Input("Villager", "Peasant")) to """{ "types": { "Peasant": "Villager" } }""",
            Invocation(RenameManagerType, RenameManagerType.Input("Story", "Saga")) to """{ "types": { "Saga": "Story" } }""",
            Invocation(RenameCastMember, RenameCastMember.Input("Baker", "Miller")) to """{ "types": { "Miller": "Baker" } }""",
            Invocation(EditProperty, EditProperty.Input("Story", "ore", PropertyDefinition.Number("iron"))) to """{ "properties": { "Story.iron": "ore" } }""",
            Invocation(RenameBeat, RenameBeat.Input("Opening", "Prologue")) to """{ "beats": { "Prologue": "Opening" } }""",
            Invocation(RenameScene, RenameScene.Input("levels/cave", "levels/mine")) to """{ "scenes": { "levels/mine": "levels/cave" } }""",
            Invocation(RenameResource, RenameResource.Input("files/sounds/hit.wav", "files/sounds/clang.wav")) to """{ "files": { "files/sounds/clang.wav": "files/sounds/hit.wav" } }""",
        ).forEach { (rename, expected) ->
            val context = context(isSaving = true)
            context.assertRoundTrip(rename) { context.saves() }
            assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(checkNotNull(context.saves())), rename.command.name)
        }
    }

    @Test
    fun aGameThatSavesNothingNotesNothing() = runTest {
        val context = context(isSaving = false)
        val rename = Invocation(RenameBeat, RenameBeat.Input("Opening", "Prologue"))
        assertEquals(null, rename.apply(context).failure)
        assertEquals(null, context.saves())
    }

    @Test
    fun aRenameThatCantBeNotedChangesNothing() = runTest {
        val context = context(isSaving = true)
        File(context.project.rootDirectory, SAVES).writeText("<<<<<<<")
        listOf(Invocation(RenameBeat, RenameBeat.Input("Opening", "Prologue")), Invocation(RenameActorType, RenameActorType.Input("Villager", "Peasant"))).forEach { rename ->
            assertEquals<Any?>(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, rename.apply(context).failure?.reason, rename.command.name)
        }
        assertEquals("Opening", context.requireType("Story").events.first().name)
        assertTrue(context.blockTypes!!["Villager"] != null)
        assertEquals("<<<<<<<", context.saves())
        assertFalse(File(context.project.rootDirectory, ".kubriko/actors/Peasant.json").exists())
    }

    @Test
    fun everyDeleteIsNotedAndUndoingItForgetsIt() = runTest {
        listOf<Pair<Invocation<*>, String>>(
            Invocation(DeleteActorType, DeleteActorType.Input("Villager")) to """{ "types": { "\tVillager": "Villager" } }""",
            Invocation(DeleteCastMember, DeleteCastMember.Input("Baker")) to """{ "types": { "\tBaker": "Baker" } }""",
            Invocation(RemoveProperty, RemoveProperty.Input("Story", "ore")) to """{ "properties": { "Story.\tore": "ore" } }""",
            Invocation(DeleteBeat, DeleteBeat.Input("Opening")) to """{ "beats": { "\tOpening": "Opening" } }""",
            Invocation(RemoveEvent, RemoveEvent.Input("Story", 0)) to """{ "beats": { "\tOpening": "Opening" } }""",
            Invocation(DeleteScene, DeleteScene.Input("levels/cave")) to """{ "scenes": { "\tlevels/cave": "levels/cave" } }""",
            Invocation(DeleteResource, DeleteResource.Input("files/sounds/hit.wav")) to """{ "files": { "\tfiles/sounds/hit.wav": "files/sounds/hit.wav" } }""",
        ).forEach { (delete, expected) ->
            val context = context(isSaving = true)
            context.assertRoundTrip(delete) { context.saves() }
            assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(checkNotNull(context.saves())), delete.command.name)
        }
    }

    @Test
    fun aDeleteInAGameThatSavesNothingNotesNothing() = runTest {
        val context = context(isSaving = false)
        listOf(Invocation(DeleteBeat, DeleteBeat.Input("Opening")), Invocation(DeleteScene, DeleteScene.Input("levels/cave"))).forEach { assertEquals(null, it.apply(context).failure) }
        assertEquals(null, context.saves())
    }

    @Test
    fun aDeleteThatCantBeNotedChangesNothing() = runTest {
        val context = context(isSaving = true)
        File(context.project.rootDirectory, SAVES).writeText("<<<<<<<")
        listOf(Invocation(DeleteBeat, DeleteBeat.Input("Opening")), Invocation(RemoveEvent, RemoveEvent.Input("Story", 0)), Invocation(DeleteScene, DeleteScene.Input("levels/cave"))).forEach { delete ->
            assertEquals<Any?>(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, delete.apply(context).failure?.reason, delete.command.name)
        }
        assertEquals("Opening", context.requireType("Story").events.first().name)
        assertEquals(listOf("levels/cave"), context.scenes.names())
    }

    @Test
    fun aBeatWhoseEventCantBeRemovedIsStillInSavedGames() = runTest {
        val context = context(isSaving = true, isLocked = true)
        assertFailsWith<IOException> { Invocation(RemoveEvent, RemoveEvent.Input("Story", 0)).apply(context) }
        assertEquals("Opening", context.requireType("Story").events.first().name)
        assertFalse("Opening" in context.saves().orEmpty())
    }

    private fun CommandContext.saves(): String? = File(project.rootDirectory, SAVES).takeIf { it.exists() }?.readText()

    /**
     * A project on disk with a story, a type, a member of the cast, and a Scene, saving the game or not.
     *
     * @param isLocked Whether no type can be changed any more.
     */
    private suspend fun TestScope.context(isSaving: Boolean, isLocked: Boolean = false): CommandContext {
        val root = testDirectory()
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        val ownWrites = OwnWrites()
        val store = checkNotNull(BlockTypeStore.open(root, ownWrites))
        val saving = EventDefinition(EventType.GAME_STARTED, blocks = listOf(SavingBlock.SaveGame, SavingBlock.LoadGame)).takeIf { isSaving }
        store.save(ManagerTypeDefinition("Story", properties = listOf(PropertyDefinition.Number("ore")), events = listOfNotNull(EventDefinition(EventType.BEAT, name = "Opening"), saving)))
        store.save(ActorTypeDefinition("Villager"))
        store.saveDefinition(DefinitionKinds.CAST, CastMemberDefinition("Baker", "Villager"))
        val controller = blockTypesController(repository = store)
        val locked = object : BlockTypes by controller {
            override fun put(definition: BlockTypeDefinition): Unit = throw IOException("The file is locked.")
        }
        val context = commandContext(blockTypes = if (isLocked) locked else controller, rootDirectory = root, ownWrites = ownWrites)
        context.scenes.write("levels/cave", "[]")
        File(context.scenes.resourcesDirectory, "files/sounds/hit.wav").apply { parentFile.mkdirs() }.writeText("")
        context.blockTypes!!.regenerate()
        context.blockTypes!!.awaitWrites()
        return context
    }

    private companion object {
        const val SAVES = ".kubriko/saves.json"
    }
}
