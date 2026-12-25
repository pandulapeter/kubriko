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
 * call of one of the project's hand-written functions that does, among [timeWords] by their full names. One
 * with a result, written in Kotlin, or of the project's never does, since nothing could wait for it.
 */
internal fun customBlocksTakingTime(definitions: List<BlockTypeDefinition>, timeWords: Set<String>): Set<String> {
    val events = definitions.flatMap { definition -> definition.customBlocks.filter { canTakeTime(it, definition.name) }.map { definition to it } }
    val taking = HashSet<String>()
    do {
        val added = events.filter { (definition, event) -> event.name !in taking && event.blocks.any { it.waitsIn(definition.kind) || (it is BlockDefinition.CallBlock && ((it.isOwnIn(definition) && it.block in taking) || it.block in timeWords)) } }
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
 * Whether the custom Block [event] of [typeName] can take time: it has no result, it needs no other Actor, which may be gone before it is over, its Blocks aren't Kotlin, and it isn't
 * one of the project's, which every Actor type would run in its own way.
 */
private fun canTakeTime(event: EventDefinition, typeName: String) = event.result == null && event.otherActorType == null && !event.kotlinBody && typeName != ProjectCustomBlocks.TYPE_NAME

/**
 * The custom Blocks that the Blocks of [typeName] call as their own and that take time: its family's, or a Manager
 * type's own (null if neither exists here).
 */
private fun BlockScope.customBlocksTakingTimeOf(typeName: String): Set<String> = when {
    managerTypes.any { it.name == typeName } -> managerTypes.first { it.name == typeName }.customBlocksTakingTime(timeWords)
    else -> family?.customBlocksTakingTimeOf(typeName, timeWords).orEmpty()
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
public val BlockScope.waitProblem: PlacementProblem? get() = waitProblemOf(eventType, customBlockResult, typeName, isAmongActors, needsOther = otherActor != null && !isAmongActors)

/**
 * Why a Block that takes time can't be in an Event of [eventType] (a custom Block's having [result], or one that [needsOther] Actor) of [typeName], in a With
 * Actors section or not ([isAmongActors]), or null if it can.
 */
private fun waitProblemOf(eventType: EventType?, result: CustomBlockResult?, typeName: String, isAmongActors: Boolean, needsOther: Boolean): PlacementProblem? = when {
    eventType == EventType.CUSTOM_BLOCK && typeName == ProjectCustomBlocks.TYPE_NAME -> PlacementProblem.BLOCK_TAKES_TIME_IN_PROJECT_BLOCK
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
 * The definitions of [typeName]'s line of custom Blocks: its family's, or the Manager type alone.
 */
private fun BlockScope.lineOf(typeName: String): List<BlockTypeDefinition> =
    managerTypes.filter { it.name == typeName }.ifEmpty { family?.let { family -> family.familyOf(family.rootOf(typeName)).mapNotNull(family::definitionOf) }.orEmpty() }

/**
 * The custom Blocks of [typeName]'s line that would take time once the custom Block [name] does, as the types declaring
 * them and their Events: every one of its name, and of each that calls one of them as its own, however deep.
 */
public fun BlockScope.customBlocksTakingTimeWith(name: String, typeName: String = this.typeName): List<Pair<String, EventDefinition>> {
    val line = lineOf(typeName)
    val reached = linkedSetOf(name)
    val waiting = ArrayDeque(reached)
    while (waiting.isNotEmpty()) {
        val called = waiting.removeFirst()
        line.forEach { definition ->
            definition.customBlocks.forEach { event ->
                val caller = event.name
                if (caller != null && caller !in reached && event.blocks.any { it is BlockDefinition.CallBlock && it.isOwnIn(definition) && it.block == called }) {
                    reached.add(caller)
                    waiting.addLast(caller)
                }
            }
        }
    }
    return line.flatMap { definition -> definition.customBlocks.filter { it.name in reached }.map { definition.name to it } }
}

/**
 * A call that can't wait for the custom Block [name] of [typeName] once it takes time, straight or through the custom
 * Blocks that would take time with it ([customBlocksTakingTimeWith]), or null if every call can.
 */
public fun BlockScope.callUnableToWaitFor(name: String, typeName: String = this.typeName): UnwaitedCall? {
    val reached = customBlocksTakingTimeWith(name, typeName).mapNotNullTo(HashSet()) { (_, event) -> event.name }
    val line = lineOf(typeName)
    line.forEach { definition ->
        definition.events.forEach { event ->
            val isAmong = amongActorsOf(event.blocks)
            event.blocks.forEachIndexed { index, block ->
                if (block is BlockDefinition.CallBlock && block.isOwnIn(definition) && block.block in reached && waitProblemOf(event.type, event.result, definition.name, isAmong[index], needsOther = event.otherActorType != null) != null) {
                    return UnwaitedCall(block.block, definition.name, event, isOfOtherType = false)
                }
            }
        }
    }
    if (line.none { it is ManagerTypeDefinition }) return null
    val others = actorTypeNames.mapNotNull { family?.definitionOf(it) } + managerTypes.filter { it.name != typeName }
    others.forEach { definition ->
        definition.events.forEach { event ->
            event.blocks.firstOrNull { it is BlockDefinition.CallBlock && it.manager == typeName && it.block in reached }
                ?.let { return UnwaitedCall((it as BlockDefinition.CallBlock).block, definition.name, event, isOfOtherType = true) }
        }
    }
    return null
}

/**
 * Which custom Blocks take time, kept for the latest words that take time alone, since those change only as the
 * project's Kotlin does, and recognized by identity first, since every Block of one scope asks with the same set.
 */
internal class LatestTakingTime {
    @Volatile
    private var latest: Pair<Set<String>, Set<String>>? = null

    fun of(timeWords: Set<String>, workOut: () -> Set<String>): Set<String> {
        latest?.let { (words, taking) -> if (words === timeWords || words == timeWords) return taking }
        return workOut().also { latest = timeWords to it }
    }
}
