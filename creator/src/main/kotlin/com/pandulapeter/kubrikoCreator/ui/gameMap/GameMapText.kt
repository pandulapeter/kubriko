/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import com.pandulapeter.kubrikoCreator.context.ProjectDigest
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.game_map_adds
import kubriko.creator.generated.resources.game_map_calls
import kubriko.creator.generated.resources.game_map_carries
import kubriko.creator.generated.resources.game_map_changes
import kubriko.creator.generated.resources.game_map_checks_beat
import kubriko.creator.generated.resources.game_map_checks_conversation
import kubriko.creator.generated.resources.game_map_checks_member
import kubriko.creator.generated.resources.game_map_checks_result
import kubriko.creator.generated.resources.game_map_checks_state_of
import kubriko.creator.generated.resources.game_map_collides_with
import kubriko.creator.generated.resources.game_map_counts
import kubriko.creator.generated.resources.game_map_declares
import kubriko.creator.generated.resources.game_map_described_on
import kubriko.creator.generated.resources.game_map_drawn_as
import kubriko.creator.generated.resources.game_map_gives_new_actor
import kubriko.creator.generated.resources.game_map_gives_values_to
import kubriko.creator.generated.resources.game_map_goes_on_with
import kubriko.creator.generated.resources.game_map_goes_to
import kubriko.creator.generated.resources.game_map_hands_on
import kubriko.creator.generated.resources.game_map_has_value_for
import kubriko.creator.generated.resources.game_map_heads_for
import kubriko.creator.generated.resources.game_map_held_with
import kubriko.creator.generated.resources.game_map_inherits_from
import kubriko.creator.generated.resources.game_map_is_cast_as
import kubriko.creator.generated.resources.game_map_is_in
import kubriko.creator.generated.resources.game_map_looks_for
import kubriko.creator.generated.resources.game_map_looks_past
import kubriko.creator.generated.resources.game_map_measures
import kubriko.creator.generated.resources.game_map_mentions
import kubriko.creator.generated.resources.game_map_moves_towards
import kubriko.creator.generated.resources.game_map_names_in_kotlin
import kubriko.creator.generated.resources.game_map_places
import kubriko.creator.generated.resources.game_map_played_in
import kubriko.creator.generated.resources.game_map_plays
import kubriko.creator.generated.resources.game_map_reacts_to
import kubriko.creator.generated.resources.game_map_reads
import kubriko.creator.generated.resources.game_map_reads_result
import kubriko.creator.generated.resources.game_map_reads_time_in_state_of
import kubriko.creator.generated.resources.game_map_reads_value
import kubriko.creator.generated.resources.game_map_receives
import kubriko.creator.generated.resources.game_map_runs_for
import kubriko.creator.generated.resources.game_map_said_by
import kubriko.creator.generated.resources.game_map_saves_reference_to
import kubriko.creator.generated.resources.game_map_sends
import kubriko.creator.generated.resources.game_map_sends_to
import kubriko.creator.generated.resources.game_map_senses
import kubriko.creator.generated.resources.game_map_shown_as
import kubriko.creator.generated.resources.game_map_shows
import kubriko.creator.generated.resources.game_map_starts_as
import kubriko.creator.generated.resources.game_map_starts_conversation
import kubriko.creator.generated.resources.game_map_starts_with
import kubriko.creator.generated.resources.game_map_takes
import kubriko.creator.generated.resources.game_map_uses_routine
import kubriko.creator.generated.resources.game_map_uses_state
import kubriko.creator.generated.resources.game_map_uses_timer
import kubriko.creator.generated.resources.game_map_waits_for
import kubriko.creator.generated.resources.game_map_writes_in

/**
 * The lines of the digest about each type, by the type.
 */
internal fun referencesByOwner(digest: ProjectDigest): Map<RelationSubject, List<ProjectDigest.RelationLine>> = digest.relations.groupBy { it.owner }

/**
 * How the map names a relation, with what it refers to as its argument.
 */
internal val RelationKind.label
    get() = when (this) {
        RelationKind.INHERITS_FROM -> Res.string.game_map_inherits_from
        RelationKind.STARTS_AS -> Res.string.game_map_starts_as
        RelationKind.SAVES_REFERENCE_TO -> Res.string.game_map_saves_reference_to
        RelationKind.COLLIDES_WITH -> Res.string.game_map_collides_with
        RelationKind.CARRIES -> Res.string.game_map_carries
        RelationKind.REACTS_TO -> Res.string.game_map_reacts_to
        RelationKind.COUNTS -> Res.string.game_map_counts
        RelationKind.MEASURES -> Res.string.game_map_measures
        RelationKind.CHECKS_STATE_OF -> Res.string.game_map_checks_state_of
        RelationKind.CHECKS_MEMBER -> Res.string.game_map_checks_member
        RelationKind.IS_CAST_AS -> Res.string.game_map_is_cast_as
        RelationKind.HELD_WITH -> Res.string.game_map_held_with
        RelationKind.TAKES -> Res.string.game_map_takes
        RelationKind.SAID_BY -> Res.string.game_map_said_by
        RelationKind.GOES_ON_WITH -> Res.string.game_map_goes_on_with
        RelationKind.CHECKS_BEAT -> Res.string.game_map_checks_beat
        RelationKind.WAITS_FOR -> Res.string.game_map_waits_for
        RelationKind.STARTS_CONVERSATION -> Res.string.game_map_starts_conversation
        RelationKind.CHECKS_CONVERSATION -> Res.string.game_map_checks_conversation
        RelationKind.HAS_VALUE_FOR -> Res.string.game_map_has_value_for
        RelationKind.DESCRIBED_ON -> Res.string.game_map_described_on
        RelationKind.PLAYED_IN -> Res.string.game_map_played_in
        RelationKind.SHOWN_AS -> Res.string.game_map_shown_as
        RelationKind.READS_TIME_IN_STATE_OF -> Res.string.game_map_reads_time_in_state_of
        RelationKind.SENSES -> Res.string.game_map_senses
        RelationKind.HEADS_FOR -> Res.string.game_map_heads_for
        RelationKind.LOOKS_FOR -> Res.string.game_map_looks_for
        RelationKind.LOOKS_PAST -> Res.string.game_map_looks_past
        RelationKind.ADDS -> Res.string.game_map_adds
        RelationKind.MOVES_TOWARDS -> Res.string.game_map_moves_towards
        RelationKind.RUNS_FOR -> Res.string.game_map_runs_for
        RelationKind.GOES_TO -> Res.string.game_map_goes_to
        RelationKind.PLACES -> Res.string.game_map_places
        RelationKind.GIVES_VALUES_TO -> Res.string.game_map_gives_values_to
        RelationKind.READS -> Res.string.game_map_reads
        RelationKind.READS_VALUE -> Res.string.game_map_reads_value
        RelationKind.HANDS_ON -> Res.string.game_map_hands_on
        RelationKind.GIVES_NEW_ACTOR -> Res.string.game_map_gives_new_actor
        RelationKind.CHANGES -> Res.string.game_map_changes
        RelationKind.NAMES_IN_KOTLIN -> Res.string.game_map_names_in_kotlin
        RelationKind.STARTS_WITH -> Res.string.game_map_starts_with
        RelationKind.MENTIONS -> Res.string.game_map_mentions
        RelationKind.USES_TIMER -> Res.string.game_map_uses_timer
        RelationKind.USES_ROUTINE -> Res.string.game_map_uses_routine
        RelationKind.USES_STATE -> Res.string.game_map_uses_state
        RelationKind.CALLS -> Res.string.game_map_calls
        RelationKind.READS_RESULT -> Res.string.game_map_reads_result
        RelationKind.CHECKS_RESULT -> Res.string.game_map_checks_result
        RelationKind.DECLARES -> Res.string.game_map_declares
        RelationKind.DRAWN_AS -> Res.string.game_map_drawn_as
        RelationKind.WRITES_IN -> Res.string.game_map_writes_in
        RelationKind.PLAYS -> Res.string.game_map_plays
        RelationKind.SENDS -> Res.string.game_map_sends
        RelationKind.SENDS_TO -> Res.string.game_map_sends_to
        RelationKind.RECEIVES -> Res.string.game_map_receives
        RelationKind.SHOWS -> Res.string.game_map_shows
        RelationKind.IS_IN -> Res.string.game_map_is_in
    }

/**
 * What a Scene places: `Brick (40), Ball, Paddle`, the most numerous first.
 */
internal fun placedText(actorCounts: Map<String, Int>) = actorCounts.entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .joinToString(", ") { (type, count) -> if (count > 1) "$type ($count)" else type }
