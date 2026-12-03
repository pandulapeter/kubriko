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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.propertyReference

/**
 * The code of the Blocks changing a Property.
 */
internal object PropertyBlockCode {

    /**
     * The statement of [block], or a comment if there is no Property of the name and kind it changes (one that was renamed,
     * deleted, or not chosen yet), so that the generated code always compiles. The other Actor's is changed only while that
     * Actor has it.
     */
    fun of(block: BlockDefinition, scope: BlockScope): BlockCode {
        val reference = checkNotNull(block.propertyReference)
        val narrowed = if (scope.hasProperty(reference)) OtherActorCode.narrowed(listOf(reference), scope) else null
        if (narrowed == null) return BlockCode(listOf("// Choose a Property for this Block."))
        val property = BlockCodeGenerator.propertyExpression(reference, narrowed.scope)
        return BlockCode(
            lines = listOf((narrowed.check?.let { "if ($it) " } ?: "") + "$property ${changeOf(block, property, narrowed.scope)}"),
            managers = BlockCodeGenerator.managersReachedBy(reference.manager, scope),
        )
    }

    private fun changeOf(block: BlockDefinition, property: String, scope: BlockScope) = when (block) {
        is BlockDefinition.SetNumber -> "= ${NumberValueCode.float(block.value, scope)}"
        is BlockDefinition.ChangeNumber -> "+= ${NumberValueCode.float(block.by, scope)}"
        is BlockDefinition.SetText -> "= ${TextAndToggleValueCode.text(block.value, scope)}"
        is BlockDefinition.SetToggle -> "= ${TextAndToggleValueCode.toggle(block.value, scope)}"
        is BlockDefinition.SetColorProperty -> "= ${ColorValueCode.color(block.value, scope)}"
        is ListBlock -> "= ${ListCode.changed(block, property, scope)}"
        else -> throw IllegalArgumentException("$block changes no Property.")
    }
}
