/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming

/**
 * Reads Events without their Blocks, as [SentenceWriter.headingOf] words them. A heading doesn't say what a custom Block takes, so
 * one [scope] knows is as it is there, and any other takes nothing.
 */
internal class EventForms(private val scope: BlockScope, private val values: ValueForms) {
    private val state = NameRule(scope.stateNames.map { it to it } + (UNCHOSEN to "")) or ""
    private val key = anyOf<KeyChoice?>(values.keyChoice, NameRule(listOf(UNCHOSEN to null))) or null
    private val typeName = values.typeName or ""

    private val trigger: SentenceRule<EventDefinition> = anyOf(
        plain(EventPhrase.GAME_STARTED, EventType.GAME_STARTED),
        plain(EventPhrase.ADDED_TO_SCENE, EventType.ADDED_TO_SCENE),
        plain(EventPhrase.EVERY_FRAME, EventType.EVERY_FRAME),
        plain(EventPhrase.EDGE_TOUCHED, EventType.EDGE_TOUCHED),
        plain(EventPhrase.LEFT_SCENE, EventType.LEFT_SCENE),
        plain(EventPhrase.REMOVED_FROM_SCENE, EventType.REMOVED_FROM_SCENE),
        plain(EventPhrase.DECIDE_STATE, EventType.DECIDE_STATE),
        plain(EventPhrase.OFFER_INTERACTION, EventType.OFFER_INTERACTION),
        plain(EventPhrase.IN_REACH, EventType.IN_REACH),
        plain(EventPhrase.OUT_OF_REACH, EventType.OUT_OF_REACH),
        plain(EventPhrase.INTERACTED_WITH, EventType.INTERACTED_WITH),
        plain(EventPhrase.CONVERSATION_STARTED, EventType.CONVERSATION_STARTED),
        plain(EventPhrase.CONVERSATION_ENDED, EventType.CONVERSATION_ENDED),
        form(EventPhrase.BEAT, name(BeatNaming::isValid)) { EventDefinition(EventType.BEAT, name = it) },
        form(EventPhrase.CONVERSATION, name(ConversationNaming::isValid)) { EventDefinition(EventType.CONVERSATION, name = it) },
        form(EventPhrase.CONVERSATION_WITH, name(ConversationNaming::isValid), typeName) { name, type -> EventDefinition(EventType.CONVERSATION, name = name, otherActorType = type) },
        form(EventPhrase.KEY_PRESSED, key) { EventDefinition(EventType.KEY_PRESSED, key = it) },
        form(EventPhrase.KEY_RELEASED, key) { EventDefinition(EventType.KEY_RELEASED, key = it) },
        form(EventPhrase.KEY_HELD, key) { EventDefinition(EventType.KEY_HELD, key = it) },
        form(EventPhrase.COLLISION, typeName) { EventDefinition(EventType.COLLISION, otherActorType = it.ifEmpty { null }) },
        form(EventPhrase.ACTOR_ADDED, typeName) { EventDefinition(EventType.ACTOR_ADDED, otherActorType = it.ifEmpty { null }) },
        form(EventPhrase.ACTOR_REMOVED, typeName) { EventDefinition(EventType.ACTOR_REMOVED, otherActorType = it.ifEmpty { null }) },
        form(EventPhrase.TIMER_FINISHED, name { TimerNaming.validate(it) == null }) { EventDefinition(EventType.TIMER_FINISHED, timer = it) },
        form(EventPhrase.ROUTINE, name { RoutineNaming.validate(it) == null }) { EventDefinition(EventType.ROUTINE, routine = it) },
        form(EventPhrase.DECIDE_STATE_IN_GROUP, name(RuleGroupNaming::isValid)) { EventDefinition(EventType.DECIDE_STATE, group = it) },
        form(EventPhrase.CUSTOM_BLOCK, name(CustomBlockNaming::isValid), ::customBlock),
        form(EventPhrase.CUSTOM_BLOCK_WITH, name(CustomBlockNaming::isValid), typeName) { name, type -> customBlock(name).copy(otherActorType = type.ifEmpty { null }) },
        form(EventPhrase.STATE_STARTED, state) { EventDefinition(EventType.STATE_STARTED, state = it.ifEmpty { null }) },
        form(EventPhrase.STATE_ENDED, state) { EventDefinition(EventType.STATE_ENDED, state = it.ifEmpty { null }) },
        form(EventPhrase.STATE_ROUTINE, state) { EventDefinition(EventType.STATE_ROUTINE, state = it.ifEmpty { null }) },
        form(EventPhrase.CUSTOM_EVENT, NameRule(scope.customEvents.keys.map { it to it } + (UNCHOSEN to "")) or "") { EventDefinition(EventType.CUSTOM_EVENT, customEvent = it.ifEmpty { null }) },
        NameRule(scope.kotlinEvents.map { it.title to EventDefinition(EventType.CUSTOM_EVENT, customEvent = it.qualifiedName) }),
    )

    val heading: SentenceRule<EventDefinition> = anyOf(
        trigger,
        form(EventPhrase.WHILE_IN_STATE, trigger or null, state) { event, state -> event?.takeIf { it.type.canBeLimitedToState }?.copy(state = state) },
    )

    private fun plain(phrase: EventPhrase, type: EventType): SentenceRule<EventDefinition> = form(phrase) { EventDefinition(type) }

    /**
     * A name of the type's own that [isValid], which needn't be there yet.
     */
    private fun name(isValid: (String) -> Boolean) = SentenceRule { line, at ->
        line.tokens.getOrNull(at)?.takeIf { it.kind == SentenceToken.Kind.WORD && isValid(it.text) }?.let { listOf(Reading(it.text, at + 1)) }.orEmpty()
    } or ""

    private fun customBlock(name: String): EventDefinition =
        scope.customBlocks.firstOrNull { it.name == name && it.word == null && !it.kotlinBody }?.asEvent() ?: EventDefinition(EventType.CUSTOM_BLOCK, name = name)

    private fun CustomBlockSignature.asEvent() =
        EventDefinition(EventType.CUSTOM_BLOCK, name = name, description = description, parameters = parameters, sentence = sentence, category = category, icon = icon, result = result, otherActorType = otherActorType)
}
