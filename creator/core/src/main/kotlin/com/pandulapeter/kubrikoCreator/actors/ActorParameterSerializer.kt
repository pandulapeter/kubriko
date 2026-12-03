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
 * Refuses a file declaring a [PropertyDefinition.Actor], which only hand-written functions do.
 */
internal object ActorParameterSerializer : KSerializer<PropertyDefinition.Actor> {
    private const val REASON = "Only a hand-written Kotlin function can take an Actor."

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("actor") { annotations = listOf(Description("$REASON Never in a file.")) }

    override fun serialize(encoder: Encoder, value: PropertyDefinition.Actor): Unit = encoder.beginStructure(descriptor).endStructure(descriptor)

    override fun deserialize(decoder: Decoder): PropertyDefinition.Actor = throw SerializationException(REASON)
}
