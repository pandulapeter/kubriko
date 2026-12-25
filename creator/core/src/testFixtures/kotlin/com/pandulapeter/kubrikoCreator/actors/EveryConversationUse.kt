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
 * Every way of using a conversation: conversations held with an Actor of a type, with one of a family, with one of a type that is gone, and
 * with nobody, made of every Block a conversation has, unfinished ones too; and every Block and condition about them in a type of
 * its own and in a Manager type, about one that doesn't exist too.
 */
object EveryConversationUse {
    private const val MEETING = "Meeting"
    private const val PARTING = "Parting"
    private const val FAMILY = "FamilyMatter"
    private const val NOBODY = "Nobody"

    private val lines = listOf(Speaker.Narrator, Speaker.Player, Speaker.Other, Speaker.Member("Smith"), Speaker.Member("Elder"), Speaker.Member("Ghost"), Speaker.Member(NOBODY), Speaker.Member(""))
        .flatMap { speaker ->
            listOf(
                ConversationBlock.Say(speaker, "Say \"\$hi\" to {EveryManager.title}, {EveryManager.score} times"),
                ConversationBlock.Say(speaker, "", seconds = NumberValue.Property("score", "EveryManager")),
            )
        }

    private val question = listOf(
        ConversationBlock.Choice("Yes, \"{EveryManager.score}\""),
        ConversationBlock.Say(text = "Good"),
        ConversationBlock.Choice("Really"),
        BlockDefinition.End,
        ConversationBlock.Choice(),
        BlockDefinition.End,
        BlockDefinition.End,
        NoteBlock("Offered only at times."),
        BlockDefinition.If(ConditionDefinition.Toggle("isShielded", manager = "EveryManager")),
        ConversationBlock.Choice("No"),
        ConversationBlock.EndConversation,
        BlockDefinition.End,
        BlockDefinition.End,
    )

    private val starting = listOf(MEETING, PARTING, FAMILY, NOBODY, "").flatMap { name -> ConversationPartner.entries.map { ConversationBlock.StartConversation(name, it) } }

    private val sections = listOf(
        ConversationBlock.Section("Start \"over\""),
        ConversationBlock.Say(text = "Again"),
        BlockDefinition.If(ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED)),
        ConversationBlock.GoToSection("Start \"over\""),
        BlockDefinition.Else,
        ConversationBlock.GoToSection("Missing"),
        BlockDefinition.End,
        ConversationBlock.Section(),
        ConversationBlock.GoToSection(),
    )

    private val oddities = listOf(
        BlockDefinition.Repeat(NumberValue.Fixed(2f)),
        ConversationBlock.Choice("Once more"),
        BlockDefinition.End,
        BlockDefinition.End,
        TimeBlock.WaitForEvent("Hit"),
        ConversationBlock.Section("Start \"over\""),
        BlockDefinition.WithActors("EveryParent"),
        ConversationBlock.Section("Inside"),
        ConversationBlock.Say(text = "To each"),
        ConversationBlock.Choice("Each"),
        ConversationBlock.GoToSection("Inside"),
        BlockDefinition.End,
        BlockDefinition.End,
        ConversationBlock.GoToSection("Inside"),
    )

    private val conditions = listOf(null, MEETING, NOBODY, "").flatMap { name -> listOf(true, false).map { ConditionDefinition.Conversation(ConversationCheck.HELD, name, it) } } +
        listOf(true, false).map { ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED, isSo = it) }

    private val checks = conditions.flatMap { listOf(BlockDefinition.If(it), BlockDefinition.End) }

    private val playing = listOf(ConversationBlock.EndConversation, ConversationBlock.AdvanceConversation, ConversationBlock.HighlightChoice(), ConversationBlock.HighlightChoice(NumberValue.Fixed(-1f)))

    val conversations: List<EventDefinition> = listOf(
        EventDefinition(EventType.CONVERSATION, name = MEETING, otherActorType = "EveryBlock", description = "The first one", blocks = lines + question + sections + starting + playing + checks),
        EventDefinition(EventType.CONVERSATION, name = PARTING, blocks = sections + lines + question + question + oddities + starting + ConversationBlock.StartConversation(MEETING)),
        EventDefinition(EventType.CONVERSATION, name = FAMILY, otherActorType = "EveryParent", blocks = listOf(ConversationBlock.Say(Speaker.Other, "I"), BlockDefinition.RemoveOther)),
        EventDefinition(EventType.CONVERSATION, name = "Orphaned", otherActorType = "Missing", blocks = lines),
        EventDefinition(EventType.CONVERSATION, name = "Empty"),
    )

    private val aloud = listOf(ConversationBlock.SayAloud("Mine: {count}, 50% \"off\""), ConversationBlock.SayAloud(seconds = NumberValue.Property("count")))
    private val outside = starting + playing + checks

    /**
     * The Events of the type of its own, which conversations are held with.
     */
    val events: List<EventDefinition> = listOf(
        EventDefinition(EventType.CONVERSATION_STARTED, blocks = outside + aloud),
        EventDefinition(EventType.CONVERSATION_ENDED, blocks = listOf(BlockDefinition.Log("Bye"))),
        EventDefinition(EventType.COLLISION, otherActorType = "EveryParent", blocks = outside),
        EventDefinition(EventType.ROUTINE, routine = "talk", blocks = outside + aloud),
    )

    val managerEvents: List<EventDefinition> = listOf(
        EventDefinition(EventType.EVERY_FRAME, blocks = outside + BlockDefinition.WithActors("EveryParent") + starting + BlockDefinition.End),
        EventDefinition(EventType.ROUTINE, routine = "talk", blocks = outside),
    )
}
