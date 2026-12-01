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
 * The Scene a Block goes to: a Scene chosen by its name, or the one a Scene value of the Blocks' own names (a custom
 * Block's Scene parameter), as [ActorTypeValue] is for Actor types.
 *
 * A fixed Scene is written as its bare name, as the field was before it could be anything else ([SceneValueSerializer]).
 */
@Serializable(with = SceneValueSerializer::class)
public sealed interface SceneValue {

    /**
     * The same Scene every time, by its name (empty until one is chosen).
     */
    public data class Fixed(val name: String) : SceneValue

    @Serializable
    @SerialName("property")
    @Description("The Scene a Scene parameter names when the Block runs.")
    public data class Property(
        @Description("The name of a Scene parameter of the custom Block.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : SceneValue

    public companion object {
        internal const val SUMMARY = "A Scene's name, or a property Scene value: {\"type\": \"property\", \"property\": a Scene parameter's name}."
    }
}

/**
 * The Scene value [this] reads, if it reads one.
 */
public val SceneValue.propertyReference: PropertyReference?
    get() = (this as? SceneValue.Property)?.let { PropertyReference(it.property, PropertyKind.SCENE, it.manager) }

/**
 * The name of the Scene [this] value always is, or null if it reads a value (or none is chosen yet).
 */
public val SceneValue.fixedName: String?
    get() = (this as? SceneValue.Fixed)?.name?.ifEmpty { null }

internal fun SceneValue.withPropertyRenamed(oldName: String, newName: String, manager: String?) =
    if (this is SceneValue.Property && this.manager == manager && property == oldName) copy(property = newName) else this

internal fun SceneValue.withManagerRenamed(oldName: String, newName: String) = if (this is SceneValue.Property && manager == oldName) copy(manager = newName) else this
