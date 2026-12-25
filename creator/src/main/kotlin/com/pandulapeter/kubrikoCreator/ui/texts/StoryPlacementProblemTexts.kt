/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.texts

import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_placement_beat_of_another_storyline
import kubriko.creator.generated.resources.error_placement_block_outside_beat
import kubriko.creator.generated.resources.error_placement_block_outside_conversation
import kubriko.creator.generated.resources.error_placement_block_say_aloud_in_manager_type
import kubriko.creator.generated.resources.error_placement_block_wait_for_event_in_conversation
import kubriko.creator.generated.resources.error_placement_cast_member_not_counted
import kubriko.creator.generated.resources.error_placement_cast_other_without_other
import kubriko.creator.generated.resources.error_placement_cast_this_in_manager_type
import kubriko.creator.generated.resources.error_placement_conversation_other_without_other
import kubriko.creator.generated.resources.error_placement_conversation_with_other_without_other
import kubriko.creator.generated.resources.error_placement_conversation_with_this_in_manager_type
import kubriko.creator.generated.resources.error_placement_event_beat_in_actor_type
import kubriko.creator.generated.resources.error_placement_event_conversation_ended_in_manager_type
import kubriko.creator.generated.resources.error_placement_event_conversation_in_type
import kubriko.creator.generated.resources.error_placement_event_conversation_started_in_manager_type
import kubriko.creator.generated.resources.error_placement_journal_not_allowed
import kubriko.creator.generated.resources.error_placement_page_not_allowed
import kubriko.creator.generated.resources.error_placement_section_inside_block
import kubriko.creator.generated.resources.error_placement_starting_facts_not_allowed
import org.jetbrains.compose.resources.StringResource

/**
 * What is wrong with where something of a story is: the cast, a conversation, or a beat.
 */
internal fun PlacementProblem.storyResource(): StringResource = when (this) {
    PlacementProblem.EVENT_CONVERSATION_STARTED_IN_MANAGER_TYPE -> Res.string.error_placement_event_conversation_started_in_manager_type
    PlacementProblem.EVENT_CONVERSATION_ENDED_IN_MANAGER_TYPE -> Res.string.error_placement_event_conversation_ended_in_manager_type
    PlacementProblem.EVENT_BEAT_IN_ACTOR_TYPE -> Res.string.error_placement_event_beat_in_actor_type
    PlacementProblem.BLOCK_OUTSIDE_BEAT -> Res.string.error_placement_block_outside_beat
    PlacementProblem.BEAT_OF_ANOTHER_STORYLINE -> Res.string.error_placement_beat_of_another_storyline
    PlacementProblem.STARTING_FACTS_NOT_ALLOWED -> Res.string.error_placement_starting_facts_not_allowed
    PlacementProblem.PAGE_NOT_ALLOWED -> Res.string.error_placement_page_not_allowed
    PlacementProblem.JOURNAL_NOT_ALLOWED -> Res.string.error_placement_journal_not_allowed
    PlacementProblem.EVENT_CONVERSATION_IN_TYPE -> Res.string.error_placement_event_conversation_in_type
    PlacementProblem.BLOCK_SAY_ALOUD_IN_MANAGER_TYPE -> Res.string.error_placement_block_say_aloud_in_manager_type
    PlacementProblem.BLOCK_WAIT_FOR_EVENT_IN_CONVERSATION -> Res.string.error_placement_block_wait_for_event_in_conversation
    PlacementProblem.BLOCK_OUTSIDE_CONVERSATION -> Res.string.error_placement_block_outside_conversation
    PlacementProblem.SECTION_INSIDE_BLOCK -> Res.string.error_placement_section_inside_block
    PlacementProblem.CONVERSATION_OTHER_WITHOUT_OTHER -> Res.string.error_placement_conversation_other_without_other
    PlacementProblem.CONVERSATION_WITH_THIS_IN_MANAGER_TYPE -> Res.string.error_placement_conversation_with_this_in_manager_type
    PlacementProblem.CONVERSATION_WITH_OTHER_WITHOUT_OTHER -> Res.string.error_placement_conversation_with_other_without_other
    PlacementProblem.CAST_MEMBER_NOT_COUNTED -> Res.string.error_placement_cast_member_not_counted
    PlacementProblem.CAST_THIS_IN_MANAGER_TYPE -> Res.string.error_placement_cast_this_in_manager_type
    PlacementProblem.CAST_OTHER_WITHOUT_OTHER -> Res.string.error_placement_cast_other_without_other
    else -> error("$name isn't about a story.")
}
