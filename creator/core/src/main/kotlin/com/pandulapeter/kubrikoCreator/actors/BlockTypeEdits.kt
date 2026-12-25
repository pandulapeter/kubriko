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
 * [event] inserted as a new one at [eventIndex], or at the nearest end when [eventIndex] is out of range.
 */
public fun BlockTypeDefinition.withEventInserted(eventIndex: Int, event: EventDefinition): BlockTypeDefinition = withEvents(
    events.toMutableList().apply { add(eventIndex.coerceIn(0, size), event.asNew()) },
)

/**
 * The Event at [eventIndex] removed, or the type as it is when there is none.
 */
public fun BlockTypeDefinition.withEventRemoved(eventIndex: Int): BlockTypeDefinition = if (eventIndex in events.indices) {
    withEvents(events.filterIndexed { index, _ -> index != eventIndex })
} else {
    this
}

/**
 * The Event at [eventIndex] moved to [targetIndex].
 */
public fun BlockTypeDefinition.withEventMoved(eventIndex: Int, targetIndex: Int): BlockTypeDefinition = if (eventIndex in events.indices) {
    withEvents(events.moved(eventIndex, targetIndex))
} else {
    this
}

/**
 * The Event at [eventIndex] reacting to [key].
 */
public fun BlockTypeDefinition.withEventKey(eventIndex: Int, key: KeyChoice): BlockTypeDefinition = withEvent(eventIndex) { it.copy(key = key) }

/**
 * The Event at [eventIndex] reacting to the Timer [timer].
 */
public fun BlockTypeDefinition.withEventTimer(eventIndex: Int, timer: String): BlockTypeDefinition = withEvent(eventIndex) { it.copy(timer = timer) }

/**
 * The Timers its timerFinished Events react to and its Blocks start or stop.
 */
public val BlockTypeDefinition.timerNames: List<String>
    get() = events.flatMap { event -> listOfNotNull(event.trigger.timer) + event.blocks.mapNotNull { it.timerName } }.distinct()

/**
 * Every timerFinished Event and Timer Block that names the Timer [oldName] names [newName] instead, and so does the
 * Kotlin using its generated members ([TimerNaming.generatedNamesOf]).
 */
public fun BlockTypeDefinition.withTimerRenamed(oldName: String, newName: String): BlockTypeDefinition = withNames(renaming(NamedKind.TIMER, oldName, newName))
    .withKotlinCode { code -> TimerNaming.generatedNamesOf(oldName).zip(TimerNaming.generatedNamesOf(newName)).fold(code) { renamed, (old, new) -> KotlinIdentifiers.withRenamed(renamed, old, new) } }

/**
 * The Event at [eventIndex] reacting to colliding with [actorTypeName].
 */
public fun BlockTypeDefinition.withEventOtherActorType(eventIndex: Int, actorTypeName: String?): BlockTypeDefinition = withEvent(eventIndex) { it.copy(otherActorType = actorTypeName) }

/**
 * [block] inserted at [blockIndex] of the Event at [eventIndex], or at the nearest end when [blockIndex] is out of range.
 */
public fun BlockTypeDefinition.withBlockInserted(eventIndex: Int, blockIndex: Int, block: BlockDefinition): BlockTypeDefinition = withEvent(eventIndex) { event ->
    val index = blockIndex.coerceIn(0, event.blocks.size)
    event.withBlocks(event.blocks.withInserted(index, listOf(block))) { it.withInserted(index, listOf(Place())) }
}

/**
 * The Block at [blockIndex] of the Event at [eventIndex] replaced by [block].
 */
public fun BlockTypeDefinition.withBlockReplaced(eventIndex: Int, blockIndex: Int, block: BlockDefinition): BlockTypeDefinition = withEvent(eventIndex) { event ->
    if (blockIndex in event.blocks.indices) event.withBlocks(event.blocks.mapIndexed { index, it -> if (index == blockIndex) block else it }) { it } else event
}

/**
 * The Block at [blockIndex] of the Event at [eventIndex] removed.
 */
public fun BlockTypeDefinition.withBlockRemoved(eventIndex: Int, blockIndex: Int): BlockTypeDefinition = withEvent(eventIndex) { event ->
    event.withBlocksKept(isKept = { it != blockIndex })
}

/**
 * The [count] Blocks from [blockIndex] of the Event at [eventIndex] replaced by [blocks], or the Event as it was when that
 * range isn't in it. Those of [blocks] that were in the range stay what they were ([Place]): [origins] says for each which of the
 * range it was, or null for a new one, and without it they are told where that is possible.
 */
public fun BlockTypeDefinition.withBlocksReplaced(eventIndex: Int, blockIndex: Int, count: Int, blocks: List<BlockDefinition>, origins: List<Int?>? = null): BlockTypeDefinition =
    withEvent(eventIndex) { event ->
        if (blockIndex !in 0..event.blocks.size || count < 0 || count > event.blocks.size - blockIndex) {
            event
        } else {
            val end = blockIndex + count
            val replaced = event.blocks.subList(blockIndex, end)
            event.withBlocks(event.blocks.subList(0, blockIndex) + blocks + event.blocks.subList(end, event.blocks.size)) { places ->
                val inRange = places.subList(blockIndex, end)
                places.subList(0, blockIndex) + (origins?.map { it?.let(inRange::get) ?: Place() } ?: inRange.following(replaced, blocks)) + places.subList(end, places.size)
            }
        }
    }

/**
 * The Block at [blockIndex] of the Event at [eventIndex] moved to [targetIndex].
 */
public fun BlockTypeDefinition.withBlockMoved(eventIndex: Int, blockIndex: Int, targetIndex: Int): BlockTypeDefinition = withEvent(eventIndex) { event ->
    if (blockIndex in event.blocks.indices) event.withBlocks(event.blocks.moved(blockIndex, targetIndex)) { it.moved(blockIndex, targetIndex) } else event
}

/**
 * The Blocks at [blockIndexes] of the Event at [eventIndex] moved, in their order, into the Event at [targetEventIndex] at
 * [targetIndex] (or the nearest end when that is out of range), or the type as it was when either Event or a Block isn't
 * in it, or both are one Event.
 */
public fun BlockTypeDefinition.withBlocksMovedToEvent(eventIndex: Int, blockIndexes: IntRange, targetEventIndex: Int, targetIndex: Int): BlockTypeDefinition {
    val source = events.getOrNull(eventIndex)
    val blocks = source?.blocks
    if (blocks == null || targetEventIndex !in events.indices || targetEventIndex == eventIndex || blockIndexes.isEmpty() || blockIndexes.first < 0 || blockIndexes.last > blocks.lastIndex) return this
    return withBlocksReplaced(eventIndex, blockIndexes.first, blockIndexes.count(), emptyList()).withEvent(targetEventIndex) { event ->
        val index = targetIndex.coerceIn(0, event.blocks.size)
        event.withBlocks(event.blocks.withInserted(index, blocks.slice(blockIndexes))) { it.withInserted(index, source.places.of(blocks).slice(blockIndexes)) }
    }
}

/**
 * Every place that names the Actor type [oldName], and the Kotlin code naming its class or its base class, names [newName]
 * instead.
 */
public fun BlockTypeDefinition.withOtherActorTypeRenamed(oldName: String, newName: String): BlockTypeDefinition = withNames(renaming(NamedKind.TYPE, oldName, newName)).withKotlinCode { code ->
    KotlinIdentifiers.withRenamed(code, oldName, newName).let { KotlinIdentifiers.withRenamed(it, oldName + BlockTypeNaming.BASE_SUFFIX, newName + BlockTypeNaming.BASE_SUFFIX) }
}

/**
 * Every place that names the Manager type [oldName], and the Kotlin code using it (by its class, or, in another type, by the
 * field the generated code looks it up in), names [newName] instead.
 */
public fun BlockTypeDefinition.withManagerRenamed(oldName: String, newName: String): BlockTypeDefinition = withNames(renaming(NamedKind.TYPE, oldName, newName)).withKotlinCode { code ->
    KotlinIdentifiers.withRenamed(code, oldName, newName).let { renamed ->
        if (name == oldName) renamed else KotlinIdentifiers.withRenamed(renamed, scope.managerField(oldName), scope.managerField(newName))
    }
}

/**
 * Every Block, text, and Kotlin code of another type that uses the Property [oldName] of the Manager type [manager]
 * uses [newName] instead. The Manager type's own code follows through [withPropertyReplaced].
 */
public fun BlockTypeDefinition.withManagerPropertyRenamed(manager: String, oldName: String, newName: String): BlockTypeDefinition =
    withNames(renaming(NamedKind.PROPERTY, oldName, newName) { it.owner == manager })
        .withKotlinCode { if (name == manager) it else KotlinIdentifiers.withRenamed(it, oldName, newName, receiver = scope.managerField(manager)) }

/**
 * Every Block that uses the Property [oldName] of the other Actor as one of [actorTypes], or gives it to an Actor it adds of
 * one, uses [newName] instead, as does a
 * Kotlin Block where the other Actor is one of them ([otherActorTypesOf]).
 */
public fun BlockTypeDefinition.withOtherPropertyRenamed(
    actorTypes: Collection<String>,
    oldName: String,
    newName: String,
    words: List<KotlinWord>,
    family: ActorTypeFamily,
): BlockTypeDefinition = withEvents(
    withNames(family.namesOfActorsOf(actorTypes.toSet()).let { owners -> renaming(NamedKind.PROPERTY, oldName, newName) { it.owner in owners } }).events.map { event ->
        val others = otherActorTypesOf(event, words, family, name)
        event.withBlocksKept(isKept = { true }) { index, block ->
            if (block is BlockDefinition.Kotlin && others[index] in actorTypes) {
                block.copy(code = withStatementsChanged(block.code) { KotlinIdentifiers.withRenamed(it, oldName, newName, receiver = OtherActor.NAME) })
            } else {
                block
            }
        }
    },
)

/**
 * [property] inserted at [index], or at the nearest end when [index] is out of range.
 */
public fun BlockTypeDefinition.withPropertyInserted(index: Int, property: PropertyDefinition): BlockTypeDefinition = withProperties(
    properties.toMutableList().apply { add(index.coerceIn(0, size), property) },
)

/**
 * The Property called [name] removed, or the type as it is when it has none.
 */
public fun BlockTypeDefinition.withPropertyRemoved(name: String): BlockTypeDefinition = withProperties(properties.filter { it.name != name }).run {
    if (events.none { event -> event.startingFacts.orEmpty().any { it.name == name } }) this else withEvents(events.map { event -> event.copy(startingFacts = event.startingFacts?.filter { it.name != name }) })
}

/**
 * The Property called [name] replaced by [property]. If that renames it, the Blocks that change it (and Log Blocks,
 * texts, and Kotlin code that use it) follow.
 */
public fun BlockTypeDefinition.withPropertyReplaced(name: String, property: PropertyDefinition): BlockTypeDefinition = withProperties(properties.map { if (it.name == name) property else it }).let { replaced ->
    if (property.name == name) replaced else replaced.withPropertyUsesRenamed(name, property.name)
}

/**
 * The Blocks that change the type's own or inherited Property [oldName] (and Log Blocks, texts, and Kotlin code that use
 * it) use [newName] instead.
 */
public fun BlockTypeDefinition.withPropertyUsesRenamed(oldName: String, newName: String): BlockTypeDefinition =
    withNames(renaming(NamedKind.PROPERTY, oldName, newName) { it.owner == null && it.role != NameRole.DECLARES })
        .withKotlinCode { KotlinIdentifiers.withRenamed(it, oldName, newName) }

/**
 * [text] inserted at [index], or at the nearest end when [index] is out of range.
 */
public fun ManagerTypeDefinition.withTextInserted(index: Int, text: ScreenTextDefinition): ManagerTypeDefinition = copy(
    texts = texts.toMutableList().apply { add(index.coerceIn(0, size), text.copy(place = Place.NONE)) },
)

/**
 * The text at [index] replaced by [text].
 */
public fun ManagerTypeDefinition.withTextReplaced(index: Int, text: ScreenTextDefinition): ManagerTypeDefinition = copy(
    texts = texts.mapIndexed { textIndex, it -> if (textIndex == index) text.copy(place = it.place) else it },
)

/**
 * The text at [index] removed.
 */
public fun ManagerTypeDefinition.withTextRemoved(index: Int): ManagerTypeDefinition = copy(texts = texts.filterIndexed { textIndex, _ -> textIndex != index })

internal fun BlockTypeDefinition.withEvent(eventIndex: Int, change: (EventDefinition) -> EventDefinition) = if (eventIndex in events.indices) {
    withEvents(events.mapIndexed { index, event -> if (index == eventIndex) change(event) else event })
} else {
    this
}

internal fun BlockTypeDefinition.withBlocks(change: (BlockDefinition) -> BlockDefinition) = withEvents(
    events.map { event -> event.withBlocksChanged(change) },
)

/**
 * The code of its Kotlin Blocks and, for a Manager type, its Kotlin UI changed by [change], except the import lines it
 * starts with.
 */
internal fun BlockTypeDefinition.withKotlinCode(change: (String) -> String): BlockTypeDefinition {
    val statementsChange = { code: String -> withStatementsChanged(code, change) }
    return withBlocks { if (it is BlockDefinition.Kotlin) it.copy(code = statementsChange(it.code)) else it }.let { changed ->
        when (changed) {
            is ManagerTypeDefinition -> changed.copy(kotlinUi = changed.kotlinUi?.let(statementsChange))
            is ActorTypeDefinition -> changed
        }
    }
}

/**
 * [code] with [change] applied to what follows the import lines it starts with, which are kept exactly as they are, so a
 * rename never touches a package name.
 */
private fun withStatementsChanged(code: String, change: (String) -> String): String {
    val lines = code.lines()
    val headerSize = KotlinUi.headerLineCount(code)
    if (headerSize == 0) return change(code)
    if (headerSize == lines.size) return code
    return lines.take(headerSize).joinToString("\n") + "\n" + change(lines.drop(headerSize).joinToString("\n"))
}

private val BlockTypeDefinition.scope get() = BlockScope(name, kind, properties)

private fun <T> List<T>.withInserted(index: Int, added: List<T>) = subList(0, index) + added + subList(index, size)

private fun <T> List<T>.moved(index: Int, targetIndex: Int) = toMutableList().apply { add(targetIndex.coerceIn(indices), removeAt(index)) }
