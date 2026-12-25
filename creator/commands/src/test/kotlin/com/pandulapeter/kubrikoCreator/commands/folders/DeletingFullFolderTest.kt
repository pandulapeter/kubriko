/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeletingFullFolderTest {
    private val monster = ActorTypeDefinition(name = "Monster", folder = "enemies")
    private val bat = ActorTypeDefinition(
        name = "Bat",
        parent = "Monster",
        folder = "enemies/flying",
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Monster"))))),
    )
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Bat")), BlockDefinition.Stop(), BlockDefinition.Kotlin("println(Bat::class)"), BlockDefinition.GoToScene("levels/1")),
            ),
            EventDefinition(EventType.COLLISION, otherActorType = "Monster"),
        ),
    )

    private fun CommandContext.writeScene(name: String, text: String = """[{"typeId":"Bat","state":"{}"},{"typeId":"Ball","state":"{}"}]""") {
        File(project.rootDirectory, "src/commonMain/composeResources/files/scenes/$name.json").apply { parentFile.mkdirs() }.writeText(text)
        scenes.refresh()
    }

    private fun CommandContext.startingWith(firstScene: String) {
        File(project.rootDirectory, "build.gradle.kts").writeText("val gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        File(project.rootDirectory, "gradle.properties").writeText("game.name=Game\ngame.firstScene=$firstScene\n")
    }

    private fun CommandContext.files() = project.rootDirectory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(project.rootDirectory).invariantSeparatorsPath to it.readText() }

    private fun CommandContext.snapshot() = Triple(blockTypes!!.types.value, files(), blockTypes!!.folders.value[BlockTypeKind.ACTOR].orEmpty())

    private fun deleting(group: FolderGroup, path: String) = Invocation(DeleteFolder, DeleteFolder.Input(group, path))

    @Test
    fun aFolderOfActorTypesGoesWithItsFoldersAndWhatRefersToItAndIsUndoneByteForByte() = runTest {
        val context = commandContext(monster, bat, ball)
        context.writeScene("level")
        val after = context.assertRoundTrip(deleting(FolderGroup.ACTOR_TYPES, "enemies")) { context.snapshot() }
        val ballAfter = after.first.single()
        assertEquals(listOf(BlockDefinition.Stop(), BlockDefinition.Kotlin("println(Bat::class)"), BlockDefinition.GoToScene("levels/1")), ballAfter.events.single().blocks)
        assertEquals(emptySet(), after.third)
        DeleteFolder.apply(context, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "enemies"))
        assertEquals(listOf("Ball"), context.scenes.actors("level")!!.map { it.typeId })
    }

    @Test
    fun theUsagesListWhatIsInTheFolderAndWhatOutsideItRefersToItButNotWhatGoesWithIt() = runTest {
        val context = commandContext(monster, bat, ball)
        context.writeScene("level")
        val expected = listOf(
            "Bat is in folder enemies: it is deleted with the folder.",
            "Monster is in folder enemies: it is deleted with the folder.",
            "Ball#0.0 adds Bat: the Block is removed.",
            "Ball#0.2 names in Kotlin Bat: left as it is, so the build fails until it is changed.",
            "Scene level places Bat: its Actors are removed.",
            "Ball#1 collides with Monster: the Event is removed with its Blocks.",
        )
        assertEquals(expected, context.usagesOf(RelationSubject.Folder(FolderGroup.ACTOR_TYPES, "enemies")).map { it.toString() })
        val executor = CommandExecutor(context = context, scope = testScope())
        val result = assertIs<CommandOutcome.Success>(executor.call("delete_folder", buildJsonObject { put("group", "actorTypes"); put("path", "enemies") })).result.jsonObject
        assertEquals(expected.map { it.replace("Ball#0.2 names", "Ball#0.1 names") }, result.getValue("usages").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun aSceneIsWrittenAndKeptForUndoOnceHoweverManyOfItsTypesGo() = runTest {
        suspend fun deletingFolderOf(typeCount: Int): Pair<Int, Long> {
            var writes = 0
            val types = List(typeCount) { ActorTypeDefinition(name = "Enemy$it", folder = "enemies") }
            val context = commandContext(*types.toTypedArray(), ball, sceneWriteText = { file, text -> file.writeText(text).also { writes++ } })
            context.writeScene("level", List(500) { """{"typeId":"Enemy${it % typeCount}","state":"{}"}""" }.joinToString(",", "[", "]"))
            val inverse = checkNotNull(DeleteFolder.apply(context, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "enemies")).inverse)
            assertEquals(emptyList(), context.scenes.actors("level"))
            return writes to inverse.retainedBytes
        }
        val (writes, retainedBytes) = deletingFolderOf(typeCount = 1)
        val (writesOfMany, retainedBytesOfMany) = deletingFolderOf(typeCount = 30)
        assertEquals(1 to 1, writes to writesOfMany)
        assertTrue(retainedBytesOfMany < 2 * retainedBytes, "$retainedBytesOfMany bytes for 30 types, $retainedBytes for one.")
    }

    @Test
    fun aFolderWithTheTypeThatInteractsIsRefusedWhileATypeOutsideItNeedsIt() = runTest {
        val player = ActorTypeDefinition(name = "Player", folder = "cast", interacts = Interactor())
        val door = ActorTypeDefinition(name = "Door", events = listOf(EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(BlockDefinition.RemoveOther))))
        val input = DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "cast")
        assertEquals(Rejection(CommandProblem.INTERACTOR_USED, "Door", "Player"), DeleteFolder.validate(commandContext(player, door), input))
        val together = commandContext(player, door.copy(folder = "cast"))
        assertNull(DeleteFolder.validate(together, input))
        together.assertRoundTrip(Invocation(DeleteFolder, input)) { together.snapshot() }
        assertEquals(emptyList(), DeleteFolder.apply(together, input).let { together.blockTypes!!.types.value })
    }

    @Test
    fun aChildOutsideTheFolderKeepsWhatItInheritsFromAnActorTypeInIt() = runTest {
        val context = commandContext(monster.copy(width = 12f), bat.copy(folder = ""), ball)
        assertEquals(UsageEffect.INHERITED_COPIED, context.usagesOf(RelationSubject.Folder(FolderGroup.ACTOR_TYPES, "enemies")).first { it.kind == RelationKind.INHERITS_FROM }.effect)
        val after = context.assertRoundTrip(deleting(FolderGroup.ACTOR_TYPES, "enemies")) { context.blockTypes!!.actorType("Bat")!! }
        assertEquals(null to 12f, after.parent to after.width)
        assertNull(context.blockTypes!!["Monster"])
    }

    @Test
    fun aFolderWithAParentWhoseEventCantBeCopiedIsRefused() = runTest {
        fun ActorTypeDefinition.with(vararg blocks: BlockDefinition) = copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())))
        val context = commandContext(monster.with(BlockDefinition.Stop()), bat.copy(folder = "").with(BlockDefinition.WithActors("Ball"), BlockDefinition.RunParentEvent), ball)
        val refused = Rejection(CommandProblem.PARENT_EVENT_NOT_COPIED, "Monster", "Bat")
        assertEquals(refused, DeleteFolder.validate(context, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "enemies")))
    }

    @Test
    fun theTopOfAGroupIsNoFolderToDelete() = runTest {
        val context = commandContext(ball)
        assertEquals(Rejection(CommandProblem.FOLDER_TOP), DeleteFolder.validate(context, DeleteFolder.Input(FolderGroup.SCENES, "")))
    }

    @Test
    fun aFolderOfScenesGoesWithItsFoldersAndTheBlocksGoingToThem() = runTest {
        val context = commandContext(ball)
        listOf("levels/1", "levels/deep/2", "main").forEach { context.writeScene(it, "[]") }
        val after = context.assertRoundTrip(deleting(FolderGroup.SCENES, "levels")) {
            Triple(context.blockTypes!!.types.value, context.files(), context.foldersOf(FolderGroup.SCENES))
        }
        assertEquals(listOf("main"), context.scenes.names())
        assertEquals(emptySet(), after.third)
        assertTrue(BlockDefinition.GoToScene("levels/1") !in after.first.single().events.first().blocks)
    }

    @Test
    fun aFolderHoldingTheFirstSceneIsntDeletedAndLeavesEverythingAsItWas() = runTest {
        val context = commandContext(ball)
        listOf("levels/1", "levels/deep/2", "main").forEach { context.writeScene(it, "[]") }
        context.startingWith("levels/deep/2")
        assertTrue("The game's settings starts with Scene levels/deep/2: prevents deleting it." in context.usagesOf(RelationSubject.Folder(FolderGroup.SCENES, "levels")).map { it.toString() })
        val before = context.blockTypes!!.types.value to context.files()
        assertEquals(Rejection(CommandProblem.SCENE_IS_FIRST, "levels/deep/2"), DeleteFolder.apply(context, DeleteFolder.Input(FolderGroup.SCENES, "levels")).failure)
        assertEquals(before, context.blockTypes!!.types.value to context.files())
        assertEquals(listOf("levels/1", "levels/deep/2", "main"), context.scenes.names())
    }

    @Test
    fun aFolderOfPagesGoesWithItsImagesAndTheMentionsOfItsPagesBecomeText() = runTest {
        val context = commandContext()
        CreatePage.apply(context, CreatePage.Input("levels/cave", "# Cave\n\nDark.\n\n![Bats](cave-1.png)\n"))
        CreatePage.apply(context, CreatePage.Input("levels/deep/pit", "# Pit\n\nDeep.\n"))
        CreatePage.apply(context, CreatePage.Input("intro", "# Intro\n\nStarts in the [cave](levels/cave.md).\n"))
        File(context.project.rootDirectory, "screenplay/levels/cave-1.png").writeText("png")
        assertEquals(
            listOf(
                "screenplay/levels/cave.md is in folder levels: it is deleted with the folder.",
                "screenplay/levels/deep/pit.md is in folder levels: it is deleted with the folder.",
                "screenplay/levels/cave-1.png is in folder levels: it is deleted with the folder.",
                "screenplay/intro.md mentions Page levels/cave: the mention becomes plain text.",
            ),
            context.usagesOf(RelationSubject.Folder(FolderGroup.PAGES, "levels")).map { it.toString() },
        )
        val after = context.assertRoundTrip(deleting(FolderGroup.PAGES, "levels")) { context.files() to context.screenplay.scanFolders() }
        assertEquals(mapOf("screenplay/intro.md" to "# Intro\n\nStarts in the cave.\n"), after.first)
        assertEquals(emptySet(), after.second)
    }

    @Test
    fun anImageOnlyPagesOfTheFolderShowGoesWithThem() = runTest {
        val context = commandContext()
        CreatePage.apply(context, CreatePage.Input("levels/cave", "# Cave\n\n![Bats](cave-1.png)\n"))
        CreatePage.apply(context, CreatePage.Input("levels/pit", "# Pit\n\nAs dark as the cave.\n\n![Bats](cave-1.png)\n"))
        File(context.project.rootDirectory, "screenplay/levels/cave-1.png").writeText("png")
        val after = context.assertRoundTrip(deleting(FolderGroup.PAGES, "levels")) { context.files() }
        assertEquals(emptyMap(), after)
    }

    @Test
    fun aFolderLeftOnDiskByAFileNothingListsIsStillUndone() = runTest {
        val context = commandContext(ball)
        listOf("levels/1", "levels/deep/2", "main").forEach { context.writeScene(it, "[]") }
        File(context.project.rootDirectory, "src/commonMain/composeResources/files/scenes/levels/.DS_Store").writeText("")
        val after = context.assertRoundTrip(deleting(FolderGroup.SCENES, "levels")) { context.scenes.names() }
        assertEquals(listOf("main"), after)
    }

    @Test
    fun aSceneDeletedOutsideCreatorJustBeforeIsntInTheWay() = runTest {
        val context = commandContext(ball)
        listOf("levels/1", "levels/deep/2", "main").forEach { context.writeScene(it, "[]") }
        File(context.project.rootDirectory, "src/commonMain/composeResources/files/scenes/levels/1.json").delete()
        assertEquals(null, DeleteFolder.apply(context, DeleteFolder.Input(FolderGroup.SCENES, "levels")).failure)
        assertEquals(listOf("main"), context.scenes.names())
    }

    @Test
    fun anAiDeletingAFolderHearsWhichPagesMentionedWhatWasInIt() = runTest {
        val context = commandContext()
        CreatePage.apply(context, CreatePage.Input("levels/cave", "# Cave\n\nNext to the [pit](deep/pit.md).\n"))
        CreatePage.apply(context, CreatePage.Input("levels/deep/pit", "# Pit\n\nDeep.\n"))
        CreatePage.apply(context, CreatePage.Input("intro", "# Intro\n\nStarts in the [cave](levels/cave.md).\n"))
        val executor = CommandExecutor(context = context, scope = testScope())
        val result = assertIs<CommandOutcome.Success>(executor.call("delete_folder", buildJsonObject { put("group", "pages"); put("path", "levels") })).result.jsonObject
        assertEquals(listOf("screenplay/intro.md"), result.getValue("mentionedIn").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun anEmptyFolderIsDeletedWithTheFoldersInIt() = runTest {
        val context = commandContext(ball)
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "props"))
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "props/walls"))
        val after = context.assertRoundTrip(deleting(FolderGroup.ACTOR_TYPES, "props")) { context.blockTypes!!.folders.value[BlockTypeKind.ACTOR].orEmpty() }
        assertEquals(emptySet(), after)
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aFolderOfCustomEventsGoesWithWhatSendsAndReceivesThem() = runTest {
        val alarm = ActorTypeDefinition(
            name = "Alarm",
            events = listOf(
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Won"), BlockDefinition.Stop())),
            ),
        )
        val context = commandContext(alarm)
        listOf(CustomEventDefinition("Hit", folder = "combat"), CustomEventDefinition("Won", folder = "combat/end"), CustomEventDefinition("Lost")).forEach { context.blockTypes!!.putCustomEvent(it) }
        assertEquals(
            listOf("Hit is in folder combat: it is deleted with the folder.", "Won is in folder combat: it is deleted with the folder."),
            context.usagesOf(RelationSubject.Folder(FolderGroup.CUSTOM_EVENTS, "combat")).map { it.toString().removePrefix("custom Event ").removePrefix("Custom Event ") }.filter { "is in" in it },
        )
        val after = context.assertRoundTrip(deleting(FolderGroup.CUSTOM_EVENTS, "combat")) {
            Triple(context.blockTypes!!.customEvents.value.map { it.name }, context.blockTypes["Alarm"]!!.events, context.blockTypes.folders.value[DefinitionKinds.CUSTOM_EVENTS])
        }
        assertEquals(Triple(listOf("Lost"), listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop()))), emptySet()), after)
    }
}
