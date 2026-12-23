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

/**
 * Where what was at an index of a type as it was [shown] is [now], which every change made since may have moved, told by its
 * [Place]. Null is for what is gone, or was never in memory. Where nothing was changed, every index is what it was.
 */
public class FollowedType private constructor(
    private val shown: BlockTypeDefinition,
    public val now: BlockTypeDefinition,
    private val isChangedByOthersIn: (now: BlockTypeDefinition) -> Boolean,
) {
    /**
     * Whether someone else than the user, who asked for something while the type was as shown, may have changed it since.
     */
    public val isChangedByOthers: Boolean get() = isChangedByOthersIn(now)

    private val events = FollowedList(shown.events, now.events) { events -> events.map { it.places.own } }

    /**
     * A Block at [blockIndex] of the Event at [eventIndex].
     */
    public data class BlockPlace(val eventIndex: Int, val blockIndex: Int)

    /**
     * Where the Event at [index] is.
     */
    public fun event(index: Int): Int? = events.indexOf(index)

    /**
     * Where something that was to go before the Event at [index] goes ([FollowedList.gap]).
     */
    public fun eventGap(index: Int): Int? = events.gap(index)

    /**
     * Where the Event at [index] ends up when it is moved to [target] ([FollowedList.moveTarget]).
     */
    public fun eventMoveTarget(index: Int, target: Int): Int? = events.moveTarget(index, target)

    /**
     * Where the Block at [blockIndex] of the Event at [eventIndex] is, which may be another Event.
     */
    public fun block(eventIndex: Int, blockIndex: Int): BlockPlace? {
        val event = shown.events.getOrNull(eventIndex) ?: return null
        val home = event(eventIndex)
        home?.let { index -> blocksOf(eventIndex, index).indexOf(blockIndex)?.let { return BlockPlace(index, it) } }
        val place = event.places.of(event.blocks).getOrNull(blockIndex) ?: return null
        return now.events.indices.firstNotNullOfOrNull { index -> now.events[index].let { it.places.of(it.blocks) }.indexOfPlace(place)?.let { BlockPlace(index, it) } }
    }

    /**
     * Where the first of the [count] Blocks from [blockIndex] of the Event at [eventIndex] is, if they are all still one after
     * the other, in their order, with nothing between them.
     */
    public fun blocks(eventIndex: Int, blockIndex: Int, count: Int): BlockPlace? {
        val first = block(eventIndex, blockIndex) ?: return null
        return first.takeIf { blocksOf(eventIndex, first.eventIndex).isRunAt(blockIndex, first.blockIndex, count) }
    }

    /**
     * Where something that was to go before the Block at [blockIndex] of the Event at [eventIndex] goes ([FollowedList.gap]).
     */
    public fun blockGap(eventIndex: Int, blockIndex: Int): BlockPlace? {
        val event = event(eventIndex) ?: return null
        return blocksOf(eventIndex, event).gap(blockIndex)?.let { BlockPlace(event, it) }
    }

    /**
     * Where the Block at [blockIndex] of the Event at [eventIndex] ends up when it is moved to [target] in it
     * ([FollowedList.moveTarget]).
     */
    public fun blockMoveTarget(eventIndex: Int, blockIndex: Int, target: Int): Int? = event(eventIndex)?.let { blocksOf(eventIndex, it).moveTarget(blockIndex, target) }

    /**
     * Where the text at [index] of a Manager type is.
     */
    public fun text(index: Int): Int? = texts().indexOf(index)

    /**
     * Where something that was to go before the text at [index] goes ([FollowedList.gap]).
     */
    public fun textGap(index: Int): Int? = texts().gap(index)

    private fun texts() = FollowedList((shown as? ManagerTypeDefinition)?.texts.orEmpty(), (now as? ManagerTypeDefinition)?.texts.orEmpty()) { texts -> texts.map { it.place } }

    /**
     * Where the state [name] of an Actor type ends up among its states when it is moved to [target] ([FollowedList.moveTarget]).
     * States are told apart by their names.
     */
    public fun stateMoveTarget(name: String, target: Int): Int? = states().moveTarget((shown as? ActorTypeDefinition)?.states.orEmpty().indexOf(name), target)

    /**
     * Where something that was to go before the state at [index] goes ([FollowedList.gap]).
     */
    public fun stateGap(index: Int): Int? = states().gap(index)

    private fun states() = named((shown as? ActorTypeDefinition)?.states.orEmpty(), (now as? ActorTypeDefinition)?.states.orEmpty())

    /**
     * Where something that was to go before the Property at [index] goes ([FollowedList.gap]).
     */
    public fun propertyGap(index: Int): Int? = named(shown.properties.map { it.name }, now.properties.map { it.name }).gap(index)

    /**
     * Where something that was to go before the parameter at [index] of [customBlock] goes ([FollowedList.gap]).
     */
    public fun parameterGap(customBlock: String, index: Int): Int? =
        named(shown.parametersOf(customBlock).map { it.name }, now.parametersOf(customBlock).map { it.name }).gap(index)

    /**
     * Where something that was to go before the local value at [index] of the Event at [eventIndex] goes ([FollowedList.gap]).
     */
    public fun localGap(eventIndex: Int, index: Int): Int? {
        val event = event(eventIndex) ?: return null
        return named(shown.events[eventIndex].locals.map { it.name }, now.events[event].locals.map { it.name }).gap(index)
    }

    /**
     * What has no [Place], and is told apart by its name.
     */
    private fun named(shown: List<String>, now: List<String>): FollowedList<String> {
        val places = HashMap<String, Place>()
        return FollowedList(shown, now) { names -> names.map { places.getOrPut(it) { Place() } } }
    }

    /**
     * The Block that was shown at [blockIndex] of the Event at [eventIndex].
     */
    public fun shownBlock(eventIndex: Int, blockIndex: Int): BlockDefinition? = shown.events.getOrNull(eventIndex)?.blocks?.getOrNull(blockIndex)

    /**
     * The text that was shown at [index].
     */
    public fun shownText(index: Int): ScreenTextDefinition? = (shown as? ManagerTypeDefinition)?.texts?.getOrNull(index)

    /**
     * The local value [name] of the Event at [eventIndex] that was shown.
     */
    public fun shownLocal(eventIndex: Int, name: String): PropertyDefinition? = shown.events.getOrNull(eventIndex)?.locals?.firstOrNull { it.name == name }

    /**
     * The Property [name] that was shown, if the type declares it itself.
     */
    public fun shownProperty(name: String): PropertyDefinition? = shown.properties.firstOrNull { it.name == name }

    /**
     * The parameter [name] of [customBlock] that was shown.
     */
    public fun shownParameter(customBlock: String, name: String): PropertyDefinition? = shown.parametersOf(customBlock).firstOrNull { it.name == name }

    /**
     * The parameter [name] of [customBlock] there is now.
     */
    public fun nowParameter(customBlock: String, name: String): PropertyDefinition? = now.parametersOf(customBlock).firstOrNull { it.name == name }

    private fun BlockTypeDefinition.parametersOf(customBlock: String) = customBlocks.firstOrNull { it.name == customBlock }?.parameters.orEmpty()

    private fun blocksOf(shownIndex: Int, index: Int): FollowedList<BlockDefinition> {
        val before = shown.events[shownIndex]
        val after = now.events[index]
        return FollowedList(before.blocks, after.blocks) { blocks -> if (blocks === before.blocks) before.places.of(blocks) else after.places.of(blocks) }
    }

    public companion object {

        /**
         * Follows [shown] to the one of [types], and [projectBlocks] of its stand-in ([ProjectCustomBlocks]), it is now: the
         * one its Events or texts are in, whatever it is called by then, or the type of its name if none are in any. Null when it
         * is gone.
         */
        public fun of(shown: BlockTypeDefinition, types: List<BlockTypeDefinition>, projectBlocks: List<EventDefinition>, isChangedByOthers: (now: BlockTypeDefinition) -> Boolean = { true }): FollowedType? {
            val now = if (shown.name == ProjectCustomBlocks.TYPE_NAME) {
                ProjectCustomBlocks.standIn(projectBlocks)
            } else {
                val named = types.firstOrNull { it.name == shown.name }
                named?.takeIf { it === shown || it.sharesPlacesWith(shown) } ?: types.firstOrNull { it.sharesPlacesWith(shown) } ?: named
            }
            return now?.let { FollowedType(shown, it, isChangedByOthers) }
        }

        /**
         * Whether [now] is what the type [shown] became, called what it was or not.
         */
        public fun isSame(shown: BlockTypeDefinition, now: BlockTypeDefinition): Boolean = shown.name == now.name || now.sharesPlacesWith(shown)

        private fun BlockTypeDefinition.sharesPlacesWith(other: BlockTypeDefinition) =
            events.any { event -> event.places.isKnown && other.events.any { it.places.own === event.places.own } } ||
                (this is ManagerTypeDefinition && other is ManagerTypeDefinition && texts.any { text -> text.place !== Place.NONE && other.texts.any { it.place === text.place } })
    }
}

/**
 * Where what is in the list [shown] is in [now], by their places ([placesOf]), which aren't asked for while the lists are equal:
 * their indexes are the same then.
 */
private class FollowedList<T>(
    private val shown: List<T>,
    private val now: List<T>,
    placesOf: (List<T>) -> List<Place>,
) {
    private val isSame = shown === now || shown == now
    private val shownPlaces by lazy(LazyThreadSafetyMode.NONE) { placesOf(shown) }
    private val nowPlaces by lazy(LazyThreadSafetyMode.NONE) { placesOf(now) }

    fun indexOf(index: Int): Int? = if (isSame) index.takeIf { it in shown.indices } else shownPlaces.getOrNull(index)?.let(nowPlaces::indexOfPlace)

    /**
     * Whether the [count] from [index] are the ones from [at] now, in their order.
     */
    fun isRunAt(index: Int, at: Int, count: Int): Boolean = if (isSame) {
        index == at && index + count <= shown.size
    } else {
        (0 until count).all { offset -> shownPlaces.getOrNull(index + offset).let { it != null && it !== Place.NONE && nowPlaces.getOrNull(at + offset) === it } }
    }

    /**
     * Where something that was to go before what is at [index] goes: after what was before it, or before that when it is gone.
     * What was to go first or last goes first or last. Null when both are gone.
     */
    fun gap(index: Int): Int? = when {
        isSame -> index
        index <= 0 -> 0
        index >= shown.size -> now.size
        else -> indexOf(index - 1)?.plus(1) ?: indexOf(index)
    }

    /**
     * Where what is at [index] ends up when it is moved to [target], past what is there: right past it still, or where the gap
     * beyond it is when it is gone.
     */
    fun moveTarget(index: Int, target: Int): Int? {
        if (isSame) return target
        val from = indexOf(index) ?: return null
        val to = (if (target > index) indexOf(target)?.plus(1) ?: gap(target + 1) else indexOf(target) ?: gap(target)) ?: return null
        return if (to > from) to - 1 else to
    }
}

private fun List<Place>.indexOfPlace(place: Place): Int? = if (place === Place.NONE) null else indexOfFirst { it === place }.takeIf { it >= 0 }
