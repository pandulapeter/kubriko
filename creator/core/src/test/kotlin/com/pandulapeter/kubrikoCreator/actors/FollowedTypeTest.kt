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

import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FollowedTypeTest {
    private val a = BlockDefinition.Log("a")
    private val b = BlockDefinition.Log("b")
    private val c = BlockDefinition.Log("c")
    private val stop = BlockDefinition.Stop()

    private fun everyFrame(vararg blocks: BlockDefinition) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())

    /**
     * [definition] as it is in memory once it took the place of [before].
     */
    private fun inMemory(definition: BlockTypeDefinition, before: BlockTypeDefinition? = null) = listOf(definition).typesFollowing(listOfNotNull(before)).single()

    private fun ballOf(vararg events: EventDefinition) = inMemory(ActorTypeDefinition("Ball", events = events.toList()))

    private fun BlockTypeDefinition.followedTo(now: BlockTypeDefinition) = assertNotNull(FollowedType.of(this, listOf(now), DefinitionSets.EMPTY))

    /**
     * A type with a number for each of its Events and Blocks, which every change made to both keeps with what it is of.
     */
    private class Numbered(val type: BlockTypeDefinition, val events: List<NumberedEvent>)

    private data class NumberedEvent(val number: Int, val blocks: List<Int>)

    private var lastNumber = 0

    private fun number() = ++lastNumber

    /**
     * Few enough that Events and Blocks that are equal are everywhere.
     */
    private fun Random.block(): BlockDefinition = listOf(a, b, stop, BlockDefinition.RemoveSelf, BlockDefinition.End).random(this)

    private fun Random.event() = everyFrame(*Array(nextInt(4)) { block() }).let { if (nextBoolean()) it else it.copy(type = EventType.KEY_PRESSED, key = KeyChoice.A) }

    private fun <T> List<T>.with(change: MutableList<T>.() -> Unit) = toMutableList().apply(change).toList()

    private fun Numbered.withBlocks(eventIndex: Int, type: BlockTypeDefinition, change: MutableList<Int>.() -> Unit) =
        Numbered(type, events.with { this[eventIndex] = this[eventIndex].let { it.copy(blocks = it.blocks.with(change)) } })

    /**
     * One change of a random kind at a random place, as the commands and the AI make them.
     */
    private fun Random.changed(before: Numbered): Numbered {
        val type = before.type
        val eventIndex = if (type.events.isEmpty()) -1 else nextInt(type.events.size)
        val size = type.events.getOrNull(eventIndex)?.blocks?.size ?: 0
        val blockIndex = if (size == 0) -1 else nextInt(size)
        return when (nextInt(11)) {
            0 -> (if (eventIndex >= 0 && nextBoolean()) type.events[eventIndex] else event()).let { added ->
                val index = nextInt(type.events.size + 1)
                Numbered(type.withEventInserted(index, added), before.events.with { add(index, NumberedEvent(number(), added.blocks.map { number() })) })
            }
            1 -> if (type.events.size < 3) before else Numbered(type.withEventRemoved(eventIndex), before.events.with { removeAt(eventIndex) })
            2 -> if (eventIndex < 0) before else nextInt(type.events.size).let { target -> Numbered(type.withEventMoved(eventIndex, target), before.events.with { add(target, removeAt(eventIndex)) }) }
            3 -> if (eventIndex < 0) before else Numbered(type.withEventKey(eventIndex, KeyChoice("${"BCD".random(this)}")), before.events)
            4, 5 -> if (eventIndex < 0) before else nextInt(size + 1).let { index -> before.withBlocks(eventIndex, type.withBlockInserted(eventIndex, index, block())) { add(index, number()) } }
            6 -> if (blockIndex < 0) before else before.withBlocks(eventIndex, type.withBlockRemoved(eventIndex, blockIndex)) { removeAt(blockIndex) }
            7 -> if (blockIndex < 0) before else Numbered(type.withBlockReplaced(eventIndex, blockIndex, block()), before.events)
            8 -> if (blockIndex < 0) before else nextInt(size).let { target -> before.withBlocks(eventIndex, type.withBlockMoved(eventIndex, blockIndex, target)) { add(target, removeAt(blockIndex)) } }
            9 -> if (blockIndex < 0) before else nextInt(type.events.size).takeIf { it != eventIndex }?.let { targetEvent ->
                val target = nextInt(type.events[targetEvent].blocks.size + 1)
                val moved = before.events[eventIndex].blocks[blockIndex]
                Numbered(type.withBlocksMovedToEvent(eventIndex, blockIndex..blockIndex, targetEvent, target), before.events)
                    .let { it.withBlocks(eventIndex, it.type) { removeAt(blockIndex) } }
                    .let { it.withBlocks(targetEvent, it.type) { add(target, moved) } }
            } ?: before
            else -> if (blockIndex < 0) before else {
                val count = nextInt(1, size - blockIndex + 1)
                val new = List(nextInt(3)) { BlockDefinition.Log("new ${number()}") }
                before.withBlocks(eventIndex, type.withBlocksReplaced(eventIndex, blockIndex, count, new)) {
                    repeat(count) { removeAt(blockIndex) }
                    addAll(blockIndex, new.map { number() })
                }
            }
        }
    }

    private fun Random.start(): Numbered {
        val type = inMemory(ActorTypeDefinition("Ball", events = List(nextInt(1, 4)) { event() }))
        return Numbered(type, type.events.map { event -> NumberedEvent(number(), event.blocks.map { number() }) })
    }

    /**
     * Checks where every Event and Block of [shown] is found in [now], which is where its number is. Nothing can tell what is where
     * equal Blocks changed places, where one is as good as the other.
     */
    private fun assertFollowed(shown: Numbered, now: Numbered, message: String) {
        val followed = shown.type.followedTo(now.type)
        val isSame = shown.type.events == now.type.events
        shown.events.forEachIndexed { eventIndex, event ->
            val home = if (isSame) eventIndex else now.events.indexOfFirst { it.number == event.number }.takeIf { it >= 0 }
            assertEquals(home, followed.event(eventIndex), "$message, Event $eventIndex")
            event.blocks.forEachIndexed { blockIndex, block ->
                val expected = if (home != null && shown.type.events[eventIndex].blocks == now.type.events[home].blocks) {
                    FollowedType.BlockPlace(home, blockIndex)
                } else {
                    now.events.indices.firstNotNullOfOrNull { index -> now.events[index].blocks.indexOf(block).takeIf { it >= 0 }?.let { FollowedType.BlockPlace(index, it) } }
                }
                assertEquals(expected, followed.block(eventIndex, blockIndex), "$message, Block $blockIndex of Event $eventIndex")
            }
        }
    }

    @Test
    fun everythingIsFoundWhereverRandomChangesMovedItOrIsGone() = repeat(500) { seed ->
        val random = Random(seed)
        val shown = random.start()
        var now = shown
        repeat(random.nextInt(1, 25)) { step ->
            val changed = random.changed(now)
            // A type that comes out equal is the one that was, as in the project's own list of them.
            if (changed.type != now.type) now = Numbered(inMemory(changed.type, before = now.type), changed.events)
            assertFollowed(shown, now, "Seed $seed, step $step")
        }
    }

    @Test
    fun everythingIsFoundAgainOnceItsRemovalIsUndone() = repeat(200) { seed ->
        val random = Random(seed)
        val shown = random.start()
        var changed = shown
        repeat(10) { changed = random.changed(changed).let { Numbered(inMemory(it.type, before = changed.type), it.events) } }
        if (changed.type == shown.type) return@repeat
        val undone = inMemory(shown.type, before = changed.type)
        assertFollowed(shown, Numbered(undone, shown.events), "Seed $seed")
        val inserted = undone.withBlockInserted(0, 0, c)
        assertFollowed(shown, Numbered(inMemory(inserted, before = undone), shown.events.with { this[0] = this[0].let { it.copy(blocks = listOf(0) + it.blocks) } }), "Seed $seed, changed again")
    }

    /**
     * [definition] as it is read from its file again.
     */
    private fun reloaded(definition: ActorTypeDefinition) = Json.decodeFromString(ActorTypeDefinition.serializer(), Json.encodeToString(ActorTypeDefinition.serializer(), definition))

    @Test
    fun whatIsReadAgainIsFoundWhereItCanOnlyBeOneThing() {
        val shown = ballOf(everyFrame(a, stop, b, stop))
        val now = inMemory(reloaded(ActorTypeDefinition("Ball", events = listOf(everyFrame(c, a, stop, b, stop)))), before = shown)
        val followed = shown.followedTo(now)
        assertEquals(FollowedType.BlockPlace(0, 1), followed.block(0, 0))
        assertEquals(FollowedType.BlockPlace(0, 3), followed.block(0, 2))
        assertNull(followed.block(0, 1), "either of two equal ones")
        assertNull(followed.block(0, 3))
    }

    @Test
    fun aCopyIsAnotherThanWhatItWasCopiedFrom() {
        val shown = ballOf(everyFrame(a))
        val twice = inMemory(shown.withEventInserted(0, shown.events.single()), before = shown)
        assertEquals(1, shown.followedTo(twice).event(0))
        assertEquals(FollowedType.BlockPlace(1, 0), shown.followedTo(twice).block(0, 0))
        val copy = inMemory((shown.asNew() as ActorTypeDefinition).copy(name = "BallCopy"))
        assertNull(FollowedType.of(shown, listOf(copy), DefinitionSets.EMPTY), "the type is gone, whatever its copy holds")
    }

    @Test
    fun aRenamedTypeIsTheOneItWas() {
        val shown = ballOf(everyFrame(a, b))
        val renamed = inMemory((shown.withBlockRemoved(0, 0) as ActorTypeDefinition).copy(name = "Puck"))
        assertEquals("Puck", shown.followedTo(renamed).now.name)
        assertEquals(FollowedType.BlockPlace(0, 0), shown.followedTo(renamed).block(0, 1))
        assertNull(shown.followedTo(renamed).block(0, 0))
    }

    @Test
    fun aRunIsFoundOnlyWhileItIsWhole() {
        val shown = ballOf(everyFrame(a, b, c))
        fun after(change: (BlockTypeDefinition) -> BlockTypeDefinition) = shown.followedTo(inMemory(change(shown), before = shown)).blocks(0, 1, count = 2)
        assertEquals(FollowedType.BlockPlace(0, 2), after { it.withBlockInserted(0, 0, stop) })
        assertEquals(FollowedType.BlockPlace(0, 1), after { it.withBlockReplaced(0, 1, stop) })
        assertNull(after { it.withBlockInserted(0, 2, stop) }, "something is between them")
        assertNull(after { it.withBlockMoved(0, 1, 2) }, "they are in another order")
        assertNull(after { it.withBlockRemoved(0, 2) })
    }

    @Test
    fun aGapIsWhereItsNeighborsAre() {
        val shown = ballOf(everyFrame(a, b))
        fun after(gap: Int, change: (BlockTypeDefinition) -> BlockTypeDefinition) = shown.followedTo(inMemory(change(shown), before = shown)).blockGap(0, gap)?.blockIndex
        assertEquals(3, after(gap = 2) { it.withBlockInserted(0, 2, c) }, "the end is the end")
        assertEquals(0, after(gap = 0) { it.withBlockInserted(0, 0, c) })
        assertEquals(2, after(gap = 1) { it.withBlockInserted(0, 0, c) })
        assertEquals(0, after(gap = 1) { it.withBlockRemoved(0, 0) })
        assertEquals(1, after(gap = 1) { it.withBlockRemoved(0, 1) })
        assertNull(after(gap = 1) { it.withBlocksReplaced(0, 0, 2, listOf(c)) })
    }

    @Test
    fun aMoveGoesPastWhatItWasToPass() {
        val shown = ballOf(everyFrame(a, b, c))
        fun after(from: Int, to: Int, change: (BlockTypeDefinition) -> BlockTypeDefinition) = shown.followedTo(inMemory(change(shown), before = shown)).blockMoveTarget(0, from, to)
        assertEquals(1, after(from = 0, to = 1) { it })
        assertEquals(2, after(from = 0, to = 1) { it.withBlockInserted(0, 0, stop) })
        assertEquals(1, after(from = 2, to = 1) { it.withBlockInserted(0, 3, stop) })
        assertEquals(1, after(from = 2, to = 0) { it.withBlockInserted(0, 0, stop) })
        assertEquals(1, after(from = 0, to = 2) { it.withBlockRemoved(0, 2) }, "past what is left")
        assertNull(after(from = 0, to = 2) { it.withBlockRemoved(0, 0) })
    }

    @Test
    fun aTextIsFoundWhereverItIs() {
        val shown = inMemory(ManagerTypeDefinition("Hud", texts = listOf(ScreenTextDefinition("Score"), ScreenTextDefinition("Score")))) as ManagerTypeDefinition
        val moved = inMemory(shown.withTextInserted(0, ScreenTextDefinition("Score")), before = shown)
        assertEquals(1, shown.followedTo(moved).text(0))
        assertEquals(2, shown.followedTo(moved).text(1))
        val left = inMemory(shown.withTextRemoved(0), before = shown)
        assertNull(shown.followedTo(left).text(0))
        assertEquals(0, shown.followedTo(left).text(1))
    }

    @Test
    fun aGapAmongWhatHasANameIsWhereItsNeighborsAre() {
        fun numbers(vararg names: String) = names.map { PropertyDefinition.Number(it) }
        fun type(vararg names: String) = ActorTypeDefinition(
            name = "Ball",
            properties = numbers(*names),
            states = names.toList(),
            events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", parameters = numbers(*names)), everyFrame(a).copy(locals = numbers(*names))),
        )
        val shown = inMemory(type("a", "b"))
        val followed = shown.followedTo(inMemory(type("new", "a", "b"), before = shown))
        assertEquals(listOf<Int?>(2, 2, 2, 2), listOf(followed.propertyGap(1), followed.stateGap(1), followed.parameterGap("hit", 1), followed.localGap(1, 1)))
        assertEquals(3, followed.propertyGap(2), "the end is the end")
        assertNull(shown.followedTo(inMemory(type("new"), before = shown)).propertyGap(1))
    }

    @Test
    fun noTwoTypesShareWhatTheyHold() {
        val shown = ballOf(everyFrame(a))
        val copy = (shown as ActorTypeDefinition).copy(name = "Aardvark")
        val types = listOf(copy, shown).typesFollowing(listOf(shown))
        assertEquals("Ball", assertNotNull(FollowedType.of(shown, types, DefinitionSets.EMPTY)).now.name)
        assertEquals(shown.eventKey(0), types.last().eventKey(0))
        assertNotEquals(shown.eventKey(0), types.first().eventKey(0))
        val renamed = listOf(shown.copy(name = "Puck")).typesFollowing(listOf(shown))
        val replaced = (listOf(ActorTypeDefinition("Ball", events = listOf(everyFrame(b)))) + renamed).typesFollowing(renamed)
        assertEquals("Puck", assertNotNull(FollowedType.of(shown, replaced, DefinitionSets.EMPTY)).now.name, "a new type took its name")
    }

    @Test
    fun aRunReplacedByItselfAndMoreKeepsWhatItWas() {
        val shown = ballOf(everyFrame(a, BlockDefinition.If(), b))
        val moved = inMemory(shown.withBlocksReplaced(0, 0, 3, listOf(BlockDefinition.If(), b, BlockDefinition.End, a), origins = listOf(1, 2, null, 0)), before = shown)
        val followed = shown.followedTo(moved)
        assertEquals(listOf<FollowedType.BlockPlace?>(FollowedType.BlockPlace(0, 3), FollowedType.BlockPlace(0, 0), FollowedType.BlockPlace(0, 1)), (0..2).map { followed.block(0, it) })
    }

    @Test
    fun theBlocksAroundTheParentsCopiedInsteadOfItsCallStayWhatTheyAre() {
        val call = BlockDefinition.RunParentEvent
        val shown = ballOf(everyFrame(a, call, a))
        val event = shown.events.single().withBlocksExpanded { if (it == call) listOf(b, c) else null }
        val followed = shown.followedTo(inMemory(ActorTypeDefinition("Ball", events = listOf(event)), before = shown))
        assertEquals(FollowedType.BlockPlace(0, 3), followed.block(0, 2))
        assertNull(followed.block(0, 1))
    }

    @Test
    fun aKeyIsTheSameForTheSameThingOnly() {
        val shown = ballOf(everyFrame(a, a))
        val moved = inMemory(shown.withBlockInserted(0, 0, stop), before = shown)
        assertEquals(assertNotNull(shown.blockKey(0, 1)), moved.blockKey(0, 2))
        assertNotEquals(shown.blockKey(0, 0), shown.blockKey(0, 1))
        assertEquals(assertNotNull(shown.eventKey(0)), moved.eventKey(0))
        assertNull(ActorTypeDefinition("Ball", events = listOf(everyFrame(a))).blockKey(0, 0))
        assertNull(shown.blockKey(0, 2))
    }

    @Test
    fun placesAreNoPartOfWhatATypeIs() {
        val plain = ActorTypeDefinition("Ball", events = listOf(everyFrame(a)))
        val placed = inMemory(plain)
        assertEquals<BlockTypeDefinition>(plain, placed)
        assertEquals(plain.hashCode(), placed.hashCode())
        assertEquals(Json.encodeToString(ActorTypeDefinition.serializer(), plain), Json.encodeToString(ActorTypeDefinition.serializer(), placed as ActorTypeDefinition))
        assertNotEquals(plain.events.single().places.isKnown, placed.events.single().places.isKnown)
    }
}
