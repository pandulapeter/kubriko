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
import com.pandulapeter.kubrikoCreator.schema.FieldsTogether
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What an if Block checks before it runs the Blocks that follow it, or what has to hold for a Manager type's text to show
 * ([ScreenTextDefinition.shownWhen]).
 */
@Serializable
@Description("What an if Block checks, or what a text is shown while. The type property says which condition it is.")
public sealed interface ConditionDefinition {

    @Serializable
    @SerialName("number")
    @Description("Compares a number Property of the type, or of a Manager type, with a value.")
    public data class Number(
        @Description("The name of one of the number Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description("How the Property is compared with the value.")
        @SerialName("comparison") val comparison: Comparison = Comparison.GREATER,
        @Description("The value.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("text")
    @Description("Checks whether a text Property of the type, or of a Manager type, is a given text.")
    public data class Text(
        @Description("The name of one of the text Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description("The text it is compared with, or a property text value.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
        @Description("True to check that it is the text, false to check that it isn't.")
        @SerialName("isEqual") val isEqual: Boolean = true,
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("toggle")
    @Description("Checks whether a toggle Property of the type, or of a Manager type, is on or off.")
    public data class Toggle(
        @Description("The name of one of the toggle Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description("True to check that it is on, false that it is off, or a property toggle value to check that both are alike.")
        @SerialName("isOn") val isOn: ToggleValue = ToggleValue.Fixed(true),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("numberList")
    @Description("Checks whether a number list Property holds a number.")
    public data class NumberList(
        @Description("The number list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description("The number looked for.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description("False to check that it doesn't.")
        @SerialName("isHeld") val isHeld: Boolean = true,
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("textList")
    @Description("Checks whether a text list Property holds a text.")
    public data class TextList(
        @Description("The text list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description("The text looked for.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
        @Description("False to check that it doesn't.")
        @SerialName("isHeld") val isHeld: Boolean = true,
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("listCount")
    @Description("Compares how many items a list Property has with a value.")
    public data class ListCount(
        @Description("The list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description("How the count is compared with the value.")
        @SerialName("comparison") val comparison: Comparison = Comparison.GREATER,
        @Description("The value. Not an edge.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("keyHeld")
    @Description("Checks whether a key is being held down.")
    public data class KeyHeld(
        @Description("The key.")
        @SerialName("key") val key: KeyValue = KeyValue.Fixed(KeyChoice.SPACE),
        @Description("True to check that it is held, false to check that it isn't.")
        @SerialName("isHeld") val isHeld: Boolean = true,
    ) : ConditionDefinition {
        public constructor(key: KeyChoice, isHeld: Boolean = true) : this(KeyValue.Fixed(key), isHeld)
    }

    @Serializable
    @SerialName("velocity")
    @Description("Compares the velocity of the Actor along one axis, in scene units per second, with a value. Only Actor types have it.")
    public data class Velocity(
        @Description("Which part of the velocity: horizontal (positive to the right) or vertical (positive downwards).")
        @SerialName("axis") val axis: Axis = Axis.HORIZONTAL,
        @Description("How the velocity is compared with the value.")
        @SerialName("comparison") val comparison: Comparison = Comparison.GREATER,
        @Description("The value.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
    ) : ConditionDefinition

    @Serializable
    @SerialName("actorCount")
    @Description("Compares how many Actors of an Actor type (types inheriting from it included) are in the Scene with a value, leaving out those a Block removed this frame, and is false while the first Scene is still loading; for \"all Bricks are gone\", compare with 0 in an actorRemoved Event.")
    public data class ActorCount(
        @Description("The name of the Actor type whose Actors are counted.")
        @SerialName("actorType") val actorType: String = "",
        @Description("How the count is compared with the value.")
        @SerialName("comparison") val comparison: Comparison = Comparison.EQUAL,
        @Description("The value.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
    ) : ConditionDefinition

    @Serializable
    @SerialName("distance")
    @Description("Compares the distance between the positions of the Actor and the nearest other Actor of an Actor type (inheriting types included, removed ones not) with a value; with none, it is endlessly far. Only Actor types have it.")
    public data class Distance(
        @Description("The Actor type whose nearest Actor it measures the distance to, or a member of the cast.")
        @SerialName("actorType") val actorType: ActorTypeValue = ActorTypeValue.Fixed(""),
        @Description("How the distance is compared with the value.")
        @SerialName("comparison") val comparison: Comparison = Comparison.LESS,
        @Description("The value, in scene units. Not an edge.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(100f),
    ) : ConditionDefinition

    @Serializable
    @SerialName("compare")
    @Description("Compares two numbers, each of any kind of number value: what the Actor senses (distanceTo, directionTo, actorsWithin), the time in a state, a Property's value, a custom Block's result, and the rest.")
    public data class Compare(
        @Description("The number compared.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description("How value is compared with to.")
        @SerialName("comparison") val comparison: Comparison = Comparison.GREATER,
        @Description("The number it is compared with.")
        @SerialName("to") val to: NumberValue = NumberValue.Fixed(0f),
    ) : ConditionDefinition

    @Serializable
    @SerialName("canSee")
    @Description("True while the Actor can see an Actor of an Actor type (inheriting types included, removed ones not): one within a distance and an angle around the direction it faces, between their positions, with no Actor of the types in blockedBy in between. Only Actor types have it.")
    public data class CanSee(
        @Description("The name of the Actor type whose Actors it looks for, or of a member of the cast to look for that one. Always give one: left out or empty, it sees none.")
        @SerialName("actorType") val actorType: String = "",
        @Description("How far it sees, in scene units. Not an edge.")
        @SerialName("distance") val distance: NumberValue = NumberValue.Fixed(300f),
        @Description("How wide it sees, in degrees: 360 all around, 90 a quarter turn centered on facing. Not an edge.")
        @SerialName("angle") val angle: NumberValue = NumberValue.Fixed(360f),
        @Description("The direction it faces, in degrees: 0 is right, 90 is down, 180 is left, and 270 is up, as Move in a direction takes it. Not an edge.")
        @SerialName("facing") val facing: NumberValue = NumberValue.Fixed(0f),
        @Description("The names of the Actor types whose Actors block its sight, by the box around each.")
        @SerialName("blockedBy") val blockedBy: List<String> = emptyList(),
    ) : ConditionDefinition

    @Serializable
    @SerialName("chance")
    @Description("True by chance, each time it is checked.")
    public data class Chance(
        @Description("How likely it is to be true, in percent, from 0 to 100.")
        @SerialName("percent") val percent: NumberValue = NumberValue.Fixed(50f),
    ) : ConditionDefinition

    @Serializable
    @SerialName("combined")
    @Description("Several conditions together: true while all of them hold (isAll), or while any of them does.")
    public data class Combined(
        @Description("The conditions, each of any type, a combined one too.")
        @SerialName("conditions") val conditions: List<ConditionDefinition> = listOf(Toggle(), Toggle()),
        @Description("True for all of them (and), false for any of them (or).")
        @SerialName("isAll") val isAll: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("result")
    @Description("Checks what a customBlock whose result is a toggle works out.")
    public data class Result(
        @Description("As callBlock's.")
        @SerialName("block") override val block: String = "",
        @Description("As callBlock's.")
        @SerialName("manager") override val manager: String? = null,
        @Description("As callBlock's.")
        @SerialName("arguments") override val arguments: List<BlockArgument> = emptyList(),
        @Description("True to check that it is on, false that it is off.")
        @SerialName("isOn") val isOn: Boolean = true,
    ) : ConditionDefinition, CallsCustomBlock {
        override val readsResult: CustomBlockResult get() = CustomBlockResult.TOGGLE

        public fun withCall(call: CustomBlockCall): Result = copy(block = call.block, manager = call.manager, arguments = call.arguments)
    }

    @Serializable
    @SerialName("paused")
    @Description("Checks whether the game is paused by a pause Block. Most useful in a Manager type's key pressed and released Events, which still run while it is.")
    public data class Paused(
        @Description("True to check that the game is paused, false to check that it isn't.")
        @SerialName("isPaused") val isPaused: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("lostActor")
    @Description("Checks whether the last moving Block whose place was an Actor (walkTo, follow, keepAway, wander, or turnTowards with the other Actor or the nearest Actor of a type) went on because that Actor was removed, or wasn't there, rather than because the Block got there. False until such a Block ends. Only Actor types have it.")
    public data class LostActor(
        @Description("True to check that the Actor was gone, false that it wasn't, which says nothing of whether the Block got there.")
        @SerialName("isLost") val isLost: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("inState")
    @Description("Checks whether the Actor, or the other Actor, is in one of its Actor type's states.")
    @FieldsTogether("state actorType")
    public data class InState(
        @Description("The state, one of the states of the Actor type checked (its parent's too).")
        @SerialName("state") val state: String = "",
        @Description("True to check that the Actor is in it, false to check that it isn't.")
        @SerialName("isIn") val isIn: Boolean = true,
        @Description("Leave out to check the Actor itself. Otherwise the Actor type the other Actor has to be of (or inherit from), whose state it checks, which isn't in any while it is of another; or a member of the cast, wherever it is, false either way while it isn't here.")
        @SerialName("actorType") val actorType: String? = null,
    ) : ConditionDefinition

    @Serializable
    @SerialName("castMember")
    @Description("Checks something about a member of the cast.")
    public data class CastMember(
        @Description("The member's name.")
        @SerialName("member") val member: String = "",
        @Description("What is checked.")
        @SerialName("check") val check: CastCheck = CastCheck.HERE,
        @Description("True to check that it is so, false that it isn't.")
        @SerialName("isSo") val isSo: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("conversation")
    @FieldsTogether("check conversation")
    @Description("Checks whether a conversation is being held, or how the last one ended.")
    public data class Conversation(
        @Description("What is checked.")
        @SerialName("check") val check: ConversationCheck = ConversationCheck.HELD,
        @Description("The conversation held is about, by its name, or null for any. Only for held.")
        @SerialName("conversation") val conversation: String? = null,
        @Description("True to check that it is so, false that it isn't.")
        @SerialName("isSo") val isSo: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("beat")
    @Description("Checks how far a storyline is, by one of its beats.")
    public data class Beat(
        @Description("The beat, by its name.")
        @SerialName("beat") val beat: String = "",
        @Description("What is checked.")
        @SerialName("check") val check: BeatCheck = BeatCheck.AT,
        @Description("True to check that it is so, false that it isn't.")
        @SerialName("isSo") val isSo: Boolean = true,
    ) : ConditionDefinition

    @Serializable
    @SerialName("savedGame")
    @Description("Checks whether there is a saved game to load.")
    public data class SavedGame(
        @Description("True to check that there is one, false that there is none.")
        @SerialName("isThere") val isThere: Boolean = true,
    ) : ConditionDefinition
}
