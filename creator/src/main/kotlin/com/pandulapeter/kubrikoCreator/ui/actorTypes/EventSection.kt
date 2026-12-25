/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks

/**
 * What [event], the one at [eventIndex], holds besides its Blocks.
 *
 * @param nameState Whether its name is being typed, where it has one of its own.
 */
@Composable
internal fun EventSection(
    event: EventDefinition,
    eventIndex: Int,
    scope: BlockScope,
    ownCategories: List<String>,
    actions: BlockTypeEditorActions,
    nameState: RenamableNameState,
) {
    if (event.type.isCustomBlock) CustomBlockSection(event, scope, actions, ownCategories)
    if (scope.typeName == ProjectCustomBlocks.TYPE_NAME) MyBlockSection(event, actions.events)
    if (event.type == EventType.CONVERSATION) ConversationSection(event, scope, actions, nameState = nameState) { actions.setEventOtherActorType(eventIndex, it) }
    if (event.type == EventType.BEAT) BeatSection(event, scope, actions, nameState = nameState)
    if (event.type == EventType.DECIDE_STATE) RuleGroupSection(event, onGroupChange = { group -> actions.setRuleGroup(eventIndex, group) })
    LocalValuesSection(event, eventIndex, scope, actions)
}
