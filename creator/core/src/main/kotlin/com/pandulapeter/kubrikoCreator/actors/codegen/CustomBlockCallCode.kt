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

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind

/**
 * The call of a custom Block's function ([EventFunctions]): every parameter in its order, given what the call says or,
 * where it says nothing (or something of another kind), the parameter's starting value, so a call made before a
 * parameter was added still compiles. A call of a custom Block that doesn't exist, or isn't generated, is a comment.
 */
internal object CustomBlockCallCode {

    fun of(block: BlockDefinition.CallBlock, scope: BlockScope): BlockCode {
        val signature = scope.customBlockOf(block.block, block.manager)
            ?.takeIf { GeneratedCode.isCustomBlockGenerated(it.name, it.parameters) }
            ?: return BlockCode(listOf(if (block.block.isEmpty()) "// Choose a custom Block for this Block." else "// There is no custom Block called ${block.block} to call."))
        val receiver = if (scope.isOwn(block.manager)) "" else scope.managerField(checkNotNull(block.manager)) + "."
        val arguments = signature.parameters.map { parameter ->
            val argument = block.arguments.firstOrNull { it.parameter == parameter.name && it.kind == PropertyKind.of(parameter) } ?: BlockArgument.defaultOf(parameter)
            expressionOf(checkNotNull(argument), scope)
        }
        return BlockCode(
            lines = listOf(arguments.joinToString(prefix = "$receiver${signature.name}(", postfix = ")")),
            imports = if (signature.parameters.any { it is PropertyDefinition.Color }) setOf(ColorValueCode.IMPORT) else emptySet(),
            managers = BlockCodeGenerator.managersReachedBy(block.manager, scope),
        )
    }

    private fun expressionOf(argument: BlockArgument, scope: BlockScope) = when (argument) {
        is BlockArgument.Number -> NumberValueCode.float(argument.value, scope)
        is BlockArgument.Text -> TextAndToggleValueCode.text(argument.value, scope)
        is BlockArgument.Toggle -> TextAndToggleValueCode.toggle(argument.value, scope)
        is BlockArgument.Color -> ColorValueCode.color(argument.value, scope)
    }
}
