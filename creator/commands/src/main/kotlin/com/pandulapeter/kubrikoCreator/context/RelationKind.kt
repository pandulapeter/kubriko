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
 * How one part of the game refers to another, with the words tool results and the digest use for it.
 */
public enum class RelationKind(
    public val verb: String,
) {
    INHERITS_FROM("inherits from"),

    /**
     * A Property of a type, or a parameter of a custom Block or custom Event, starting as an Actor type or a Scene.
     */
    STARTS_AS("has a Property starting as"),

    /**
     * A Scene saving an Actor type reference Property's value naming an Actor type, which only [ProjectReferences] reports.
     */
    SAVES_REFERENCE_TO("saves a reference to"),
    COLLIDES_WITH("collides with"),

    /**
     * A member of the cast being of an Actor type.
     */
    IS_CAST_AS("is of the type"),

    /**
     * A member of the cast having its own value for a Property of its Actor type.
     */
    HAS_VALUE_FOR("has its own value for"),

    /**
     * A member of the cast having a sprite as its portrait, which only [ProjectReferences] reports.
     */
    SHOWN_AS("has the portrait"),

    /**
     * An If Block checking whether a member of the cast is here or gone, or whether an Actor is the member.
     */
    CHECKS_MEMBER("checks on"),

    /**
     * A conversation being held with an Actor of a type.
     */
    HELD_WITH("is held with an Actor of"),

    /**
     * A custom Block being given an Actor of a type as its other Actor.
     */
    TAKES("is given an Actor of"),

    /**
     * A member of the cast saying a line of a conversation, naming it.
     */
    SAID_BY("has a line said by"),

    /**
     * A Block starting a conversation, and a condition checking whether it is held.
     */
    STARTS_CONVERSATION("starts"),
    CHECKS_CONVERSATION("checks on"),

    /**
     * A Block having a storyline go on with a beat, and a condition checking whether it got there.
     */
    GOES_ON_WITH("goes on with"),
    CHECKS_BEAT("depends on"),

    /**
     * A beat naming the page that describes it, which only [ProjectReferences] and the health checks report.
     */
    DESCRIBED_ON("is described on"),

    /**
     * A beat being tried out in a Scene, where the game starts then; the story itself never goes there for it.
     */
    PLAYED_IN("is tried out in"),

    /**
     * A Block waiting for a custom Event.
     */
    WAITS_FOR("waits for"),

    /**
     * An Actor type's state carrying an Actor of a type, and each of its Events reaching that Actor as their other Actor.
     */
    CARRIES("has a state carrying an Actor of"),

    /**
     * A Manager type's actorAdded or actorRemoved Event, about the Actors of a type.
     */
    REACTS_TO("reacts to"),

    /**
     * An If Block counting the Actors of a type (the actorCount condition).
     */
    COUNTS("counts"),

    /**
     * An If Block measuring the distance to the nearest Actor of a type (the distance condition), naming it.
     */
    MEASURES("measures the distance to"),

    /**
     * An If Block checking the state of the other Actor as one of a type (the inState condition), naming it.
     */
    CHECKS_STATE_OF("checks the state of"),

    /**
     * A Block or condition reading how long the other Actor has been in its state as one of a type, naming it.
     */
    READS_TIME_IN_STATE_OF("reads the time in the state of"),

    /**
     * A Block or condition reading the distance or direction to the nearest Actor of a type, or how many of its Actors are
     * near ([com.pandulapeter.kubrikoCreator.actors.NumberValue.Sensing]), naming it.
     */
    SENSES("senses"),

    /**
     * An If Block looking for the Actors of a type ([com.pandulapeter.kubrikoCreator.actors.ConditionDefinition.CanSee]),
     * naming it.
     */
    LOOKS_FOR("looks for"),

    /**
     * An If Block looking for Actors whose sight the Actors of a type block, naming it.
     */
    LOOKS_PAST("has its sight blocked by"),

    /**
     * A Block moving the Actor towards the nearest Actor of a type ([com.pandulapeter.kubrikoCreator.actors.PlaceValue.Nearest]),
     * naming it.
     */
    HEADS_FOR("heads for"),
    ADDS("adds"),
    MOVES_TOWARDS("moves towards"),
    RUNS_FOR("runs Blocks for"),
    GOES_TO("goes to"),
    PLACES("places"),

    /**
     * A Scene giving the Properties of a Manager type values when it starts.
     */
    GIVES_VALUES_TO("gives values to"),
    READS("reads"),

    /**
     * A Block or condition reading a Property as one of its values, of any kind
     * ([com.pandulapeter.kubrikoCreator.actors.ValueTransform]): a number, a color, an Actor type, a text, or a toggle.
     */
    READS_VALUE("reads the value of"),

    /**
     * A Block giving an Actor type or Scene to a custom Block's or custom Event's parameter.
     */
    HANDS_ON("hands on"),

    /**
     * A Block adding an Actor and giving one of its Properties a value.
     */
    GIVES_NEW_ACTOR("gives a new Actor a value for"),
    CHANGES("changes"),
    NAMES_IN_KOTLIN("names in Kotlin"),

    /**
     * The game's settings starting with a Scene, which only [ProjectReferences] reports.
     */
    STARTS_WITH("starts with"),

    /**
     * A page's or document's link to what it names, which only [ProjectReferences] reports.
     */
    MENTIONS("mentions"),

    /**
     * A timerFinished Event, or a Block starting or stopping a Timer, which only [ProjectReferences] reports.
     */
    USES_TIMER("uses"),

    /**
     * An Event about or limited to a state, a Switch to Block, or a condition checking a state, which only
     * [ProjectReferences] reports.
     */
    USES_STATE("uses"),

    /**
     * A Block starting or stopping a routine, which only [ProjectReferences] and the health checks report.
     */
    USES_ROUTINE("uses"),

    /**
     * A callBlock Block running a custom Block (and so reaching the Manager type it belongs to, if any).
     */
    CALLS("calls"),

    /**
     * A number or text value working out a custom Block's result (and so reaching the Manager type it belongs to, if
     * any), which becomes its kind's default without it.
     */
    READS_RESULT("reads the result of"),

    /**
     * A condition checking a custom Block's toggle result (and so reaching the Manager type it belongs to, if any).
     */
    CHECKS_RESULT("checks the result of"),

    /**
     * A customBlock Event declaring a custom Block (an Actor type's child replacing its parent's too), which only
     * [ProjectReferences] reports.
     */
    DECLARES("declares"),

    /**
     * A Send Block sending a custom Event, or sending it to the Actors of a type.
     */
    SENDS("sends"),
    SENDS_TO("sends a custom Event to"),

    /**
     * A customEvent Event receiving a custom Event.
     */
    RECEIVES("receives"),

    /**
     * An Actor type's sprite, which only [ProjectReferences] reports.
     */
    DRAWN_AS("is drawn as"),

    /**
     * A Block playing a sound or music, or a Scene's music, which only [ProjectReferences] reports.
     */
    PLAYS("plays"),

    /**
     * A Manager type's text drawn in a font file, which only [ProjectReferences] reports.
     */
    WRITES_IN("writes in"),

    /**
     * A page's image of a sprite, which only [ProjectReferences] reports.
     */
    SHOWS("shows"),

    /**
     * A type, custom Event, Scene, or page in a folder, which only deleting the folder reports.
     */
    IS_IN("is in"),
}
