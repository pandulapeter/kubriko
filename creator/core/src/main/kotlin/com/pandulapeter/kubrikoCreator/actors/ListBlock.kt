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
 * A Block that changes a list Property.
 */
@Serializable
public sealed interface ListBlock : BlockDefinition {
    public val property: String
    public val change: ListChange
    public val manager: String?

    /**
     * [this] Block making [change] instead, without its value when the change takes none, so that nothing it doesn't use is read.
     */
    public fun withChange(change: ListChange): ListBlock

    @Serializable
    @SerialName("changeNumberList")
    @Description("Adds to or removes from a number list Property.")
    public data class ChangeNumberList(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @SerialName("change") override val change: ListChange = ListChange.ADD,
        @Description("For add and remove only.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : ListBlock {
        override fun withChange(change: ListChange): ChangeNumberList = copy(change = change, value = if (change.takesValue) value else NumberValue.Fixed(0f))
    }

    @Serializable
    @SerialName("changeTextList")
    @Description("Adds to or removes from a text list Property, like an inventory.")
    public data class ChangeTextList(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @SerialName("change") override val change: ListChange = ListChange.ADD,
        @Description("For add and remove only.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : ListBlock {
        override fun withChange(change: ListChange): ChangeTextList = copy(change = change, value = if (change.takesValue) value else TextValue.Fixed(""))
    }
}
