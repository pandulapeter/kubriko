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
 * The custom Blocks among [definitions] (an Actor type's whole family, or one Manager type) that take time: those holding
 * a Block that does, a call of one that does, by name, since a family's custom Blocks of one name are one function, or a
 * call of one of the project's that does: a hand-written function among [timeWords], by its full name, or a shared custom Block
 * among [sharedTakingTime], which only Actor types call. One with a result, given another Actor, or written in Kotlin never does, since
 * nothing could wait for it.
 */
internal fun customBlocksTakingTime(definitions: List<BlockTypeDefinition>, timeWords: Set<String>, sharedTakingTime: Set<String> = emptySet()): Set<String> {
    val events = definitions.flatMap { definition -> definition.customBlocks.filter(::canTakeTime).map { definition to it } }
    val taking = HashSet<String>()
    do {
        val added = events.filter { (definition, event) -> event.name !in taking && event.blocks.any { it.waitsIn(definition.kind) || (it is BlockDefinition.CallBlock && ((it.isOwnIn(definition) && (it.block in taking || it.block in sharedTakingTime)) || it.block in timeWords)) } }
        added.mapNotNullTo(taking) { (_, event) -> event.name }
    } while (added.isNotEmpty())
    return taking
}

/**
 * Whether [this] Block waits ([TimeBlock]) in a type of [kind]: one moving the Actor only in an Actor type, being a comment
 * elsewhere. What a conversation is made of counts too, since its lines and choices wait for the player and its sections end a
 * step.
 */
internal fun BlockDefinition.waitsIn(kind: BlockTypeKind) = (this is TimeBlock && (this !is MovingBlock || kind == BlockTypeKind.ACTOR)) || (this is ConversationBlock && isPartOfConversation) || this is StoryBlock

/**
 * Whether [this] call is of a custom Block of [definition], whose Blocks it is among: one naming no Manager type, or, in
 * a Manager type, one naming it.
 */
private fun BlockDefinition.CallBlock.isOwnIn(definition: BlockTypeDefinition) = manager == null || (definition is ManagerTypeDefinition && manager == definition.name)

/**
 * Whether the custom Block [event] can take time: it has no result, it needs no other Actor, which may be gone before it is over,
 * and its Blocks aren't Kotlin.
 */
private fun canTakeTime(event: EventDefinition) = event.result == null && event.otherActorType == null && !event.kotlinBody

/**
 * The custom Blocks that the Blocks of [typeName] call as their own and that take time: its family's with the shared ones, or a
 * Manager type's own.
 */
private fun BlockScope.customBlocksTakingTimeOf(typeName: String): Set<String> = when {
    managerTypes.any { it.name == typeName } -> managerTypes.first { it.name == typeName }.customBlocksTakingTime(timeWords)
    else -> family?.customBlocksTakingTimeOf(typeName, timeWords, sharedTakingTime).orEmpty() + sharedTakingTime
}

/**
 * The custom Blocks the Blocks here call as their own that take time ([customBlocksTakingTime]).
 */
public val BlockScope.customBlocksTakingTime: Set<String> get() = customBlocksTakingTimeOf(typeName)

/**
 * Whether [this] Block takes time where [scope] is: one that waits ([waitsIn]), or a call of a custom Block or a
 * hand-written function that takes time.
 */
public fun BlockDefinition.takesTime(scope: BlockScope): Boolean =
    waitsIn(scope.kind) || (this is BlockDefinition.CallBlock && (block in scope.timeWords || block in scope.customBlocksTakingTimeOf(manager ?: scope.typeName)))

/**
 * Whether the custom Block whose Event [scope] is about takes time, so it runs as a routine its callers wait for.
 */
public val BlockScope.isInCustomBlockTakingTime: Boolean get() = eventType == EventType.CUSTOM_BLOCK && customBlockName?.let { it in customBlocksTakingTime } == true

/**
 * Why a Block that takes time can't be where [scope] is, or null if it can: in a routine, or a custom Block that can wait,
 * outside a With Actors section.
 */
public val BlockScope.waitProblem: PlacementProblem? get() = waitProblemOf(eventType, customBlockResult, isAmongActors, needsOther = otherActor != null && !isAmongActors)

/**
 * Why a Block that takes time can't be in an Event of [eventType] (a custom Block's having [result], or one that [needsOther] Actor), in a With
 * Actors section or not ([isAmongActors]), or null if it can.
 */
private fun waitProblemOf(eventType: EventType?, result: CustomBlockResult?, isAmongActors: Boolean, needsOther: Boolean): PlacementProblem? = when {
    eventType == EventType.CUSTOM_BLOCK && result != null -> PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_RESULT
    eventType == EventType.CUSTOM_BLOCK && needsOther -> PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_OTHER
    eventType?.isRoutine != true && eventType != EventType.CUSTOM_BLOCK -> PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE
    isAmongActors -> PlacementProblem.BLOCK_TAKES_TIME_AMONG_ACTORS
    else -> null
}

/**
 * A place calling the custom Block [called] that couldn't wait for it once it took time: an Event of [typeName] that can't
 * wait ([waitProblem]), or one of another type ([isOfOtherType]), which only starts a custom Block of a Manager type.
 */
public class UnwaitedCall(public val called: String, public val typeName: String, public val event: EventDefinition, public val isOfOtherType: Boolean)

/**
 * The lines of types whose Blocks may call the custom Blocks of [typeName] as their own, its own first: its family, a Manager type
 * alone, or, for the shared custom Blocks, their stand-in and then every family.
 */
private fun BlockScope.linesCalling(typeName: String): List<List<BlockTypeDefinition>> {
    managerTypes.firstOrNull { it.name == typeName }?.let { return listOf(listOf(it)) }
    val family = family ?: return emptyList()
    if (typeName != ProjectCustomBlocks.TYPE_NAME) return listOf(family.familyOf(family.rootOf(typeName)).mapNotNull(family::definitionOf))
    val families = actorTypeNames.filter { family.parentOf(it) == null }.map { root -> family.familyOf(root).mapNotNull(family::definitionOf) }
    return listOf(listOf(ProjectCustomBlocks.standIn(sharedCustomBlocks))) + families
}

/**
 * The custom Blocks of [line] that take time once those [called] do, which the line calls as its own, with those of [called] themselves
 * that no type of it declares: each that calls one of them, however deep.
 */
private fun callersIn(line: List<BlockTypeDefinition>, called: Set<String>): Set<String> {
    val reached = LinkedHashSet(called)
    val waiting = ArrayDeque(reached)
    while (waiting.isNotEmpty()) {
        val name = waiting.removeFirst()
        line.forEach { definition ->
            definition.customBlocks.forEach { event ->
                val caller = checkNotNull(event.name)
                if (caller !in reached && event.blocks.any { it is BlockDefinition.CallBlock && it.isOwnIn(definition) && it.block == name }) {
                    reached.add(caller)
                    waiting.addLast(caller)
                }
            }
        }
    }
    return reached
}

/**
 * Each of the [linesCalling] the custom Block [name] of [typeName], with the names of the custom Blocks its Blocks call that would
 * take time once that one does.
 */
private fun BlockScope.linesTakingTimeWith(name: String, typeName: String): List<Pair<List<BlockTypeDefinition>, Set<String>>> {
    val lines = linesCalling(typeName)
    val own = lines.firstOrNull() ?: return emptyList()
    val called = callersIn(own, setOf(name))
    return listOf(own to called) + lines.drop(1).map { line ->
        val declared = line.flatMapTo(HashSet()) { definition -> definition.customBlocks.map { it.name } }
        line to callersIn(line, called.filterNotTo(LinkedHashSet()) { it in declared })
    }
}

/**
 * The custom Blocks that would take time once the custom Block [name] of [typeName] does, as the types declaring them and
 * their Events: every one of its name, and of each that calls one of them as its own, however deep, in every family for a shared one.
 */
public fun BlockScope.customBlocksTakingTimeWith(name: String, typeName: String = this.typeName): List<Pair<String, EventDefinition>> =
    linesTakingTimeWith(name, typeName).flatMap { (line, taking) ->
        line.flatMap { definition -> definition.customBlocks.filter { it.name in taking }.map { definition.name to it } }
    }

/**
 * A call that can't wait for the custom Block [name] of [typeName] once it takes time, straight or through the custom
 * Blocks that would take time with it ([customBlocksTakingTimeWith]), or null if every call can.
 */
public fun BlockScope.callUnableToWaitFor(name: String, typeName: String = this.typeName): UnwaitedCall? {
    val lines = linesTakingTimeWith(name, typeName)
    lines.forEach { (line, taking) -> unwaitedCallIn(line, taking)?.let { return it } }
    val (line, taking) = lines.firstOrNull() ?: return null
    if (line.none { it is ManagerTypeDefinition }) return null
    val others = actorTypeNames.mapNotNull { family?.definitionOf(it) } + managerTypes.filter { it.name != typeName }
    others.forEach { definition ->
        definition.events.forEach { event ->
            event.blocks.firstOrNull { it is BlockDefinition.CallBlock && it.manager == typeName && it.block in taking }
                ?.let { return UnwaitedCall((it as BlockDefinition.CallBlock).block, definition.name, event, isOfOtherType = true) }
        }
    }
    return null
}

/**
 * A call among the Blocks of [line] of one of its custom Blocks [taking] time, where nothing can wait for it.
 */
private fun unwaitedCallIn(line: List<BlockTypeDefinition>, taking: Set<String>): UnwaitedCall? {
    line.forEach { definition ->
        definition.events.forEach { event ->
            val isAmong = amongActorsOf(event.blocks)
            event.blocks.forEachIndexed { index, block ->
                if (block is BlockDefinition.CallBlock && block.isOwnIn(definition) && block.block in taking && waitProblemOf(event.type, event.result, isAmong[index], needsOther = event.otherActorType != null) != null) {
                    return UnwaitedCall(block.block, definition.name, event, isOfOtherType = false)
                }
            }
        }
    }
    return null
}

/**
 * Which custom Blocks take time, kept for the latest words and shared custom Blocks that take time alone, since those seldom
 * change, and recognized by identity first, since every Block of one scope asks with the same sets.
 */
internal class LatestTakingTime {
    @Volatile
    private var latest: Triple<Set<String>, Set<String>, Set<String>>? = null

    fun of(timeWords: Set<String>, sharedTakingTime: Set<String> = emptySet(), workOut: () -> Set<String>): Set<String> {
        latest?.let { (words, shared, taking) -> if (words.isSameAs(timeWords) && shared.isSameAs(sharedTakingTime)) return taking }
        return workOut().also { latest = Triple(timeWords, sharedTakingTime, it) }
    }

    private fun Set<String>.isSameAs(other: Set<String>) = this === other || this == other
}
