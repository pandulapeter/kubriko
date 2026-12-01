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

import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads and writes a [KeyValue] in JSON: a fixed key as its bare name, read as [KeyChoice] reads one (older names too).
 */
internal object KeyValueSerializer : FixedOrPropertySerializer<KeyValue, KeyValue.Property>(
    valueClass = KeyValue::class,
    summary = KeyValue.SUMMARY,
    fixedName = "key",
    fixedKind = PrimitiveKind.STRING,
    propertyClass = KeyValue.Property::class,
    propertySerializer = KeyValue.Property.serializer(),
    noun = "a key value",
    fixedForm = "a key's name",
) {
    override fun encodeFixed(json: Json, value: KeyValue) = json.encodeToJsonElement(KeyChoice.serializer(), (value as KeyValue.Fixed).key)

    override fun decodeFixed(json: Json, element: JsonPrimitive) = if (element.isString) KeyValue.Fixed(json.decodeFromJsonElement(KeyChoice.serializer(), element)) else throw notAValue(element)
}
