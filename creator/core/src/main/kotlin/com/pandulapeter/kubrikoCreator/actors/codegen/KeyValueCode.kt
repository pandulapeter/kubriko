/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.propertyReference

/**
 * The Kotlin expressions of the keys and Scenes Blocks take ([KeyValue], [SceneValue]).
 */
internal object KeyValueCode {

    /**
     * [value] as a Compose `Key`, or null for a key no Compose constant has, or a key value that doesn't exist.
     */
    fun key(value: KeyValue, scope: BlockScope): String? = when (value) {
        is KeyValue.Fixed -> literalOf(value.key)
        is KeyValue.Property -> value.propertyReference?.takeIf { scope.hasProperty(it) }?.let { BlockCodeGenerator.propertyExpression(it, scope) }
    }

    /**
     * [key] as a Compose `Key` constant, or null for one Compose doesn't have.
     */
    fun literalOf(key: KeyChoice): String? = if (key.isKnown) "Key.${key.composeKeyName}" else null

    /**
     * [value] as the name of a Scene, or null for none chosen, or a Scene value that doesn't exist.
     */
    fun scene(value: SceneValue, scope: BlockScope): String? = when (value) {
        is SceneValue.Fixed -> value.name.ifEmpty { null }?.let(BlockCodeGenerator::stringLiteral)
        is SceneValue.Property -> value.propertyReference?.takeIf { scope.hasProperty(it) }?.let { BlockCodeGenerator.propertyExpression(it, scope) }
    }
}
