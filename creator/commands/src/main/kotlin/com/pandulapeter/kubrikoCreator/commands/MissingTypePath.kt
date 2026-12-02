/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Finds the object of an input that lacks the class discriminator its polymorphic type needs, which kotlinx.serialization
 * reports without saying where, by walking the input along the descriptor of what decodes it.
 */
@OptIn(ExperimentalSerializationApi::class)
internal object MissingTypePath {

    /**
     * The path of the first object in [element] without its [discriminator], as kotlinx.serialization writes paths
     * (`$.block.condition`), or null if [descriptor] leads to none.
     */
    fun of(descriptor: SerialDescriptor, element: JsonElement, discriminator: String): String? = find(descriptor, element, discriminator, "$")

    private fun find(descriptor: SerialDescriptor, element: JsonElement, discriminator: String, path: String): String? = when {
        descriptor.isInline -> find(descriptor.getElementDescriptor(0), element, discriminator, path)
        descriptor.kind is PolymorphicKind -> (element as? JsonObject)?.let { value ->
            when (val type = (value[discriminator] as? JsonPrimitive)?.contentOrNull) {
                null -> path
                else -> subclassOf(descriptor, type)?.let { find(it, value, discriminator, path) }
            }
        }
        descriptor.kind == StructureKind.CLASS || descriptor.kind == StructureKind.OBJECT -> (element as? JsonObject)?.let { value ->
            (0 until descriptor.elementsCount).firstNotNullOfOrNull { index ->
                val name = descriptor.getElementName(index)
                value[name]?.let { find(descriptor.getElementDescriptor(index), it, discriminator, "$path.$name") }
            }
        }
        descriptor.kind == StructureKind.LIST -> (element as? JsonArray)?.withIndex()?.firstNotNullOfOrNull { (index, item) ->
            find(descriptor.getElementDescriptor(0), item, discriminator, "$path[$index]")
        }
        descriptor.kind == StructureKind.MAP -> (element as? JsonObject)?.entries?.firstNotNullOfOrNull { (key, value) ->
            find(descriptor.getElementDescriptor(1), value, discriminator, "$path.$key")
        }
        else -> null
    }

    /**
     * The descriptor of the subclass of a sealed [descriptor] whose serial name is [type]: a sealed type's descriptor holds
     * the discriminator and then one element per subclass, by its serial name.
     */
    private fun subclassOf(descriptor: SerialDescriptor, type: String): SerialDescriptor? {
        if (descriptor.kind != PolymorphicKind.SEALED || descriptor.elementsCount < 2) return null
        val subclasses = descriptor.getElementDescriptor(1)
        return (0 until subclasses.elementsCount).firstOrNull { subclasses.getElementName(it) == type }?.let(subclasses::getElementDescriptor)
    }
}
