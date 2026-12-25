/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

/**
 * What deleting something does to a [Usage] of it, with the words tool results use for it.
 */
public enum class UsageEffect(
    public val english: String,
) {
    BLOCK_REMOVED("the Block is removed"),

    /**
     * An if Block whose condition reads what is deleted, removed with every Block up to its end Block, else Blocks included.
     */
    SECTION_REMOVED("the Block is removed with the Blocks inside it"),

    /**
     * A condition combined with or (in an if Block or a text), which keeps the conditions that still mean something.
     */
    CONDITION_DROPPED("the condition checking it is dropped from the or combining it"),
    EVENT_REMOVED("the Event is removed with its Blocks"),

    /**
     * A Manager type's text shown only while a condition on what is deleted holds.
     */
    TEXT_REMOVED("the text is removed"),
    ACTORS_REMOVED("its Actors are removed"),

    /**
     * A reference Property starting as a deleted Actor type, sound, or music, which then starts as none.
     */
    STARTING_VALUE_CLEARED("the Property starts as none"),

    /**
     * A state carrying an Actor of a deleted Actor type, which then carries none, so its Events have no other Actor.
     */
    CARRIED_ACTOR_DROPPED("the state carries no Actor"),

    /**
     * A member of the cast of a deleted Actor type, which isn't in the game until it is given another one.
     */
    CAST_MEMBER_WITHOUT_TYPE("the member of the cast is left without a type, so it isn't in the game until it is given one"),

    /**
     * A member of the cast with its own value for a deleted Property.
     */
    OWN_VALUE_DROPPED("it has no value of its own for it"),
    CONVERSATION_WITH_NOBODY("the conversation is held with nobody in particular"),
    CUSTOM_BLOCK_WITHOUT_OTHER("the custom Block is given no other Actor"),
    SPEAKER_UNCHOSEN("the line is said by nobody until someone is chosen"),
    PORTRAIT_CLEARED("the member of the cast has no portrait"),
    PAGE_CLEARED("the beat names no page"),
    BEAT_SCENE_CLEARED("trying the beat out starts in the game's first Scene"),

    /**
     * A Scene's saved reference value naming a deleted Actor type, sound, or music, which then names none.
     */
    SAVED_REFERENCE_CLEARED("the saved reference names none"),

    /**
     * A Scene giving a deleted Manager type's Properties values, which then gives none.
     */
    SCENE_VALUES_REMOVED("the Scene no longer gives it values"),
    PLACEHOLDER_TO_TEXT("the placeholder becomes plain text"),

    /**
     * A Block or condition reading a deleted Property as one of its values (a number or a color), which then becomes the
     * Property's starting value.
     */
    VALUE_TO_FIXED("the Property's value becomes its starting value, fixed"),

    /**
     * A number sensing the Actors of a deleted Actor type, which then names none, so it senses nothing.
     */
    SENSED_TYPE_UNCHOSEN("the number names no Actor type, so it senses nothing"),

    /**
     * A Start or Stop routine Block of a routine that is gone, which then names none, so it does nothing.
     */
    ROUTINE_UNCHOSEN("the Block names no routine, so it does nothing"),

    /**
     * A place that is the nearest Actor of a deleted Actor type, which then names none, so it is nowhere.
     */
    PLACE_TYPE_UNCHOSEN("the place names no Actor type, so it is nowhere"),

    /**
     * A condition looking for Actors past those of a deleted Actor type, which then no longer block its sight.
     */
    SIGHT_BLOCKER_DROPPED("the condition no longer has its sight blocked by the type"),

    /**
     * A Block adding an Actor and giving its deleted Property a value.
     */
    NEW_ACTOR_VALUE_DROPPED("the new Actor gets no value for it"),

    /**
     * Kotlin Kubriko Creator never rewrites, so the build fails until it is changed by hand.
     */
    KOTLIN_TO_CHANGE("left as it is, so the build fails until it is changed"),
    MENTION_TO_TEXT("the mention becomes plain text"),
    SPRITE_CLEARED("its Actors are drawn as its shape"),
    FONT_CLEARED("the text is drawn in its family of letters"),
    MUSIC_CLEARED("the Scene plays no music"),

    /**
     * A page's image of a deleted sprite, which a copy next to the page then shows.
     */
    IMAGE_COPIED("the page shows a copy of the image kept next to it"),

    /**
     * A type, Scene, or page in a deleted folder, deleted as its own delete would, cleaning up what refers to it.
     */
    DELETED_WITH_FOLDER("it is deleted with the folder"),

    /**
     * What makes the delete refused: a child Actor type, or the game starting with the Scene.
     */
    PREVENTS_DELETING("prevents deleting it"),

    /**
     * An Actor type keeps what it inherits ([com.pandulapeter.kubrikoCreator.actors.withoutParent]).
     */
    INHERITED_COPIED("what it inherits is copied into it"),
}
