/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.TextFont
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * Properties written as short lines, as [EventNotation] writes Events.
 */
internal object TypeNotation {

    fun of(property: PropertyDefinition) = when (property) {
        is PropertyDefinition.Number -> "${property.name}: number = ${EventNotation.number(property.initialValue)}"
        is PropertyDefinition.Text -> "${property.name}: text = \"${property.initialValue}\""
        is PropertyDefinition.Toggle -> "${property.name}: toggle = ${if (property.initialValue) "on" else "off"}"
        is PropertyDefinition.Color -> "${property.name}: color = ${ColorHex.format(property.initialValue)}"
        is PropertyDefinition.ActorType -> "${property.name}: Actor type = ${property.initialValue.ifEmpty { "none" }}"
        is PropertyDefinition.Sound -> "${property.name}: sound = ${property.initialValue.ifEmpty { "none" }}"
        is PropertyDefinition.Music -> "${property.name}: music = ${property.initialValue.ifEmpty { "none" }}"
        is PropertyDefinition.Scene -> "${property.name}: Scene = ${property.initialValue.ifEmpty { "none" }}"
        is PropertyDefinition.NumberList -> "${property.name}: number list = ${EventNotation.items(property)}"
        is PropertyDefinition.TextList -> "${property.name}: text list = ${EventNotation.items(property)}"
        is PropertyDefinition.Key -> "${property.name}: key = ${property.initialValue.composeKeyName}"
        is PropertyDefinition.Actor -> "${property.name}: Actor"
        is PropertyDefinition.Place -> "${property.name}: place"
    }
}
