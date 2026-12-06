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

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Why an Event, a Block, or what they name doesn't fit where it was put. Events and Blocks are named by their titles in
 * the editor, with their IDs in brackets for the AI.
 */
public enum class PlacementProblem(override val english: String) : DomainText {
    EVENT_GAME_STARTED_IN_ACTOR_TYPE("Only a Manager type can have a When the game starts (gameStarted) Event, since an Actor type's Actors come into Scenes after the game started. Use When added to the Scene (addedToScene) instead."),
    EVENT_ADDED_TO_SCENE_IN_MANAGER_TYPE("A Manager type is never added to a Scene, so it can't have a When added to the Scene (addedToScene) Event. Use When the game starts (gameStarted) instead."),
    EVENT_EDGE_TOUCHED_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it can't have a When it reaches an edge of the Scene (edgeTouched) Event."),
    EVENT_LEFT_SCENE_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it can't have a When it leaves the Scene (leftScene) Event."),
    EVENT_REMOVED_FROM_SCENE_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it can't have a When it is removed from the Scene (removedFromScene) Event."),
    EVENT_COLLISION_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it can't have a When it collides with (collision) Event."),
    EVENT_ACTOR_ADDED_IN_ACTOR_TYPE("Only a Manager type can have a When an Actor is added (actorAdded) Event, since Manager types outlive every Scene. Give the Actor type itself a When added to the Scene (addedToScene) Event, or put this one in a Manager type."),
    EVENT_ACTOR_REMOVED_IN_ACTOR_TYPE("Only a Manager type can have a When an Actor is removed (actorRemoved) Event, since Manager types outlive every Scene. Put it in a Manager type."),
    BLOCK_BOUNCE_OFF_EDGE_OUTSIDE_EDGE_TOUCHED("Bounce off the edge (bounceOffEdge) works only in a When it reaches an edge of the Scene (edgeTouched) Event, the only one that knows which edge was touched."),
    BLOCK_BOUNCE_OFF_OTHER_WITHOUT_OTHER("Bounce off it (bounceOffOther) works only where there is another Actor: in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one."),
    BLOCK_REMOVE_OTHER_WITHOUT_OTHER("Remove the other Actor (removeOther) works only where there is another Actor: in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one."),
    BLOCK_MOVE_TOWARDS_OTHER_WITHOUT_OTHER("Move towards it (moveTowardsOther) works only where there is another Actor: in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one."),
    BLOCK_ON_OTHER_WITHOUT_OTHER("A Block acting on the other Actor (onOther) works only where there is another Actor: in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one."),
    BLOCK_MOVE_WITH_KEYS_OUTSIDE_EVERY_FRAME("Move with keys (moveWithKeys) works only in an Every frame (everyFrame) Event, which checks the keys held on every frame."),
    BLOCK_MOVEMENT_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it has nothing for the Movement Blocks (setVelocity, addToVelocity, moveInDirection, moveWithKeys, stop, jumpTo, moveTowardsNearest, moveTowardsOther, bounceOffEdge, and bounceOffOther) to move. They belong in an Actor type; only setVelocity, addToVelocity, moveInDirection, stop, and jumpTo can act on the other Actor (onOther) in a With Actors section instead."),
    BLOCK_REMOVE_SELF_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so it can't have a Remove this Actor (removeSelf) Block."),
    BLOCK_ANIMATION_IN_MANAGER_TYPE("A Manager type isn't in a Scene and has no sprite, so it can't have the Set the frame (setFrame) or Set the animation (setAnimation) Blocks. They belong in an Actor type drawn as a sprite cut into frames."),
    BLOCK_APPEARANCE_IN_MANAGER_TYPE("A Manager type isn't in a Scene and isn't drawn, so it can't have the Set the color (setColor), Set the opacity (setOpacity), or Change the opacity (changeOpacity) Blocks, except to act on the other Actor (onOther) in a With Actors section."),
    BLOCK_SIZE_IN_MANAGER_TYPE("A Manager type isn't in a Scene and isn't drawn, so it has no size or scale for the Set the size (setSize), Set the scale (setScale), or Change the scale (changeScale) Blocks to change, except the other Actor's (onOther) in a With Actors section."),
    BLOCK_ANIMATE_IN_MANAGER_TYPE("A Manager type isn't in a Scene and isn't drawn, so it can't have an Animate (animate) Block. It belongs in an Actor type."),
    BLOCK_FOLLOW_WITH_CAMERA_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so the camera can't follow it (followWithCamera). It belongs in an Actor type."),
    BLOCK_RUN_PARENT_EVENT_IN_MANAGER_TYPE("Only Actor types inherit Events, so a Manager type can't have a Run the parent's Event (runParentEvent) Block."),
    BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK("A Result Block (resultNumber, resultText, or resultToggle) ends a custom Block with what it works out, so it works only in a customBlock Event whose result is of its kind."),
    CONDITION_NOT_ALLOWED("Only an Actor type has a velocity, so only its If Blocks can check it (the velocity condition)."),
    KEY_NOT_ALLOWED("Only the key Events (keyPressed, keyReleased, and keyHeld) have a key."),
    OTHER_ACTOR_TYPE_NOT_ALLOWED("Only a When it collides with (collision), When an Actor is added (actorAdded), or When an Actor is removed (actorRemoved) Event has another Actor type."),
    EVENT_STATE_STARTED_IN_MANAGER_TYPE("Only Actor types have states, so a Manager type can't have a When a state starts (stateStarted) Event."),
    EVENT_STATE_ENDED_IN_MANAGER_TYPE("Only Actor types have states, so a Manager type can't have a When a state ends (stateEnded) Event."),
    EVENT_DECIDE_STATE_IN_MANAGER_TYPE("Only Actor types have states, so a Manager type can't have a Decide the state (decideState) Event."),
    STATE_NOT_ALLOWED("Only the Events of an Actor type about what happens to its Actors in a Scene, or to a Timer, can be limited to a state."),
    RULE_GROUP_NOT_ALLOWED("Only a Decide the state (decideState) Event holds a group of rules."),
    STATE_MISSING("A When a state starts (stateStarted) or When a state ends (stateEnded) Event needs one of its Actor type's states."),
    BLOCK_SWITCH_STATE_IN_MANAGER_TYPE("Only Actor types have states, so a Manager type can't have a Switch to (switchState) Block."),
    BLOCK_SWITCH_STATE_WITHOUT_CARRIED("%1\$s carries an Actor of %2\$s, which a Switch to (switchState) Block hands it, and there is no other Actor here that can be one: there is one only in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one."),
    TIMER_NOT_ALLOWED("Only a When a Timer finishes (timerFinished) Event has a Timer."),
    CUSTOM_BLOCK_FIELDS_NOT_ALLOWED("Only a custom Block (customBlock) has a name, a description, parameters, a sentence, a category, an icon, and a result."),
    NUMBER_PROPERTY_MISSING("%2\$s has no number Property called %1\$s."),
    TEXT_PROPERTY_MISSING("%2\$s has no text Property called %1\$s."),
    TOGGLE_PROPERTY_MISSING("%2\$s has no toggle Property called %1\$s."),
    NUMBER_PROPERTY_MISSING_SIMILAR("%2\$s has no number Property called %1\$s. Close matches: %3\$s."),
    TEXT_PROPERTY_MISSING_SIMILAR("%2\$s has no text Property called %1\$s. Close matches: %3\$s."),
    TOGGLE_PROPERTY_MISSING_SIMILAR("%2\$s has no toggle Property called %1\$s. Close matches: %3\$s."),
    NUMBER_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a number Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    TEXT_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a text Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    TOGGLE_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a toggle Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    COLOR_PROPERTY_MISSING("%2\$s has no color Property called %1\$s."),
    COLOR_PROPERTY_MISSING_SIMILAR("%2\$s has no color Property called %1\$s. Close matches: %3\$s."),
    COLOR_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a color Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    ACTOR_TYPE_PROPERTY_MISSING("%2\$s has no actorType Property called %1\$s."),
    ACTOR_TYPE_PROPERTY_MISSING_SIMILAR("%2\$s has no actorType Property called %1\$s. Close matches: %3\$s."),
    ACTOR_TYPE_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't an actorType Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    SOUND_PROPERTY_MISSING("%2\$s has no sound Property called %1\$s."),
    SOUND_PROPERTY_MISSING_SIMILAR("%2\$s has no sound Property called %1\$s. Close matches: %3\$s."),
    SOUND_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a sound Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    MUSIC_PROPERTY_MISSING("%2\$s has no music Property called %1\$s."),
    MUSIC_PROPERTY_MISSING_SIMILAR("%2\$s has no music Property called %1\$s. Close matches: %3\$s."),
    SCENE_PROPERTY_MISSING("%2\$s has no Scene parameter called %1\$s."),
    SCENE_PROPERTY_MISSING_SIMILAR("%2\$s has no Scene parameter called %1\$s. Close matches: %3\$s."),
    SCENE_PROPERTY_OF_OTHER_KIND("%2\$s has a value called %1\$s, but it isn't a Scene parameter, so this Block can't use it. Use another one."),
    KEY_PROPERTY_MISSING("%2\$s has no key parameter called %1\$s."),
    KEY_PROPERTY_MISSING_SIMILAR("%2\$s has no key parameter called %1\$s. Close matches: %3\$s."),
    KEY_PROPERTY_OF_OTHER_KIND("%2\$s has a value called %1\$s, but it isn't a key parameter, so this Block can't use it. Use another one."),
    MUSIC_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a music Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    LIST_PROPERTY_MISSING("%2\$s has no list Property called %1\$s."),
    LIST_PROPERTY_MISSING_SIMILAR("%2\$s has no list Property called %1\$s. Close matches: %3\$s."),
    LIST_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a list Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    NUMBER_LIST_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a number list Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    TEXT_LIST_PROPERTY_OF_OTHER_KIND("%2\$s has a Property called %1\$s, but it isn't a text list Property, so this Block can't use it. Use a Block for its kind, or another Property."),
    SEND_WITH_SENDER_FROM_MANAGER("%1\$s tells who sent it, so only an Actor type can send it."),
    SEND_TO_THIS_FROM_MANAGER("Only an Actor type can send a custom Event to itself (this)."),
    SEND_TO_OTHER_NOT_ALLOWED("Only a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one has another Actor to send to (other)."),
    WITH_NEAREST_IN_MANAGER_TYPE("A Manager type isn't in a Scene, so no Actor is the nearest to it. Use every Actor of the type, or a random one."),
    OTHER_PROPERTY_WITHOUT_OTHER("%1\$s is an Actor type, so its Properties are the other Actor's, and there is no other Actor here: only a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one has one."),
    OTHER_PROPERTY_OF_OTHER_TYPE("The other Actor here is of the type %2\$s, which never is a %1\$s, so it has none of its Properties."),
    OTHER_STATE_WITHOUT_OTHER("Checking the state of a %1\$s, or reading how long it has been in it, works only where there is another Actor: in a When it collides with (collision) Event, one receiving a custom Event that tells who sent it, a With Actors (withActors) section, or an Event of a state carrying one. Leave out actorType for the Actor itself."),
    TIME_IN_STATE_IN_MANAGER_TYPE("Only Actor types have states, so a Manager type has no time in its state (timeInState) of its own: name the Actor type (actorType) of the other Actor to read its time."),
    OTHER_STATE_OF_OTHER_TYPE("The other Actor here is of the type %2\$s, which never is a %1\$s, so it is never in one of its states."),
    SEND_ACTOR_TYPE_NOT_ALLOWED("Only a Send to the Actors of a type (actorsOfType) names an Actor type."),
    CUSTOM_EVENT_NOT_ALLOWED("Only a When it receives (customEvent) Event has a custom Event."),
}
