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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Block about what is said and chosen in a conversation ([EventType.CONVERSATION]), or about playing one.
 */
@Serializable
public sealed interface ConversationBlock : BlockDefinition {

    /**
     * Whether the Block is one of what a conversation is made of, which works nowhere else.
     */
    public val isPartOfConversation: Boolean get() = this is Say || this is Choice || this is Section || this is GoToSection

    @Serializable
    @SerialName("say")
    @Description("Takes time: says a line, going on with the Blocks after it when the player goes on or, with seconds, once they passed after all of it was said. A line right before choice Blocks stays while the player chooses. Only in a conversation, outside withActors sections.")
    public data class Say(
        @Description("Who says it: a member of the cast, by its name, or narrator, player, or other, the Actor the conversation is held with.")
        @SerialName("speaker") val speaker: Speaker = Speaker.Narrator,
        @Description("What is said, as the player reads it, showing Properties as {name} or {Type.name}.")
        @SerialName("text") val text: String = "",
        @Description("How many seconds it stays once all of it was said, before the conversation goes on by itself; left out, it waits for the player.")
        @SerialName("seconds") val seconds: NumberValue? = null,
    ) : ConversationBlock, TemplateBlock

    @Serializable
    @SerialName("choice")
    @Description("One of the things the player can choose from, whose Blocks, up to the matching end Block, run when it is chosen. The choice Blocks right after each other are one question, going on after the last of them. An if section among them holding nothing but choice Blocks offers those only while its condition is true. With nothing to choose, the conversation goes on when the player does. Only in a conversation, outside withActors sections.")
    public data class Choice(
        @Description("What it reads as, showing Properties as {name} or {Type.name}.")
        @SerialName("text") val text: String = "",
    ) : ConversationBlock, TemplateBlock

    @Serializable
    @SerialName("section")
    @Description("Names the place it is at, which goToSection Blocks of the conversation go to; the Blocks before it go on into it. Only in a conversation, outside every section (if, repeat, choice, or withActors).")
    public data class Section(
        @Description("Its name, like Ask again, one of its own in the conversation.")
        @SerialName("name") val name: String = "",
    ) : ConversationBlock

    @Serializable
    @SerialName("goToSection")
    @Description("Goes on from the conversation's section of that name on the next frame, instead of with the Blocks after it. Only in a conversation, outside withActors sections.")
    public data class GoToSection(
        @Description("The section's name.")
        @SerialName("name") val name: String = "",
    ) : ConversationBlock

    @Serializable
    @SerialName("sayAloud")
    @Description("Shows what this Actor says above it for a while, in passing: the game goes on, and the Blocks after it run at once (a wait Block waits for it). What the Actor said before goes away. For what the player answers or goes on from, start a conversation. Only Actor types can use it.")
    public data class SayAloud(
        @Description("What it says, as the player reads it, showing Properties as {name} or {Type.name}.")
        @SerialName("text") val text: String = "",
        @Description("How many seconds it is shown.")
        @SerialName("seconds") val seconds: NumberValue = NumberValue.Fixed(2f),
    ) : ConversationBlock, TemplateBlock

    @Serializable
    @SerialName("startConversation")
    @Description("Starts a conversation; only one is held at a time in the whole game. In a routine, or a customBlock that takes time, outside withActors sections, it takes time: it waits for the one being held to end, then until this one did. In a conversation it ends that one and goes on with this one. Anywhere else it only starts it, and does nothing while another is being held.")
    public data class StartConversation(
        @Description("The conversation, by its name.")
        @SerialName("conversation") val conversation: String = "",
        @Description("Who it is held with: an Actor of the conversation's otherActorType, if it has one. That Actor is its other Actor, and its speaker other.")
        @SerialName("with") val with: ConversationPartner = ConversationPartner.NONE,
    ) : ConversationBlock

    @Serializable
    @SerialName("endConversation")
    @Description("Ends the conversation: in one, as its last Block does; anywhere else, cutting short the one being held.")
    public data object EndConversation : ConversationBlock

    @Serializable
    @SerialName("advanceConversation")
    @Description("Does what a player going on does: says the rest of the line at once, chooses the highlighted choice, or goes on to the next line. For keys and gamepads.")
    public data object AdvanceConversation : ConversationBlock

    @Serializable
    @SerialName("highlightChoice")
    @Description("Highlights the choice that many further down, or up when negative, going round. For keys and gamepads.")
    public data class HighlightChoice(
        @Description("How many further down.")
        @SerialName("by") val by: NumberValue = NumberValue.Fixed(1f),
    ) : ConversationBlock
}
