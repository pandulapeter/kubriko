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
 * Whether something is on that a Block or a condition takes: fixed, or the value of a toggle Property, as [NumberValue] is
 * for numbers.
 *
 * A fixed one is written as a bare `true` or `false`, as those fields were before they could be anything else, and a
 * Property's as an object naming its kind in `type` ([ToggleValueSerializer]).
 */
@Serializable(with = ToggleValueSerializer::class)
public sealed interface ToggleValue {

    /**
     * On ([isOn]) or off every time.
     */
    public data class Fixed(val isOn: Boolean) : ToggleValue

    @Serializable
    @SerialName("property")
    @Description("The value of a toggle Property, of the type itself or of a Manager type, as it is when the Block runs.")
    public data class Property(
        @Description("The name of one of the toggle Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : ToggleValue
}

/**
 * The toggle Property [this] value reads, if it reads one.
 */
public val ToggleValue.propertyReference: PropertyReference?
    get() = (this as? ToggleValue.Property)?.let { PropertyReference(it.property, PropertyKind.TOGGLE, it.manager) }
