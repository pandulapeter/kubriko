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
 * What a Block changing a list Property does to it.
 *
 * @param takesValue Whether it needs the value it adds or removes.
 */
@Serializable
@Description("What happens to the list.")
public enum class ListChange(public val takesValue: Boolean) {

    @Description("Adds the value to its end.")
    @SerialName("add")
    ADD(takesValue = true),

    @Description("Removes the first item equal to the value.")
    @SerialName("remove")
    REMOVE(takesValue = true),

    @SerialName("removeFirst")
    REMOVE_FIRST(takesValue = false),

    @SerialName("removeLast")
    REMOVE_LAST(takesValue = false),

    @Description("Removes every item.")
    @SerialName("clear")
    CLEAR(takesValue = false),
}
