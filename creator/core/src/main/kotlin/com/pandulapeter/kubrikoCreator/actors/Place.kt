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
 * What tells one Event, Block, or text apart from every other for as long as it exists, whatever it is changed to and wherever
 * it is moved: the same instance is the same thing. The types in memory are given them ([typesFollowing]), and the edits of
 * their lists hand them on, so that a change asked for while something else was being changed is made to what it was about
 * ([FollowedType]). They are never written to a file, and never make two definitions differ: every place equals every other.
 */
public class Place internal constructor() {
    override fun equals(other: Any?): Boolean = other is Place

    override fun hashCode(): Int = 0

    override fun toString(): String = "Place"

    public companion object {

        /**
         * The place of what isn't in a type in memory yet.
         */
        public val NONE: Place = Place()
    }
}

/**
 * Tells the thing [place] is of apart from every other, where places themselves are all equal: two are equal only for the same one.
 */
public class PlaceKey internal constructor(private val place: Place) {
    override fun equals(other: Any?): Boolean = other is PlaceKey && other.place === place

    override fun hashCode(): Int = System.identityHashCode(place)
}

/**
 * What tells the Event at [index] apart from every other, or null for one that isn't in a type in memory.
 */
public fun BlockTypeDefinition.eventKey(index: Int): PlaceKey? = events.getOrNull(index)?.places?.takeIf { it.isKnown }?.let { PlaceKey(it.own) }

/**
 * What tells the Block at [blockIndex] of the Event at [eventIndex] apart from every other, or null for one that isn't in a type in
 * memory.
 */
public fun BlockTypeDefinition.blockKey(eventIndex: Int, blockIndex: Int): PlaceKey? =
    events.getOrNull(eventIndex)?.takeIf { it.places.isKnown }?.let { it.places.of(it.blocks).getOrNull(blockIndex) }?.let(::PlaceKey)

/**
 * What tells the text at [index] apart from every other, or null for one that isn't in a type in memory.
 */
public fun ManagerTypeDefinition.textKey(index: Int): PlaceKey? = texts.getOrNull(index)?.place?.takeIf { it !== Place.NONE }?.let(::PlaceKey)

/**
 * The [Place]s of an Event and its Blocks.
 *
 * @param own The Event's.
 * @param blocks The Blocks as they were when [ofBlocks] were told: other ones in the Event by now were changed by something that
 *   doesn't know of places, after which each is the only one it can be told to be, or a new one.
 */
public class EventPlaces private constructor(
    internal val own: Place,
    private val blocks: List<BlockDefinition>,
    private val ofBlocks: List<Place>,
) {
    internal val isKnown get() = own !== Place.NONE

    /**
     * The places of [blocks], those the Event has now.
     */
    internal fun of(blocks: List<BlockDefinition>): List<Place> = if (blocks === this.blocks) ofBlocks else ofBlocks.following(this.blocks, blocks)

    /**
     * These once [blocks] took the place of [before], whose places [change] makes theirs of.
     */
    internal fun changed(before: List<BlockDefinition>, blocks: List<BlockDefinition>, change: (List<Place>) -> List<Place>): EventPlaces =
        if (isKnown) EventPlaces(own, blocks, change(of(before))) else this

    internal fun isOf(blocks: List<BlockDefinition>) = isKnown && blocks === this.blocks

    override fun equals(other: Any?): Boolean = other is EventPlaces

    override fun hashCode(): Int = 0

    override fun toString(): String = "EventPlaces"

    public companion object {

        /**
         * The places of an Event that isn't in a type in memory yet.
         */
        public val NONE: EventPlaces = EventPlaces(Place.NONE, emptyList(), emptyList())

        /**
         * The places of a new Event holding [blocks].
         */
        internal fun ofNew(blocks: List<BlockDefinition>) = EventPlaces(Place(), blocks, blocks.map { Place() })
    }
}

/**
 * [this] Event as another one than it is a copy of.
 */
public fun EventDefinition.asNew(): EventDefinition = if (places.isKnown) copy(places = EventPlaces.NONE) else this

/**
 * An Event no type has yet, like this one but with [blocks], none of which is one it had.
 */
public fun EventDefinition.asNewWith(blocks: List<BlockDefinition>): EventDefinition = asNew().withBlocks(blocks) { it }

/**
 * [this] type as another one than it is a copy of.
 */
public fun BlockTypeDefinition.asNew(): BlockTypeDefinition = withEvents(events.map { it.asNew() }).let { type ->
    if (type is ManagerTypeDefinition) type.copy(texts = type.texts.map { it.copy(place = Place.NONE) }) else type
}

/**
 * [this] Event with [blocks], whose places [change] makes of those of the Blocks it has, by the change that made [blocks] of
 * them.
 */
internal fun EventDefinition.withBlocks(blocks: List<BlockDefinition>, change: (List<Place>) -> List<Place>): EventDefinition =
    copy(blocks = blocks, places = places.changed(this.blocks, blocks, change))

/**
 * [this] Event with each of its Blocks changed by [change] where it is.
 */
internal fun EventDefinition.withBlocksChanged(change: (BlockDefinition) -> BlockDefinition): EventDefinition = withBlocks(blocks.map(change)) { it }

/**
 * [this] Event with each of its Blocks for which [change] has any replaced by those, which are new.
 */
internal fun EventDefinition.withBlocksExpanded(change: (BlockDefinition) -> List<BlockDefinition>?): EventDefinition {
    val expanded = blocks.map(change)
    return withBlocks(blocks.flatMapIndexed { index, block -> expanded[index] ?: listOf(block) }) { places ->
        places.flatMapIndexed { index, place -> expanded[index]?.map { Place() } ?: listOf(place) }
    }
}

/**
 * [this] Event with those of its Blocks that [isKept], by their indexes, each changed by [change] where it is.
 */
public fun EventDefinition.withBlocksKept(isKept: (index: Int) -> Boolean, change: (index: Int, BlockDefinition) -> BlockDefinition = { _, block -> block }): EventDefinition =
    withBlocks(blocks.mapIndexedNotNull { index, block -> if (isKept(index)) change(index, block) else null }) { places -> places.filterIndexed { index, _ -> isKept(index) } }
