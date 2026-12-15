/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.longOrNull

/**
 * This Property starting with what a Scene keeps for it ([value]), or as it is while the Scene keeps nothing, or nothing
 * of its kind: the value an Actor has, whichever of the two gives it.
 */
internal fun PropertyDefinition.startingWith(value: JsonElement?): PropertyDefinition = when (this) {
    is PropertyDefinition.Number -> copy(initialValue = (value as? JsonPrimitive)?.floatOrNull ?: initialValue)
    is PropertyDefinition.Text -> copy(initialValue = value.text ?: initialValue)
    is PropertyDefinition.Toggle -> copy(initialValue = (value as? JsonPrimitive)?.booleanOrNull ?: initialValue)
    is PropertyDefinition.Color -> copy(initialValue = (value as? JsonPrimitive)?.longOrNull?.let(SceneSettingsState::argbOf) ?: initialValue)
    is PropertyDefinition.ActorType -> copy(initialValue = value.text ?: initialValue)
    is PropertyDefinition.AudioFile -> withInitialValue(value.text ?: initialValue)
    is PropertyDefinition.NumberList -> copy(initialValue = (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.floatOrNull } ?: initialValue)
    is PropertyDefinition.TextList -> copy(initialValue = (value as? JsonArray)?.mapNotNull { it.text } ?: initialValue)
    is PropertyDefinition.Scene, is PropertyDefinition.Key, is PropertyDefinition.Actor, is PropertyDefinition.Place -> this
}

private val JsonElement?.text get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
