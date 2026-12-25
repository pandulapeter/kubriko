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
 * Definitions of every [DefinitionKind], for the tests that hold each kind to what every kind has to do.
 */
public object DefinitionKindSamples {

    /**
     * A name a definition of [kind] can have.
     */
    public fun nameOf(kind: DefinitionKind<*>): String = when (kind) {
        DefinitionKinds.PROJECT_BLOCKS -> "wobble"
        DefinitionKinds.CUSTOM_EVENTS -> "Hit"
        DefinitionKinds.CAST -> "Smith"
        DefinitionKinds.CONVERSATIONS -> "Greeting"
        else -> error("No sample of the kind $kind.")
    }

    /**
     * A definition of [kind] called [name], which names the Actor type [actorType].
     */
    @Suppress("UNCHECKED_CAST")
    public fun <T : Any> of(kind: DefinitionKind<T>, name: String = nameOf(kind), actorType: String = "Ball"): T = when (kind) {
        DefinitionKinds.PROJECT_BLOCKS -> EventDefinition(EventType.CUSTOM_BLOCK, name = name, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed(actorType))))
        DefinitionKinds.CUSTOM_EVENTS -> CustomEventDefinition(name, parameters = listOf(PropertyDefinition.ActorType("hitter", actorType)))
        DefinitionKinds.CAST -> CastMemberDefinition(name, actorType = actorType)
        DefinitionKinds.CONVERSATIONS -> EventDefinition(EventType.CONVERSATION, name = name, otherActorType = actorType, blocks = listOf(ConversationBlock.Say(Speaker.Player, "Hello")))
        else -> error("No sample of the kind $kind.")
    } as T
}
