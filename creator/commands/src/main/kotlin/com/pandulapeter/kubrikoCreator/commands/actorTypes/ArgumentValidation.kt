/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * Why [arguments] can't be what the [parameters] of [owner] are given: one is for a parameter it doesn't have ([missing], or
 * [missingSimilar] when some are called almost that), of another kind ([ofOtherKind]), or given
 * twice ([repeated]).
 */
internal fun validateArguments(
    arguments: List<BlockArgument>,
    parameters: List<PropertyDefinition>,
    owner: String,
    missing: LookupProblem,
    missingSimilar: LookupProblem,
    ofOtherKind: CommandProblem = CommandProblem.ARGUMENT_OF_OTHER_KIND,
    repeated: CommandProblem = CommandProblem.ARGUMENT_REPEATED,
): Rejection? {
    arguments.forEachIndexed { index, argument ->
        val parameter = parameters.firstOrNull { it.name == argument.parameter }
            ?: return SimilarNames.rejection(missing, missingSimilar, argument.parameter, parameters.map { it.name }, owner, argument.parameter)
        if (PropertyKind.of(parameter) != argument.kind) return Rejection(ofOtherKind, parameter.name, owner, PropertyKind.of(parameter).serialName)
        if (arguments.take(index).any { it.parameter == argument.parameter }) return Rejection(repeated, argument.parameter)
    }
    return null
}
