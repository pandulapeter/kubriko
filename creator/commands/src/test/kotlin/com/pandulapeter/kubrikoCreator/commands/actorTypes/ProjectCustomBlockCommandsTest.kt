/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class ProjectCustomBlockCommandsTest {
    private val project = ProjectCustomBlocks.TYPE_NAME
    private val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", parameters = listOf(PropertyDefinition.Number("turns", 2f)))
    private val callsSpin = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("spin", arguments = listOf(BlockArgument.Number("turns", NumberValue.Fixed(3f))))))
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("health")), events = listOf(callsSpin))
    private val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")))

    private fun TestScope.context(vararg blocks: EventDefinition): CommandContext = commandContext(enemy, game).also { context ->
        blocks.forEach { context.blockTypes!!.putProjectBlock(it) }
    }

    private fun CommandContext.callOf(typeName: String) = blockTypes!![typeName]!!.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.CallBlock>().single()

    @Test
    fun theProjectTakesNewCustomBlocksAndOnlyThose() = runTest {
        val context = context()
        val added = context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input(project, EventType.CUSTOM_BLOCK, name = "spin"))) { context.blockTypes!!.projectBlocks.value.map { it.name } }
        assertEquals(listOf("spin"), added)
        assertEquals(Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS), AddEvent.validate(context, AddEvent.Input(project, EventType.EVERY_FRAME)))
    }

    @Test
    fun itsBlocksSeeWhatEveryActorTypeHasAndManagersButNoTimer() = runTest {
        val context = context(spin)
        assertNull(AddBlock.validate(context, AddBlock.Input(project, 0, BlockDefinition.ChangeNumber("score", manager = "Game", by = NumberValue.Property("turns")))))
        assertNotNull(AddBlock.validate(context, AddBlock.Input(project, 0, BlockDefinition.ChangeNumber("health", by = NumberValue.Fixed(1f)))), "No Actor type's Property is in reach.")
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_TIMER), AddBlock.validate(context, AddBlock.Input(project, 0, BlockDefinition.StartTimer("t"))))
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_KOTLIN_BODY), SetCustomBlockKotlinBody.validate(context, SetCustomBlockKotlinBody.Input(project, "spin", isKotlin = true)))
    }

    @Test
    fun anActorTypeCallsOneButAManagerTypeDoesNotAndNamesStayApart() = runTest {
        val context = context(spin)
        assertNull(AddBlock.validate(context, AddBlock.Input("Enemy", 0, BlockDefinition.CallBlock("spin"))))
        assertNotNull(AddEvent.validate(context, AddEvent.Input("Enemy", EventType.CUSTOM_BLOCK, name = "spin")))
        val withOwn = context(spin).also { AddEvent.apply(it, AddEvent.Input("Enemy", EventType.CUSTOM_BLOCK, name = "dash")) }
        assertNotNull(AddEvent.validate(withOwn, AddEvent.Input(project, EventType.CUSTOM_BLOCK, name = "dash")))
    }

    @Test
    fun renamingOrDeletingOneReachesTheCallsOfEveryActorType() = runTest {
        val context = context(spin)
        context.assertRoundTrip(Invocation(RenameCustomBlock, RenameCustomBlock.Input(project, "spin", "twirl"))) { context.blockTypes!!.projectBlocks.value.map { it.name } to context.callOf("Enemy").block }
        RenameCustomBlock.apply(context, RenameCustomBlock.Input(project, "spin", "twirl"))
        assertEquals("twirl", context.callOf("Enemy").block)
        AddParameter.apply(context, AddParameter.Input("Enemy", "twirl", PropertyDefinition.Toggle("isFast")))
        assertEquals(listOf("turns", "isFast"), context.blockTypes!!.projectBlocks.value.single { it.name == "twirl" }.parameters.map { it.name }, "Changed through a caller, it is the project's that changes.")
        val deleted = context.assertRoundTrip(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(project, "twirl"))) { context.blockTypes!!.projectBlocks.value to context.blockTypes!!["Enemy"] }
        assertEquals(emptyList(), deleted.first)
        assertEquals(emptyList(), deleted.second!!.events.single().blocks, "Its calls go with it.")
    }

    @Test
    fun whatChangesTypesLeavesTheProjectAlone() = runTest {
        val context = context(spin)
        assertNotNull(AddProperty.validate(context, AddProperty.Input(project, PropertyDefinition.Number("x"))))
        assertNotNull(RenameActorType.validate(context, RenameActorType.Input(project, "Other")))
        assertNotNull(RenameManagerType.validate(context, RenameManagerType.Input(project, "Other")))
        assertNotNull(ConvertToCode.validate(context, ConvertToCode.Input(project)))
    }

    @Test
    fun aNewActorTypeCallsOneButDoesNotDeclareOneOfItsName() = runTest {
        val context = context(spin)
        assertNull(CreateActorType.validate(context, ActorTypeDefinition("Bat", events = listOf(callsSpin))))
        assertNotNull(CreateActorType.validate(context, ActorTypeDefinition("Bat", events = listOf(spin))))
    }

    @Test
    fun renamedThroughACallerItIsCheckedAgainstEveryActorType() = runTest {
        val context = context(spin)
        CreateActorType.apply(context, ActorTypeDefinition("Wall", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "dash"))))
        assertNotNull(RenameCustomBlock.validate(context, RenameCustomBlock.Input("Enemy", "spin", "dash")))
        assertNull(RenameCustomBlock.validate(context, RenameCustomBlock.Input("Enemy", "spin", "twirl")))
    }

    @Test
    fun theNameOfAFileThatCantBeReadStaysTaken() = runTest {
        val repository = FakeBlockTypeRepository(listOf(enemy)).apply {
            unreadableFiles = listOf(UnreadableBlockTypeFile(DefinitionKinds.PROJECT_BLOCKS.pathOf("shake"), BlockTypeFileProblem.Unparsable("Broken.")))
        }
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        assertNotNull(AddEvent.validate(context, AddEvent.Input(project, EventType.CUSTOM_BLOCK, name = "shake")))
        assertNull(AddEvent.validate(context, AddEvent.Input(project, EventType.CUSTOM_BLOCK, name = "spin")))
        assertNotNull(CreateActorType.validate(context, ActorTypeDefinition("Bat", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "shake")))))
    }

    @Test
    fun theSharedCustomBlocksKeepTheirOrder() = runTest {
        val context = context(spin, EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble"))
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_NOT_MOVED), MoveEvent.validate(context, MoveEvent.Input(project, 0, 1)))
    }

    @Test
    fun whatTheProjectsCustomBlocksNameFollowsItsRename() = runTest {
        val context = commandContext(enemy, game, ActorTypeDefinition("Wall"))
        context.blockTypes!!.putProjectBlock(
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "explode",
                blocks = listOf(
                    BlockDefinition.ChangeNumber("score", manager = "Game"),
                    BlockDefinition.GoToScene("cave"),
                    BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")),
                    BlockDefinition.AddActor(ActorTypeValue.Fixed("Wall")),
                ),
            ),
        )
        listOf("files/scenes/cave.json" to "[]", "files/sounds/hit.wav" to "").forEach { (path, text) ->
            File(context.project.rootDirectory, "src/commonMain/composeResources/$path").apply { parentFile.mkdirs() }.writeText(text)
        }
        context.scenes.refresh()
        EditProperty.apply(context, EditProperty.Input("Game", "score", PropertyDefinition.Number("points")))
        RenameScene.apply(context, RenameScene.Input("cave", "grotto"))
        RenameResource.apply(context, RenameResource.Input("files/sounds/hit.wav", "files/sounds/bang.wav"))
        RenameActorType.apply(context, RenameActorType.Input("Wall", "Rock"))
        assertEquals(
            listOf(
                BlockDefinition.ChangeNumber("points", manager = "Game"),
                BlockDefinition.GoToScene("grotto"),
                BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/bang.wav")),
                BlockDefinition.AddActor(ActorTypeValue.Fixed("Rock")),
            ),
            context.blockTypes!!.projectBlocks.value.single().blocks,
        )
    }
}
