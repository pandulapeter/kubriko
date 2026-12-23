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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

/**
 * Undoing a rename after something else came to name what was renamed, as an agent's edit of a file does: it names the thing
 * by the name it has again, and doing it all again brings back what the agent wrote.
 */
@OptIn(EditorMutation::class)
class UndoRenameTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        states = listOf("wandering", "fleeing"),
        properties = listOf(PropertyDefinition.Number("speed", 3f)),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.StartTimer("spawn"), RoutineBlock.StartRoutine("patrol"))),
            EventDefinition(EventType.ROUTINE, routine = "patrol"),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(PropertyDefinition.Number("strength"))),
        ),
    )
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))

    private fun TestScope.project() = testDirectory().let { root ->
        val sounds = listOf(SOUND, NEW_SOUND)
        fun sound(path: String) = File(root, "src/commonMain/composeResources/$path")
        sound(SOUND).apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(1))
        commandContext(enemy, game, rootDirectory = root, scannedAudioFiles = { AudioFiles(sounds = sounds.filter { sound(it).exists() }, music = emptyList()) })
    }.also { context ->
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage"))))
        listOf("main", "levels/first").forEach { context.scenes.write(it, "[]") }
        context.page("hero", "# Hero\n")
    }

    private fun CommandContext.page(name: String, text: String) {
        File(project.rootDirectory, "screenplay/$name.md").apply { parentFile.mkdirs() }.writeText(text)
        screenplay.refresh()
    }

    private suspend fun CommandExecutor.assertStepped(isUndo: Boolean) = assertIs<CommandOutcome.Success>(step(isUndo))

    /**
     * Makes [rename], then [add], and checks that [read] finds [undone] after each undo and what [add] made after a redo.
     */
    private suspend fun <T> TestScope.assertFollowedBack(rename: Invocation<*>, undone: T, add: CommandContext.() -> Unit, read: CommandContext.() -> T) {
        val context = project()
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(rename))
        context.add()
        val added = context.read()
        executor.assertStepped(isUndo = true)
        assertEquals(undone, context.read(), "After undoing $rename")
        executor.assertStepped(isUndo = false)
        assertEquals(added, context.read(), "After redoing $rename")
        executor.assertStepped(isUndo = true)
        assertEquals(undone, context.read(), "After undoing $rename again")
    }

    /**
     * [assertFollowedBack] for a new type with one Event running one Block, which [blockNaming] makes naming a name.
     */
    private suspend fun TestScope.assertBlockFollowedBack(rename: Invocation<*>, oldName: String, newName: String, parent: String? = null, blockNaming: (String) -> BlockDefinition) {
        fun typeNaming(name: String) = ActorTypeDefinition("Added", parent = parent, events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(blockNaming(name)))))
        assertFollowedBack(rename, undone = typeNaming(oldName), add = { blockTypes!!.put(typeNaming(newName)) }) { blockTypes!!["Added"] }
    }

    @Test
    fun aBlockNamingTheNewNameFollowsItBack() = runTest {
        assertBlockFollowedBack(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe")), "Enemy", "Foe") { BlockDefinition.AddActor(ActorTypeValue.Fixed(it)) }
        assertBlockFollowedBack(Invocation(RenameManagerType, RenameManagerType.Input("Game", "Rules")), "Game", "Rules") { BlockDefinition.Log("{$it.score}") }
        assertBlockFollowedBack(Invocation(RenameScene, RenameScene.Input("main", "menu")), "main", "menu") { BlockDefinition.GoToScene(it) }
        assertBlockFollowedBack(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.SCENES, "levels", "worlds")), "levels/first", "worlds/first") { BlockDefinition.GoToScene(it) }
        assertBlockFollowedBack(Invocation(RenameResource, RenameResource.Input(SOUND, NEW_SOUND)), SOUND, NEW_SOUND) { BlockDefinition.PlaySound(SoundValue.Fixed(it)) }
        assertBlockFollowedBack(Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike")), "Hit", "Strike") { BlockDefinition.SendEvent(it) }
        assertBlockFollowedBack(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("harm"))), "damage", "harm") {
            BlockDefinition.SendEvent("Hit", arguments = listOf(BlockArgument.Number(it)))
        }
    }

    @Test
    fun aBlockOfTheFamilyNamingTheNewNameFollowsItBack() = runTest {
        assertBlockFollowedBack(Invocation(RenameState, RenameState.Input("Enemy", "fleeing", "running")), "fleeing", "running", parent = "Enemy") { BlockDefinition.SwitchState(it) }
        assertBlockFollowedBack(Invocation(RenameTimer, RenameTimer.Input("Enemy", "spawn", "appear")), "spawn", "appear", parent = "Enemy") { BlockDefinition.StartTimer(it) }
        assertBlockFollowedBack(Invocation(RenameRoutine, RenameRoutine.Input("Enemy", "patrol", "wander")), "patrol", "wander", parent = "Enemy") { RoutineBlock.StartRoutine(it) }
        assertBlockFollowedBack(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Enemy", "explode", "burst")), "explode", "burst", parent = "Enemy") { BlockDefinition.CallBlock(it) }
        assertBlockFollowedBack(Invocation(EditParameter, EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("power"))), "strength", "power", parent = "Enemy") {
            BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number(it)))
        }
        assertBlockFollowedBack(Invocation(EditProperty, EditProperty.Input("Enemy", "speed", PropertyDefinition.Number("pace", 3f))), "speed", "pace", parent = "Enemy") {
            BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Property(it))))
        }
    }

    @Test
    fun aSceneNamingTheNewNameFollowsItBackWithItsLineBreaks() = runTest {
        fun scene(type: String, property: String) = "[\r\n{\"typeId\":\"$type\",\"state\":\"{\\\"$property\\\":2}\",\"id\":\"a\"}\r\n]\r\n"
        assertFollowedBack(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe")), undone = scene("Enemy", "speed"), add = { scenes.write("added", scene("Foe", "speed")) }) { scenes.read("added") }
        assertFollowedBack(
            Invocation(EditProperty, EditProperty.Input("Enemy", "speed", PropertyDefinition.Number("pace", 3f))),
            undone = scene("Enemy", "speed"),
            add = { scenes.write("added", scene("Enemy", "pace")) },
        ) { scenes.read("added") }
    }

    @Test
    fun aSceneKeepingAValueByTheNewNameAlreadyIsLeftAsItWas() = runTest {
        val context = project()
        val executor = CommandExecutor(context, testScope())
        val left = "[{\"typeId\":\"Enemy\",\"state\":\"{\\\"pace\\\":2}\",\"id\":\"a\"}]"
        context.scenes.write("main", left)
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(EditProperty, EditProperty.Input("Enemy", "speed", PropertyDefinition.Number("pace", 3f)))))
        executor.assertStepped(isUndo = true)
        assertEquals(left, context.scenes.read("main"))
        executor.assertStepped(isUndo = false)
        executor.assertStepped(isUndo = true)
        assertEquals(left, context.scenes.read("main"))
    }

    @Test
    fun aChangeAfterWhichTheDiskCantBeReadStaysMadeAndIsUndoneByItsOwnInverse() = runTest {
        val unreadable = following("speed", "pace") { _, _ -> FollowedPlaces(onDisk = { throw IllegalStateException("Locked.") }) }
        val inverse = Invocation(RenameActorType, RenameActorType.Input("Foe", "Enemy"))
        assertSame(inverse, project().undoneByFollowing(unreadable) { Applied(inverse = inverse) }.inverse)
    }

    @Test
    fun anUndoCountsEvenIfAnActorAddedSinceCantFollowIt() = runTest {
        var isLocked = false
        val console = mutableListOf<ConsoleEntry>()
        val context = commandContext(
            enemy,
            sceneWriteText = { file, text -> if (isLocked) throw IllegalStateException("Locked.") else file.writeTextAtomically(text) },
            report = { console += it },
        )
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe"))))
        val added = """[{"typeId":"Foe","state":"{}","id":"a"}]"""
        context.scenes.write("added", added)
        isLocked = true
        executor.assertStepped(isUndo = true)
        assertEquals(enemy, context.blockTypes!!["Enemy"])
        assertEquals(added, context.scenes.read("added"))
        assertEquals(1, executor.history.value.redoable.size)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(CommandProblem.FAILED, isError = true, arguments = listOf("Locked."))), console)
    }

    /**
     * What the console says once names that [find] finds the places of are followed.
     */
    private suspend fun TestScope.reportedFollowing(find: CommandContext.() -> FollowedPlaces): List<ConsoleEntry> {
        val console = mutableListOf<ConsoleEntry>()
        val context = commandContext(enemy, report = { console += it })
        val applied = FollowNames.apply(context, FollowNames.Input(following("Enemy", "Foe") { _, _ -> find() }, left = emptySet()))
        assertEquals(true to null, applied.isUnchanged to applied.failure)
        return console
    }

    @Test
    fun whateverKeepsNamesFromFollowingIsToldButACancellation() = runTest {
        assertEquals(
            listOf<ConsoleEntry>(ConsoleEntry.Status(CommandProblem.FAILED, isError = true, arguments = listOf("Broken."))),
            reportedFollowing { throw IllegalStateException("Broken.") },
        )
        val vanished = reportedFollowing {
            scenes.write("gone", "[]")
            scenes.refresh()
            scenes.fileOf("gone").delete()
            FollowedPlaces(scenes = mapOf("gone" to "[ ]"))
        }
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(LookupProblem.SCENE_MISSING, isError = true, arguments = listOf("gone"))), vanished)
        assertFailsWith<CancellationException> { reportedFollowing { throw CancellationException("Cancelled.") } }
    }

    @Test
    fun aPageLinkingToTheNewNameFollowsItBack() = runTest {
        suspend fun assertLinkFollowedBack(rename: Invocation<*>, oldPath: String, newPath: String) =
            assertFollowedBack(rename, undone = "[It](../$oldPath)", add = { page("added", "[It](../$newPath)") }) { File(project.rootDirectory, "screenplay/added.md").readText() }
        assertLinkFollowedBack(Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe")), ".kubriko/actors/Enemy.json", ".kubriko/actors/Foe.json")
        val scenes = "src/commonMain/composeResources/files/scenes"
        assertLinkFollowedBack(Invocation(RenameScene, RenameScene.Input("main", "menu")), "$scenes/main.json", "$scenes/menu.json")
        val resources = "src/commonMain/composeResources"
        assertLinkFollowedBack(Invocation(RenameResource, RenameResource.Input(SOUND, NEW_SOUND)), "$resources/$SOUND", "$resources/$NEW_SOUND")
        assertFollowedBack(Invocation(MovePage, MovePage.Input("hero", "champion")), undone = "[It](hero.md)", add = { page("added", "[It](champion.md)") }) {
            File(project.rootDirectory, "screenplay/added.md").readText()
        }
    }

    private companion object {
        const val SOUND = "files/sounds/hit.wav"
        const val NEW_SOUND = "files/sounds/bang.wav"
    }
}
