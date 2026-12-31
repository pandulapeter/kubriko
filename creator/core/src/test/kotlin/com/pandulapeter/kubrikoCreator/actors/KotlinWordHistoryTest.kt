/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class KotlinWordHistoryTest {
    private val flee = word("game.flee", "Flee at {speed}", "speed")
    private val sing = word("game.sing", "Sing")
    private val history = KotlinWordHistory().after(listOf(flee, sing))
    private val type = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call("game.flee", "speed")))))

    @Test
    fun aRenamedFunctionIsFollowedWhateverItsFileOrParametersAreCalled() {
        val run = word("game.npc.run", "Flee at {pace}", "pace")
        assertEquals(listOf(call("game.npc.run", "pace")), blocksWith(history.after(listOf(run, sing)), listOf(run, sing)))
        val later = run.copy(qualifiedName = "game.dash")
        assertEquals(listOf(call("game.dash", "pace")), blocksWith(history.after(listOf(run, sing)).after(listOf(later, sing)), listOf(later, sing)), "Typed in steps.")
        val gone = history.after(listOf(sing))
        assertEquals("Flee at speed", gone.sentenceOf("game.flee"))
        assertEquals(listOf(call("game.npc.run", "pace")), blocksWith(gone.after(listOf(run, sing)), listOf(run, sing)), "Gone while it was typed.")
    }

    @Test
    fun aParameterRenamedAloneIsFollowedAndOneThatOnlyMovedIsnt() {
        val renamed = word("game.flee", "Flee at {pace}", "pace")
        assertEquals(listOf(call("game.flee", "pace")), blocksWith(history.after(listOf(renamed)), listOf(renamed)))
        val two = word("game.flee", "Flee {speed} {time}", "speed", "time")
        val swapped = word("game.flee", "Flee {speed} {time}", "time", "speed")
        assertEquals(listOf(call("game.flee", "speed")), blocksWith(KotlinWordHistory().after(listOf(two)).after(listOf(swapped)), listOf(swapped)))
    }

    @Test
    fun whatIsntCertainIsLeftAlone() {
        val one = flee.copy(qualifiedName = "game.one")
        val other = flee.copy(qualifiedName = "game.other")
        assertEquals(type.events.single().blocks, blocksWith(history.after(listOf(one, other)), listOf(one, other)), "Two could be it.")
        val rephrased = word("game.run", "Run at {speed}", "speed")
        assertEquals(type.events.single().blocks, blocksWith(history.after(listOf(rephrased)), listOf(rephrased)))
        val beside = KotlinWordHistory().after(listOf(flee, one))
        assertEquals(type.events.single().blocks, blocksWith(beside.after(listOf(one)), listOf(one)), "It was there already.")
        assertSame(type, history.followedIn(type, listOf(flee, sing), emptySet()))
    }

    @Test
    fun aFunctionDeletedEarlierIsntTakenForTheOneRenamedNow() {
        val run = flee.copy(qualifiedName = "game.run")
        val dash = flee.copy(qualifiedName = "game.dash")
        val calling = type.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call("game.run", "speed")))))
        assertEquals(listOf(call("game.dash", "speed")), blocksWith(history.after(listOf(flee, run)).after(listOf(run)).after(listOf(dash)), listOf(dash), calling))
    }

    @Test
    fun aParameterThatIsBackIsntTakenForWhatItWasRenamedTo() {
        val pace = word("game.flee", "Flee at {pace}", "pace")
        val both = word("game.flee", "Flee at {speed} {pace}", "speed", "pace")
        assertEquals(type.events.single().blocks, blocksWith(history.after(listOf(pace)).after(listOf(both)).after(listOf(pace)), listOf(pace)))
    }

    @Test
    fun anEventsValueIsFollowedInItsBlocksAndNeverInKotlin() {
        val hit = word("game.Ball.onHit", "When hit by {force}", "force").copy(isEvent = true)
        val renamed = word("game.Ball.onHit", "When hit by {power}", "power").copy(isEvent = true)
        val kotlin = BlockDefinition.Kotlin("val force = power * 2")
        val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "game.Ball.onHit", blocks = listOf(BlockDefinition.Log("{force}"), kotlin))))
        assertEquals(listOf(BlockDefinition.Log("{power}"), kotlin), blocksWith(KotlinWordHistory().after(listOf(hit)).after(listOf(renamed)), listOf(renamed), ball))
    }

    @Test
    fun aFunctionThatIsBackIsCalledAgain() {
        val run = flee.copy(qualifiedName = "game.run")
        assertEquals(type.events.single().blocks, blocksWith(history.after(listOf(run)).after(listOf(flee)), listOf(flee)))
        assertEquals(listOf(call("game.flee", "speed")), blocksWith(history.after(listOf(run)).after(listOf(flee)), listOf(flee), type.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call("game.run", "speed")))))))
    }

    @Test
    fun whatIsPutBackCallsTheFunctionItCalledWhoeverHasItsNameNow() {
        val a = word("game.a", "Act")
        val b = word("game.b", "Bow")
        fun List<KotlinWord>.renamed(from: String, to: String) = map { if (it.qualifiedName == "game.$from") it.copy(qualifiedName = "game.$to") else it }
        fun callsAfter(vararg reads: List<KotlinWord>, since: Int = 0) = reads.fold(KotlinWordHistory().after(listOf(a, b))) { history, words -> history.after(words) }.let { history ->
            val calling = type.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf("a", "b").map { BlockDefinition.CallBlock("game.$it") }), EventDefinition(EventType.CUSTOM_EVENT, customEvent = "game.a")))
            val renamed = history.renamingSince(since)?.let(calling::withNames) ?: calling
            assertEquals((renamed.events.first().blocks.first() as BlockDefinition.CallBlock).block, renamed.events.last().customEvent)
            renamed.events.first().blocks.map { (it as BlockDefinition.CallBlock).block.substringAfter('.') }
        }
        val both = listOf(a, b)
        val new = word("game.a", "New")
        assertEquals(listOf("b", "c"), callsAfter(both.renamed("b", "c"), both.renamed("b", "c").renamed("a", "b")), "Another took the name by a rename.")
        assertEquals(listOf("b", "a"), callsAfter(both.renamed("a", "t"), both.renamed("a", "t").renamed("b", "a"), both.renamed("a", "t").renamed("b", "a").renamed("t", "b")), "They were swapped.")
        val hum = both.renamed("a", "hum")
        assertEquals(listOf("hum", "a"), callsAfter(hum, hum + new, hum, hum.renamed("b", "a")), "A new one had the name between.")
        assertEquals(listOf("a", "b"), callsAfter(hum, hum + new, since = 1), "It called the new one.")
        assertEquals(listOf("a", "b"), callsAfter(hum, both), "It is back.")
        assertEquals(listOf("a", "b"), callsAfter(hum, hum + a, both), "It is back beside the renamed one, which went then.")
        assertEquals(listOf("hum", "b"), callsAfter(hum, hum + new, listOf(b, new)), "It is gone, and another has its name.")
        assertEquals(listOf("a", "b"), callsAfter(listOf(a.copy(sentence = "Bow"), b.copy(sentence = "Act"))), "At once, their sentences may be what was swapped.")
    }

    @Test
    fun anEventsFunctionIsFollowedWithTheValuesItsBlocksRead() {
        val hit = word("game.Creature.onHit", "When hit by {force}", "force").copy(isEvent = true)
        val struck = word("game.Creature.onStruck", "When hit by {power}", "power").copy(isEvent = true)
        fun typeWith(event: String, value: String) = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = event, blocks = listOf(BlockDefinition.SetOpacity(NumberValue.Property(value))))))
        val changed = KotlinWordHistory().after(listOf(hit)).after(listOf(struck))
        assertEquals(typeWith("game.Creature.onStruck", "power"), changed.followedIn(typeWith("game.Creature.onHit", "force"), listOf(struck), emptySet()))
        assertEquals(typeWith("game.Creature.onStruck", "force"), changed.followedIn(typeWith("game.Creature.onHit", "force"), listOf(struck), setOf("force")), "It is the type's Property.")
    }

    private fun blocksWith(history: KotlinWordHistory, words: List<KotlinWord>, type: ActorTypeDefinition = this.type) = history.followedIn(type, words, emptySet()).events.single().blocks

    private fun call(name: String, parameter: String) = BlockDefinition.CallBlock(name, arguments = listOf(BlockArgument.Number(parameter, NumberValue.Fixed(3f))))

    private fun word(name: String, sentence: String, vararg parameters: String) =
        KotlinWord(name, receiver = null, path = "Words.kt", parameters = parameters.map { KotlinWord.Parameter(PropertyDefinition.Number(it, 0f), "Float") }, sentence = sentence)
}
