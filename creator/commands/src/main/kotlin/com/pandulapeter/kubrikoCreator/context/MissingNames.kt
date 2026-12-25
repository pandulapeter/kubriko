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

import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Whether this says that something the rename and delete tools follow
 * ([com.pandulapeter.kubrikoCreator.commands.names.NamedSubjectKind]) isn't there.
 */
internal val DomainText.isMissingName: Boolean get() = this in missingNames

private val missingNames: Set<DomainText> = setOf(
    LookupProblem.ACTOR_PROPERTY_MISSING, LookupProblem.ACTOR_PROPERTY_MISSING_SIMILAR, LookupProblem.ACTOR_TYPE_MISSING, LookupProblem.ACTOR_TYPE_MISSING_SIMILAR,
    LookupProblem.MANAGER_TYPE_MISSING, LookupProblem.MANAGER_TYPE_MISSING_SIMILAR, LookupProblem.TYPE_MISSING, LookupProblem.TYPE_MISSING_SIMILAR,
    LookupProblem.PROPERTY_UNKNOWN, LookupProblem.PROPERTY_UNKNOWN_SIMILAR,
    LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, LookupProblem.TIMER_UNKNOWN, LookupProblem.TIMER_UNKNOWN_SIMILAR,
    LookupProblem.ROUTINE_UNKNOWN, LookupProblem.ROUTINE_UNKNOWN_SIMILAR, LookupProblem.CUSTOM_BLOCK_UNKNOWN, LookupProblem.CUSTOM_BLOCK_UNKNOWN_SIMILAR,
    LookupProblem.CAST_MEMBER_UNKNOWN, LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR,
    LookupProblem.CONVERSATION_UNKNOWN, LookupProblem.CONVERSATION_UNKNOWN_SIMILAR, LookupProblem.BEAT_UNKNOWN, LookupProblem.BEAT_UNKNOWN_SIMILAR,
    LookupProblem.CUSTOM_EVENT_UNKNOWN, LookupProblem.CUSTOM_EVENT_UNKNOWN_SIMILAR, LookupProblem.SCENE_MISSING, LookupProblem.SCENE_MISSING_SIMILAR,
    LookupProblem.SOUND_MISSING, LookupProblem.SOUND_MISSING_SIMILAR, LookupProblem.MUSIC_MISSING, LookupProblem.MUSIC_MISSING_SIMILAR,
    LookupProblem.SPRITE_MISSING, LookupProblem.SPRITE_MISSING_SIMILAR, LookupProblem.FONT_MISSING, LookupProblem.FONT_MISSING_SIMILAR,
    LookupProblem.RESOURCE_MISSING, LookupProblem.RESOURCE_MISSING_SIMILAR, LookupProblem.PAGE_MISSING, LookupProblem.PAGE_MISSING_SIMILAR,
    PlacementProblem.NUMBER_PROPERTY_MISSING, PlacementProblem.NUMBER_PROPERTY_MISSING_SIMILAR, PlacementProblem.TEXT_PROPERTY_MISSING, PlacementProblem.TEXT_PROPERTY_MISSING_SIMILAR,
    PlacementProblem.TOGGLE_PROPERTY_MISSING, PlacementProblem.TOGGLE_PROPERTY_MISSING_SIMILAR, PlacementProblem.COLOR_PROPERTY_MISSING, PlacementProblem.COLOR_PROPERTY_MISSING_SIMILAR,
    PlacementProblem.ACTOR_TYPE_PROPERTY_MISSING, PlacementProblem.ACTOR_TYPE_PROPERTY_MISSING_SIMILAR, PlacementProblem.SOUND_PROPERTY_MISSING, PlacementProblem.SOUND_PROPERTY_MISSING_SIMILAR,
    PlacementProblem.MUSIC_PROPERTY_MISSING, PlacementProblem.MUSIC_PROPERTY_MISSING_SIMILAR, PlacementProblem.LIST_PROPERTY_MISSING, PlacementProblem.LIST_PROPERTY_MISSING_SIMILAR,
)
