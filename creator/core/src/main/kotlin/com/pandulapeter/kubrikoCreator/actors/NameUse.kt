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
 * A place in the model that names something of the project's by its name ([withNames]): what it names, whose, and what for.
 *
 * @param name The name, never empty: a place that names nothing yet uses none.
 * @param owner The type whose Property, state, or custom Block it is, empty while that isn't chosen, or null for the type's
 *   own (or its family's).
 * @param of For a parameter, what takes it: the custom Block, or the custom Event. For the type owning what a place uses,
 *   what of it that is, with an empty name while none is chosen.
 * @param isUsed False for a name a field keeps while the choice beside it leaves it out (the Actor type of a Send Block
 *   that sends to every Actor): a rename follows it, so choosing it again finds it, but it counts as no use.
 */
public data class NameUse(
    val kind: NamedKind,
    val name: String,
    val role: NameRole,
    val owner: String? = null,
    val of: NameUse? = null,
    val isUsed: Boolean = true,
)

/**
 * The kinds of things the model names by their names, which a rename follows and a delete cleans up.
 *
 * Some names aren't among them: a Marker is named by a text value, as an Actor's name is, which can be put together while
 * the game runs; a rule group and a custom Block's category are only labels, there while something carries them; and a local
 * value is read as a Property of its Event's own, which only that Event can name.
 */
public enum class NamedKind {

    /**
     * An Actor type, a Manager type, or a member of the cast, which share their names.
     */
    TYPE,
    PROPERTY,

    /**
     * A parameter of a custom Block or a custom Event, where a call or a Send Block gives it a value.
     */
    PARAMETER,
    STATE,
    TIMER,
    ROUTINE,
    CUSTOM_BLOCK,
    CUSTOM_EVENT,
    CONVERSATION,
    BEAT,
    SCENE,

    /**
     * A page of the screenplay.
     */
    PAGE,

    /**
     * A file, by its path from `composeResources`, as are the following ones.
     */
    SPRITE,
    FONT,
    SOUND,
    MUSIC,
    ;

    public val isResource: Boolean get() = this == SPRITE || this == FONT || this == SOUND || this == MUSIC
}

/**
 * What a place names something for, which every place declares once, where [withNames] or [withValues] reaches it.
 */
public enum class NameRole {

    IS_PARENT,
    IS_STARTING_VALUE,
    IS_CARRIED,

    /**
     * A member of the cast being of an Actor type.
     */
    IS_CAST_AS,

    /**
     * A member of the cast having its own value for a Property of its Actor type.
     */
    HAS_VALUE_FOR,

    /**
     * A member of the cast having a portrait.
     */
    SHOWN_AS,
    CARRIES,
    DECLARES,

    /**
     * What an Event is about: the other Actor type, the Timer, the state, the routine, or the custom Event.
     */
    TRIGGERS,
    ADDS,
    MOVES_TOWARDS,
    HEADS_FOR,
    RUNS_FOR,
    COUNTS,
    MEASURES,
    LOOKS_FOR,
    LOOKS_PAST,
    READS_TIME_IN_STATE_OF,
    SENSES,

    /**
     * A condition checking a state, or the type the other Actor has to be of for that.
     */
    CHECKS_STATE,

    /**
     * A Block changing a Property.
     */
    CHANGES,

    /**
     * A condition checking a Property, or a text or Log Block showing it.
     */
    CHECKS,
    SHOWS,

    /**
     * A condition checking on a member of the cast.
     */
    CHECKS_MEMBER,

    /**
     * A conversation being held with an Actor of an Actor type.
     */
    HELD_WITH,

    /**
     * A custom Block being given an Actor of an Actor type as its other Actor.
     */
    TAKES,

    /**
     * A member of the cast saying a line of a conversation.
     */
    SAYS,

    /**
     * A Block starting a conversation, and a condition checking whether one is held.
     */
    STARTS,
    CHECKS_CONVERSATION,

    /**
     * A Block having a storyline go on with a beat, and a condition checking whether it got there.
     */
    GOES_ON_WITH,
    CHECKS_BEAT,

    /**
     * A beat being described on a page.
     */
    DESCRIBED_ON,

    /**
     * The game starting in a Scene when it is played from a beat.
     */
    PLAYED_IN,

    /**
     * A Block waiting for a custom Event.
     */
    WAITS_FOR,

    /**
     * A value reading a Property.
     */
    READS_VALUE,

    /**
     * An argument: what it gives a value to, or what that value names.
     */
    GIVES,
    CALLS,
    READS_RESULT,
    CHECKS_RESULT,
    SENDS,
    SENDS_TO,
    SWITCHES_TO,

    /**
     * A Block starting or stopping a Timer or a routine.
     */
    CONTROLS,
    GOES_TO,
    PLAYS,
    DRAWN_AS,
    WRITES_IN,
    ;

    /**
     * Whether what names an Actor type this way can name a member of the cast instead: anything about one Actor, not what
     * is about all those of a type.
     */
    internal val takesCastMember: Boolean
        get() = when (this) {
            IS_STARTING_VALUE, ADDS, MOVES_TOWARDS, HEADS_FOR, RUNS_FOR, MEASURES, LOOKS_FOR, READS_TIME_IN_STATE_OF, SENSES, CHECKS_STATE, CHECKS_MEMBER, SAYS, READS_VALUE, GIVES, SENDS_TO -> true
            else -> false
        }
}

/**
 * What [withNames] makes of each name it reaches.
 */
public fun interface NameTransform {

    /**
     * The name [use] has instead, or the one it has.
     */
    public fun nameOf(use: NameUse): String
}

/**
 * What calls the thing of [kind] called [oldName] [newName] in each place naming it that [isIt] picks, which tells apart
 * those of one name by their owners.
 */
public fun renaming(kind: NamedKind, oldName: String, newName: String, isIt: (NameUse) -> Boolean = { true }): NameTransform =
    NameTransform { use -> if (use.kind == kind && use.name == oldName && isIt(use)) newName else use.name }

/**
 * What calls each thing of [kind] in [renamed] (each old name with its new one) by its new name, all at once, so that names
 * can be exchanged.
 */
public fun renaming(kind: NamedKind, renamed: Map<String, String>): NameTransform = NameTransform { use -> renamed[use.name]?.takeIf { use.kind == kind } ?: use.name }

/**
 * What names each file of [renamed] (each old path from `composeResources` with its new one) by its new path.
 */
public fun renamingResources(renamed: Map<String, String>): NameTransform = NameTransform { use -> renamed[use.name]?.takeIf { use.kind.isResource } ?: use.name }
