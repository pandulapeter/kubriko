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

import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NameUse
import com.pandulapeter.kubrikoCreator.actors.NamedKind

/**
 * How the place using this name refers to what it names, or null when that is part of what declares it, which goes with it:
 * a type's own Properties and states, and what a state carries for the state. [eventType] is the Event's, if it is in one.
 */
internal fun NameUse.relationKind(eventType: EventType?): RelationKind? = when (role) {
    NameRole.IS_PARENT -> RelationKind.INHERITS_FROM
    NameRole.IS_STARTING_VALUE -> RelationKind.STARTS_AS
    NameRole.IS_CARRIED -> RelationKind.CARRIES
    NameRole.IS_CAST_AS -> RelationKind.IS_CAST_AS
    NameRole.HAS_VALUE_FOR -> RelationKind.HAS_VALUE_FOR
    NameRole.SHOWN_AS -> RelationKind.SHOWN_AS
    NameRole.CARRIES -> null
    NameRole.DECLARES -> RelationKind.DECLARES.takeIf { kind == NamedKind.CUSTOM_BLOCK || kind == NamedKind.ROUTINE || kind == NamedKind.CONVERSATION || kind == NamedKind.BEAT }
    NameRole.TRIGGERS -> when (kind) {
        NamedKind.TIMER -> RelationKind.USES_TIMER
        NamedKind.STATE -> RelationKind.USES_STATE
        NamedKind.CUSTOM_EVENT -> RelationKind.RECEIVES
        else -> if (eventType == EventType.COLLISION) RelationKind.COLLIDES_WITH else RelationKind.REACTS_TO
    }
    NameRole.ADDS -> RelationKind.ADDS
    NameRole.MOVES_TOWARDS -> RelationKind.MOVES_TOWARDS
    NameRole.HEADS_FOR -> RelationKind.HEADS_FOR
    NameRole.RUNS_FOR -> RelationKind.RUNS_FOR
    NameRole.COUNTS -> RelationKind.COUNTS
    NameRole.MEASURES -> RelationKind.MEASURES
    NameRole.LOOKS_FOR -> RelationKind.LOOKS_FOR
    NameRole.LOOKS_PAST -> RelationKind.LOOKS_PAST
    NameRole.READS_TIME_IN_STATE_OF -> RelationKind.READS_TIME_IN_STATE_OF
    NameRole.SENSES -> RelationKind.SENSES
    NameRole.CHECKS_STATE -> if (kind == NamedKind.STATE) RelationKind.USES_STATE else RelationKind.CHECKS_STATE_OF
    NameRole.CHANGES -> RelationKind.CHANGES
    NameRole.CHECKS_MEMBER -> RelationKind.CHECKS_MEMBER
    NameRole.HELD_WITH -> RelationKind.HELD_WITH
    NameRole.TAKES -> RelationKind.TAKES
    NameRole.SAYS -> RelationKind.SAID_BY
    NameRole.STARTS -> RelationKind.STARTS_CONVERSATION
    NameRole.GOES_ON_WITH -> RelationKind.GOES_ON_WITH
    NameRole.CHECKS_BEAT -> RelationKind.CHECKS_BEAT
    NameRole.WAITS_FOR -> RelationKind.WAITS_FOR
    NameRole.DESCRIBED_ON -> RelationKind.DESCRIBED_ON
    NameRole.PLAYED_IN -> RelationKind.PLAYED_IN
    NameRole.CHECKS_CONVERSATION -> RelationKind.CHECKS_CONVERSATION
    NameRole.CHECKS, NameRole.SHOWS -> RelationKind.READS
    NameRole.READS_VALUE -> RelationKind.READS_VALUE
    NameRole.GIVES -> when {
        kind == NamedKind.PROPERTY -> RelationKind.GIVES_NEW_ACTOR
        kind.isResource -> RelationKind.PLAYS
        else -> RelationKind.HANDS_ON
    }
    NameRole.CALLS -> RelationKind.CALLS
    NameRole.READS_RESULT -> RelationKind.READS_RESULT
    NameRole.CHECKS_RESULT -> RelationKind.CHECKS_RESULT
    NameRole.SENDS -> RelationKind.SENDS
    NameRole.SENDS_TO -> RelationKind.SENDS_TO
    NameRole.SWITCHES_TO -> RelationKind.USES_STATE
    NameRole.CONTROLS -> if (kind == NamedKind.ROUTINE) RelationKind.USES_ROUTINE else RelationKind.USES_TIMER
    NameRole.GOES_TO -> RelationKind.GOES_TO
    NameRole.PLAYS -> RelationKind.PLAYS
    NameRole.DRAWN_AS -> RelationKind.DRAWN_AS
    NameRole.WRITES_IN -> RelationKind.WRITES_IN
}

/**
 * Whether a condition using this name checks it, so that it means nothing once what it names is gone.
 */
internal val NameUse.isChecked: Boolean
    get() = when (role) {
        NameRole.COUNTS, NameRole.MEASURES, NameRole.LOOKS_FOR, NameRole.CHECKS_STATE, NameRole.CHECKS_MEMBER, NameRole.CHECKS_CONVERSATION, NameRole.CHECKS_BEAT, NameRole.CHECKS, NameRole.CHECKS_RESULT -> true
        else -> false
    }

/**
 * Whether the place using this name names nothing instead once what it names is gone.
 */
internal val NameUse.isUnchosenWhenGone: Boolean
    get() = when (role) {
        NameRole.SENSES, NameRole.HEADS_FOR, NameRole.LOOKS_PAST, NameRole.IS_STARTING_VALUE, NameRole.IS_CAST_AS, NameRole.HAS_VALUE_FOR, NameRole.SHOWN_AS, NameRole.HELD_WITH, NameRole.TAKES, NameRole.SAYS, NameRole.DESCRIBED_ON, NameRole.PLAYED_IN -> true
        NameRole.GIVES -> kind != NamedKind.PROPERTY && kind != NamedKind.PARAMETER
        else -> false
    }
