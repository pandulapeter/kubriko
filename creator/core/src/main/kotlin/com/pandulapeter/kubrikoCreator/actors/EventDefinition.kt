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
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * One Event of an Actor type and the Blocks that run when it happens.
 *
 * @param key The key of an Event that reacts to one ([EventType.takesKey]); null for every other type.
 * @param otherActorType The Actor type a [EventType.COLLISION], [EventType.ACTOR_ADDED], or [EventType.ACTOR_REMOVED]
 *   Event reacts to, the one of the Actor a [EventType.CONVERSATION] is held with, or the one a [EventType.CUSTOM_BLOCK]'s calls give it
 *   ([EventType.takesActorType]); null for every other type, and until one is chosen.
 * @param timer The name of the Timer a [EventType.TIMER_FINISHED] Event reacts to ([TimerNaming]); null for every other type.
 * @param name The name of a [EventType.CUSTOM_BLOCK] ([CustomBlockNaming]) or a [EventType.CONVERSATION]
 *   ([ConversationNaming]); null for every other type.
 *   A [EventType.BEAT] has one too ([BeatNaming]).
 * @param journal What the player's journal says from when a [EventType.BEAT] starts, showing Properties as a text does; null for
 *   nothing, and for every other type.
 * @param page The page of the screenplay that describes a [EventType.BEAT], by its name; null for none, and for every other type.
 * @param startingFacts The Properties of its Manager type a [EventType.BEAT] starts with other values of when the game is played
 *   from it, or null for what follows from the beats before it ([StoryFacts]).
 * @param startingScene The Scene the game starts in when it is played from a [EventType.BEAT], or null for its first one, and for
 *   every other type.
 * @param parameters The values a [EventType.CUSTOM_BLOCK] takes, each with the value it has when a call leaves it out;
 *   its Blocks read them as they read the type's Properties. Empty for every other type, and left out of the file while
 *   empty, so the files of Events written before custom Blocks don't change.
 * @param sentence What a [EventType.CUSTOM_BLOCK] reads as on its calls ([CustomBlockSentence]); null for its name.
 * @param category The palette category a [EventType.CUSTOM_BLOCK] is in ([CustomBlockCategories]); null for the Custom
 *   Blocks category.
 * @param icon The icon a [EventType.CUSTOM_BLOCK] is shown with; null for [CustomBlockIcon.BLOCK].
 * @param result What a [EventType.CUSTOM_BLOCK] works out for its callers, ended by a Result Block; null for none.
 * @param kotlinBody Whether a [EventType.CUSTOM_BLOCK] is written in Kotlin instead of Blocks
 *   ([com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies]).
 * @param origin Which of the user's own Blocks a project custom Block was copied from, or added as; null for none.
 * @param customEvent The name of the project's custom Event a [EventType.CUSTOM_EVENT] Event reacts to ([CustomEvents]); null
 *   for every other type, and until one is chosen.
 * @param group The group of rules a [EventType.DECIDE_STATE] Event holds ([RuleGroupNaming]), which a child's Event of the
 *   group replaces; null for the group without a name, and for every other type.
 * @param routine The name of a [EventType.ROUTINE] ([RoutineNaming]), which Start and Stop routine Blocks name; null for
 *   every other type.
 * @param locals The Event's local values ([LocalValues]): numbers, texts, and toggles its Blocks read and change as they do
 *   the type's Properties, starting from their initial values each time the Event runs, or, in a routine or a custom Block
 *   that takes time, each time it starts. Left out of the file while empty.
 * @param places What tells it and its Blocks apart in memory ([Place]).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("Something an Actor reacts to, with the Blocks it runs when it happens.")
public data class EventDefinition(
    @Description("When the Event happens.")
    @SerialName("type") val type: EventType,
    @Description("The key a keyPressed, keyReleased, or keyHeld Event reacts to, " + KeyChoice.DESCRIPTION + ". Only those have one.")
    @SerialName("key") val key: KeyChoice? = null,
    @Description("The Actor type a collision, actorAdded, or actorRemoved Event reacts to, the one of the Actor a conversation is held with, or that of the other Actor a customBlock needs, which its calls hand on: it is then only called where the other Actor is one, and can neither take time nor be written in Kotlin. Only those have one.")
    @SerialName("otherActorType") val otherActorType: String? = null,
    @Description("The name of the Timer a timerFinished Event reacts to, like spawnEnemy: a letter, then letters and digits, starting lowercase. Only timerFinished Events have one.")
    @Serializable(with = TimerNameSerializer::class)
    @SerialName("timer") val timer: String? = null,
    @Description("The state of its Actor type a stateStarted or stateEnded Event is about, or the one any other Event of an Actor type but addedToScene, decideState, customBlock, and customEvent is limited to, running only while the Actor is in it; none for every state. An Event limited to a state takes the place of a parent's only when that one is limited to the same state.")
    @SerialName("state") val state: String? = null,
    @Description("The group of rules a decideState Event holds, like danger: a child's decideState Events of a group take the place of its parent's of that group, and a runParentEvent Block among them runs the parent's rules of the group where it stands, so the child's rules go before, after, or around them. A family's groups are read in the order its topmost type has them, each child's new ones after its parent's. None is a group too. Only decideState Events have one.")
    @SerialName("group") val group: String? = null,
    @Description("A routine's name, like patrol, which startRoutine and stopRoutine Blocks name: a letter, then letters and digits, starting lowercase. A child's routine of a name takes the place of its parent's. Only routine Events have one.")
    @SerialName("routine") val routine: String? = null,
    @Description("A customBlock's name, like explode, which callBlock Blocks call it by, or a conversation's, like AskingTheSmith, which startConversation Blocks start it by, or a beat's, like TheSmithNeedsOre, which goToBeat Blocks and beat conditions name.")
    @SerialName("name") val name: String? = null,
    @Description("What a customBlock does, or a conversation or a beat is about, in one short line.")
    @SerialName("description") val description: String? = null,
    @Description("What the player's journal says once a beat starts, showing Properties as {name} or {Type.name}.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("journal") val journal: String? = null,
    @Description("The screenplay page describing a beat: its path in screenplay/ without .md, like story/the-smith.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("page") val page: String? = null,
    @Description("Only for trying the story out from this beat: its Manager type's Properties with other values by then, each as its kind, name, and that value as initialValue. Left out, they follow from the beats before it.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("startingFacts") val startingFacts: List<PropertyDefinition>? = null,
    @Description("The Scene that starts in, if not the first.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("startingScene") val startingScene: String? = null,
    @Description("A customBlock's parameters (number, text, toggle, color, actorType, sound, music, scene, or key, not named like the type's Properties), which its Blocks read like Properties; a call leaving one out gives its initialValue.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
    @Description("What a customBlock's calls read as, each parameter as {name}.")
    @SerialName("sentence") val sentence: String? = null,
    @Description("A customBlock's palette category, like movement, or the project's own.")
    @SerialName("category") val category: String? = null,
    @Description("A customBlock's icon.")
    @SerialName("icon") val icon: CustomBlockIcon? = null,
    @Description("What a customBlock works out, which number or text values (of the type result) and result conditions read; a Result Block of its kind ends it. Left out for none.")
    @SerialName("result") val result: CustomBlockResult? = null,
    @Description(
        "Whether a customBlock is written in Kotlin rather than Blocks: as `fun <Type>.<name>(<parameters>)` in the file blocks/<Type><Name>.kt, its name starting with a capital there, which goes in the package beside generated and which you write too. " +
            "Never one of a type with a parent or children, one every Actor type can call, or one with an otherActorType: there, a function with a @BlockSentence does the same.",
    )
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("kotlinBody") val kotlinBody: Boolean = false,
    @Description("Which of My Blocks a customBlock is a copy of. Kubriko Creator writes it: keep it as it is, and never give a new one any.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("origin") val origin: MyBlockOrigin? = null,
    @Description("The custom Event a customEvent Event reacts to, or the full name of a function with an @EventSentence of the type's Kotlin parent. Only those have one.")
    @SerialName("customEvent") val customEvent: String? = null,
    @Description("Local values only its Blocks use.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("locals") val locals: List<PropertyDefinition> = emptyList(),
    @Description("The Blocks the Event runs, in order.")
    @SerialName("blocks") val blocks: List<BlockDefinition> = emptyList(),
    @Transient val places: EventPlaces = EventPlaces.NONE,
) {
    /**
     * What makes the Event happen, without the fields its type doesn't use, which a file edited by hand may have.
     */
    public val trigger: EventTrigger
        get() = EventTrigger(
            type = type,
            key = key.takeIf { type.takesKey },
            otherActorType = otherActorType.takeIf { type.takesActorType },
            timer = timer.takeIf { type == EventType.TIMER_FINISHED },
            customBlock = name.takeIf { type.isCustomBlock },
            conversation = name.takeIf { type == EventType.CONVERSATION },
            beat = name.takeIf { type == EventType.BEAT },
            customEvent = customEvent.takeIf { type.isCustomEvent },
            state = state.takeIf { type.takesState },
            group = group.takeIf { type == EventType.DECIDE_STATE },
            routine = routine.takeIf { type == EventType.ROUTINE },
        )
}
