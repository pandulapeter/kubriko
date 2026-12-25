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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConversationTextsTest {
    private val shop = ManagerTypeDefinition("Shop", properties = listOf(PropertyDefinition.Number("ore"), PropertyDefinition.Text("town")))
    private val family = ActorTypeFamily(listOf(ActorTypeDefinition("Villager")), cast = listOf(CastMemberDefinition("Smith", "Villager", title = "The old smith")))

    /**
     * What a project whose one conversation is made of [blocks] has its texts as, by their keys.
     */
    private fun textsOf(vararg blocks: BlockDefinition, shop: ManagerTypeDefinition = this.shop, otherActorType: String = "Villager"): Map<String, String> {
        val conversation = EventDefinition(EventType.CONVERSATION, name = "Greeting", otherActorType = otherActorType, blocks = blocks.asList())
        val file = ConversationsCode.generateTexts(listOf(conversation), listOf("Villager"), listOf(shop), family, emptyList(), emptyList())
        assertTrue(GeneratedFile.isUnchanged(file))
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.byteInputStream()).getElementsByTagName("string")
        return (0 until nodes.length).associate { index -> (nodes.item(index) as Element).let { it.getAttribute("name") to it.textContent } }
    }

    @Test
    fun everythingThePlayerReadsIsAResource() = assertEquals(
        setOf("Hello!", "What?", "Bye", "You", "Villager", "The old smith"),
        textsOf(
            ConversationBlock.Say(Speaker.Player, "Hello!"),
            ConversationBlock.Say(Speaker.Other, "What?"),
            ConversationBlock.Choice("Bye"),
            BlockDefinition.End,
            ConversationBlock.Say(text = "Hello!"),
            ConversationBlock.Say(text = ""),
        ).values.toSet(),
    )

    @Test
    fun aTypeWhoSpeaksIsCalledInWordsUnderTheKeyTheCodeAsksFor() {
        assertEquals("Town Crier", textsOf(ConversationBlock.Say(Speaker.Other, "What?"), otherActorType = "TownCrier")[ConversationTexts.keyOf("Town Crier")])
    }

    @Test
    fun aValueIsAPlaceholderSoThatRenamingItsPropertyKeepsTheKey() {
        val texts = textsOf(ConversationBlock.Say(text = "{Shop.town} has {Shop.ore} ore, {nobody}"))
        assertTrue("%1\$s has %2\$s ore, {nobody}" in texts.values, texts.toString())
        val renamed = shop.copy(properties = listOf(PropertyDefinition.Number("iron"), PropertyDefinition.Text("town")))
        assertEquals(texts, textsOf(ConversationBlock.Say(text = "{Shop.town} has {Shop.iron} ore, {nobody}"), shop = renamed))
    }

    @Test
    fun whatComposeAndXmlReadAsTheirOwnIsEscaped() {
        val texts = textsOf(ConversationBlock.Say(text = "a < b & c > d \"e\" it's \\n\nnext\tcolumn\u0001 \uD83D\uDE00"))
        assertTrue("a < b & c > d \"e\" it's \\\\n\\nnext\\tcolumn \uD83D\uDE00" in texts.values, texts.toString())
    }

    @Test
    fun aKeyIsMadeOfItsText() {
        val key = ConversationTexts.keyOf("Fresh bread! You have some already, and it is still warm.")!!
        assertTrue(Regex("text_fresh_bread_you_have_some_alread_[0-9a-f]{10}").matches(key), key)
        assertEquals(key, ConversationTexts.keyOf("Fresh bread! You have some already, and it is still warm."))
        assertNotEquals(key, ConversationTexts.keyOf("Fresh bread! You have some already, and it is still cold."))
        assertTrue(Regex("text_[0-9a-f]{10}").matches(ConversationTexts.keyOf("…")!!))
        assertFalse(ConversationTexts.keyOf("Good") == ConversationTexts.keyOf("good"))
    }

    @Test
    fun whatAFormattedResourceWouldTakeForAValueStaysInTheCode() {
        assertNull(ConversationTexts.keyOf("It is %1\$s"))
        assertNull(ConversationTexts.keyOf(" "))
        assertFalse(textsOf(ConversationBlock.Say(text = "It is %1\$s, {Shop.ore}")).values.any { "It is" in it })
    }

    @Test
    fun whatIsSaidAloudToTheOtherActorsIsReadWhereItIsSaid() {
        val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Text("title")))
        val crier = ActorTypeDefinition("Crier", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Villager"), ConversationBlock.SayAloud("Hello, {Villager.title}"), BlockDefinition.End))))
        val types = listOf(villager, crier)
        val file = ConversationsCode.generateTexts(emptyList(), types.map { it.name }, emptyList(), ActorTypeFamily(types), emptyList(), emptyList(), types)
        assertTrue("Hello, %1\$s" in file, file)
    }
}
