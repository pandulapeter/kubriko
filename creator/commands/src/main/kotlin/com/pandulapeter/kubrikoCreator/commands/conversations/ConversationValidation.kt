/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.conversations

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.leaves
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.familyCustomBlockNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes

/**
 * Why Events of [types] can't be of the type [typeName]: a stand-in holds one kind of them alone, and nothing else holds a
 * conversation.
 */
internal fun validateFitting(typeName: String, types: List<EventType>): Rejection? = when (StandIn.called(typeName)) {
    StandIn.PROJECT_BLOCKS -> Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS).takeIf { types.any { !it.isCustomBlock } }
    StandIn.CONVERSATIONS -> Rejection(CommandProblem.CONVERSATIONS_ONLY).takeIf { types.any { it != EventType.CONVERSATION } }
    null -> Rejection(PlacementProblem.EVENT_CONVERSATION_IN_TYPE).takeIf { EventType.CONVERSATION in types }
}

/**
 * The names a new Event of [type] in the type [typeName] can't take: the other conversations', with those of the files that can't be
 * read, the beats of every storyline, or for any other kind the custom Blocks' of its family.
 */
internal fun CommandContext.takenEventNames(typeName: String, type: EventType): List<String> = when (type) {
    EventType.CONVERSATION -> takenConversationNames()
    EventType.BEAT -> Storylines.beatNamesOf(model.types)
    else -> familyCustomBlockNames(typeName)
}

/**
 * The names of the conversations, with those of their files that couldn't be read, which keep their names.
 */
internal fun CommandContext.takenConversationNames(): List<String> =
    model.conversations.mapNotNull { it.name } + requireBlockTypes.unreadableFiles.value.filter { DefinitionKinds.CONVERSATIONS.holds(it.path) }.map { it.name }

/**
 * The conversations, at the one called the first of [names] that one is, if any is.
 */
internal fun CommandContext.targetOfConversation(vararg names: String): CommandTarget = CommandTarget.BlockType(
    name = Conversations.TYPE_NAME,
    eventIndex = names.firstNotNullOfOrNull { name -> model.conversations.indexOfFirst { it.name == name }.takeIf { it >= 0 } },
)

/**
 * Why there is no conversation called [name] to change.
 */
internal fun CommandContext.validateConversation(name: String): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    model.conversations.none { it.name == name } -> unknownConversation(name, model.conversations.mapNotNull { it.name })
    else -> null
}

private fun unknownConversation(name: String, names: Collection<String>) = SimilarNames.rejection(LookupProblem.CONVERSATION_UNKNOWN, LookupProblem.CONVERSATION_UNKNOWN_SIMILAR, name, names, name)

/**
 * Why the conversation [event] can't have its name beside [otherNames].
 */
internal fun validateConversationName(event: EventDefinition, otherNames: List<String>): Rejection? = ConversationNaming.validate(event.name.orEmpty(), otherNames)?.let(::Rejection)

/**
 * Why what [block] says of conversations can't be so where [scope] is: a speaker who isn't of the cast, the other Actor saying something
 * where there is none, a conversation that isn't there, or one started without the Actor it is held with, or with one of
 * another type. What isn't chosen yet is allowed, as anywhere.
 */
internal fun validateConversationNames(block: BlockDefinition, scope: BlockScope): Rejection? = when (block) {
    is ConversationBlock.Say -> when (val speaker = block.speaker) {
        is Speaker.Member -> speaker.name.takeIf { it.isNotEmpty() && it !in scope.cast }
            ?.let { SimilarNames.rejection(LookupProblem.CAST_MEMBER_UNKNOWN, LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR, it, scope.cast.keys, it) }
        Speaker.Other -> Rejection(PlacementProblem.CONVERSATION_OTHER_WITHOUT_OTHER).takeIf { scope.otherActor == null }
        Speaker.Narrator, Speaker.Player -> null
    }
    is ConversationBlock.StartConversation -> validateStart(block, scope)
    // A conversation's Timers would be nobody's: it is no type, and holds nothing once it ended.
    is BlockDefinition.StartTimer, is BlockDefinition.StopTimer -> Rejection(CommandProblem.CONVERSATION_TIMER).takeIf { scope.typeName == Conversations.TYPE_NAME }
    is ConditionBlock -> block.condition.leaves.firstNotNullOfOrNull { (it as? ConditionDefinition.Conversation)?.conversation }?.takeIf { it.isNotEmpty() && it !in scope.conversations }
        ?.let { unknownConversation(it, scope.conversations.keys) }
    else -> null
}

private fun validateStart(block: ConversationBlock.StartConversation, scope: BlockScope): Rejection? {
    if (block.with == ConversationPartner.THIS && scope.kind == BlockTypeKind.MANAGER) return Rejection(PlacementProblem.CONVERSATION_WITH_THIS_IN_MANAGER_TYPE)
    if (block.with == ConversationPartner.OTHER && scope.otherActor == null) return Rejection(PlacementProblem.CONVERSATION_WITH_OTHER_WITHOUT_OTHER)
    if (block.conversation.isEmpty()) return null
    if (block.conversation !in scope.conversations) return unknownConversation(block.conversation, scope.conversations.keys)
    val partnerType = scope.conversations[block.conversation]?.takeIf { it in scope.actorTypeNames } ?: return null
    val canBeHeld = when (block.with) {
        ConversationPartner.NONE -> false
        ConversationPartner.THIS -> scope.typeName == ProjectCustomBlocks.TYPE_NAME || scope.canThisBe(partnerType)
        ConversationPartner.OTHER -> scope.canOtherBe(partnerType)
    }
    return if (canBeHeld) null else Rejection(CommandProblem.CONVERSATION_PARTNER_NOT_FITTING, block.conversation, partnerType)
}

/**
 * Whether an Actor of the type [this] scope is about, or of one inheriting from it, can be of [actorType].
 */
private fun BlockScope.canThisBe(actorType: String) =
    typeName == actorType || family?.ancestorsOf(typeName)?.contains(actorType) == true || family?.ancestorsOf(actorType)?.contains(typeName) == true

/**
 * Why the Block at [index] of [event] can't be where it is among the conversation's others: a section inside another Block's, or
 * called as another is, or one going to a section that isn't there.
 */
internal fun validateConversationPart(event: EventDefinition, index: Int): Rejection? = when (val block = event.blocks[index]) {
    is ConversationBlock.Section -> when {
        BlockNesting.of(event.blocks).first[index].depth > 0 -> Rejection(PlacementProblem.SECTION_INSIDE_BLOCK)
        block.name.isNotEmpty() && Conversations.sectionsOf(event.blocks).count { it == block.name } > 1 -> Rejection(CommandProblem.SECTION_NAME_TAKEN, block.name)
        else -> null
    }
    is ConversationBlock.GoToSection -> Conversations.sectionsOf(event.blocks).filter { it.isNotEmpty() }.let { sections ->
        if (block.name.isEmpty() || block.name in sections) null else SimilarNames.rejection(LookupProblem.SECTION_UNKNOWN, LookupProblem.SECTION_UNKNOWN_SIMILAR, block.name, sections, event.name.orEmpty(), block.name)
    }
    else -> null
}
