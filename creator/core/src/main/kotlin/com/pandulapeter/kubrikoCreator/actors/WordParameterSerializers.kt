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
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Refuses a file declaring a parameter of a kind ([serialName]) that only hand-written functions take, for [reason].
 */
internal abstract class WordParameterSerializer<T : PropertyDefinition>(serialName: String, private val reason: String) : KSerializer<T> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(serialName) { annotations = listOf(Description("$reason Never in a file.")) }

    override fun serialize(encoder: Encoder, value: T): Unit = encoder.beginStructure(descriptor).endStructure(descriptor)

    override fun deserialize(decoder: Decoder): T = throw SerializationException(reason)
}

/**
 * Refuses a file declaring a [PropertyDefinition.Actor].
 */
internal object ActorParameterSerializer : WordParameterSerializer<PropertyDefinition.Actor>("actor", "Only a hand-written Kotlin function can take an Actor.")

/**
 * Refuses a file declaring a [PropertyDefinition.Place].
 */
internal object PlaceParameterSerializer : WordParameterSerializer<PropertyDefinition.Place>("place", "Only a hand-written Kotlin function can take a place.")
