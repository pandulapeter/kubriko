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

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_remove_beat
import kubriko.creator.generated.resources.action_remove_conversation
import kubriko.creator.generated.resources.action_remove_event
import org.jetbrains.compose.resources.StringResource

/**
 * What a conversation or a beat is to the rest of the project, which knows it by its name, or null for an Event nothing names so.
 */
internal val EventDefinition.storySubject: RelationSubject?
    get() = name?.let { name ->
        when (type) {
            EventType.CONVERSATION -> RelationSubject.Conversation(name)
            EventType.BEAT -> RelationSubject.Beat(name)
            else -> null
        }
    }

/**
 * What removing an Event of this type is called.
 */
internal val EventType.removeLabel: StringResource
    get() = when (this) {
        EventType.CONVERSATION -> Res.string.action_remove_conversation
        EventType.BEAT -> Res.string.action_remove_beat
        else -> Res.string.action_remove_event
    }
