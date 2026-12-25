/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.names

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.project.CheckProject
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.isMissingName
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class NameToolsTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        states = listOf("idle", "angry"),
        properties = listOf(PropertyDefinition.Number("speed", 3f)),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SwitchState("angry"), BlockDefinition.StartTimer("spawn"), RoutineBlock.StartRoutine("patrol"), BlockDefinition.CallBlock("explode"),
                    BlockDefinition.GoToScene("other"), BlockDefinition.PlaySound(SoundValue.Fixed(SOUND)), BlockDefinition.SendEvent("Hit"), BlockDefinition.ChangeNumber("speed"),
                    BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Smith")), ConversationBlock.StartConversation("Greeting"), BlockDefinition.If(ConditionDefinition.Beat("Opening")), BlockDefinition.End,
                ),
            ),
            EventDefinition(EventType.ROUTINE, routine = "patrol"),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "explode"),
        ),
    )
    private val bat = ActorTypeDefinition("Bat", parent = "Enemy")

    private suspend fun TestScope.executor(): CommandExecutor {
        val root = testDirectory()
        fun sounds() = File(root, "src/commonMain/composeResources/files").walkTopDown().filter { it.isFile && it.extension == "wav" }.map { "files/" + it.relativeTo(File(root, "src/commonMain/composeResources/files")).invariantSeparatorsPath }.toList()
        File(root, "src/commonMain/composeResources/$SOUND").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(1))
        File(root, "screenplay/levels/cave.md").apply { parentFile.mkdirs() }.writeText("# Cave\n")
        val context = commandContext(enemy, bat, ManagerTypeDefinition("Game"), ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening"))), rootDirectory = root, scannedAudioFiles = { AudioFiles(sounds = sounds()) }, spriteFiles = SpriteFiles(), fontFiles = FontFiles())
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit"))
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Smith", "Enemy")))
        context.blockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting")))
        listOf("main", "other", "caves/first").forEach { context.scenes.write(it, "[]") }
        context.screenplay.refresh()
        return CommandExecutor(context, testScope())
    }

    private suspend fun CommandExecutor.tool(tool: String, kind: String, name: String, vararg more: Pair<String, String>): CommandOutcome =
        call(tool, buildJsonObject { (listOf("kind" to kind, "name" to name) + more).forEach { (key, value) -> put(key, value) } })

    /**
     * Each kind's name in the project, what finds it, a new name, and the commands that rename and delete it.
     */
    private class Case(val kind: String, val name: String, val newName: String, val renaming: String, val deleting: String, vararg val more: Pair<String, String>)

    private val cases = listOf(
        Case("actorType", "Bat", "Owl", "rename_actor_type", "delete_actor_type"),
        Case("managerType", "Game", "Rules", "rename_manager_type", "delete_manager_type"),
        Case("property", "speed", "pace", "edit_property", "remove_property", "of" to "Enemy"),
        Case("state", "angry", "furious", "rename_state", "delete_state", "of" to "Enemy"),
        Case("timer", "spawn", "appear", "rename_timer", "delete_timer", "of" to "Enemy"),
        Case("routine", "patrol", "wander", "rename_routine", "delete_routine", "of" to "Enemy"),
        Case("customBlock", "explode", "burst", "rename_custom_block", "delete_custom_block", "of" to "Enemy"),
        Case("customEvent", "Hit", "Strike", "rename_custom_event", "delete_custom_event"),
        Case("castMember", "Smith", "Farrier", "rename_cast_member", "delete_cast_member"),
        Case("conversation", "Greeting", "Welcome", "rename_conversation", "delete_conversation"),
        Case("beat", "Opening", "Dawn", "rename_beat", "delete_beat"),
        Case("scene", "other", "caves/other", "rename_scene", "delete_scene"),
        Case("page", "levels/cave", "levels/den", "move_page", "delete_page"),
        Case("resource", SOUND, "files/sounds/bang.wav", "rename_resource", "delete_resource"),
        Case("folder", "caves", "dens", "rename_folder", "delete_folder", "group" to "scenes"),
    )

    @Test
    fun everyKindIsRenamedAndDeletedByTheCommandOfItsKind() = runTest {
        assertEquals(NamedSubjectKind.entries.size, cases.size)
        cases.forEach { case ->
            val executor = executor()
            fun undoing() = executor.history.value.nextUndoCommandName
            assertIs<CommandOutcome.Success>(executor.tool("rename", case.kind, case.name, "newName" to case.newName, *case.more), "${case.kind}")
            assertEquals(case.renaming, undoing())
            assertIs<CommandOutcome.Rejected>(executor.tool("find_usages", case.kind, case.name, *case.more), "The ${case.kind} is still called ${case.name}.")
            assertIs<CommandOutcome.Success>(executor.tool("delete", case.kind, case.newName, *case.more), "${case.kind}")
            assertEquals(case.deleting, undoing())
            assertIs<CommandOutcome.Rejected>(executor.tool("find_usages", case.kind, case.newName, *case.more), "The ${case.kind} is still there.")
        }
    }

    @Test
    fun usagesAreListedForWhatBlocksName() = runTest {
        val executor = executor()
        cases.filter { it.kind !in setOf("actorType", "managerType", "page", "folder") }.forEach { case ->
            val usages = assertIs<CommandOutcome.Success>(executor.tool("find_usages", case.kind, case.name, *case.more), case.kind).result
            assertEquals(listOf("Enemy#0"), (usages as JsonArray).map { it.jsonPrimitive.content }.filterNot { "declares" in it }.map { it.substringBefore('.') }.distinct(), case.kind)
        }
        val children = assertIs<CommandOutcome.Success>(executor.tool("find_usages", "actorType", "Enemy")).result
        assertEquals(listOf("Bat", "Smith"), (children as JsonArray).map { it.jsonPrimitive.content.substringBefore(' ') })
    }

    @Test
    fun deletingARoutineSaysWhatElseItChanged() = runTest {
        val executor = executor()
        executor.context.blockTypes!!.put(enemy.copy(events = enemy.events + EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.Kotlin("${RoutineNaming.generatedNamesOf("patrol").first()}()")))))
        val result = assertIs<CommandOutcome.Success>(executor.tool("delete", "routine", "patrol", "of" to "Bat")).result.toString()
        assertContains(result, "Enemy#0")
        assertContains(result, "Kotlin")
        val events = executor.context.blockTypes!!["Enemy"]!!.events
        assertFalse(events.any { it.type == EventType.ROUTINE }, "$events")
        assertContains(events[0].blocks, RoutineBlock.StartRoutine(""))
    }

    @Test
    fun whatWasJustWrittenToTheFilesIsKnown() = runTest {
        val root = testDirectory()
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        fun save(type: ActorTypeDefinition) = BlockTypeStore.open(root)!!.save(type, isReplacing = false)
        save(ActorTypeDefinition("Bat"))
        val executor = CommandExecutor(commandContext(blockTypes = blockTypesController(repository = BlockTypeStore.open(root)!!), rootDirectory = root), testScope())
        executor.context.scenes.write("other", "[]")
        assertEquals("[]", assertIs<CommandOutcome.Success>(executor.tool("find_usages", "scene", "other")).result.toString())
        save(ActorTypeDefinition("Owl", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.GoToScene("other"))))))
        assertContains(assertIs<CommandOutcome.Success>(executor.tool("find_usages", "scene", "other")).result.toString(), "Owl")
        save(ActorTypeDefinition("Hawk"))
        assertIs<CommandOutcome.Success>(executor.tool("rename", "actorType", "Hawk", "newName" to "Eagle"))
    }

    @Test
    fun theSameNameIsRefusedInOneWay() = runTest {
        cases.filter { it.kind != "folder" }.forEach { case ->
            val executor = executor()
            assertEquals(CommandProblem.NAME_UNCHANGED, assertIs<CommandOutcome.Rejected>(executor.tool("rename", case.kind, case.name, "newName" to case.name, *case.more), case.kind).rejection.reason, case.kind)
        }
    }

    @Test
    fun aFolderIsMovedPastOneInItsWay() = runTest {
        val executor = executor()
        listOf("levels", "dens", "levels/caves").forEach { executor.context.scenes.createFolder(it) }
        assertIs<CommandOutcome.Success>(executor.tool("rename", "folder", "caves", "newName" to "levels/dens", "group" to "scenes"))
        assertContains(executor.context.scenes.names(), "levels/dens/first")
        assertEquals(CommandProblem.FOLDER_INTO_ITSELF, assertIs<CommandOutcome.Rejected>(executor.tool("rename", "folder", "levels", "newName" to "levels/old", "group" to "scenes")).rejection.reason)
    }

    @Test
    fun aPropertyIsRenamedAndFoundWhereItComesFrom() = runTest {
        val executor = executor()
        assertEquals(1, (assertIs<CommandOutcome.Success>(executor.tool("find_usages", "property", "speed", "of" to "Bat")).result as JsonArray).size)
        assertIs<CommandOutcome.Success>(executor.tool("rename", "property", "speed", "newName" to "pace", "of" to "Bat"))
        assertEquals(listOf("pace"), executor.context.blockTypes!!["Enemy"]!!.properties.map { it.name })
    }

    @Test
    fun aFolderIsMovedAndRenamedAsOneStep() = runTest {
        val executor = executor()
        executor.context.scenes.createFolder("levels")
        assertIs<CommandOutcome.Success>(executor.tool("rename", "folder", "caves", "newName" to "levels/dens", "group" to "scenes"))
        assertContains(executor.context.scenes.names(), "levels/dens/first")
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertContains(executor.context.scenes.names(), "caves/first")
    }

    @Test
    fun whatDoesNotSayEnoughOrIsNotThereIsRefusedWithWhatToDo() = runTest {
        val executor = executor()
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.NAMED_WITHOUT_TYPE, "angry")), executor.tool("rename", "state", "angry", "newName" to "furious"))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.NAMED_WITHOUT_GROUP, "caves")), executor.tool("delete", "folder", "caves"))
        assertEquals(CommandOutcome.Rejected(Rejection(LookupProblem.ROUTINE_UNKNOWN_SIMILAR, "Enemy", "patrool", "patrol")), executor.tool("delete", "routine", "patrool", "of" to "Enemy"))
        assertEquals(emptyList(), executor.history.value.undoable)
    }

    @Test
    fun aNameThatIsGoneIsOneTheToolsFollowWhateverItsKind() = runTest {
        val executor = executor()
        // Nothing names a folder, so none is lost in the files.
        cases.filter { it.kind != "folder" }.forEach { case ->
            listOf("Nowhere", case.name.dropLast(1)).forEach { name ->
                val reason = assertIs<CommandOutcome.Rejected>(executor.tool("delete", case.kind, name, *case.more), "${case.kind} $name").rejection.reason
                assertTrue(reason.isMissingName, "${case.kind} $name: $reason")
            }
        }
    }

    @Test
    fun aNameLostInTheFilesIsReportedWithTheToolThatFollowsNames() = runTest {
        val executor = executor()
        suspend fun CommandContext.mistakes() = (assertIs<CommandOutcome.Success>(CheckProject.read(this, NoInput)).result as JsonPrimitive).content
        assertFalse("rename and delete tools" in executor.context.mistakes())
        mapOf("angry" to enemy.copy(states = listOf("idle", "furious")), "speed" to enemy.copy(properties = listOf(PropertyDefinition.Number("pace"))), "explode" to enemy.copy(events = enemy.events.dropLast(1))).forEach { (lost, type) ->
            executor.context.blockTypes!!.put(type)
            val mistakes = executor.context.mistakes()
            assertContains(mistakes, lost)
            assertContains(mistakes, "rename and delete tools")
        }
    }

    private companion object {
        const val SOUND = "files/sounds/hit.wav"
    }

    @Test
    fun aFolderOfCustomEventsIsMovedAndDeletedByItsGroup() = runTest {
        val executor = executor()
        val types = executor.context.blockTypes!!
        types.putCustomEvent(CustomEventDefinition("Won", folder = "endings"))
        types.createFolder(DefinitionKinds.CUSTOM_EVENTS, "story")
        assertIs<CommandOutcome.Success>(executor.tool("rename", "folder", "endings", "newName" to "story/ends", "group" to "customEvents"))
        assertEquals("story/ends", types.customEvent("Won")?.folder)
        assertIs<CommandOutcome.Success>(executor.tool("delete", "folder", "story", "group" to "customEvents"))
        assertEquals(listOf("Hit"), types.customEvents.value.map { it.name })
    }
}
