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
 * Reads and writes a [SceneValue] in JSON: a fixed Scene as its bare name.
 */
internal object SceneValueSerializer : FixedOrPropertySerializer<SceneValue, SceneValue.Property>(
    valueClass = SceneValue::class,
    summary = SceneValue.SUMMARY,
    fixedName = "scene",
    fixedKind = PrimitiveKind.STRING,
    propertyClass = SceneValue.Property::class,
    propertySerializer = SceneValue.Property.serializer(),
    noun = "a Scene value",
    fixedForm = "a Scene's name",
) {
    override fun encodeFixed(json: Json, value: SceneValue) = JsonPrimitive((value as SceneValue.Fixed).name)

    override fun decodeFixed(json: Json, element: JsonPrimitive) = if (element.isString) SceneValue.Fixed(element.content) else throw notAValue(element)
}
