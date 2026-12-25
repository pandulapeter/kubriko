/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationCheck
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConversationsCodeTest {
    private val villager = ActorTypeDefinition("Villager")
    private val shop = ManagerTypeDefinition("Shop", properties = listOf(PropertyDefinition.Number("ore")))
    private val smith = CastMemberDefinition("Smith", "Villager", title = "The old smith", portrait = "drawable/smith-face.png")
    private val scope = BlockScope("Villager", managerTypes = listOf(shop), conversations = mapOf("Greeting" to null))

    private fun generate(vararg blocks: BlockDefinition, cast: List<CastMemberDefinition> = listOf(smith), otherActorType: String? = null) = ConversationsCode.generate(
        conversations = listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting", otherActorType = otherActorType, blocks = blocks.asList())),
        packageName = "com.example.game",
        actorTypeNames = listOf("Villager", "TownCrier"),
        managerTypes = listOf(shop),
        family = ActorTypeFamily(listOf(villager, ActorTypeDefinition("TownCrier")), cast = cast),
        customEvents = emptyList(),
        words = emptyList(),
    )

    @Test
    fun aConversationIsAFunctionPlayedByItsName() {
        val code = generate(ConversationBlock.Say(Speaker.Member("Smith"), "What?"))
        assertContains(code, "class GeneratedConversations(isInSceneEditor: Boolean = false) : GeneratedDialogue(isInSceneEditor) {")
        assertContains(code, "            \"Greeting\" -> _playGreeting(deltaTimeInMilliseconds)\n")
        assertContains(code, "        \"Greeting\" -> kotlin.collections.listOf(\"Smith\")\n")
        assertContains(code, "    private fun _playGreeting(")
        assertTrue(GeneratedFile.isUnchanged(code))
    }

    @Test
    fun aSpeakerIsWhoTheyAreToThePlayer() {
        assertContains(generate(ConversationBlock.Say(Speaker.Member("Smith"), "What?")), "GeneratedLineSpeaker(\"The old smith\", portrait = \"smith_face\", key = \"${ConversationTexts.keyOf("The old smith")}\")")
        assertContains(generate(ConversationBlock.Say(Speaker.Player, "Me?")), "GeneratedLineSpeaker(\"You\", key = \"${ConversationTexts.keyOf("You")}\")")
        assertContains(generate(ConversationBlock.Say(Speaker.Other, "Me?"), otherActorType = "Villager"), "_other(\"Villager\", \"${ConversationTexts.keyOf("Villager")}\")")
        assertContains(generate(ConversationBlock.Say(Speaker.Other, "Me?"), otherActorType = "TownCrier"), "_other(\"Town Crier\", \"${ConversationTexts.keyOf("Town Crier")}\")")
        assertContains(generate(cast = listOf(CastMemberDefinition("OldSmith", "Villager"))), "\"OldSmith\" -> GeneratedLineSpeaker(\"Old Smith\", key = \"${ConversationTexts.keyOf("Old Smith")}\")")
        assertContains(generate(ConversationBlock.Say(Speaker.Member("Nobody"), "Me?")), "_say(GeneratedLine(\"Me?\", key = \"${ConversationTexts.keyOf("Me?")}\"))")
    }

    @Test
    fun aLineShowsValuesInTheCodeAndInItsResource() {
        val code = generate(ConversationBlock.Say(text = "{Shop.ore} ore", seconds = NumberValue.Fixed(2f)))
        val value = Regex("GeneratedLine\\(\"\\$\\{(.+?)\\} ore\", key = \"text_1_s_ore_[0-9a-f]+\", values = kotlin\\.collections\\.listOf<Any>\\((.+?)\\)\\), seconds = 2f\\)").find(code)
        assertEquals(value?.groupValues?.get(1), value?.groupValues?.get(2))
        assertTrue(value != null, code)
    }

    @Test
    fun onlyAGameWithPortraitsLoadsThem() {
        assertContains(generate(), "painterResource(it)")
        val code = generate(cast = listOf(smith.copy(portrait = null)))
        assertFalse("painterResource" in code)
        assertContains(code, "        if (showsTextBox) GeneratedConversationBox(this, windowInsets)\n")
    }

    @Test
    fun theLineBeforeChoicesStaysWhileTheyAreShown() {
        val code = generate(ConversationBlock.Say(text = "Well?"), ConversationBlock.Choice("Yes"), BlockDefinition.End, ConversationBlock.Choice("No"), BlockDefinition.End)
        assertContains(code, "isBeforeChoices = true)")
        assertContains(code, "_addChoice(1, GeneratedLine(\"Yes\"")
        assertContains(code, "_addChoice(3, GeneratedLine(\"No\"")
        assertEquals(1, Regex("_offer\\(\\)").findAll(code).count(), "They are one question.")
    }

    @Test
    fun startingOneNeedsItAndWhoItIsHeldWith() {
        fun linesOf(block: ConversationBlock, scope: BlockScope = this.scope) = ConversationBlockCode.of(block, scope).lines.single()
        assertEquals("generatedConversations.start(\"Greeting\")", linesOf(ConversationBlock.StartConversation("Greeting")))
        assertEquals("generatedConversations.start(\"Greeting\", this)", linesOf(ConversationBlock.StartConversation("Greeting", ConversationPartner.THIS)))
        listOf(ConversationBlock.StartConversation(), ConversationBlock.StartConversation("Nothing"), ConversationBlock.StartConversation("Greeting", ConversationPartner.OTHER)).forEach { block ->
            assertTrue(linesOf(block).startsWith("//"), "$block")
        }
        assertTrue(linesOf(ConversationBlock.EndConversation, BlockScope("Villager")).startsWith("//"))
    }

    @Test
    fun aConditionAboutAConversationThatIsntThereIsFalse() {
        fun code(condition: ConditionDefinition.Conversation, scope: BlockScope = this.scope) = ConditionCode.of(condition, scope).lines.single()
        assertEquals("generatedConversations.isPlaying", code(ConditionDefinition.Conversation()))
        assertEquals("!generatedConversations.isHeld(\"Greeting\")", code(ConditionDefinition.Conversation(conversation = "Greeting", isSo = false)))
        assertEquals("generatedConversations.wasInterrupted", code(ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED)))
        listOf(true, false).forEach { isSo -> assertEquals("false", code(ConditionDefinition.Conversation(conversation = "Nothing", isSo = isSo))) }
        assertEquals("true", code(ConditionDefinition.Conversation(isSo = false), BlockScope("Villager")))
    }

    @Test
    fun aConversationInTheFileOfAManagerTypeIsLeftOut() {
        val code = ManagerTypeCodeGenerator.generateManagerType(ManagerTypeDefinition("Shop", events = listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting", blocks = listOf(ConversationBlock.Say(text = "Hello"))))), "com.example.game")
        assertFalse("Greeting" in code || "Hello" in code, code)
    }

    @Test
    fun aQuestionInARepeatIsAsked() {
        val code = generate(BlockDefinition.Repeat(NumberValue.Fixed(2f)), ConversationBlock.Choice("Yes"), BlockDefinition.End, BlockDefinition.End)
        assertContains(code, "_addChoice(1, GeneratedLine(\"Yes\"")
        assertContains(code, "_offer()")
    }

    @Test
    fun whatGoesToNoSectionAndASectionNothingGoesToAreComments() {
        val again = ConversationBlock.Section("Again")
        val code = generate(again, ConversationBlock.Say(text = "Hm."), again, ConversationBlock.Section(), ConversationBlock.GoToSection("Gone"), ConversationBlock.GoToSection(), ConversationBlock.GoToSection("Again"))
        assertContains(code, "// Nothing goes to this section: another before it is called Again, or it is inside another Block.")
        assertContains(code, "// Give this section a name to go to it by.")
        assertContains(code, "// This conversation has no section called Gone to go to.")
        assertContains(code, "// Choose the section this Block goes to.")
        assertEquals(2, Regex("_routineStep = 1\n").findAll(code).count(), "The first section is reached, and gone back to once.")
    }

    @Test
    fun aConversationWaitsForNoCustomEvent() = assertContains(generate(TimeBlock.WaitForEvent("News")), "// A conversation receives no custom Event, so it can't wait for one.")
}
