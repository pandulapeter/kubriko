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

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.foundation.Phrase

/**
 * What the Events, Blocks, and conditions of a type read as, in one sentence each, which says everything they hold. What
 * isn't chosen yet is `…`.
 *
 * @param scope What the type's Blocks can refer to, which says how the custom Blocks they call read.
 * @param keyName What a key is called.
 */
public class SentenceWriter(
    private val scope: BlockScope,
    keyName: (KeyChoice) -> String = KeyChoice::composeKeyName,
) {
    private val values = ValueWording(scope, keyName)
    private val conditions = ConditionWording(values)
    private val blocks = BlockWording(scope, values, conditions)

    public fun sentenceOf(block: BlockDefinition): Phrase = blocks.of(block)

    /**
     * What [condition] checks, as the rest of a sentence starting with "if".
     */
    public fun sentenceOf(condition: ConditionDefinition): Phrase = conditions.of(condition)

    public fun phraseOf(text: TextValue): Phrase = values.of(text)

    /**
     * What the call of a custom Block says of the value [argument] gives.
     */
    public fun phraseOf(argument: BlockArgument): Phrase = values.of(argument)

    /**
     * When [event] happens, with the state it is limited to.
     */
    public fun headingOf(event: EventDefinition): Phrase {
        val heading = trigger(event)
        val state = event.trigger.state?.takeIf { event.type.canBeLimitedToState } ?: return heading
        return Phrase.Of(EventPhrase.WHILE_IN_STATE, heading, values.named(state))
    }

    private fun trigger(event: EventDefinition): Phrase = when (event.type) {
        EventType.GAME_STARTED -> Phrase.Of(EventPhrase.GAME_STARTED)
        EventType.ADDED_TO_SCENE -> Phrase.Of(EventPhrase.ADDED_TO_SCENE)
        EventType.EVERY_FRAME -> Phrase.Of(EventPhrase.EVERY_FRAME)
        EventType.KEY_PRESSED -> Phrase.Of(EventPhrase.KEY_PRESSED, key(event))
        EventType.KEY_RELEASED -> Phrase.Of(EventPhrase.KEY_RELEASED, key(event))
        EventType.KEY_HELD -> Phrase.Of(EventPhrase.KEY_HELD, key(event))
        EventType.EDGE_TOUCHED -> Phrase.Of(EventPhrase.EDGE_TOUCHED)
        EventType.LEFT_SCENE -> Phrase.Of(EventPhrase.LEFT_SCENE)
        EventType.REMOVED_FROM_SCENE -> Phrase.Of(EventPhrase.REMOVED_FROM_SCENE)
        EventType.COLLISION -> Phrase.Of(EventPhrase.COLLISION, values.named(event.otherActorType.orEmpty()))
        EventType.TIMER_FINISHED -> Phrase.Of(EventPhrase.TIMER_FINISHED, values.named(event.timer.orEmpty()))
        EventType.ACTOR_ADDED -> Phrase.Of(EventPhrase.ACTOR_ADDED, values.named(event.otherActorType.orEmpty()))
        EventType.ACTOR_REMOVED -> Phrase.Of(EventPhrase.ACTOR_REMOVED, values.named(event.otherActorType.orEmpty()))
        EventType.CUSTOM_BLOCK -> values.named(event.name.orEmpty()).let { name -> event.otherActorType?.let { Phrase.Of(EventPhrase.CUSTOM_BLOCK_WITH, name, values.named(it)) } ?: Phrase.Of(EventPhrase.CUSTOM_BLOCK, name) }
        EventType.CUSTOM_EVENT -> scope.kotlinEventOf(event)?.let { Phrase.Name(it.title) } ?: Phrase.Of(EventPhrase.CUSTOM_EVENT, values.named(event.customEvent.orEmpty()))
        EventType.STATE_STARTED -> Phrase.Of(EventPhrase.STATE_STARTED, values.named(event.state.orEmpty()))
        EventType.STATE_ENDED -> Phrase.Of(EventPhrase.STATE_ENDED, values.named(event.state.orEmpty()))
        EventType.DECIDE_STATE -> event.trigger.group?.let { Phrase.Of(EventPhrase.DECIDE_STATE_IN_GROUP, Phrase.Name(it)) } ?: Phrase.Of(EventPhrase.DECIDE_STATE)
        EventType.STATE_ROUTINE -> Phrase.Of(EventPhrase.STATE_ROUTINE, values.named(event.state.orEmpty()))
        EventType.BEAT -> Phrase.Of(EventPhrase.BEAT, values.named(event.name.orEmpty()))
        EventType.ROUTINE -> Phrase.Of(EventPhrase.ROUTINE, values.named(event.routine.orEmpty()))
        EventType.OFFER_INTERACTION -> Phrase.Of(EventPhrase.OFFER_INTERACTION)
        EventType.IN_REACH -> Phrase.Of(EventPhrase.IN_REACH)
        EventType.OUT_OF_REACH -> Phrase.Of(EventPhrase.OUT_OF_REACH)
        EventType.INTERACTED_WITH -> Phrase.Of(EventPhrase.INTERACTED_WITH)
        EventType.CONVERSATION_STARTED -> Phrase.Of(EventPhrase.CONVERSATION_STARTED)
        EventType.CONVERSATION_ENDED -> Phrase.Of(EventPhrase.CONVERSATION_ENDED)
        EventType.CONVERSATION -> values.named(event.name.orEmpty()).let { name -> event.otherActorType?.let { Phrase.Of(EventPhrase.CONVERSATION_WITH, name, values.named(it)) } ?: Phrase.Of(EventPhrase.CONVERSATION, name) }
    }

    private fun key(event: EventDefinition) = event.key?.let(values::of) ?: values.named("")
}
