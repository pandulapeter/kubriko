/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.conversations

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class ConversationCommandsTest {
    private val villager = ActorTypeDefinition("Villager")
    private val guard = ActorTypeDefinition("Guard")
    private val smith = CastMemberDefinition("Smith", "Villager")
    private val greeting = EventDefinition(
        EventType.CONVERSATION,
        name = "Greeting",
        otherActorType = "Villager",
        blocks = listOf(
            ConversationBlock.Section("Again"),
            ConversationBlock.Say(Speaker.Member("Smith"), "Good day"),
            ConversationBlock.Choice("Work"),
            ConversationBlock.GoToSection("Again"),
            BlockDefinition.End,
        ),
    )
    private val farewell = EventDefinition(EventType.CONVERSATION, name = "Farewell", blocks = listOf(ConversationBlock.Say(text = "Dusk falls.")))
    private val player = ActorTypeDefinition(
        "Player",
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Villager", blocks = listOf(ConversationBlock.StartConversation("Greeting", ConversationPartner.OTHER))),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Conversation(conversation = "Greeting")), ConversationBlock.EndConversation, BlockDefinition.End)),
        ),
    )

    private fun TestScope.context(): CommandContext = commandContext(villager, guard, player, ManagerTypeDefinition("Game")).also { context ->
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = listOf(smith))
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(greeting, farewell))
    }

    private fun CommandContext.conversations() = blockTypes!!.model.value.conversations

    private fun CommandContext.greeting() = conversations().single { it.name == "Greeting" }

    private fun CommandContext.playerBlocks() = blockTypes!!["Player"]!!.events.map { it.blocks }

    private fun adding(name: String?, type: EventType = EventType.CONVERSATION, typeName: String = Conversations.TYPE_NAME) = AddEvent.Input(typeName, type, name = name)

    @Test
    fun aConversationIsAddedUnderANameNoOtherHas() = runTest {
        val context = context()
        val names = context.assertRoundTrip(Invocation(AddEvent, adding("Haggling"))) { context.conversations().map { it.name } }
        assertEquals(setOf<String?>("Farewell", "Greeting", "Haggling"), names.toSet())
        assertEquals(Rejection(NameProblem.CONVERSATION_TAKEN), AddEvent.validate(context, adding("GREETING")))
        assertNull(AddEvent.validate(context, adding("Smith")), "It shares its name with nothing else.")
    }

    @Test
    fun conversationsAreNoEventsOfATypeAndNoOtherEventsAreAmongThem() = runTest {
        val context = context()
        assertEquals(Rejection(PlacementProblem.EVENT_CONVERSATION_IN_TYPE), AddEvent.validate(context, adding("Haggling", typeName = "Game")))
        assertEquals(Rejection(PlacementProblem.EVENT_CONVERSATION_IN_TYPE), AddEvent.validate(context, adding("Haggling", typeName = "Player")))
        assertEquals(Rejection(CommandProblem.CONVERSATIONS_ONLY), AddEvent.validate(context, adding(null, EventType.EVERY_FRAME)))
        assertEquals(Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS), AddEvent.validate(context, adding("Haggling", typeName = ProjectCustomBlocks.TYPE_NAME)))
    }

    @Test
    fun renamingAConversationReachesTheBlocksNamingIt() = runTest {
        val context = context()
        val (names, blocks) = context.assertRoundTrip(Invocation(RenameConversation, RenameConversation.Input("Greeting", "Welcome"))) { context.conversations().map { it.name }.toSet() to context.playerBlocks() }
        assertEquals(setOf<String?>("Farewell", "Welcome"), names)
        assertEquals(ConversationBlock.StartConversation("Welcome", ConversationPartner.OTHER), blocks[0].single())
        assertEquals(ConditionDefinition.Conversation(conversation = "Welcome"), (blocks[1].first() as BlockDefinition.If).condition)
        assertEquals(Rejection(NameProblem.CONVERSATION_TAKEN), RenameConversation.validate(context, RenameConversation.Input("Welcome", "FAREWELL")))
        assertEquals(LookupProblem.CONVERSATION_UNKNOWN, RenameConversation.validate(context, RenameConversation.Input("Haggling", "Trade"))?.reason)
    }

    private fun CommandContext.namingSection(name: String) =
        Invocation(EditBlock, EditBlock.Input(Conversations.TYPE_NAME, conversations().indexOfFirst { it.name == "Greeting" }, blockIndex = 0, ConversationBlock.Section(name)))

    private fun CommandContext.sectionsNamed() = greeting().blocks.mapNotNull { block ->
        when (block) {
            is ConversationBlock.Section -> block.name
            is ConversationBlock.GoToSection -> block.name
            else -> null
        }
    }

    @Test
    fun whatGoesToASectionFollowsItsNameAndAnUndoBringsBackOnlyWhatFollowed() = runTest {
        val context = context()
        assertEquals(listOf("Once", "Once"), context.assertRoundTrip(context.namingSection("Once")) { context.sectionsNamed() })
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(greeting.copy(blocks = greeting.blocks + ConversationBlock.GoToSection("Later"))))
        assertEquals(listOf("Later", "Later", "Later"), context.assertRoundTrip(context.namingSection("Later")) { context.sectionsNamed() })
    }

    @Test
    fun aSectionsNameTypedLetterByLetterIsFollowedAsOneStep() = runTest {
        val context = context()
        val executor = CommandExecutor(context, testScope())
        listOf("Agai", "Aga", "Agate").forEach { assertIs<CommandOutcome.Success>(executor.execute(context.namingSection(it))) }
        assertEquals(listOf("Agate", "Agate"), context.sectionsNamed())
        assertEquals(1, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        assertEquals(listOf("Again", "Again"), context.sectionsNamed())
        executor.step(isUndo = false)
        assertEquals(listOf("Agate", "Agate"), context.sectionsNamed())
    }

    @Test
    fun aSectionLeftWithoutANameTakesNothingAlong() = runTest {
        val context = context()
        assertEquals(listOf("", "Again"), context.assertRoundTrip(context.namingSection("")) { context.sectionsNamed() })
    }

    @Test
    fun thePagesMentioningAConversationFollowItsNameAndAnAgentHearsOfThem() = runTest {
        val context = context()
        fun page() = File(context.project.rootDirectory, "screenplay/README.md").readText()
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nThe [greeting](../.kubriko/conversations/Greeting.json) of the [smith](../.kubriko/cast/Smith.json).\n"))
        assertEquals(
            "# Game\n\nThe [greeting](../.kubriko/conversations/Welcome.json) of the [smith](../.kubriko/cast/Smith.json).\n",
            context.assertRoundTrip(Invocation(RenameConversation, RenameConversation.Input("Greeting", "Welcome"))) { page() },
        )
        val executor = CommandExecutor(context, testScope())
        listOf(Triple("conversation", "Welcome", "Haggling"), Triple("castMember", "Smith", "Ironsmith")).forEach { (kind, name, newName) ->
            val arguments = buildJsonObject {
                put("kind", kind)
                put("name", name)
                put("newName", newName)
            }
            val result = assertIs<CommandOutcome.Success>(executor.call("rename", arguments), kind).result.jsonObject
            assertEquals(listOf("screenplay/README.md"), result.getValue("mentionedIn").jsonArray.map { it.jsonPrimitive.content }, kind)
        }
    }

    @Test
    fun aCopiedConversationMayShareItsNameWithACustomBlock() = runTest {
        val context = context()
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.PROJECT_BLOCKS, put = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "haggling")))
        val copied = Invocation(InsertEvent, InsertEvent.Input(Conversations.TYPE_NAME, 0, farewell.copy(name = "Haggling")))
        assertEquals(setOf<String?>("Farewell", "Greeting", "Haggling"), context.assertRoundTrip(copied) { context.conversations().map { it.name }.toSet() })
    }

    @Test
    fun deletingAConversationTakesTheBlocksNamingItWithIt() = runTest {
        val context = context()
        val (names, blocks) = context.assertRoundTrip(Invocation(DeleteConversation, DeleteConversation.Input("Greeting"))) { context.conversations().map { it.name } to context.playerBlocks() }
        assertEquals(listOf<String?>("Farewell"), names)
        assertEquals(emptyList(), blocks[0])
        assertEquals(emptyList(), blocks[1].filter { it is BlockDefinition.If })
    }

    @Test
    fun aConversationIsDescribedAndABlankDescriptionIsNone() = runTest {
        val context = context()
        assertEquals("In the forge", context.assertRoundTrip(Invocation(SetConversationDescription, SetConversationDescription.Input("Greeting", "In the forge"))) { context.greeting().description })
        assertNull(context.assertRoundTrip(Invocation(SetConversationDescription, SetConversationDescription.Input("Greeting", " "))) { context.greeting().description })
    }

    @Test
    fun whatIsWrittenStaysWhenWhoeverSaysItIsDeleted() = runTest {
        val context = context()
        val said = context.assertRoundTrip(Invocation(DeleteCastMember, DeleteCastMember.Input("Smith"))) { context.greeting().blocks[1] as ConversationBlock.Say }
        assertEquals("Good day", said.text)
        assertNotEquals<Speaker>(Speaker.Member("Smith"), said.speaker)
        val withoutType = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Villager"))) { context.greeting() }
        assertEquals(null to 5, withoutType.otherActorType to withoutType.blocks.size)
    }

    @Test
    fun aConversationFollowsItsSpeakersAndItsPartnersType() = runTest {
        val context = context()
        assertEquals(Speaker.Member("Ironsmith"), context.assertRoundTrip(Invocation(RenameCastMember, RenameCastMember.Input("Smith", "Ironsmith"))) { (context.greeting().blocks[1] as ConversationBlock.Say).speaker })
        assertEquals("Citizen", context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Villager", "Citizen"))) { context.greeting().otherActorType })
    }

    @Test
    fun aBlockThatCantWorkInTheConversationIsRefused() = runTest {
        val context = context()
        fun problemOf(conversation: String, block: BlockDefinition, index: Int = 0) =
            AddBlock.validate(context, AddBlock.Input(Conversations.TYPE_NAME, context.conversations().indexOfFirst { it.name == conversation }, block, index))?.reason
        assertEquals(LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR, problemOf("Greeting", ConversationBlock.Say(Speaker.Member("Smit"), "Hm")))
        assertEquals(PlacementProblem.CONVERSATION_OTHER_WITHOUT_OTHER, problemOf("Farewell", ConversationBlock.Say(Speaker.Other, "Hm")))
        assertNull(problemOf("Greeting", ConversationBlock.Say(Speaker.Other, "Hm")))
        assertEquals(CommandProblem.SECTION_NAME_TAKEN, problemOf("Greeting", ConversationBlock.Section("Again")))
        assertEquals(PlacementProblem.SECTION_INSIDE_BLOCK, problemOf("Greeting", ConversationBlock.Section("Inside"), index = 3))
        assertEquals(LookupProblem.SECTION_UNKNOWN, problemOf("Farewell", ConversationBlock.GoToSection("Again")))
        assertEquals(CommandProblem.CONVERSATION_TIMER, problemOf("Greeting", BlockDefinition.StartTimer("spawn", NumberValue.Fixed(1f))))
        assertEquals(PlacementProblem.BLOCK_WAIT_FOR_EVENT_IN_CONVERSATION, problemOf("Greeting", TimeBlock.WaitForEvent()))
        assertNull(problemOf("Greeting", TimeBlock.WaitUntil(ConditionDefinition.Chance())))
        assertNull(problemOf("Farewell", ConversationBlock.GoToSection()), "What isn't chosen yet is allowed.")
    }

    @Test
    fun aConversationIsStartedWithAnActorLikeTheOneItIsHeldWith() = runTest {
        val context = context()
        fun problemOf(typeName: String, eventIndex: Int, block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input(typeName, eventIndex, block, index = 0))?.reason
        fun starting(conversation: String, with: ConversationPartner) = ConversationBlock.StartConversation(conversation, with)
        assertNull(problemOf("Player", 0, starting("Greeting", ConversationPartner.OTHER)))
        assertNull(problemOf("Player", 0, starting("Farewell", ConversationPartner.NONE)))
        assertEquals(CommandProblem.CONVERSATION_PARTNER_NOT_FITTING, problemOf("Player", 0, starting("Greeting", ConversationPartner.THIS)))
        assertEquals(CommandProblem.CONVERSATION_PARTNER_NOT_FITTING, problemOf("Player", 1, starting("Greeting", ConversationPartner.NONE)))
        assertEquals(PlacementProblem.CONVERSATION_WITH_OTHER_WITHOUT_OTHER, problemOf("Player", 1, starting("Greeting", ConversationPartner.OTHER)))
        assertEquals(LookupProblem.CONVERSATION_UNKNOWN_SIMILAR, problemOf("Player", 1, starting("Greetin", ConversationPartner.NONE)))
        assertEquals(PlacementProblem.BLOCK_OUTSIDE_CONVERSATION, problemOf("Player", 1, ConversationBlock.Choice("Work")))
    }
}
