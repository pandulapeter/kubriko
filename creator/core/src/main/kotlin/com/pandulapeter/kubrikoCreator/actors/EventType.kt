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
 * When an Event's Blocks run.
 *
 * @param misplacedProblem Why a type that can't react to this Event ([isAvailableIn]) can't have it; set exactly for
 *   the Events some kind of type can't have (`EventTypeTest` holds them to it).
 */
@Serializable
@Description("When an Event happens.")
public enum class EventType(public val misplacedProblem: PlacementProblem? = null) {

    @Description("Once, when the game starts. Only Manager types have it.")
    @SerialName("gameStarted")
    GAME_STARTED(PlacementProblem.EVENT_GAME_STARTED_IN_ACTOR_TYPE),

    @Description("Once, when the Actor is added to the Scene. Only Actor types have it.")
    @SerialName("addedToScene")
    ADDED_TO_SCENE(PlacementProblem.EVENT_ADDED_TO_SCENE_IN_MANAGER_TYPE),

    @Description("On every frame (in an Actor type, before the Actor moves).")
    @SerialName("everyFrame")
    EVERY_FRAME,

    @Description("When the player presses the Event's key.")
    @SerialName("keyPressed")
    KEY_PRESSED,

    @Description("When the player lets go of the Event's key (or the game loses the focus while it is held), even while paused; in an Actor type, only after the Actor heard it pressed while the game ran.")
    @SerialName("keyReleased")
    KEY_RELEASED,

    @Description("On every frame the player holds the Event's key down (in an Actor type, before the Actor moves), while the game isn't paused.")
    @SerialName("keyHeld")
    KEY_HELD,

    @Description("When the Actor starts reaching past an edge of the Scene (the screen's, while it has no bounds). Touching an edge doesn't stop the Actor: the Actor type's staysInsideScene does. Only Actor types have it.")
    @SerialName("edgeTouched")
    EDGE_TOUCHED(PlacementProblem.EVENT_EDGE_TOUCHED_IN_MANAGER_TYPE),

    @Description("Once, when the Actor, having been at least partly inside the Scene's bounds (the screen's, while it has none), is wholly outside them. An Actor added outside them fires it only after it came in, and one whose type stays inside the Scene never. Without bounds, moving the camera moves the screen's. Only Actor types have it.")
    @SerialName("leftScene")
    LEFT_SCENE(PlacementProblem.EVENT_LEFT_SCENE_IN_MANAGER_TYPE),

    @Description("Once, when a Block removes the Actor (its own, another Actor's, or an Animate Block's), right before it goes, so its Blocks can still use where it is; never when a Scene change takes it away. Only Actor types have it.")
    @SerialName("removedFromScene")
    REMOVED_FROM_SCENE(PlacementProblem.EVENT_REMOVED_FROM_SCENE_IN_MANAGER_TYPE),

    @Description("On every frame the Actor overlaps an Actor of the Event's other Actor type, once per overlapping Actor. Only Actor types have it.")
    @SerialName("collision")
    COLLISION(PlacementProblem.EVENT_COLLISION_IN_MANAGER_TYPE),

    @Description("When the Event's Timer, started by a startTimer Block, finishes (each time, if it repeats).")
    @SerialName("timerFinished")
    TIMER_FINISHED,

    @Description("On the frame after an Actor of the Event's other Actor type (or of a type inheriting from it) joins the Scene, once per Actor: placed in a Scene that starts, or added by a Block. Only Manager types have it.")
    @SerialName("actorAdded")
    ACTOR_ADDED(PlacementProblem.EVENT_ACTOR_ADDED_IN_ACTOR_TYPE),

    @Description("On the frame after an Actor of the Event's other Actor type (or of a type inheriting from it) is removed, once per Actor; never for the Actors a Scene change takes away. Only Manager types have it.")
    @SerialName("actorRemoved")
    ACTOR_REMOVED(PlacementProblem.EVENT_ACTOR_REMOVED_IN_ACTOR_TYPE),

    @Description("Not something that happens: the type's own Block, named in name, run wherever a callBlock Block calls it, its Blocks reading its parameters. An Actor type's children inherit it; one of theirs of its name replaces it. One holding a Block that takes time (or a call of one that does) takes time too: only routines and other such customBlocks of its own type call it, waiting until it ends; calling it again while it runs starts it over. It then has no result or runParentEvent, and its local values keep what its Blocks set them to across frames, as a routine's do.")
    @SerialName("customBlock")
    CUSTOM_BLOCK,

    @Description("When a sendEvent Block sends the project's custom Event named in customEvent to this type's Actors (or Manager). Its Blocks read the custom Event's parameters like Properties, and, if it has a sender, reach the Actor that sent it as the other Actor.")
    @SerialName("customEvent")
    CUSTOM_EVENT,

    @Description("When the Actor starts being in the Event's state: when a switchState Block switches to it, or when the Actor is added to the Scene in it, its first one, right after its addedToScene Event. Only Actor types have it.")
    @SerialName("stateStarted")
    STATE_STARTED(PlacementProblem.EVENT_STATE_STARTED_IN_MANAGER_TYPE),

    @Description("When a switchState Block switches the Actor from the Event's state to another one, before that one starts; a switchState Block in it picks which one starts instead, or keeps the Actor in this one when it names it. Never when the Actor is removed. Only Actor types have it.")
    @SerialName("stateEnded")
    STATE_ENDED(PlacementProblem.EVENT_STATE_ENDED_IN_MANAGER_TYPE),

    @Description("On every frame, before the everyFrame Events, its rules decide the state: read top to bottom, the first switchState Block it reaches switches the Actor's state (handing it the other Actor of a withActors section around it, like the nearest Actor of a type) and ends it, so an if Block around each one is its condition and an if Block checking the state groups the rules that apply only in that state. A state a switchState Block elsewhere switches to holds until a rule above the first rule switching to it says otherwise (one no rule switches to, above the first rule outside every if Block), and one a rule switched to with minimumSeconds holds from that rule down until that time passed. Its group lets a child put its own rules before, after, or in place of its parent's of that group. Only Actor types have it.")
    @SerialName("decideState")
    DECIDE_STATE(PlacementProblem.EVENT_DECIDE_STATE_IN_MANAGER_TYPE),

    @Description("The routine of the Event's state: its Blocks run one after another while the Actor is in the state, waiting where a Block takes time (wait, waitUntil, repeatForever) and going on with the Blocks after it on the frame it is done, each frame after the everyFrame Events. It starts from its first Block whenever the state starts, the first one as the Actor is added, and ends with the state, though the Blocks up to the next one that takes time still run, as an Event's do after a switchState Block. It stands still while the game is paused and ends with the Actor. A return in a kotlin Block ends its frame, so the Blocks since the last one that took time run again on the next, and a break or continue outside a loop of the Block's own skips the rest of those Blocks. Its local values keep what its Blocks set them to across the frames it runs over, and start from their starting values whenever it starts. Only Actor types have it.")
    @SerialName("stateRoutine")
    STATE_ROUTINE(PlacementProblem.EVENT_STATE_ROUTINE_IN_MANAGER_TYPE),

    @Description("A routine with a name: its Blocks run one after another, as a state's routine's do, from when a startRoutine Block starts it until its last Block or a stopRoutine Block, each frame after the state's routine, beside it and any other routine. Starting a routine that isn't running starts it from its first Block, and one that is running goes on where it is unless the startRoutine Block restarts it. It stands still while the game is paused and ends with its Actor. A return in a kotlin Block ends its frame, so the Blocks since the last one that took time run again on the next, and a break or continue outside a loop of the Block's own skips the rest of those Blocks. Its local values keep what its Blocks set them to across the frames it runs over, and start from their starting values whenever it starts. Manager types have routines too.")
    @SerialName("routine")
    ROUTINE(null),

    @Description("Not something that happens: what the Actor offers the Actor that interacts (the Actor type whose interacts is set) right now, worked out for it on every frame. Read top to bottom, the first offerInteraction Block it reaches offers an interaction with its prompt within its reach, and ends it, so an if Block around each one is when it is on offer; reaching none offers nothing. The Actor that interacts is its other Actor. Of every Actor offering it one within reach, the nearest is the only one offered. Only Actor types have it.")
    @SerialName("offerInteraction")
    OFFER_INTERACTION(PlacementProblem.EVENT_OFFER_INTERACTION_IN_MANAGER_TYPE),

    @Description("When the Actor becomes the one the Actor that interacts is offered: the nearest offering it an interaction within reach. The Actor that interacts is its other Actor. Only Actor types have it.")
    @SerialName("inReach")
    IN_REACH(PlacementProblem.EVENT_IN_REACH_IN_MANAGER_TYPE),

    @Description("When the Actor stops being the one the Actor that interacts is offered: it went out of reach, stopped offering, another came nearer, or either was removed. The Actor that interacts is its other Actor. Only Actor types have it.")
    @SerialName("outOfReach")
    OUT_OF_REACH(PlacementProblem.EVENT_OUT_OF_REACH_IN_MANAGER_TYPE),

    @Description("When the Actor that interacts presses its key or gamepad button while this Actor is the one it is offered. The Actor that interacts is its other Actor. Only Actor types have it.")
    @SerialName("interactedWith")
    INTERACTED_WITH(PlacementProblem.EVENT_INTERACTED_WITH_IN_MANAGER_TYPE),

    @Description("When a conversation this Actor is in starts: one held with it, or one a line of which the member of the cast it is says. Its Blocks run before the first line. Only Actor types have it.")
    @SerialName("conversationStarted")
    CONVERSATION_STARTED(PlacementProblem.EVENT_CONVERSATION_STARTED_IN_MANAGER_TYPE),

    @Description("When a conversation this Actor is in ends, unless the Actor is what was removed. A conversation condition tells whether it was interrupted. Only Actor types have it.")
    @SerialName("conversationEnded")
    CONVERSATION_ENDED(PlacementProblem.EVENT_CONVERSATION_ENDED_IN_MANAGER_TYPE),

    @Description("Not something that happens: a conversation of the project, in a file of its own, never in a type. Its Blocks run one after another as a routine's do, once a startConversation Block starts it: say Blocks are its lines, choice Blocks what the player can answer, and any other Block does its thing between them, so if Blocks around lines and choices are their conditions. It stands still while the game is paused. It has a name, and an otherActorType if it is held with an Actor, which is its other Actor.")
    @SerialName("conversation")
    CONVERSATION(PlacementProblem.EVENT_CONVERSATION_IN_TYPE),

    @Description("A step of a story. A Manager type's beats, in their order, are a storyline: the first starts with the game, and a beat is over once its Blocks, which run one after another as a routine's do, have all run, when the one after it starts, unless a goToBeat or endStory Block chose otherwise. So what it waits for (a waitUntil or waitForEvent Block) is what finishes it, the Blocks before that run as it starts, and those after it as it finishes. The story stays where it is when the Scene changes. A game may have several storylines, each a Manager type, whose Properties are what its story remembers. It has a name of its own in the whole project, and may have a journal text. Only Manager types have it.")
    @SerialName("beat")
    BEAT(PlacementProblem.EVENT_BEAT_IN_ACTOR_TYPE);

    /**
     * Whether the Event is about a conversation the Actor is in.
     */
    public val isAboutConversation: Boolean
        get() = this == CONVERSATION_STARTED || this == CONVERSATION_ENDED

    /**
     * Whether the Event is about interacting, so the Actor that interacts is its other Actor.
     */
    public val isAboutInteraction: Boolean
        get() = this == OFFER_INTERACTION || this == IN_REACH || this == OUT_OF_REACH || this == INTERACTED_WITH

    /**
     * Whether the Event is about a state starting or ending, which it names in `state`.
     */
    public val isAboutState: Boolean
        get() = this == STATE_STARTED || this == STATE_ENDED || this == STATE_ROUTINE

    /**
     * Whether the Event is a routine, whose Blocks may take time ([TimeBlock]).
     */
    public val isRoutine: Boolean
        get() = this == STATE_ROUTINE || this == ROUTINE || this == CONVERSATION || this == BEAT

    /**
     * Whether the Event can be limited to a state, which it names in `state`: what happens while an Actor is in a scene,
     * but not its being added, which is always in its first state, nor what Blocks call or send.
     */
    public val canBeLimitedToState: Boolean
        get() = when (this) {
            EVERY_FRAME, KEY_PRESSED, KEY_RELEASED, KEY_HELD, EDGE_TOUCHED, LEFT_SCENE, REMOVED_FROM_SCENE, COLLISION, TIMER_FINISHED, IN_REACH, OUT_OF_REACH, INTERACTED_WITH, CONVERSATION_STARTED, CONVERSATION_ENDED -> true
            GAME_STARTED, ADDED_TO_SCENE, ACTOR_ADDED, ACTOR_REMOVED, CUSTOM_BLOCK, CUSTOM_EVENT, STATE_STARTED, STATE_ENDED, DECIDE_STATE, STATE_ROUTINE, ROUTINE, OFFER_INTERACTION, CONVERSATION, BEAT -> false
        }

    /**
     * Whether the Event names a state in `state`, either kind.
     */
    public val takesState: Boolean
        get() = isAboutState || canBeLimitedToState

    /**
     * Whether the Event reacts to one of the project's custom Events, which it names in `customEvent`.
     */
    public val isCustomEvent: Boolean
        get() = this == CUSTOM_EVENT

    /**
     * Whether the Event is a custom Block, which runs when a Block calls it rather than when something happens.
     */
    public val isCustomBlock: Boolean
        get() = this == CUSTOM_BLOCK

    /**
     * Whether the Event reacts to a key, which it names in `key`.
     */
    public val takesKey: Boolean
        get() = this == KEY_PRESSED || this == KEY_RELEASED || this == KEY_HELD

    /**
     * Whether the Event reacts to Actors of another Actor type, or has one of it as its other Actor, which it names in `otherActorType`.
     */
    public val takesActorType: Boolean
        get() = this == COLLISION || this == ACTOR_ADDED || this == ACTOR_REMOVED || this == CONVERSATION || this == CUSTOM_BLOCK

    /**
     * Whether a type of [kind] can react to this Event, which none does to a conversation, only what stands in for them all
     * ([Conversations.standIn]). Managers aren't in the Scene, so they have no position, edges, or
     * collisions, and they start with the game and outlive every Scene, so they are the ones to hear about Actors coming
     * and going.
     */
    public fun isAvailableIn(kind: BlockTypeKind): Boolean = when (this) {
        GAME_STARTED, ACTOR_ADDED, ACTOR_REMOVED, BEAT -> kind == BlockTypeKind.MANAGER
        ADDED_TO_SCENE, EDGE_TOUCHED, LEFT_SCENE, REMOVED_FROM_SCENE, COLLISION, STATE_STARTED, STATE_ENDED, DECIDE_STATE, STATE_ROUTINE,
        OFFER_INTERACTION, IN_REACH, OUT_OF_REACH, INTERACTED_WITH, CONVERSATION_STARTED, CONVERSATION_ENDED,
        -> kind == BlockTypeKind.ACTOR
        CONVERSATION -> false
        EVERY_FRAME, KEY_PRESSED, KEY_RELEASED, KEY_HELD, TIMER_FINISHED, CUSTOM_BLOCK, CUSTOM_EVENT, ROUTINE -> true
    }
}
