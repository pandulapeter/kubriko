/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class SentenceReaderTest {
    private val reader = SentenceReader(WordedBlocks.scope)
    private val writer = SentenceWriter(WordedBlocks.scope)

    @Test
    fun everySentenceIsReadBackIntoItsBlock() {
        val misread = WordedBlocks.sentences.filterNot { (block, sentence) -> reader.read(sentence).firstOrNull() == block }.map { (block, sentence) -> "$sentence\n    is $block\n    read ${reader.read(sentence)}" }
        assertEquals(emptyList(), misread, misread.joinToString("\n"))
    }

    @Test
    fun everySentenceTypedInFullOffersItsBlockFirst() {
        val misread = WordedBlocks.sentences.filterNot { (block, sentence) -> reader.matching(sentence).firstOrNull() == block }.map { (block, sentence) -> "$sentence\n    is $block\n    offers ${reader.matching(sentence).take(3)}" }
        assertEquals(emptyList(), misread, misread.joinToString("\n"))
    }

    @Test
    fun aBlockAboutTheOtherActorIsReadOnlyWhereThereIsOne() {
        val alone = SentenceReader(WordedBlocks.scope.copy(otherActor = null))
        listOf("Remove the other Actor", "Stop, for the other Actor", "Set hp to the distance to the other Actor", "Send Hit to the other Actor").forEach { line ->
            assertEquals(1, reader.read(line).size, line)
            assertEquals(emptyList(), alone.read(line), line)
        }
    }

    @Test
    fun aSentenceMayStartWithWhatItWorksOut() {
        val plus = CustomBlockSignature(owner = "Ball", name = "plus", parameters = listOf(PropertyDefinition.Number("a"), PropertyDefinition.Number("b")), description = null, sentence = "{a} plus {b}", result = CustomBlockResult.NUMBER)
        val brave = CustomBlockSignature(owner = "Ball", name = "brave", parameters = listOf(PropertyDefinition.Text("who")), description = null, sentence = "{who} the brave", result = CustomBlockResult.TEXT)
        val scope = WordedBlocks.scope.copy(customBlocks = WordedBlocks.scope.customBlocks + plus + brave)
        val reader = SentenceReader(scope)
        fun sum(a: NumberValue, b: NumberValue) = NumberValue.Result("plus", arguments = listOf(BlockArgument.Number("a", a), BlockArgument.Number("b", b)))
        val (two, three, four) = listOf(2f, 3f, 4f).map { NumberValue.Fixed(it) }
        assertEquals(listOf<BlockDefinition>(TimeBlock.Wait(two)), reader.read("Wait 2 seconds"))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("hp", sum(two, three))), reader.read("Set hp to 2 plus 3"))
        assertEquals(
            setOf<BlockDefinition>(BlockDefinition.SetNumber("hp", sum(sum(two, three), four)), BlockDefinition.SetNumber("hp", sum(two, sum(three, four)))),
            reader.read("Set hp to 2 plus 3 plus 4").toSet(),
        )
        assertEquals(BlockDefinition.SetNumber("hp", sum(two, three)), reader.matching("set hp to 2 plus 3").first())
        assertEquals(TimeBlock.Wait(two), reader.matching("wait 2").first())
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetText("line", TextValue.Result("brave", arguments = listOf(BlockArgument.Text("who", TextValue.Fixed("Ali")))))), reader.read("Set line to “Ali” the brave"))
        assertEquals(emptyList(), reader.read("Greet the player"))
    }

    @Test
    fun aLineTypedInShortOffersWhatItMeans() {
        fun first(line: String) = reader.matching(line).firstOrNull()?.let { writer.sentenceOf(it).english }
        listOf(
            "wait 2" to "Wait 2 seconds",
            "if hp < 3" to "If hp is less than 3",
            "if hp <= 3 and the game is paused" to "If hp is at most 3 and the game is paused",
            "hp = 3" to "Set hp to 3",
            "hp > 3" to "If hp is more than 3",
            "set hp 5" to "Set hp to 5",
            "stop music" to "Stop the music",
            "play pop" to "Play the sound “pop.wav”",
            "go to level 2" to "Go to the Scene “Level 2”",
            "add coin" to "Add an Actor of Coin at x 0, y 0 from this Actor",
            "switch to fl" to "Switch to fleeing",
            "note greet the player" to "Note: “greet the player”",
            "log hello there" to "Write “hello there” to the console",
            "else" to "Otherwise",
            "walk to where it started" to "Walk to where it started at a speed of 150",
            "remove the ot" to "Remove the other Actor",
            "destroy this" to "Remove this Actor",
            "shake by 5" to "Shake by 5, hard",
        ).forEach { (typed, sentence) -> assertEquals(sentence, first(typed), typed) }
    }

    @Test
    fun aLineTypedSoFarOffersEverythingItMayBecome() {
        val offered = reader.matching("wait").map { writer.sentenceOf(it).english }
        assertContains(offered, "Wait 1 second")
        assertContains(offered, "Wait until a chance of 50 percent comes up")
    }

    @Test
    fun aWholeLineNamingWhatIsNotThereIsNotRead() {
        listOf("Set mana to 5", "Switch to sleeping", "Go to the Scene “Level 9”", "Greet the player", "Wait", "wait 2", "Play the sound “hit.wav”", "").forEach { assertEquals(emptyList(), reader.read(it), it) }
    }

    @Test
    fun aWholeLineIsReadInAnyCaseWithPlainQuotesAndAPeriod() {
        assertEquals(listOf<BlockDefinition>(TimeBlock.Wait(NumberValue.Fixed(2f))), reader.read("  wait 2 Seconds. "))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/pop.wav"))), reader.read("Play the sound \"pop.wav\""))
        assertEquals(listOf<BlockDefinition>(NoteBlock("Say \"hi\"")), reader.read("Note: \"Say \\\"hi\\\"\""))
    }

    @Test
    fun conditionsAreReadAsTheyAreGrouped() {
        val low = ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f))
        val paused = ConditionDefinition.Paused()
        val open = ConditionDefinition.Toggle("isOpen")
        val line = ConditionDefinition.Text("line", TextValue.Fixed("a and b"))
        listOf(
            ConditionDefinition.Combined(listOf(low, paused, open)),
            ConditionDefinition.Combined(listOf(low, ConditionDefinition.Combined(listOf(paused, line), isAll = false))),
            ConditionDefinition.Combined(listOf(ConditionDefinition.Combined(listOf(low, open)), line), isAll = false),
            ConditionDefinition.Combined(emptyList()),
            ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Coin", "Villager")),
            ConditionDefinition.CanSee("Goblin", angle = NumberValue.Fixed(90f), facing = NumberValue.Property("hp")),
        ).map { BlockDefinition.If(it) }.forEach { assertEquals(listOf<BlockDefinition>(it), reader.read(writer.sentenceOf(it).english)) }
    }

    @Test
    fun aHandedValueIsReadWithItsOwner() {
        val call = BlockDefinition.CallBlock("shake", arguments = listOf(BlockArgument.Number("strength", NumberValue.Property("speed", "Hud"))))
        assertEquals("Shake by speed of Hud, hard", writer.sentenceOf(call).english)
        assertEquals(listOf<BlockDefinition>(call), reader.read("Shake by speed of Hud, hard"))
    }

    @Test
    fun aLongLineIsReadWithoutDelay() {
        val conditions = List(12) { "hp is less than $it" }
        val line = "If " + conditions.dropLast(1).joinToString(", ") + ", and " + conditions.last()
        assertEquals(1, reader.read(line).size)
        reader.matching(line)
        assertEquals("x\n".repeat(20_000), (reader.read("Note: “" + "x\\n".repeat(20_000) + "”").single() as NoteBlock).text)
    }
}
