/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What an Actor type can take from its parent or have its own of.
 */
@Serializable
public enum class AppearancePart {
    @SerialName("shape")
    SHAPE,

    /**
     * The sprite and whether it is tinted.
     */
    @SerialName("sprite")
    SPRITE,

    @SerialName("color")
    COLOR,

    @SerialName("size")
    SIZE,
}
