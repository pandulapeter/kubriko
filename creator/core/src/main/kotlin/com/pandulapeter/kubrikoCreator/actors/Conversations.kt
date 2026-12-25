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
 * The project's conversations, each the Event ([EventType.CONVERSATION]) of one, whose Blocks are what is said, chosen, and done
 * in it. A Manager type standing in for all of them ([standIn]) is what the commands change them through and their code is
 * generated from.
 */
public object Conversations {

    /**
     * The folder under `.kubriko` that keeps them, one file each, named after it.
     */
    public const val FOLDER: String = "conversations"

    /**
     * What the commands call the type standing in for them: no type can have it, since a type's name starts with an uppercase
     * letter.
     */
    public const val TYPE_NAME: String = "conversations"

    /**
     * A Manager type with nothing but [conversations] as its Events, in their order.
     */
    public fun standIn(conversations: List<EventDefinition>): ManagerTypeDefinition = ManagerTypeDefinition(name = TYPE_NAME, events = conversations)

    /**
     * What Blocks starting one of [conversations] go by: their names, each with the Actor type of the Actor it is held with, or
     * null for one held with nobody in particular.
     */
    public fun partnersOf(conversations: List<EventDefinition>): Map<String, String?> = conversations.mapNotNull { event -> event.name?.let { it to event.otherActorType } }.toMap()

    /**
     * The names of the sections of a conversation made of [blocks], in their order.
     */
    public fun sectionsOf(blocks: List<BlockDefinition>): List<String> = blocks.mapNotNull { (it as? ConversationBlock.Section)?.name }

    /**
     * The members of the cast who say something among [blocks].
     */
    public fun speakersOf(blocks: List<BlockDefinition>): List<String> = blocks.mapNotNull { ((it as? ConversationBlock.Say)?.speaker as? Speaker.Member)?.name?.ifEmpty { null } }.distinct()
}
