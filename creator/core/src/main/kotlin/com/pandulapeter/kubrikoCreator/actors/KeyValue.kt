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
 * The key a condition checks: a key chosen by its name ([KeyChoice]), or the one a key value of the Blocks' own names (a
 * custom Block's key parameter), as [ActorTypeValue] is for Actor types.
 *
 * A fixed key is written as its bare name, as the field was before it could be anything else ([KeyValueSerializer]).
 */
@Serializable(with = KeyValueSerializer::class)
public sealed interface KeyValue {

    /**
     * The same key every time.
     */
    public data class Fixed(val key: KeyChoice) : KeyValue

    @Serializable
    @SerialName("property")
    @Description("The key a key parameter names when the condition is checked.")
    public data class Property(
        @Description("The name of a key parameter of the custom Block.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : KeyValue

    public companion object {
        internal const val SUMMARY = "A key, " + KeyChoice.DESCRIPTION + " Or a property key value: {\"type\": \"property\", \"property\": a key parameter's name}."
    }
}

/**
 * The key value [this] reads, if it reads one.
 */
public val KeyValue.propertyReference: PropertyReference?
    get() = (this as? KeyValue.Property)?.let { PropertyReference(it.property, PropertyKind.KEY, it.manager) }

/**
 * The key [this] value always is, or null if it reads a value.
 */
public val KeyValue.fixedKey: KeyChoice?
    get() = (this as? KeyValue.Fixed)?.key

internal fun KeyValue.withPropertyRenamed(oldName: String, newName: String, manager: String?) =
    if (this is KeyValue.Property && this.manager == manager && property == oldName) copy(property = newName) else this

internal fun KeyValue.withManagerRenamed(oldName: String, newName: String) = if (this is KeyValue.Property && manager == oldName) copy(manager = newName) else this
