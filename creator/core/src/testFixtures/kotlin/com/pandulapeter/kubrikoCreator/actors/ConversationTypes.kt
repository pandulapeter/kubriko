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

import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry

/**
 * The types and the conversations the behavior tests of conversations play: who holds them ([talker]), who only starts and watches
 * them ([stenographer]), and what is said, with the farrier of [CastTypes] among those who say it.
 */
object ConversationTypes {

    /**
     * Counts the conversations it is in as they start (`started`) and end (`ended`), and does one thing per order: starting [GREETING] with
     * itself, or waiting for it in a routine that then counts it (`waited`), and removing itself.
     */
    val talker = ActorTypeDefinition(
        name = "Talker",
        properties = numbers("order", "started", "ended", "waited"),
        events = listOf(
            EventDefinition(EventType.CONVERSATION_STARTED, blocks = listOf(BlockDefinition.ChangeNumber("started"))),
            EventDefinition(EventType.CONVERSATION_ENDED, blocks = listOf(BlockDefinition.ChangeNumber("ended"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, ConversationBlock.StartConversation(GREETING, ConversationPartner.THIS)) + order(2, RoutineBlock.StartRoutine("talk")) + order(3, BlockDefinition.RemoveSelf) + order(4, ConversationBlock.SayAloud("Hm {started}", NumberValue.Fixed(0.5f))),
            ),
            EventDefinition(EventType.ROUTINE, routine = "talk", blocks = listOf(ConversationBlock.StartConversation(GREETING, ConversationPartner.THIS), BlockDefinition.ChangeNumber("waited"))),
        ),
    )

    /**
     * Starts [ARRIVAL] with itself as it is added, as it is with its Scene, [QUAY].
     */
    val harborMaster = ActorTypeDefinition(
        name = "HarborMaster",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(ConversationBlock.StartConversation(ARRIVAL, ConversationPartner.THIS)))),
    )

    /**
     * Notes on every frame what it can tell of the conversations, and does one thing about them per order; its `work`, `rounds`, and `mayLeave`
     * are what the conversations change and ask.
     */
    val stenographer = ManagerTypeDefinition(
        name = "Stenographer",
        properties = numbers("order", "isAnyHeld", "isGreetingHeld", "isInterrupted", "work", "rounds", "mayLeave"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = noted("isAnyHeld", ConditionDefinition.Conversation()) + noted("isGreetingHeld", ConditionDefinition.Conversation(conversation = GREETING)) +
                    noted("isInterrupted", ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED)) +
                    order(1, ConversationBlock.StartConversation(FAREWELL)) + order(2, ConversationBlock.EndConversation) +
                    order(3, ConversationBlock.AdvanceConversation) + order(4, ConversationBlock.HighlightChoice()) + order(5, ConversationBlock.StartConversation(PONDERING)) +
                    order(6, ConversationBlock.StartConversation(QUIZ)),
            ),
        ),
    )

    val conversations: List<EventDefinition> = listOf(
        // Asks for work, or, once it may, offers leaving, and ends with a line that goes on by itself.
        EventDefinition(
            EventType.CONVERSATION,
            name = GREETING,
            otherActorType = talker.name,
            blocks = listOf(
                ConversationBlock.Say(text = "The forge is hot."),
                ConversationBlock.Say(Speaker.Member("Farrier"), "What do you want?"),
                ConversationBlock.Choice("Work"),
                BlockDefinition.ChangeNumber("work", manager = stenographer.name),
                ConversationBlock.Say(Speaker.Player, "Work, please."),
                BlockDefinition.End,
                BlockDefinition.If(ConditionDefinition.Number("mayLeave", Comparison.EQUAL, NumberValue.Fixed(1f), manager = stenographer.name)),
                ConversationBlock.Choice("Nothing"),
                ConversationBlock.EndConversation,
                BlockDefinition.End,
                BlockDefinition.End,
                ConversationBlock.Say(Speaker.Other, "You did {Stenographer.work}.", seconds = NumberValue.Fixed(1f)),
            ),
        ),
        EventDefinition(EventType.CONVERSATION, name = ARRIVAL, otherActorType = harborMaster.name, blocks = listOf(ConversationBlock.Say(Speaker.Other, "Welcome!"))),
        // Goes round once, and on to another.
        EventDefinition(
            EventType.CONVERSATION,
            name = FAREWELL,
            blocks = listOf(
                ConversationBlock.Section("Again"),
                BlockDefinition.ChangeNumber("rounds", manager = stenographer.name),
                ConversationBlock.Say(Speaker.Player, "Farewell {Stenographer.rounds}"),
                BlockDefinition.If(ConditionDefinition.Number("rounds", Comparison.LESS, NumberValue.Fixed(2f), manager = stenographer.name)),
                ConversationBlock.GoToSection("Again"),
                BlockDefinition.End,
                ConversationBlock.StartConversation(EPILOGUE),
                ConversationBlock.Say(text = "Never said."),
            ),
        ),
        EventDefinition(EventType.CONVERSATION, name = EPILOGUE, blocks = listOf(TimeBlock.Wait(NumberValue.Fixed(0.5f)), ConversationBlock.Say(text = "The end."))),
        // Has a question nothing of which is offered.
        EventDefinition(
            EventType.CONVERSATION,
            name = PONDERING,
            blocks = listOf(
                ConversationBlock.Say(Speaker.Player, "Hm."),
                BlockDefinition.If(ConditionDefinition.Number("mayLeave", Comparison.EQUAL, NumberValue.Fixed(1f), manager = stenographer.name)),
                ConversationBlock.Choice("Leave"),
                BlockDefinition.End,
                BlockDefinition.End,
                BlockDefinition.ChangeNumber("rounds", manager = stenographer.name),
            ),
        ),
        // Has nothing but a question in a section, asked twice.
        EventDefinition(
            EventType.CONVERSATION,
            name = QUIZ,
            blocks = listOf(
                BlockDefinition.Repeat(NumberValue.Fixed(2f)),
                ConversationBlock.Choice("Right"),
                BlockDefinition.ChangeNumber("rounds", manager = stenographer.name),
                BlockDefinition.End,
                ConversationBlock.Choice("Wrong"),
                BlockDefinition.End,
                BlockDefinition.End,
            ),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(talker, harborMaster, stenographer)

    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        QUAY to listOf(SceneActorEntry(harborMaster.name, """{"body":{"position":{"x":0.0,"y":0.0}}}""", id = "harborMaster")),
    )

    /**
     * Blocks keeping the number [property] at 1 while [condition] holds, and at 0 otherwise.
     */
    private fun noted(property: String, condition: ConditionDefinition) = listOf(
        BlockDefinition.If(condition),
        BlockDefinition.SetNumber(property, NumberValue.Fixed(1f)),
        BlockDefinition.Else,
        BlockDefinition.SetNumber(property),
        BlockDefinition.End,
    )

    const val GREETING = "Greeting"
    const val FAREWELL = "Farewell"
    const val EPILOGUE = "Epilogue"
    const val PONDERING = "Pondering"
    const val QUIZ = "Quiz"
    const val ARRIVAL = "Arrival"
    const val QUAY = "Quay"
}
