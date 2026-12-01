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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a custom Block works out for its callers ([EventDefinition.result]), ended by a Result Block: a number or a text,
 * which a number or text value reads as one more source of values, or a toggle, which a condition checks.
 */
@Serializable
@Description("What a customBlock works out: number, text, or toggle.")
public enum class CustomBlockResult(public val kind: PropertyKind) {
    @SerialName("number")
    NUMBER(PropertyKind.NUMBER),

    @SerialName("text")
    TEXT(PropertyKind.TEXT),

    @SerialName("toggle")
    TOGGLE(PropertyKind.TOGGLE),
}
