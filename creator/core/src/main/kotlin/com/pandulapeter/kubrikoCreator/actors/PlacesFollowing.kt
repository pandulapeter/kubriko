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

import java.util.Collections
import java.util.IdentityHashMap

/**
 * [this] type list as it is in memory once it takes the place of [before]: every Event, Block, and text has a [Place], the one
 * it had wherever that can be told, which an edit that hands them on always can. What was read from a file again, or replaced
 * whole, is what it was only where it is the only one like it on both sides; whatever else there is counts as new. No two types
 * share a place: the one that was there under its name keeps it, and in a copy of it whatever has it is new.
 */
internal fun List<BlockTypeDefinition>.typesFollowing(before: List<BlockTypeDefinition>): List<BlockTypeDefinition> {
    val previous = before.asReversed().associateBy { it.name }
    val taken = newPlaceSet()
    val followed = toMutableList()
    indices.sortedBy { this[it].name !in previous }.forEach { index -> followed[index] = this[index].following(previous[this[index].name], taken) }
    return followed
}

private fun BlockTypeDefinition.following(before: BlockTypeDefinition?, taken: MutableSet<Place>): BlockTypeDefinition {
    if (before == this) {
        before.events.forEach { taken += it.places.own }
        (before as? ManagerTypeDefinition)?.texts?.forEach { taken += it.place }
        return before
    }
    val followed = events.eventsFollowing(before?.events.orEmpty(), taken).let { if (it === events) this else withEvents(it) }
    if (followed !is ManagerTypeDefinition) return followed
    return followed.texts.textsFollowing((before as? ManagerTypeDefinition)?.texts.orEmpty(), taken).let { if (it === followed.texts) followed else followed.copy(texts = it) }
}

/**
 * [this] list of Events as [typesFollowing] says, once it takes the place of [before]. The places in [taken] are others', and
 * those of these are added to it.
 */
internal fun List<EventDefinition>.eventsFollowing(before: List<EventDefinition>, taken: MutableSet<Place> = newPlaceSet()): List<EventDefinition> {
    if (this === before) return onEach { taken += it.places.own }
    val isKept = map { it.places.isKnown && taken.add(it.places.own) }
    if (isKept.all { it } && all { it.places.isOf(it.blocks) }) return this
    val left = before.filter { it.places.isKnown && it.places.own !in taken }
    val unknown = indices.filter { !isKept[it] }
    val matches = onlyMatches(left, unknown.map(::get), { ByIdentity(it) }, { it }, { it.trigger })
    val followed = HashMap<Int, EventDefinition>()
    unknown.forEachIndexed { index, eventIndex -> matches[index]?.let { followed[eventIndex] = left[it] } }
    return mapIndexed { index, event ->
        if (isKept[index] && event.places.isOf(event.blocks)) return@mapIndexed event
        val places = if (isKept[index]) event.places else followed[index]?.places
        event.copy(places = places?.changed(event.blocks, event.blocks) { it } ?: EventPlaces.ofNew(event.blocks))
    }.onEach { taken += it.places.own }
}

private fun List<ScreenTextDefinition>.textsFollowing(before: List<ScreenTextDefinition>, taken: MutableSet<Place>): List<ScreenTextDefinition> {
    if (this === before) return onEach { taken += it.place }
    val isKept = map { it.place !== Place.NONE && taken.add(it.place) }
    if (isKept.all { it }) return this
    val left = before.filter { it.place !in taken }
    val unknown = indices.filter { !isKept[it] }
    val matches = onlyMatches(left, unknown.map(::get), { ByIdentity(it) }, { it })
    val followed = HashMap<Int, Place>()
    unknown.forEachIndexed { index, textIndex -> matches[index]?.let { followed[textIndex] = left[it].place } }
    return mapIndexed { index, text -> if (isKept[index]) text else text.copy(place = followed[index] ?: Place()) }.onEach { taken += it.place }
}

/**
 * [this] list of places of [before] as those of [after], which took its place.
 */
internal fun <T : Any> List<Place>.following(before: List<T>, after: List<T>): List<Place> {
    val matches = onlyMatches(before, after, { ByIdentity(it) }, { it })
    return after.indices.map { index -> matches[index]?.let(::get) ?: Place() }
}

/**
 * For each of [after], the index of the one of [before] it is, or null when that can't be told: the only one with the same key
 * on both sides, by the first of [keys] that tells it among those left.
 */
private fun <T : Any> onlyMatches(before: List<T>, after: List<T>, vararg keys: (T) -> Any): List<Int?> {
    val matches = arrayOfNulls<Int>(after.size)
    val left = before.indices.toMutableSet()
    keys.forEach { key ->
        val old = left.groupBy { key(before[it]) }
        after.indices.filter { matches[it] == null }.groupBy { key(after[it]) }.forEach { (value, indexes) ->
            val match = old[value]?.singleOrNull()
            if (match != null && indexes.size == 1) {
                matches[indexes.single()] = match
                left -= match
            }
        }
    }
    return matches.asList()
}

private class ByIdentity(private val value: Any) {
    override fun equals(other: Any?) = other is ByIdentity && other.value === value

    override fun hashCode() = System.identityHashCode(value)
}

private fun newPlaceSet(): MutableSet<Place> = Collections.newSetFromMap(IdentityHashMap())
