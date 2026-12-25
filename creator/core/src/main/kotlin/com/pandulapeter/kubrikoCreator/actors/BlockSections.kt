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
 * Whether [this] Block starts a section, which runs up to its end Block.
 */
public val BlockDefinition.opensSection: Boolean
    get() = this is BlockDefinition.If || this is BlockDefinition.Repeat || this is BlockDefinition.WithActors || this == TimeBlock.RepeatForever || this is ConversationBlock.Choice

/**
 * The scope each of [blocks] runs in, all of them one Event's, whose scope is [this] one ([BlockScope.forEvent]): those in a
 * With Actors section reach the Actor it runs for as their other Actor. A With Actors Block itself runs outside its section.
 */
public fun BlockScope.scopesOf(blocks: List<BlockDefinition>): List<BlockScope> = valuesOf(blocks, outside = this) { scope, section ->
    (if (section is BlockDefinition.WithActors) scope.inSectionOf(section).copy(isAmongActors = true) else scope).copy(isRepeated = true)
}

/**
 * Whether each of [blocks] is in a With Actors section, which goes through its Actors in one frame.
 */
public fun amongActorsOf(blocks: List<BlockDefinition>): List<Boolean> = valuesOf(blocks, outside = false) { isAmong, section -> isAmong || section is BlockDefinition.WithActors }

/**
 * A value for each of [blocks]: [outside] for those in no With Actors section, and what [inside] makes of the value around
 * a section for those in it.
 */
private fun <T> valuesOf(blocks: List<BlockDefinition>, outside: T, inside: (T, BlockDefinition) -> T): List<T> {
    if (blocks.none { it.isRepeating }) return List(blocks.size) { outside }
    val nesting = BlockNesting.of(blocks).first
    val sections = ArrayDeque(listOf(outside))
    return blocks.mapIndexed { index, block ->
        if (nesting[index].role == BlockNesting.Role.CLOSES) sections.removeLast()
        sections.last().also { value ->
            if (nesting[index].role == BlockNesting.Role.OPENS) sections.addLast(if (block.isRepeating) inside(value, block) else value)
        }
    }
}

/**
 * The Actor type of [family] the other Actor each Block of [event] reaches is of, or null where there is none or it may be any
 * Actor. An Event for one of [words] reaches the Actor that function takes, and one about or limited to a state of
 * [typeName] the Actor the state carries.
 */
public fun otherActorTypesOf(event: EventDefinition, words: List<KotlinWord>, family: ActorTypeFamily, typeName: String): List<String?> {
    val outside = when (event.type) {
        EventType.COLLISION, EventType.CONVERSATION, EventType.CUSTOM_BLOCK -> event.otherActorType
        EventType.OFFER_INTERACTION, EventType.IN_REACH, EventType.OUT_OF_REACH, EventType.INTERACTED_WITH -> family.interactorType
        EventType.CUSTOM_EVENT -> words.firstOrNull { it.isEvent && it.qualifiedName == event.customEvent }?.otherActorIn(family)?.actorType
        else -> event.trigger.state?.let { family.carriedActorsOf(typeName)[it] }?.actorType
    }
    return valuesOf(event.blocks, outside) { around, section -> if (section is BlockDefinition.WithActors) family.actorTypeOf(section.actorType) ?: section.actorType else around }
}

/**
 * Those of [blocks], one Event's, whose other Actor is the Event's: in no With Actors section, which has one of its own.
 */
public fun outsideWithActors(blocks: List<BlockDefinition>): List<BlockDefinition> =
    valuesOf(blocks, outside = true) { _, _ -> false }.let { isOutside -> blocks.filterIndexed { index, _ -> isOutside[index] } }

/**
 * Whether [this] Block reaches the other Actor: to move, draw, or remove it, bounce off it, or send to it, or through a Property of one of
 * [actorTypeNames]. A call may give it to a hand-written function ([givesOther]). A Kotlin Block may too.
 */
public fun BlockDefinition.reachesOther(actorTypeNames: Collection<String>): Boolean = needsOther ||
    (this is BlockDefinition.SendEvent && to == EventReceivers.OTHER) ||
    (listOfNotNull(propertyReference) + checkedCondition?.propertyReferences.orEmpty() + valuePropertyReferences).any { it.manager in actorTypeNames } ||
    (this is ConversationBlock.StartConversation && with == ConversationPartner.OTHER) ||
    (this is TemplateBlock && PropertyPlaceholders.find(template).any { it.manager in actorTypeNames })

/**
 * Whether [this] Event's Blocks reach its own other Actor rather than a With Actors section's: with a Block
 * ([reachesOther]), a call handing it to a hand-written function, or Kotlin naming `other`. [scope] is the Event's
 * ([BlockScope.forEvent]), and [actorTypeNames] the project's Actor types.
 */
public fun EventDefinition.reachesItsOther(actorTypeNames: Collection<String>, scope: BlockScope): Boolean = outsideWithActors(blocks).let { reaching ->
    reaching.any { it.reachesOther(actorTypeNames) || scope.givesOther(it) } || isOwnValueCheckedOrNamedInKotlin(copy(blocks = reaching), OtherActor.NAME)
}

/**
 * Where a Block that needs another Actor goes in [blocks] unless it is placed by hand, the Event's scope being [this] one:
 * last, if there is another Actor there, otherwise last in the last With Actors section; null if it can't go anywhere.
 */
public fun BlockScope.indexWithOther(blocks: List<BlockDefinition>): Int? = indexWhere(blocks) { it.otherActor != null }

/**
 * Last in [blocks] if the scope there is one [fits] takes, otherwise last in the last With Actors section with one; null if
 * there is none.
 */
public fun BlockScope.indexWhere(blocks: List<BlockDefinition>, fits: (BlockScope) -> Boolean): Int? {
    if (fits(scopeAfter(blocks))) return blocks.size
    val section = blocks.indices.lastOrNull { index -> (blocks[index] as? BlockDefinition.WithActors)?.let { fits(inSectionOf(it)) } == true } ?: return null
    return BlockNesting.sectionOf(blocks, section).last
}

/**
 * The scope a Block added after the last of [blocks] would run in, of the Event whose scope is [this] one.
 */
public fun BlockScope.scopeAfter(blocks: List<BlockDefinition>): BlockScope = scopesOf(blocks + BlockDefinition.Stop()).last()

/**
 * The scope of a Block put before the one at [gap] of [event], or after its last, in the type this is the scope of.
 */
public fun BlockScope.forEventAt(event: EventDefinition, gap: Int): BlockScope = forEvent(event).scopeAfter(event.blocks.take(gap))

/**
 * Whether the section this Block opens may run its Blocks more than once.
 */
internal val BlockDefinition.isRepeating: Boolean get() = this is BlockDefinition.Repeat || this is BlockDefinition.WithActors || this == TimeBlock.RepeatForever
