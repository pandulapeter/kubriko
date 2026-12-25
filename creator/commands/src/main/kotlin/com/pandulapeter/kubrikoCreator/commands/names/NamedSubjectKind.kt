/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.names

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The kinds of things an agent renames, deletes, and finds the usages of by name.
 *
 * @param isOwned Whether a type has it, so that it takes the type's name to find.
 */
@Serializable
public enum class NamedSubjectKind(
    internal val isOwned: Boolean = false,
) {
    @SerialName("actorType")
    ACTOR_TYPE,

    @SerialName("managerType")
    MANAGER_TYPE,

    @SerialName("property")
    PROPERTY(isOwned = true),

    @SerialName("state")
    STATE(isOwned = true),

    @SerialName("timer")
    TIMER(isOwned = true),

    @SerialName("routine")
    ROUTINE(isOwned = true),

    @SerialName("customBlock")
    CUSTOM_BLOCK(isOwned = true),

    @SerialName("customEvent")
    CUSTOM_EVENT,

    @SerialName("castMember")
    CAST_MEMBER,

    @SerialName("conversation")
    CONVERSATION,

    @SerialName("beat")
    BEAT,

    @SerialName("scene")
    SCENE,

    @SerialName("page")
    PAGE,

    @SerialName("resource")
    RESOURCE,

    @SerialName("folder")
    FOLDER,
}
